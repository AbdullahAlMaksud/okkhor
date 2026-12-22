#import "Voice.h"
#import "Candidates.h"
#import "Controller.h"

static NSString *helper;
static Voice *active;
static NSString *status, *progress;
static __weak NSMenu *latest;

@interface Child : NSObject
- (void)run:(NSArray *)args receive:(void (^)(NSString *))receive;
- (void)stop;
- (void)cancel;
@end

@implementation Child {
  NSTask *task;
  dispatch_queue_t queue;
  NSFileHandle *writer;
}

- (void)run:(NSArray *)args receive:(void (^)(NSString *))receive {
  NSURL *url = helper ? [NSURL fileURLWithPath:helper] :
      [NSBundle.mainBundle URLForAuxiliaryExecutable:@"okkhor-voice"];
  queue = dispatch_queue_create("org.okkhor.voice", DISPATCH_QUEUE_SERIAL);
  dispatch_async(queue, ^{
    self->task = [NSTask new];
    NSTask *child = self->task;
    if (url) child.executableURL = url;
    child.arguments = args;
    NSPipe *inPipe = [NSPipe pipe], *outPipe = [NSPipe pipe];
    child.standardInput = inPipe;
    child.standardOutput = outPipe;
    self->writer = inPipe.fileHandleForWriting;
    fcntl(self->writer.fileDescriptor, F_SETNOSIGPIPE, 1);
    if (!url || ![child launchAndReturnError:nil]) {
      dispatch_async(dispatch_get_main_queue(), ^{ receive(nil); });
      return;
    }
    dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED, 0), ^{
      NSFileHandle *reader = outPipe.fileHandleForReading;
      FILE *stream = fdopen(dup(reader.fileDescriptor), "r");
      if (stream) {
        char *line = nullptr;
        size_t size = 0;
        while (getline(&line, &size, stream) >= 0) @autoreleasepool {
          line[strcspn(line, "\r\n")] = 0;
          NSString *value = [NSString stringWithUTF8String:line];
          if (value) dispatch_async(dispatch_get_main_queue(), ^{ receive(value); });
        }
        free(line);
        fclose(stream);
      }
      dispatch_async(dispatch_get_main_queue(), ^{ receive(nil); });
    });
  });
}

- (void)stop {
  dispatch_async(queue, ^{ if (self->writer) write(self->writer.fileDescriptor, "stop\n", 5); });
}

- (void)cancel {
  dispatch_async(queue, ^{
    [self->writer closeAndReturnError:nil];
    if (self->task.running) [self->task terminate];
  });
}
@end

static Child *query, *installer;
static void updateMenu() {
  NSMenuItem *item = [latest itemWithTag:701];
  BOOL unsupported = [status isEqual:@"unsupported"];
  item.title = unsupported ? @"Voice typing needs macOS 26" : @"Voice typing";
  item.action = unsupported ? NULL : @selector(voice:);
  item.enabled = !unsupported;
  NSMenuItem *download = [latest itemWithTag:702];
  download.hidden = !installer && ![status isEqual:@"download"];
  download.title = progress ?: @"Download Bangla voice model";
  download.action = installer ? NULL : @selector(downloadVoice:);
  download.enabled = !installer;
}

@interface Voice ()
- (void)begin;
@end

static void check() {
  if (status || query) return;
  query = [Child new];
  __weak Child *current = query;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 5 * NSEC_PER_SEC), dispatch_get_main_queue(), ^{
    if (query && query == current) [query cancel];
  });
  [query run:@[@"--status"] receive:^(NSString *line) {
    if (!query || query != current) return;
    [query cancel];
    query = nil;
    if ([@[@"ready", @"download", @"unsupported"] containsObject:line]) status = line;
    updateMenu();
    [active begin];
  }];
}

@implementation Voice {
  Candidates *panel;
  id<IMKTextInput> client;
  Child *child;
  NSString *draft;
  BOOL listening, stopping, notice;
  NSTimer *watch;
}
+ (Voice *)active { return active; }
- (id)client { return client; }
#ifdef OKKHOR_TEST
+ (void)testHelper:(NSString *)path {
  [query cancel];
  query = nil;
  helper = path;
  status = nil;
}
#endif

+ (void)menu:(NSMenu *)menu {
  latest = menu;
  NSMenuItem *item = [menu addItemWithTitle:@"" action:NULL keyEquivalent:@"v"];
  item.tag = 701;
  item.keyEquivalentModifierMask = NSEventModifierFlagControl | NSEventModifierFlagOption;
  [menu addItemWithTitle:@"" action:NULL keyEquivalent:@""].tag = 702;
  updateMenu();
  check();
}

+ (void)install {
  if (installer || ![status isEqual:@"download"]) return;
  installer = [Child new];
  [installer run:@[@"--install"] receive:^(NSString *line) {
    if ([line hasPrefix:@"progress "])
      progress = [NSString stringWithFormat:@"Download Bangla voice model (%@%%)", [line substringFromIndex:9]];
    if (!line) {
      installer = nil;
      progress = status = nil;
      check();
    }
    updateMenu();
  }];
  updateMenu();
}

+ (void)start:(OkkhorInputController *)controller panel:(Candidates *)view {
  Voice *session = [Voice new];
  session->_owner = controller;
  session->panel = view;
  session->client = controller.client;
  active = session;
  if (status) [session begin];
  else check();
}

- (void)begin {
  if (notice || child) return;
  if (_owner.secure || !status || [status isEqual:@"unsupported"]) return [self finish:NO];
  if ([status isEqual:@"download"]) return [self message:@"বাংলা ভয়েস মডেল নামানো নেই"];
  child = [Child new];
  __weak Voice *session = self;
  watch = [NSTimer scheduledTimerWithTimeInterval:0.25 repeats:YES block:^(__unused NSTimer *timer) {
    if (session.owner.secure) [session finish:NO];
  }];
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 60 * NSEC_PER_SEC), dispatch_get_main_queue(), ^{
    Voice *pending = session;
    if (pending && !pending->listening) [pending finish:YES];
  });
  [child run:@[] receive:^(NSString *line) {
    if (active && active == session) [session receive:line];
  }];
}

- (void)message:(NSString *)text {
  [child cancel];
  child = nil;
  notice = YES;
  [panel label:text controller:_owner];
  __weak Voice *session = self;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 3 * NSEC_PER_SEC), dispatch_get_main_queue(), ^{
    [session finish:NO];
  });
}

- (void)receive:(NSString *)line {
  if (_owner.secure) return [self finish:NO];
  if (notice) return;
  if (!line) return [self finish:YES];
  if ([line isEqual:@"listening"] && !stopping) {
    listening = YES;
    [panel label:@"শুনছি…" controller:_owner];
    __weak Voice *session = self;
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 60 * NSEC_PER_SEC), dispatch_get_main_queue(), ^{
      [session stop];
    });
  } else if ([line hasPrefix:@"draft "]) {
    NSString *text = [line substringFromIndex:6];
    if ([text isEqual:draft ?: @""]) return;
    draft = text;
    [client setMarkedText:text selectionRange:NSMakeRange(text.length, 0)
         replacementRange:NSMakeRange(NSNotFound, 0)];
  } else if ([line hasPrefix:@"final "]) {
    [self insert:[line substringFromIndex:6]];
  } else if ([line isEqual:@"error microphone"]) {
    [self message:@"মাইক্রোফোনের অনুমতি দিন"];
  } else if ([line hasPrefix:@"error "]) {
    if ([line isEqual:@"error download"] || [line isEqual:@"error unsupported"]) {
      status = [line substringFromIndex:6];
      updateMenu();
    }
    if ([line isEqual:@"error download"]) [self message:@"বাংলা ভয়েস মডেল নামানো নেই"];
    else [self finish:YES];
  }
}

- (void)stop {
  if (active != self || stopping) return;
  if (!child || _owner.secure) return [self finish:NO];
  stopping = YES;
  [panel label:@"লেখা তৈরি হচ্ছে…" controller:_owner];
  [child stop];
  __weak Voice *session = self;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 5 * NSEC_PER_SEC), dispatch_get_main_queue(), ^{
    [session finish:YES];
  });
}

- (void)finish:(BOOL)commit { [self insert:commit ? draft : nil]; }

- (void)insert:(NSString *)text {
  if (active != self) return;
  id<IMKTextInput> target = client;
  BOOL clear = draft.length > 0;
  BOOL commit = text.length && !_owner.secure;
  [watch invalidate];
  [panel hide];
  [child cancel];
  active = nil;
  NSRange range = NSMakeRange(NSNotFound, 0);
  if (commit) [target insertText:text replacementRange:range];
  else if (clear) [target setMarkedText:@"" selectionRange:NSMakeRange(0, 0) replacementRange:range];
}
@end
