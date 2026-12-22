#import "Controller.h"
#import <Carbon/Carbon.h>
#include "../engine.h"

static bool isEnabled(TISInputSourceRef source) {
  return CFBooleanGetValue((CFBooleanRef)TISGetInputSourceProperty(
      source, kTISPropertyInputSourceIsEnabled));
}

static int registerModes(NSBundle *bundle) {
  OSStatus status = TISRegisterInputSource((__bridge CFURLRef)bundle.bundleURL);
  printf("Register %s: %d\n", bundle.bundlePath.UTF8String, (int)status);
  if (status != noErr) return 1;
  int failed = 0;
  bool added = false, enabled = false;
  for (NSString *mode in @[@"", @".Phonetic"]) {
    NSString *name = [bundle.bundleIdentifier stringByAppendingString:mode];
    NSDictionary *filter = @{(__bridge NSString *)kTISPropertyInputSourceID: name};
    NSArray *sources = CFBridgingRelease(TISCreateInputSourceList((__bridge CFDictionaryRef)filter, true));
    if (!sources.count) {
      printf("Missing %s\n", name.UTF8String);
      failed = 1;
      continue;
    }
    auto source = (__bridge TISInputSourceRef)sources.firstObject;
    // An update keeps the layouts the user chose. Only the parent, listed first, shows this.
    if (!mode.length) added = isEnabled(source);
    if (!added && TISEnableInputSource(source) != noErr) failed = 1;
    // Recent macOS returns noErr but waits for the user to add the keyboard.
    if (!mode.length) enabled = isEnabled(source);
  }
  if (!failed)
    puts(enabled ? "Okkhor is ready in the input menu."
                 : "Installed. Add Okkhor in System Settings to use it.");
  return failed;
}

int main(int argc, char **argv) {
  @autoreleasepool {
    if (argc == 2 && !strcmp(argv[1], "--check")) {
      auto phonetic = ok_fixed(false);
      auto national = ok_fixed(true);
      ok_destroy(national);
      ok_destroy(phonetic);
      return 0;
    }
    NSBundle *bundle = NSBundle.mainBundle;
    if (argc == 2 && !strcmp(argv[1], "--register")) return registerModes(bundle);
    if (argc != 1) return 1;
    [NSApplication sharedApplication];
    __attribute__((objc_precise_lifetime)) IMKServer *server = [[IMKServer alloc]
        initWithName:[bundle objectForInfoDictionaryKey:@"InputMethodConnectionName"]
        bundleIdentifier:bundle.bundleIdentifier];
    if (!server) return 1;
    [NSApp run];
  }
  return 0;
}
