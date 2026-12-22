#import <InputMethodKit/InputMethodKit.h>

@interface OkkhorInputController : IMKInputController
- (void)choose:(NSUInteger)index;
- (BOOL)secure;
@end
