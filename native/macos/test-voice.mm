#import "Voice.h"

static void waitFor(BOOL (^done)(), double seconds = 2) {
  NSDate *end = [NSDate dateWithTimeIntervalSinceNow:seconds];
  while (!done()) {
    assert(end.timeIntervalSinceNow > 0);
    [NSRunLoop.currentRunLoop runUntilDate:[NSDate dateWithTimeIntervalSinceNow:0.01]];
  }
}

static void fake(NSString *body, NSString *state = @"ready") {
  NSString *path = [@(getenv("HOME")) stringByAppendingPathComponent:NSUUID.UUID.UUIDString];
  NSString *script = [NSString stringWithFormat:
      @"#!/bin/sh\nif [ \"$1\" = --status ]; then echo %@; exit; fi\n"
       "echo listening\n%@\n", state, body];
  assert([script writeToFile:path atomically:YES encoding:NSUTF8StringEncoding error:nil]);
  assert(!chmod(path.fileSystemRepresentation, 0700));
  [Voice testHelper:path];
}

static BOOL toggle(TestController *c) {
  return key(c, 'v', kVK_ANSI_V, NSEventModifierFlagControl | NSEventModifierFlagOption);
}

static NSString *label() {
  for (NSWindow *window in NSApp.windows)
    if ([window isKindOfClass:NSPanel.class] && window.visible)
      return [[window.contentView valueForKey:@"words"] firstObject];
  return nil;
}

static void voiceTests(TestController *c, TestController *d) {
  Client *a = c.fake, *b = d.fake;
  [c commitComposition:a];
  [a.text setString:@""];
  [b.text setString:@""];
  NSString *draft = @"আমি \"বাংলা\" 🎙️";
  NSString *listen = @"echo 'draft আমি \"বাংলা\" 🎙️'\nread line || exit\n"
                      "[ \"$line\" = stop ] || exit 1\n";
  fake(@"echo 'draft আমি'\necho 'final আমি বাংলা।'");
  assert(toggle(c));
  waitFor(^BOOL{ return !Voice.active; });
  assert([a.text isEqual:@"আমি বাংলা।"] && !a.marked.length);
  [a.text setString:@""];
  fake([listen stringByAppendingString:@"sleep 0.15\necho 'final আমি বাংলা।'"]);
  auto start = ^{
    assert(toggle(c));
    waitFor(^BOOL{ return [a.marked isEqual:draft] && [label() isEqual:@"শুনছি…"]; });
  };
  start();
  assert(toggle(c));
  waitFor(^BOOL{ return [label() isEqual:@"লেখা তৈরি হচ্ছে…"]; });
  waitFor(^BOOL{ return !Voice.active; });
  assert([a.text isEqual:@"আমি বাংলা।"] && !a.marked.length);
  [a.text setString:@""];
  start();
  assert(key(c, 0, kVK_Escape) && !a.marked.length && !a.text.length);
  start();
  type(c, "ami");
  assert([a.text isEqual:draft] && [a.marked isEqual:@"আমি"]);
  key(c, 0, kVK_Escape);
  [a.text setString:@""];
  start();
  [d activateServer:b];
  assert([a.text isEqual:draft] && !a.marked.length && !b.text.length);
  assert(toggle(d));
  waitFor(^BOOL{ return [b.marked isEqual:draft]; });
  [d deactivateServer:b];
  assert([b.text isEqual:draft] && !b.marked.length);
  [a.text setString:@""];
  start();
  c.secure = YES;
  assert(!toggle(c) && !Voice.active && !a.text.length && !a.marked.length);
  assert(!toggle(c) && !Voice.active);
  c.secure = NO;
  start();
  c.secure = YES;
  waitFor(^BOOL{ return !Voice.active; });
  assert(!a.marked.length && !a.text.length);
  c.secure = NO;
  start();
  assert(toggle(c));
  assert(key(c, 0, kVK_Escape));
  start();
  [NSRunLoop.currentRunLoop runUntilDate:[NSDate dateWithTimeIntervalSinceNow:0.2]];
  assert([a.marked isEqual:draft] && !a.text.length);
  [c setValue:@"org.okkhor.inputmethod.Okkhor.National" forTag:kTextServiceInputModePropertyTag client:a];
  assert([a.text isEqual:draft] && !a.marked.length);
  [c setValue:@"org.okkhor.inputmethod.Okkhor.Phonetic" forTag:kTextServiceInputModePropertyTag client:a];
  [a.text setString:@""];
  assert(toggle(c));
  assert(key(c, 0, kVK_Escape));
  start();
  [c commitComposition:a];
  assert([a.text isEqual:draft]);
  [a.text setString:@""];
  fake([listen stringByAppendingString:@"read more"]);
  start();
  assert(toggle(c));
  waitFor(^BOOL{ return !Voice.active; }, 6);
  assert([a.text isEqual:draft] && !a.marked.length);
  [a.text setString:@""];
  fake(@"kill -KILL $$");
  assert(toggle(c));
  waitFor(^BOOL{ return !Voice.active; });
  type(c, "ami ");
  assert([a.text isEqual:@"আমি "]);
  [a.text setString:@""];
  fake(@"exit 1", @"download");
  assert(toggle(c));
  waitFor(^BOOL{ return [label() isEqual:@"বাংলা ভয়েস মডেল নামানো নেই"]; });
  NSMenu *menu = c.menu;
  assert(![menu itemWithTitle:@"Download Bangla voice model"].hidden);
  assert(key(c, 0, kVK_Escape));
  fake(@"echo 'error microphone'");
  assert(toggle(c));
  waitFor(^BOOL{ return [label() isEqual:@"মাইক্রোফোনের অনুমতি দিন"]; });
  [c commitComposition:a];
  fake(@"exit 1", @"unsupported");
  menu = c.menu;
  waitFor(^BOOL{ return [menu itemWithTitle:@"Voice typing needs macOS 26"] != nil; });
  assert(![menu itemWithTitle:@"Voice typing needs macOS 26"].enabled);
  assert(toggle(c) && !Voice.active && !a.text.length && !a.marked.length);
}
