#import <AppKit/AppKit.h>
@class OkkhorInputController;
struct Input;

@interface Candidates : NSObject
- (void)update:(Input *)input controller:(OkkhorInputController *)controller;
- (void)label:(NSString *)text controller:(OkkhorInputController *)controller;
- (void)hide;
@end
