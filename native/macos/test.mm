#import "Controller.h"
#import <Carbon/Carbon.h>
#include "../engine.h"
#include <algorithm>
#include <chrono>
#include <random>

@interface Client : NSObject
@property NSMutableString *text;
@property NSString *marked;
@property int queries;
@end

@implementation Client
- (instancetype)init {
  if ((self = [super init])) {
    _text = [NSMutableString string];
    _marked = @"";
  }
  return self;
}
- (void)insertText:(NSString *)text replacementRange:(NSRange)range {
  assert(range.location == NSNotFound && text.length);
  [_text appendString:text];
  _marked = @"";
}
- (void)setMarkedText:(NSString *)text selectionRange:(NSRange)selection
     replacementRange:(NSRange)range {
  assert(range.location == NSNotFound && selection.location == text.length);
  assert(![_marked isEqual:text]);
  _marked = text;
}
- (void)overrideKeyboardWithKeyboardNamed:(NSString *)name {
  assert([name isEqual:@"com.apple.keylayout.US"]);
}
- (NSDictionary *)attributesForCharacterIndex:(NSUInteger)index lineHeightRectangle:(NSRect *)rect {
  ++_queries;
  *rect = NSZeroRect;
  return @{};
}
- (NSInteger)windowLevel { return 0; }
@end

@interface TestController : OkkhorInputController
@property BOOL secure;
@property Client *fake;
@end
@implementation TestController
- (id<IMKTextInput, NSObject>)client { return (id)_fake; }
@end

static NSEvent *event(int ch, int code = 0, NSUInteger flags = 0) {
  NSString *s = [NSString stringWithFormat:@"%C", (unichar)ch];
  return [NSEvent keyEventWithType:NSEventTypeKeyDown location:NSZeroPoint modifierFlags:flags
      timestamp:0 windowNumber:0 context:nil characters:s charactersIgnoringModifiers:s
      isARepeat:NO keyCode:code];
}

static BOOL key(TestController *c, int ch, int code = 0, NSUInteger flags = 0) {
  return [c handleEvent:event(ch, code, flags) client:c.client];
}

static void type(TestController *c, const char *keys) {
  for (; *keys; ++keys) {
    BOOL used = key(c, *keys, 0, isupper(*keys) ? NSEventModifierFlagShift : 0);
    if (!used) {
      assert(*keys == ' ');
      [c.client insertText:@" " replacementRange:NSMakeRange(NSNotFound, 0)];
    }
  }
}

static void fuzz(TestController *c, Client *client) {
  auto reference = ok_fixed(false);
  NSMutableString *expected = [client.text mutableCopy];
  std::mt19937 random(42);
  using Clock = std::chrono::steady_clock;
  double ms[10000];
  for (double &sample : ms) @autoreleasepool {
    constexpr char keys[] = "abcdefghijklmnopqrstuvwxyzAIO.,,     \b\033\r";
    int ch = keys[random() % (sizeof(keys) - 1)];
    int code = ch == 8 ? kVK_Delete : ch == 27 ? kVK_Escape : ch == 13 ? kVK_Return : 0;
    NSEvent *e = event(ch, code);
    auto start = Clock::now();
    BOOL used = [c handleEvent:e client:client];
    sample = std::chrono::duration<double, std::milli>(Clock::now() - start).count();
    assert(used == ok_key(reference, ch, true));
    if (used) [expected appendString:@(ok_commit(reference))];
    assert([client.text isEqual:expected]);
    assert([client.marked isEqual:@(ok_preedit(reference))]);
  }
  ok_destroy(reference);
  std::sort(std::begin(ms), std::end(ms));
  printf("10000 keys: p50 %.3f ms, p95 %.3f ms, p99 %.3f ms\n", ms[4999], ms[9499], ms[9899]);
  assert(ms[9899] <= 4);
}

#include <sys/stat.h>
#include "test-voice.mm"

int main() {
  @autoreleasepool {
    [NSApplication sharedApplication];
    fake(@"exit 1");
    Client *a = [Client new], *b = [Client new];
    TestController *c = [TestController new];
    c.fake = a;
    TestController *d = [TestController new];
    d.fake = b;
    [c activateServer:a];
    type(c, "ami ");
    assert([a.text isEqual:@"আমি "] && !a.marked.length);
    type(c, "hobe");
    assert([a.marked isEqual:@"হবে"]);
    assert(key(c, 0, kVK_DownArrow));
    NSString *choice = a.marked;
    assert(![choice isEqual:@"হবে"]);
    type(c, " ");
    assert([a.text isEqual:[[@"আমি " stringByAppendingString:choice] stringByAppendingString:@" "]]);
    type(c, "hobe");
    assert([a.marked isEqual:choice]);
    key(c, 0, kVK_Escape);
    assert(!a.marked.length);
    [a.text setString:@""];
    type(c, "a");
    assert(key(c, 0, kVK_Delete) && !a.marked.length);
    type(c, ",,");
    assert([a.text isEqual:@"্"]);
    [a.text setString:@""];
    type(c, "ami");
    [c activateServer:a];
    assert(!key(c, 's', 0, NSEventModifierFlagCommand));
    assert([a.text isEqual:@"আমি"] && !a.marked.length);
    for (int code : {kVK_Tab, kVK_LeftArrow, kVK_RightArrow, kVK_PageDown, kVK_ForwardDelete}) {
      [a.text setString:@""];
      type(c, "ami");
      assert(!key(c, 0, code) && [a.text isEqual:@"আমি"] && !a.marked.length);
    }
    [a.text setString:@""];
    type(c, "ami");
    type(d, "ami");
    [c deactivateServer:a];
    assert([a.text isEqual:@"আমি"] && [b.marked isEqual:@"আমি"]);
    [c activateServer:a];
    assert([b.text isEqual:@"আমি"] && !b.marked.length);
    type(c, "ami");
    [c commitComposition:a];
    assert([a.text isEqual:@"আমিআমি"]);
    c.secure = YES;
    assert(!key(c, 'a') && !a.marked.length);
    c.secure = NO;
    type(c, "ami");
    c.secure = YES;
    assert(!key(c, 's'));
    c.secure = NO;
    [c commitComposition:a];
    assert([a.text isEqual:@"আমিআমি"]);
    a.marked = @""; // The protected field replaced the old editor.
    for (int code : {int(kVK_Return), int(kVK_ANSI_KeypadEnter)}) {
      [a.text setString:@""];
      type(c, "ami");
      assert(key(c, 0, code) && [a.text isEqual:@"আমি"]);
    }
    for (auto flag : {NSEventModifierFlagControl, NSEventModifierFlagOption}) {
      [a.text setString:@""];
      type(c, "ami");
      assert(!key(c, 'a', 0, flag) && [a.text isEqual:@"আমি"]);
    }

    [d setValue:@"org.okkhor.inputmethod.Okkhor.National" forTag:kTextServiceInputModePropertyTag client:b];
    [b.text setString:@""];
    type(d, "gfmd hfQVfG");
    assert([b.text isEqual:@"আমি বাংলা।"]);
    assert(key(d, '6', 0, NSEventModifierFlagOption) && [b.text hasSuffix:@"÷"]);
    assert(!key(d, 'a', 0, NSEventModifierFlagOption));

    assert(key(d, 'J', 0, NSEventModifierFlagCapsLock) && [b.text hasSuffix:@"ক"]);
    type(d, "g");
    assert(!key(d, 0, kVK_UpArrow) && [b.text hasSuffix:@"্"] && !b.marked.length);
    [a.text setString:@""];
    type(c, "ami");
    assert(!a.queries && c.menu.numberOfItems == 6);
    [NSRunLoop.currentRunLoop runUntilDate:[NSDate dateWithTimeIntervalSinceNow:0.05]];
    assert(a.queries == 1);
    for (NSWindow *window in NSApp.windows) {
      if (![window isKindOfClass:NSPanel.class] || !window.visible) continue;
      NSEvent *click = [NSEvent mouseEventWithType:NSEventTypeLeftMouseDown location:NSMakePoint(9, 9)
          modifierFlags:0 timestamp:0 windowNumber:window.windowNumber context:nil eventNumber:1
          clickCount:1 pressure:1];
      [window.contentView mouseDown:click];
    }
    assert([a.text isEqual:@"আমি"] && !a.marked.length);
    [a.text setString:@""];
    for (int i = 0; i < 65; ++i) type(c, "k");
    assert(a.text.length && [a.marked isEqual:@"ক"]);
    [c deactivateServer:a];
    assert(!a.marked.length);
    fuzz(c, a);
    voiceTests(c, d);
  }
}
