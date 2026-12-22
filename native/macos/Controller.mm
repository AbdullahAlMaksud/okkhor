#import "Voice.h"
#import "Controller.h"
#import "Candidates.h"
#import <Carbon/Carbon.h>
#include "../engine.h"

static OkkhorInputController *owner;
static Candidates *panel;
static const NSRange current = {NSNotFound, 0};

static Input *engine(bool national) {
  static Input *inputs[2];
  if (!inputs[national])
    inputs[national] = ok_fixed(national);
  return inputs[national];
}

@implementation OkkhorInputController {
  bool national;
  NSString *marked;
}

+ (void)initialize {
  if (self != OkkhorInputController.class) return;
  [NSDistributedNotificationCenter.defaultCenter addObserver:self
      selector:@selector(sourceChanged:)
      name:(__bridge NSString *)kTISNotifySelectedKeyboardInputSourceChanged object:nil];
}

+ (void)sourceChanged:(NSNotification *)notification {
  if (!owner && !Voice.active) return;
  auto source = TISCopyCurrentKeyboardInputSource();
  if (!source) return;
  NSString *bundle = (__bridge NSString *)TISGetInputSourceProperty(source, kTISPropertyBundleID);
  if (![bundle isEqual:NSBundle.mainBundle.bundleIdentifier])
    [owner discard];
  [Voice.active finish:YES];
  CFRelease(source);
}

- (void)discard {
  if (owner != self) return;
  ok_reset(engine(national));
  marked = nil;
  [panel hide];
  owner = nil;
}

- (BOOL)secure {
  return IsSecureEventInputEnabled();
}

- (void)activateServer:(id)sender {
  if (Voice.active && (Voice.active.owner != self || Voice.active.client != sender || self.secure))
    [Voice.active finish:!self.secure];
  if ([self secure]) [owner discard];
  else if (owner != self) [owner commitComposition:nil];
  [sender overrideKeyboardWithKeyboardNamed:@"com.apple.keylayout.US"];
}

- (void)setValue:(id)value forTag:(long)tag client:(id)sender {
  if (tag != kTextServiceInputModePropertyTag) {
    [super setValue:value forTag:tag client:sender];
    return;
  }
  bool next = [value isEqual:@"org.okkhor.inputmethod.Okkhor.National"];
  if (next != national) [self commitComposition:sender];
  national = next;
}

- (void)render {
  auto input = engine(national);
  NSString *text = @(ok_commit(input));
  NSString *draft = @(ok_preedit(input));
  BOOL pending = ok_pending(input);
  owner = pending ? self : nil;
  BOOL suggestions = pending && ok_candidate(input, 0);
  if (!suggestions) [panel hide];

  // Insertion consumes the previous marked range, even at the 64-key boundary.
  if (text.length) {
    marked = nil;
    [self.client insertText:text replacementRange:current];
    if (owner != self) return;
  }
  if (![draft isEqual:marked ?: @""]) {
    marked = draft;
    [self.client setMarkedText:draft selectionRange:NSMakeRange(draft.length, 0)
              replacementRange:current];
  }
  if (owner == self && suggestions) {
    if (!panel) panel = [Candidates new];
    [panel update:input controller:self];
  }
}

- (void)commitComposition:(id)sender {
  if (Voice.active.owner == self) [Voice.active finish:YES];
  if (owner != self) return;
  if ([self secure]) [self discard];
  else if (ok_key(engine(national), 260, true)) [self render];
}

- (void)deactivateServer:(id)sender {
  [self commitComposition:sender];
}

- (void)inputControllerWillClose {
  [self commitComposition:nil];
  [super inputControllerWillClose];
}

- (void)hidePalettes {
  if (owner == self) [panel hide];
}

- (void)choose:(NSUInteger)index {
  if (owner != self) return;
  if ([self secure]) [self discard];
  else if (ok_select(engine(national), index)) [self render];
}

- (BOOL)handleEvent:(NSEvent *)event client:(id)sender {
  if (event.type != NSEventTypeKeyDown) return NO;
  if ([self secure]) {
    [Voice.active finish:NO];
    [owner discard];
    return NO;
  }
  if (owner != self) [owner commitComposition:nil];
  auto flags = event.modifierFlags;
  if (Voice.active && (Voice.active.owner != self || Voice.active.client != sender))
    [Voice.active finish:YES];
  auto shortcut = NSEventModifierFlagControl | NSEventModifierFlagOption;
  if (event.keyCode == kVK_ANSI_V &&
      (flags & (shortcut | NSEventModifierFlagCommand | NSEventModifierFlagShift)) == shortcut) {
    if (!event.isARepeat) [self voice:nil];
    return YES;
  }
  if (Voice.active) {
    BOOL cancel = event.keyCode == kVK_Escape;
    [Voice.active finish:!cancel];
    if (cancel) return YES;
  }
  bool option = flags & NSEventModifierFlagOption;
  if ((flags & (NSEventModifierFlagCommand | NSEventModifierFlagControl)) ||
      (option && !national)) {
    [self commitComposition:sender];
    return NO;
  }

  int key;
  if (option) {
    NSString *chars = event.charactersIgnoringModifiers;
    int ch = chars.length == 1 ? [chars characterAtIndex:0] : 0;
    if (ch < 33 || ch > 126 || !ok_key(engine(true), 0x1000 | tolower(ch), true)) {
      [self commitComposition:sender];
      return NO;
    }
    [self render];
    return YES;
  }
  switch (event.keyCode) {
  case kVK_Return:
  case kVK_ANSI_KeypadEnter: key = 13; break;
  case kVK_Delete: key = 8; break;
  case kVK_Escape: key = 27; break;
  case kVK_UpArrow:
  case kVK_DownArrow:
    if (!national) {
      key = event.keyCode == kVK_UpArrow ? 256 : 257;
      break;
    }
    [[fallthrough]];
  case kVK_LeftArrow:
  case kVK_RightArrow:
  case kVK_Tab:
  case kVK_Home:
  case kVK_End:
  case kVK_PageUp:
  case kVK_PageDown:
  case kVK_ForwardDelete:
    [self commitComposition:sender];
    return NO;
  default: {
    NSString *chars = national ? event.charactersIgnoringModifiers : event.characters;
    if (chars.length != 1) return NO;
    key = [chars characterAtIndex:0];
    if (key < 32 || key > 126) return NO;
    if (national)
      key = flags & NSEventModifierFlagShift ? toupper(key) : tolower(key);
  }
  }
  if (!ok_key(engine(national), key, true)) return NO;
  [self render];
  return YES;
}

- (void)voice:(id)sender {
  if (self.secure) return [Voice.active finish:NO];
  if (Voice.active.owner == self) return [Voice.active stop];
  [Voice.active finish:YES];
  [owner commitComposition:nil];
  if (!panel) panel = [Candidates new];
  [Voice start:self panel:panel];
}

- (void)downloadVoice:(id)sender { [Voice install]; }

- (NSMenu *)menu {
  NSMenu *menu = [NSMenu new];
  auto input = engine(false);
  [menu addItemWithTitle:@"Vertical suggestions" action:@selector(vertical:)
           keyEquivalent:@""].state = ok_vertical_suggestions(input);
  [menu addItemWithTitle:@"Remember my choices" action:@selector(learning:)
           keyEquivalent:@""].state = ok_learning(input);
  [Voice menu:menu];
  [menu addItemWithTitle:@"Key map and guide" action:@selector(guide:) keyEquivalent:@""];
  NSString *version = [NSBundle.mainBundle objectForInfoDictionaryKey:@"CFBundleShortVersionString"];
  [menu addItemWithTitle:[@"Okkhor " stringByAppendingString:version ?: @""]
                  action:NULL keyEquivalent:@""];
  return menu;
}

- (void)vertical:(id)sender {
  auto input = engine(false);
  ok_set_vertical_suggestions(input, !ok_vertical_suggestions(input));
  if (owner && ok_candidate(input, 0)) [panel update:input controller:owner];
}

- (void)learning:(id)sender {
  auto input = engine(false);
  ok_set_learning(input, !ok_learning(input));
}

- (void)guide:(id)sender {
  [NSWorkspace.sharedWorkspace openURL:
      [NSURL URLWithString:@"https://abdullahalmaksud.github.io/okkhor/#try"]];
}
@end
