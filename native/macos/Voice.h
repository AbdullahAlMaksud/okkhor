#import <AppKit/AppKit.h>
@class Candidates, OkkhorInputController;

@interface Voice : NSObject
@property(readonly) id client;
@property(readonly) OkkhorInputController *owner;
+ (Voice *)active;
+ (void)start:(OkkhorInputController *)controller panel:(Candidates *)panel;
+ (void)menu:(NSMenu *)menu;
+ (void)install;
- (void)stop;
- (void)finish:(BOOL)commit;
#ifdef OKKHOR_TEST
+ (void)testHelper:(NSString *)path;
#endif
@end
