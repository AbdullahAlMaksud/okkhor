#import "Candidates.h"
#import "Controller.h"
#include "../engine.h"

@interface WordView : NSView
@property NSArray<NSString *> *words;
@property NSArray<NSValue *> *cells;
@property NSUInteger selected;
@property (weak) OkkhorInputController *controller;
@end

static NSDictionary *style() {
  static NSDictionary *attributes = @{NSFontAttributeName: [NSFont systemFontOfSize:17],
                                      NSForegroundColorAttributeName: NSColor.labelColor};
  return attributes;
}

@implementation WordView
- (BOOL)isFlipped { return YES; }
- (BOOL)acceptsFirstMouse:(NSEvent *)event { return YES; }

- (void)mouseDown:(NSEvent *)event {
  NSPoint p = [self convertPoint:event.locationInWindow fromView:nil];
  for (NSUInteger i = 0; i < _cells.count; ++i)
    if (NSPointInRect(p, _cells[i].rectValue)) {
      [_controller choose:i];
      return;
    }
}

- (void)drawRect:(NSRect)dirty {
  [NSColor.windowBackgroundColor setFill];
  NSRectFill(dirty);
  for (NSUInteger i = 0; i < _words.count; ++i) {
    NSRect cell = _cells[i].rectValue;
    NSDictionary *attrs = style();
    if (i == _selected) {
      [NSColor.controlAccentColor setFill];
      [[NSBezierPath bezierPathWithRoundedRect:cell xRadius:5 yRadius:5] fill];
      attrs = @{NSFontAttributeName: style()[NSFontAttributeName],
                NSForegroundColorAttributeName: NSColor.selectedMenuItemTextColor};
    }
    [_words[i] drawInRect:NSInsetRect(cell, 8, 4) withAttributes:attrs];
  }
}
@end

static NSScreen *screenAt(NSPoint point) {
  for (NSScreen *screen in NSScreen.screens)
    if (NSPointInRect(point, screen.frame)) return screen;
  return nil;
}

@implementation Candidates {
  NSPanel *window;
  WordView *view;
  NSCache<NSString *, NSValue *> *sizes;
  NSRect last;
  BOOL queued;
  NSString *label;
  Input *input;
  __weak OkkhorInputController *controller;
}

- (void)hide {
  controller = nil;
  view.controller = nil;
  if (window.visible) [window orderOut:nil];
}

- (void)label:(NSString *)text controller:(OkkhorInputController *)client {
  [self update:nullptr controller:client];
  label = text;
}

- (void)update:(Input *)next controller:(OkkhorInputController *)client {
  label = nil;
  input = next;
  controller = client;
  view.controller = nil;
  if (queued) return;
  queued = YES;
  [self performSelector:@selector(refresh) withObject:nil afterDelay:0];
}

- (void)refresh {
  queued = NO;
  OkkhorInputController *target = controller;
  if (!target) return;
  if (target.secure) {
    [target commitComposition:nil];
    return;
  }
  NSRect caret = NSZeroRect;
  [target.client attributesForCharacterIndex:0 lineHeightRectangle:&caret];
  NSInteger level = [target.client windowLevel] + 1;
  if (target != controller || queued) return;
  if (caret.size.height > 0 && screenAt(caret.origin)) last = caret;
  else caret = last;
  NSScreen *screen = screenAt(caret.origin);
  if (!caret.size.height || !screen) {
    caret.origin = NSEvent.mouseLocation;
    screen = screenAt(caret.origin) ?: NSScreen.mainScreen;
  }
  NSRect bounds = screen.visibleFrame;
  if (!window) {
    window = [[NSPanel alloc] initWithContentRect:NSZeroRect
        styleMask:NSWindowStyleMaskBorderless | NSWindowStyleMaskNonactivatingPanel
        backing:NSBackingStoreBuffered defer:NO];
    window.hidesOnDeactivate = NO;
    window.hasShadow = YES;
    window.animationBehavior = NSWindowAnimationBehaviorNone;
    window.collectionBehavior = NSWindowCollectionBehaviorCanJoinAllSpaces |
        NSWindowCollectionBehaviorFullScreenAuxiliary | NSWindowCollectionBehaviorIgnoresCycle;
    view = [WordView new];
    window.contentView = view;
    sizes = [NSCache new];
    sizes.countLimit = 512;
  }

  NSMutableArray *words = [NSMutableArray array];
  NSMutableArray *cells = [NSMutableArray array];
  bool vertical = !label && ok_vertical_suggestions(input);
  CGFloat width = 0, height = 0;
  for (NSUInteger i = 0; ; ++i) {
    if (label && i) break;
    const char *s = label ? label.UTF8String : ok_candidate(input, i);
    if (!s) break;
    NSString *word = @(s);
    NSValue *cached = [sizes objectForKey:word];
    if (!cached) {
      cached = [NSValue valueWithSize:[word sizeWithAttributes:style()]];
      [sizes setObject:cached forKey:word];
    }
    NSSize size = cached.sizeValue;
    NSRect cell = NSMakeRect(vertical ? 0 : width, vertical ? height : 0,
                             ceil(size.width) + 16, ceil(size.height) + 8);
    width = MAX(width, NSMaxX(cell));
    height = MAX(height, NSMaxY(cell));
    [words addObject:word];
    [cells addObject:[NSValue valueWithRect:cell]];
  }
  NSUInteger selected = label ? 0 : ok_selected(input);
  if (selected >= words.count) return;
  width = MIN(width, NSWidth(bounds));
  height = MIN(height, NSHeight(bounds));
  NSRect active = [cells[selected] rectValue];
  for (NSUInteger i = 0; i < cells.count; ++i) {
    NSRect cell = [cells[i] rectValue];
    if (vertical) cell.size.width = width;
    cells[i] = [NSValue valueWithRect:NSOffsetRect(cell,
        MIN(0, width - NSMaxX(active)), MIN(0, height - NSMaxY(active)))];
  }
  CGFloat x = MIN(MAX(NSMinX(caret), NSMinX(bounds)), NSMaxX(bounds) - width);
  CGFloat y = NSMinY(caret) - height - 3;
  if (y < NSMinY(bounds)) y = NSMaxY(caret) + 3;
  y = MIN(MAX(y, NSMinY(bounds)), NSMaxY(bounds) - height);
  view.words = words;
  view.cells = cells;
  view.selected = label ? NSNotFound : selected;
  view.controller = label ? nil : target;
  window.level = level;
  [window setFrame:NSMakeRect(x, y, width, height) display:NO];
  view.needsDisplay = YES;
  [window orderFrontRegardless];
  NSAccessibilityPostNotificationWithUserInfo(view, NSAccessibilityAnnouncementRequestedNotification,
      @{NSAccessibilityAnnouncementKey: words[selected],
        NSAccessibilityPriorityKey: @(NSAccessibilityPriorityMedium)});
}
@end
