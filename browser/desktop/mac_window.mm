// The AppKit frame and its actions are outside the renderer. This file can
// also be compiled with the command line SDK and a local test driver.
#import <AppKit/AppKit.h>
#import <QuartzCore/QuartzCore.h>
#include "mac_window.h"
#include "download_source.h"
#include "network_status.h"

using namespace reddy::mac;
namespace {
NSString* Text(const std::string& s) {
  return [[NSString alloc] initWithBytes:s.data() length:s.size()
                                encoding:NSUTF8StringEncoding] ?: @"";
}
std::string String(NSString* s) { return s.UTF8String ?: ""; }
NSString* DownloadName(NSString* suggestion) {
  NSString* name = suggestion.lastPathComponent;
  NSCharacterSet* forbidden = [NSCharacterSet characterSetWithCharactersInString:@"/:\\\r\n\t\u202e\u202d"];
  name = [[name componentsSeparatedByCharactersInSet:forbidden] componentsJoinedByString:@"_"];
  if (!name.length || [name hasPrefix:@"."]) return @"Download";
  return name;
}
bool CopyPicture(NSPasteboard* board, NSData* data) {
  NSImage* image = [[NSImage alloc] initWithData:data];
  if (!image.isValid) return false;
  [board clearContents];
  return [board writeObjects:@[image]];
}
NSColor* RGB(unsigned value) {
  return [NSColor colorWithSRGBRed:((value >> 16) & 255) / 255.
                            green:((value >> 8) & 255) / 255.
                             blue:(value & 255) / 255. alpha:1];
}
NSImage* Symbol(NSString* symbol, CGFloat size = 15) {
  NSImage* icon = [NSImage imageWithSystemSymbolName:symbol accessibilityDescription:nil];
  return [icon imageWithSymbolConfiguration:
      [NSImageSymbolConfiguration configurationWithPointSize:size weight:NSFontWeightMedium]];
}
NSTextField* Label(NSString* s, CGFloat size, NSFontWeight weight) {
  NSTextField* v = [NSTextField labelWithString:s];
  v.font = [NSFont systemFontOfSize:size weight:weight];
  v.lineBreakMode = NSLineBreakByTruncatingTail;
  v.usesSingleLineMode = YES;
  return v;
}
NSView* Surface(NSView* parent, CGFloat radius) {
  NSView* v = [[NSView alloc] initWithFrame:NSZeroRect];
  v.wantsLayer = YES;
  v.layer.cornerRadius = radius;
  v.layer.cornerCurve = kCACornerCurveContinuous;
  v.layer.masksToBounds = YES;
  [parent addSubview:v];
  return v;
}
NSArray<NSString*>* Engines() {
  return @[@"DuckDuckGo", @"Google", @"Bing", @"Brave"];
}
NSString* Destination(NSString* input, NSInteger engine) {
  NSString* q = [input stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
  if (!q.length || q.length > 8192 || [q rangeOfCharacterFromSet:NSCharacterSet.controlCharacterSet].length) return nil;
  BOOL explicitURL = [q.lowercaseString hasPrefix:@"https://"] || [q.lowercaseString hasPrefix:@"http://"];
  NSString* candidate = explicitURL ? q : [@"https://" stringByAppendingString:q];
  NSString* authority = [q componentsSeparatedByString:@"/"].firstObject;
  if (explicitURL || (![authority containsString:@" "] &&
                      ([authority containsString:@"."] || [authority isEqual:@"localhost"] ||
                       [authority hasPrefix:@"localhost:"] || [authority hasPrefix:@"["]))) {
    NSURLComponents* c = [NSURLComponents componentsWithString:candidate];
    if (c.host.length && !c.user && !c.password && ![q containsString:@"\\"])
      return c.URL.absoluteString;
    return nil;
  }
  if ([q containsString:@"://"] || [q.lowercaseString hasPrefix:@"javascript:"] ||
      [q.lowercaseString hasPrefix:@"data:"] || [q.lowercaseString hasPrefix:@"file:"]) return nil;
  NSArray* base = @[@"https://duckduckgo.com/?q=", @"https://www.google.com/search?q=",
                    @"https://www.bing.com/search?q=", @"https://search.brave.com/search?q="];
  return [base[engine] stringByAppendingString:
      [q stringByAddingPercentEncodingWithAllowedCharacters:NSCharacterSet.alphanumericCharacterSet]];
}
}  // namespace

// Animate only native controls. Keep the web surface and hit targets at final size.
static BOOL ReducedMotion() {
  return NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceMotion ||
         NSProcessInfo.processInfo.lowPowerModeEnabled;
}
static CFTimeInterval MotionTime(NSView* view, double seconds) {
  // Core Animation owns the actual presentation clock, including variable refresh.
  NSInteger hz = view.window.screen.maximumFramesPerSecond;
  return hz >= 24 && hz <= 500 ? round(seconds * hz) / hz : seconds;
}
static void RevealControl(NSView* view, CGFloat offset) {
  if (ReducedMotion() || view.inLiveResize) return;
  CABasicAnimation* rise = [CABasicAnimation animationWithKeyPath:@"transform.translation.y"];
  rise.fromValue = @(offset);
  rise.toValue = @0;
  rise.duration = MotionTime(view,.19);
  rise.timingFunction = [CAMediaTimingFunction functionWithControlPoints:.2f :.8f :.2f :1.f];
  [view.layer addAnimation:rise forKey:@"arrival"];
}

// Pass precise gestures and momentum through to AppKit. Map a conventional
// vertical mouse wheel to the overflowing tab row, never the page underneath.
@interface RDTabScroll : NSScrollView
@end
@implementation RDTabScroll
- (void)scrollWheel:(NSEvent*)event {
  NSClipView* clip = self.contentView;
  NSView* document = self.documentView;
  CGFloat limit = document.frame.size.width - clip.bounds.size.width;
  if (!self.hasHorizontalScroller || limit <= 0 || event.hasPreciseScrollingDeltas ||
      event.scrollingDeltaX != 0 || event.scrollingDeltaY == 0) {
    [super scrollWheel:event];
    return;
  }
  NSPoint origin = clip.bounds.origin;
  origin.x = MAX(0.,MIN(limit,origin.x - 42. * event.scrollingDeltaY));
  [clip scrollToPoint:origin];
  [self reflectScrolledClipView:clip];
}
@end

@class RDButton;
static void HoverTab(RDButton* button, BOOL inside);
@interface RDButton : NSButton
@property(nonatomic, strong) NSColor* fill;
@end
@implementation RDButton {
  NSTrackingArea* _tracking;
}
@synthesize fill = _fill;
// Treat decorative labels and symbols as part of the button. Close is a
// sibling with its own hit target, never a subview of the tab button.
- (NSView*)hitTest:(NSPoint)point {
  return [super hitTest:point] ? self : nil;
}
- (void)setFill:(NSColor*)fill {
  _fill = fill;
  self.layer.backgroundColor = fill.CGColor;
}
- (void)updateTrackingAreas {
  [super updateTrackingAreas];
  if (_tracking) [self removeTrackingArea:_tracking];
  _tracking = [[NSTrackingArea alloc] initWithRect:NSZeroRect
      options:NSTrackingMouseEnteredAndExited | NSTrackingActiveInKeyWindow | NSTrackingInVisibleRect
      owner:self userInfo:nil];
  [self addTrackingArea:_tracking];
}
- (void)shade:(NSColor*)color {
  CALayer* layer = self.layer;
  CGColorRef prior = (layer.presentationLayer ?: layer).backgroundColor;
  CABasicAnimation* fade = [CABasicAnimation animationWithKeyPath:@"backgroundColor"];
  fade.fromValue = (__bridge id)(prior ?: NSColor.clearColor.CGColor);
  fade.toValue = (__bridge id)color.CGColor;
  fade.duration = MotionTime(self,.12);
  layer.backgroundColor = color.CGColor;
  [layer removeAnimationForKey:@"selection"];
  if (!ReducedMotion())
    [layer addAnimation:fade forKey:@"hover"];
}
- (void)mouseEntered:(NSEvent*)event {
  if (self.action == NSSelectorFromString(@"choose:")) HoverTab(self,YES);
  if (self.enabled) {
    BOOL close = self.action == NSSelectorFromString(@"closeTab:");
    NSColor* tint = close ? NSColor.systemRedColor : NSColor.labelColor;
    NSColor* base = self.fill ?: NSColor.clearColor;
    [self shade:[base blendedColorWithFraction:(close ? .19 : .10) ofColor:tint] ?: base];
  }

}
- (void)mouseExited:(NSEvent*)event { if (self.action == NSSelectorFromString(@"choose:")) HoverTab(self,NO); [self shade:self.fill ?: NSColor.clearColor]; }
@end

// Match only bare, explicitly typed HTTPS origins. No URL from a page
// callback, redirect, history item or bookmark reaches this dispatcher.
static NSString* RouteOrigin(NSString* address) {
  if (!address.length || address.length > 262) return nil;
  NSString* lower = address.lowercaseString;
  NSString* pattern = @"^https://(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?[.])+[a-z]{2,63}/?$";
  NSRange match = [lower rangeOfString:pattern options:NSRegularExpressionSearch];
  if (match.length != lower.length) return nil;
  return [lower hasSuffix:@"/"] ? [lower substringToIndex:lower.length-1] : lower;
}
static NSArray<NSString*>* Profiles() { return @[@"Personal",@"Work",@"Study"]; }
static BOOL SafeSource(NSString* value) {
  if (![value hasPrefix:@"https://"] || value.length > 8192) return NO;
  NSURLComponents* url = [NSURLComponents componentsWithString:value];
  return url.host.length && !url.user && !url.password;
}

@interface RDDivider : NSView
@property(nonatomic) BOOL vertical;
@property(nonatomic,copy) void (^onMove)(CGFloat);
@end
@implementation RDDivider
@synthesize vertical = _vertical, onMove = _onMove;
- (void)resetCursorRects {
  [self addCursorRect:self.bounds cursor:_vertical ? NSCursor.resizeLeftRightCursor : NSCursor.resizeUpDownCursor];
}
- (void)mouseDown:(NSEvent*)event {}
- (void)mouseDragged:(NSEvent*)event {
  NSPoint point = [self.superview convertPoint:event.locationInWindow fromView:nil];
  NSSize size = self.superview.bounds.size;
  if (_onMove) _onMove(_vertical ? point.x / size.width : 1 - point.y / size.height);
}
@end

@interface RDTab : NSObject
@property(nonatomic) int number;
@property(nonatomic, weak) NSView* view;
@property(nonatomic, copy) NSString *url, *title;
@property(nonatomic) BOOL busy, back, forward, closing;
@property(nonatomic) int error;
@end
@implementation RDTab
@synthesize number = _number, view = _view;
@synthesize url = _url, title = _title;
@synthesize busy = _busy, back = _back, forward = _forward, closing = _closing;
@synthesize error = _error;
@end

@interface RDShell : NSObject <NSWindowDelegate, NSTextFieldDelegate, NSPopoverDelegate>
@property(nonatomic, strong) NSWindow* window;
@property(nonatomic, strong) NSView* content;
@property(nonatomic, strong) NSMutableArray<RDTab*>* tabs;
@property(nonatomic, strong) RDTab* current;
@property(nonatomic, copy) NSString *profile, *home;
- (void)start;
- (RDTab*)tab:(int)number;
- (void)activate:(RDTab*)tab;
- (void)refresh;
- (void)layout;
- (void)transfer:(const Transfer&)transfer;
- (void)hover:(RDButton*)button inside:(BOOL)inside;
- (void)hideHover;
- (void)thumbnail:(NSImage*)image number:(int)number ticket:(uint64_t)ticket;
- (void)themeFrom:(RDTab*)tab;
- (void)renderDownloads;
- (void)showCandidates:(NSArray<NSString*>*)candidates;
- (void)stopTransfer:(NSButton*)button;
- (void)cancelOnline;
@end

static RDShell* shell;
static void HoverTab(RDButton* button, BOOL inside) {
  if (button.target == shell) [shell hover:button inside:inside];
}

@implementation RDShell {
  NSView *_bar, *_rail, *_location, *_line;
  NSScrollView* _scroll;
  NSView* _selectionMark;
  NSView* _suggestions;
  NSView* _hoverCard;
  NSTextField* _hoverHint;
  CGFloat _heldWidth;
  id _stripMonitor;
  NSImageView* _thumb;
  __weak RDButton* _hoverButton;
  uint64_t _ticket;
  NSTimeInterval _lastPreview;
  NSString* _finish;
  NSColor* _accent;
  __weak NSScrollView* _downloadList;
  BOOL _downloadPaintPending;
  NSArray<NSString*>* _candidates;
  BOOL _online;
  NSString* _recentTerm;
  NSArray<NSString*>* _recentLocal;
  NSArray<NSString*>* _recentResults;
  NSTimeInterval _recentUntil;
  uint64_t _queryEpoch;
  NSURLSessionDataTask* _suggestTask;
  NSURLSession* _suggestSession;
  NSInteger _highlight;
  NSMutableDictionary<NSNumber*,NSArray*>* _rows;
  __weak NSScrollView* _matches;
  NSTextField *_address, *_brand, *_section, *_profileName, *_error;
  NSImageView *_logo, *_identity;
  RDButton *_side, *_back, *_forward, *_refresh, *_homeButton, *_bookmark, *_shield,
           *_more, *_add, *_overview, *_library, *_downloads, *_media, *_accounts;
  NSPopover* _popover;
  NSMutableArray<NSString*> *_saved, *_closed, *_history;
  NSMutableDictionary<NSNumber*, NSDictionary*>* _transfers;
  NSColor *_base, *_tint, *_tile, *_ink, *_quiet, *_active;
  BOOL _vertical, _privateMode, _islands;
  NSInteger _engine;
  NSString* _prefs;
  NSMutableDictionary<NSString*,NSString*>* _routes;
  RDTab *_first, *_second;
  RDButton *_leftLabel, *_rightLabel, *_study;
  RDDivider* _divider;
  BOOL _stacked;
  RDTab* _video;
  BOOL _ownsSpace, _entering, _leaving;
  NSTextField* _exitHint;
  NSUInteger _hintGeneration;
  CGFloat _fraction;
  NSMutableArray<NSDictionary*> *_spaces, *_notes;
  NSString* _lastQuery;
}
@synthesize window = _window, content = _content;
@synthesize tabs = _tabs, current = _current;
@synthesize profile = _profile, home = _home;
- (RDTab*)tab:(int)number {
  for (RDTab* tab in _tabs) if (tab.number == number) return tab;
  return nil;
}
- (RDButton*)button:(NSString*)symbol name:(NSString*)name parent:(NSView*)parent
              click:(SEL)click {
  RDButton* b = [[RDButton alloc] initWithFrame:NSMakeRect(0,0,32,32)];
  b.bordered = NO;
  b.title = @"";
  b.target = self;
  b.action = click;
  b.controlSize = NSControlSizeRegular;
  b.font = [NSFont systemFontOfSize:13 weight:NSFontWeightMedium];
  b.image = Symbol(symbol);
  b.imagePosition = NSImageOnly;
  b.toolTip = name;
  [b setAccessibilityLabel:name];
  b.wantsLayer = YES;
  b.layer.cornerRadius = 9;
  b.contentTintColor = _ink;
  [parent addSubview:b];
  return b;
}
- (void)start {
  _privateMode = [_profile isEqual:@"Private"];
  _prefs = [@"Reddy." stringByAppendingString:_profile];
  NSDictionary* settings = _privateMode ? nil : [NSUserDefaults.standardUserDefaults dictionaryForKey:_prefs];
  _routes = [settings[@"siteProfiles"] mutableCopy] ?: [NSMutableDictionary dictionary];
  _islands = !_privateMode && [settings[@"islands"] boolValue];
  _online = !_privateMode && [settings[@"googleSuggestions"] boolValue];
  _engine = [settings[@"engine"] integerValue];
  if (_engine < 0 || _engine >= 4) _engine = 0;
  _vertical = [settings[@"compactTabs"] boolValue];
  _saved = [settings[@"saved"] mutableCopy] ?: [NSMutableArray array];
  _spaces = [settings[@"spaces"] mutableCopy] ?: [NSMutableArray array];
  _notes = [settings[@"notes"] mutableCopy] ?: [NSMutableArray array];
  _fraction = .5;
  _closed = [NSMutableArray array];
  _history = [NSMutableArray array];
  _transfers = [NSMutableDictionary dictionary];
  NSInteger restored = -1;
  for (NSDictionary* entry in settings[@"downloadHistory"]) {
    if (restored < -100) break;
    _transfers[@(restored--)] = entry;
  }
  _tabs = [NSMutableArray array];
  NSRect screen = NSScreen.mainScreen.visibleFrame;
  NSRect frame = NSMakeRect(0,0,MIN(1380,screen.size.width*.92),MIN(900,screen.size.height*.91));
  _window = [[NSWindow alloc] initWithContentRect:frame
      styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskFullSizeContentView |
                NSWindowStyleMaskResizable | NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskClosable
      backing:NSBackingStoreBuffered defer:NO];
  _window.title = _privateMode ? @"Reddy · Private" : @"Reddy";
  _window.titleVisibility = NSWindowTitleHidden;
  _window.titlebarAppearsTransparent = YES;
  _window.titlebarSeparatorStyle = NSTitlebarSeparatorStyleNone;
  _window.releasedWhenClosed = NO;
  _window.restorable = NO;
  _window.tabbingMode = NSWindowTabbingModeDisallowed;
  _window.minSize = NSMakeSize(820,510);
  _window.movableByWindowBackground = NO;
  _window.acceptsMouseMovedEvents = YES;
  _window.delegate = self;
  [_window center];
  NSView* root = _window.contentView;
  root.wantsLayer = YES;
  _rail = Surface(root,0);
  _bar = Surface(root,0);
  _location = Surface(_bar,12);
  _content = Surface(root,13);
  _content.layer.backgroundColor = RGB(0x121212).CGColor;
  _line = Surface(_bar,1);
  _logo = [NSImageView imageViewWithImage:NSApp.applicationIconImage];
  [_rail addSubview:_logo];
  _brand = Label(@"Reddy",19,NSFontWeightBold);
  _section = Label(@"TABS",10,NSFontWeightSemibold);
  _profileName = Label(_profile,12,NSFontWeightMedium);
  for (NSView* v in @[_brand,_section,_profileName]) [_rail addSubview:v];
  _scroll = [[RDTabScroll alloc] initWithFrame:NSZeroRect];
  _scroll.drawsBackground = NO;
  _scroll.contentView.postsBoundsChangedNotifications = YES;
  [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(stripScrolled:)
      name:NSViewBoundsDidChangeNotification object:_scroll.contentView];
  _scroll.scrollerStyle = NSScrollerStyleOverlay;
  _scroll.documentView = [[NSView alloc] initWithFrame:NSZeroRect];
  [_rail addSubview:_scroll];
  _selectionMark = Surface((NSView*)_scroll.documentView,1);
  _side = [self button:@"sidebar.left" name:@"Switch tab layout" parent:_bar click:@selector(toggle:)];
  _back = [self button:@"chevron.left" name:@"Back" parent:_bar click:@selector(back:)];
  _forward = [self button:@"chevron.right" name:@"Forward" parent:_bar click:@selector(forward:)];
  _refresh = [self button:@"arrow.clockwise" name:@"Reload or stop" parent:_bar click:@selector(reload:)];
  _homeButton = [self button:@"house" name:@"Start page" parent:_bar click:@selector(home:)];
  _shield = [self button:@"shield.lefthalf.filled" name:@"Protection" parent:_bar click:@selector(shield:)];
  _study = [self button:@"books.vertical" name:@"Spaces and Split View" parent:_bar click:@selector(study:)];
  _leftLabel = [self button:@"circle" name:@"First pane" parent:root click:@selector(choose:)];
  _rightLabel = [self button:@"circle" name:@"Second pane" parent:root click:@selector(choose:)];
  _divider = [[RDDivider alloc] initWithFrame:NSZeroRect];
  _divider.wantsLayer = YES;
  __weak RDShell* weakShell = self;
  _divider.onMove = ^(CGFloat position) { [weakShell resizeSplit:position]; };
  [root addSubview:_divider];
  _media = [self button:@"play.rectangle" name:@"Media and reading" parent:_bar click:@selector(media:)];
  _accounts = [self button:@"person.crop.circle" name:@"Google accounts and browser profiles" parent:_bar click:@selector(accounts:)];
  _more = [self button:@"ellipsis.circle" name:@"Reddy menu" parent:_bar click:@selector(menu:)];
  _bookmark = [self button:@"bookmark" name:@"Save or remove bookmark" parent:_location click:@selector(save:)];
  _add = [self button:@"plus" name:@"New tab" parent:_rail click:@selector(newTab:)];
  _overview = [self button:@"square.grid.2x2" name:@"Search open tabs" parent:_rail click:@selector(overview:)];
  _library = [self button:@"book" name:@"Bookmarks and history" parent:_rail click:@selector(library:)];
  _downloads = [self button:@"arrow.down.circle" name:@"Downloads" parent:_rail click:@selector(downloads:)];
  _identity = [[NSImageView alloc] initWithFrame:NSZeroRect];
  [_location addSubview:_identity];
  _address = [[NSTextField alloc] initWithFrame:NSZeroRect];
  _address.bordered = NO;
  _address.drawsBackground = NO;
  _address.focusRingType = NSFocusRingTypeNone;
  _address.font = [NSFont systemFontOfSize:13 weight:NSFontWeightRegular];
  _address.usesSingleLineMode = YES;
  _address.lineBreakMode = NSLineBreakByTruncatingTail;
  _address.baseWritingDirection = NSWritingDirectionLeftToRight;
  _address.delegate = self;
  _address.target = self;
  _address.action = @selector(go:);
  [_address setAccessibilityLabel:@"Search or enter web address"];
  [_location addSubview:_address];
  _error = Label(@"",13,NSFontWeightMedium);
  _error.alignment = NSTextAlignmentCenter;
  _error.hidden = YES;
  [root addSubview:_error];
  _exitHint = Label(@"",14,NSFontWeightMedium);
  _exitHint.alignment = NSTextAlignmentCenter;
  _exitHint.drawsBackground = YES;
  _exitHint.backgroundColor = [NSColor.blackColor colorWithAlphaComponent:.85];
  _exitHint.textColor = NSColor.whiteColor;
  _exitHint.hidden = YES;
  [root addSubview:_exitHint];
  _hoverCard = Surface(root,14);
  _hoverCard.hidden = YES;
  _hoverCard.layer.borderWidth = 1;
  _hoverCard.layer.borderColor = [NSColor.grayColor colorWithAlphaComponent:.25].CGColor;
  _thumb = [[NSImageView alloc] initWithFrame:NSMakeRect(8,8,208,122)];
  _thumb.imageScaling = NSImageScaleProportionallyUpOrDown;
  [_hoverCard addSubview:_thumb];
  _hoverHint = Label(@"",12,NSFontWeightMedium);
  _hoverHint.frame = NSMakeRect(12,9,200,18);
  [_hoverCard addSubview:_hoverHint];
  _rows = [NSMutableDictionary dictionary];
  _suggestions = Surface(root,13);
  _suggestions.hidden = YES;
  [self installMenu];
  [self layout];
  [_window makeKeyAndOrderFront:nil];
  if (@available(macOS 14.0, *)) [NSApp activate]; else [NSApp activateIgnoringOtherApps:YES];
}
- (void)persist {
  if (!_privateMode)
    [NSUserDefaults.standardUserDefaults setObject:@{@"saved":_saved, @"engine":@(_engine), @"googleSuggestions":@(_online),
      @"downloadHistory":[NSUserDefaults.standardUserDefaults dictionaryForKey:_prefs][@"downloadHistory"] ?: @[],
      @"siteProfiles":_routes, @"spaces":_spaces, @"notes":_notes, @"islands":@(_islands), @"compactTabs":@(_vertical)} forKey:_prefs];
}
- (void)themeFrom:(RDTab*)tab {
  if (_privateMode || tab != _current || ![tab.url isEqual:_home] || ![tab.title hasPrefix:@"New tab · "]) return;
  NSArray<NSString*>* fields = [[tab.title substringFromIndex:[@"New tab · " length]] componentsSeparatedByString:@" #"];
  if (fields.count != 2 || ![@[@"Light",@"Dark",@"Glass",@"AMOLED"] containsObject:fields[0]] ||
      fields[1].length != 6 || [fields[1] rangeOfCharacterFromSet:[NSCharacterSet characterSetWithCharactersInString:@"abcdefABCDEF0123456789"].invertedSet].location != NSNotFound) return;
  unsigned color = 0;
  if (![[NSScanner scannerWithString:fields[1]] scanHexInt:&color]) return;
  if ([_finish isEqual:fields[0]] && [_accent isEqual:RGB(color)]) return;
  _finish = fields[0];
  _accent = RGB(color);
  _window.appearance = [_finish isEqual:@"Glass"] ? nil :
      [NSAppearance appearanceNamed:[_finish isEqual:@"Light"] ? NSAppearanceNameAqua : NSAppearanceNameDarkAqua];
  [self layout];
}
- (void)cancelHoverForTab:(int)number { if (_hoverButton.tag == number) [self hideHover]; }
- (void)stripScrolled:(NSNotification*)note { [self hideHover]; }
- (void)hideHover {
  if (!_hoverButton && _hoverCard.hidden) return;
  ++_ticket;
  _hoverButton = nil;
  if (!_hoverCard.hidden) _lastPreview = NSProcessInfo.processInfo.systemUptime;
  [_hoverCard.layer removeAnimationForKey:@"arrival"];
  _hoverCard.hidden = YES;
  _thumb.image = nil;
  _hoverHint.stringValue = @"";
  RequestHover(0,0);
}
- (void)hover:(RDButton*)button inside:(BOOL)inside {
  if (!inside) { if (_hoverButton == button) [self hideHover]; return; }
  [self hideHover];
  if (@available(macOS 12.0, *)) { if ([NSProcessInfo.processInfo isLowPowerModeEnabled]) return; }
  if (button.superview != _scroll.documentView || _privateMode || _video || button.window != _window || _popover.shown ||
      button.tag == _current.number || !_window.isKeyWindow) return;
  _hoverButton = button;
  uint64_t ticket = ++_ticket;
  // Wait on first entry, shorten the delay when scanning adjacent tabs.
  int64_t delay = NSProcessInfo.processInfo.systemUptime - _lastPreview < .42 ? 60 : 190;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delay*NSEC_PER_MSEC),dispatch_get_main_queue(), ^{
    if (ticket != self->_ticket || self->_hoverButton != button || button.window != self->_window ||
        !self->_window.isKeyWindow || self->_popover.shown || self->_video) return;
    RDTab* tab = [self tab:(int)button.tag];
    if (!tab || tab.closing || tab == self->_current) return;
    NSPoint local = [button convertPoint:self->_window.mouseLocationOutsideOfEventStream fromView:nil];
    if (!NSPointInRect(local,button.visibleRect)) return;
    // A neutral hint works even on pages that must never be captured.
    NSRect rect = [button convertRect:button.bounds toView:self->_window.contentView];
    CGFloat x = self->_vertical ? NSMaxX(rect)+12 : MAX(8.,MIN(NSMinX(rect),self->_window.contentView.bounds.size.width-234));
    CGFloat y = self->_vertical ? MAX(12.,NSMidY(rect)-18) : NSMinY(rect)-45;
    self->_hoverCard.frame = NSMakeRect(x,y,224,36);
    self->_hoverCard.layer.backgroundColor = self->_tile.CGColor;
    self->_hoverHint.textColor = self->_ink;
    self->_hoverHint.stringValue = [NSString stringWithFormat:@"Tab %lu   ·   Click to switch",
        (unsigned long)[self->_tabs indexOfObject:tab]+1];
    self->_hoverHint.hidden = NO;
    self->_thumb.hidden = YES;
    self->_hoverCard.hidden = NO;
    RevealControl(self->_hoverCard,4);
    RequestHover((int)button.tag,ticket);
  });
}
- (void)thumbnail:(NSImage*)image number:(int)number ticket:(uint64_t)ticket {
  RDButton* button = _hoverButton;
  if (!image || _privateMode || !button || button.tag != number || ticket != _ticket ||
      _video || button.window != _window || !_window.isKeyWindow || ![self tab:number]) return;
  if (_popover.shown || !NSPointInRect([button convertPoint:_window.mouseLocationOutsideOfEventStream fromView:nil],button.visibleRect)) return;
  NSRect rect = [button convertRect:button.bounds toView:_window.contentView];
  CGFloat x = _vertical ? NSMaxX(rect)+12 : MAX(8.,MIN(NSMinX(rect),_window.contentView.bounds.size.width-234));
  CGFloat y = _vertical ? MAX(12.,NSMidY(rect)-69) : NSMinY(rect)-147;
  _hoverCard.frame = NSMakeRect(x,y,224,138);
  _hoverCard.layer.backgroundColor = _tile.CGColor;
  _hoverHint.hidden = YES;
  _thumb.image = image;
  _thumb.hidden = NO;
  _hoverCard.hidden = NO;
  RevealControl(_thumb,3);
}
- (void)releaseTabWidth {
  if (_stripMonitor) { [NSEvent removeMonitor:_stripMonitor]; _stripMonitor = nil; }
  if (_heldWidth == 0) return;
  _heldWidth = 0;
  [self refresh];
}
- (void)windowDidResignKey:(NSNotification*)notification { [self releaseTabWidth]; [self hideHover]; [self forgetSuggestions]; [self cancelOnline]; _suggestions.hidden = YES; }
- (void)layout {
  [self hideHover];
  const BOOL dark = [[_window.effectiveAppearance bestMatchFromAppearancesWithNames:
      @[NSAppearanceNameAqua,NSAppearanceNameDarkAqua]] isEqual:NSAppearanceNameDarkAqua];
  _base = RGB(dark ? 0x171819 : 0xf2f1ee);
  _ink = RGB(dark ? 0xf4f3ef : 0x272727);
  _quiet = RGB(dark ? 0xa9a9ae : 0x68686f);
  _tile = RGB(dark ? 0x27282b : 0xffffff);
  _tint = RGB(_privateMode ? (dark ? 0xcab6ff : 0x6849be) : (dark ? 0xffbc84 : 0xa24718));
  _active = RGB(dark ? 0x393a3d : 0xffffff);
  if (_accent && !_privateMode) {
    _base = [_finish isEqual:@"AMOLED"] ? NSColor.blackColor :
        [_base blendedColorWithFraction:(dark ? .21 : .43) ofColor:_accent] ?: _base;
    _tile = [_tile blendedColorWithFraction:(dark ? .13 : .09) ofColor:_accent] ?: _tile;
    _active = dark ? ([_base blendedColorWithFraction:.21 ofColor:_accent] ?: _active) : _tile;
    _quiet = [_ink blendedColorWithFraction:.24 ofColor:_base] ?: _quiet;
    _tint = [_accent blendedColorWithFraction:(dark ? .25 : .48) ofColor:_ink] ?: _tint;
  }
  _window.backgroundColor = _base;
  _rail.layer.backgroundColor = _base.CGColor;
  _bar.layer.backgroundColor = _base.CGColor;
  _location.layer.backgroundColor = _tile.CGColor;
  [self cancelOnline];
  _suggestions.hidden = YES;
  _location.layer.borderColor = [_quiet colorWithAlphaComponent:.20].CGColor;
  _location.layer.borderWidth = 1;
  _section.textColor = _quiet;
  _profileName.textColor = _tint;
  _accounts.contentTintColor = _tint;
  _add.fill = [_tint colorWithAlphaComponent:.12];
  _add.contentTintColor = _tint;
  _shield.contentTintColor = _tint;
  for (RDButton* b in @[_side,_back,_forward,_refresh,_homeButton,_more,_bookmark,
                          _overview,_library,_downloads,_media]) b.contentTintColor = _ink;
  CGFloat w = _window.contentView.bounds.size.width, h = _window.contentView.bounds.size.height;
  // The toolbar never moves under the pointer. Only the tab rail changes orientation.
  CGFloat left = _vertical ? 212 : 8, top = _vertical ? 54 : 98;
  _rail.frame = _vertical ? NSMakeRect(0,0,left,h-54) : NSMakeRect(0,h-98,w,44);
  _bar.frame = NSMakeRect(84,h-54,w-92,54);
  NSRect viewport = _video ? _window.contentView.bounds : NSMakeRect(left,8,w-left-8,h-top-8);
  if (!NSEqualRects(_content.frame,viewport)) _content.frame = viewport;
  _bar.hidden = _rail.hidden = _video != nil;
  for (NSWindowButton kind : {NSWindowCloseButton, NSWindowMiniaturizeButton, NSWindowZoomButton})
    [_window standardWindowButton:kind].hidden = _video != nil;
  _content.layer.cornerRadius = _video ? 0 : 13;

  _exitHint.frame = NSMakeRect(round((w-430)/2),h-82,430,26);
  _error.frame = NSMakeRect(left,round(h/2),w-left-8,26);
  _logo.hidden = _brand.hidden = _section.hidden = YES;
  _profileName.hidden = _vertical;
  _logo.frame = NSMakeRect(12,h-84,35,35);
  _brand.frame = NSMakeRect(52,h-79,140,26);
  _profileName.frame = _vertical ? NSMakeRect(20,20,100,19) : NSMakeRect(w-238,10,77,20);
  _section.frame = NSMakeRect(20,h-174,120,16);
  if (_vertical) _add.frame = NSMakeRect(164,h-98,36,36);
  _side.toolTip = _vertical ? @"Show horizontal tabs" : @"Show sidebar";
  [_side setAccessibilityLabel:_side.toolTip];
  _side.fill = _vertical ? [_tint colorWithAlphaComponent:.16] : NSColor.clearColor;
  _section.hidden = !_vertical;
  _section.frame = NSMakeRect(14,h-89,96,18);
  _add.title = @"";
  _add.imagePosition = NSImageOnly;
  _overview.frame = _vertical ? NSMakeRect(122,h-96,32,32) : NSMakeRect(w-48,6,32,32);
  _library.frame = _vertical ? NSMakeRect(12,12,32,32) : NSMakeRect(w-126,6,32,32);
  _downloads.frame = _vertical ? NSMakeRect(54,12,32,32) : NSMakeRect(w-87,6,32,32);
  _scroll.frame = _vertical ? NSMakeRect(6,54,200,h-160) : NSMakeRect(8,2,w-305,40);
  _scroll.hasVerticalScroller = _vertical;
  _scroll.hasHorizontalScroller = !_vertical;
  CGFloat width = _bar.bounds.size.width;
  CGFloat x = 0;
  for (NSButton* b in @[_side,_back,_forward,_refresh,_homeButton]) {
    b.frame = NSMakeRect(x,11,31,32);
    x += 33;
  }
  _location.frame = NSMakeRect(x+6,9,width-x-193,36);
  _identity.frame = NSMakeRect(11,10,16,16);
  _address.frame = NSMakeRect(34,8,_location.bounds.size.width-72,19);
  _bookmark.frame = NSMakeRect(_location.bounds.size.width-33,3,30,30);
  _study.frame = NSMakeRect(width-179,11,32,32);
  _study.contentTintColor = _tint;
  _shield.frame = NSMakeRect(width-143,11,32,32);
  _accounts.frame = NSMakeRect(width-71,11,32,32);
  _media.frame = NSMakeRect(width-107,11,32,32);
  _more.frame = NSMakeRect(width-35,11,32,32);
  _line.frame = NSMakeRect(x+16,6,_location.bounds.size.width-20,2);
  _line.layer.backgroundColor = _tint.CGColor;
  [self refresh];
}
// The page owns only transitions it initiated. Preserve a user's existing
// full-screen Space and never toggle AppKit mid-animation.
- (void)reconcileSpace {
  if (_entering || _leaving) return;
  BOOL full = (_window.styleMask & NSWindowStyleMaskFullScreen) != 0;
  if (_video && !full) {
    _ownsSpace = _entering = YES;
    [_window toggleFullScreen:nil];
  } else if (!_video && _ownsSpace) {
    _ownsSpace = NO;
    if (full) {
      _leaving = YES;
      [_window toggleFullScreen:nil];
    }
  }
}
- (void)presentPage:(RDTab*)tab {
  _video = tab;
  if (_video) [_popover close];
  [_popover close];
  NSUInteger generation = ++_hintGeneration;
  _exitHint.hidden = !tab;
  if (tab) {
    NSString* origin = [NSURL URLWithString:tab.url ?: @""].host;
    _exitHint.stringValue = [NSString stringWithFormat:@"%@  ·  Esc to exit full screen",
        !_privateMode && origin.length && origin.length < 36 ? origin : @"Reddy"];
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 3*NSEC_PER_SEC), dispatch_get_main_queue(), ^{
      if (generation == self->_hintGeneration) self->_exitHint.hidden = YES;
    });
  }
  [self layout];
}
- (void)page:(RDTab*)tab fullscreen:(BOOL)enabled {
  if (!tab || (enabled ? (tab != _current || tab.closing) : tab != _video)) return;
  [self presentPage:enabled ? tab : nil];
  [self reconcileSpace];
}
- (void)leavePage {
  if (!_video) return;
  int number = _video.number;
  [self presentPage:nil];
  Perform(Action::ExitFullscreen,number);
  [self reconcileSpace];
}
- (void)windowWillEnterFullScreen:(NSNotification*)note { _entering = YES; }
- (void)windowDidEnterFullScreen:(NSNotification*)note {
  _entering = NO;
  [self layout];
  [self reconcileSpace];
}
- (void)windowWillExitFullScreen:(NSNotification*)note {
  _leaving = YES;
  _ownsSpace = NO;
  [self leavePage];
}
- (void)windowDidExitFullScreen:(NSNotification*)note {
  _leaving = NO;
  [self layout];
  [self reconcileSpace];
}
- (void)windowDidFailToEnterFullScreen:(NSWindow*)window {
  _ownsSpace = _entering = NO;
  [self leavePage];
}
- (void)windowDidFailToExitFullScreen:(NSWindow*)window {
  _leaving = NO;
  [self layout];
}
- (void)windowDidResize:(NSNotification*)notification { [self layout]; }
- (void)windowDidChangeEffectiveAppearance:(NSNotification*)notification { [self layout]; }
- (void)windowDidBecomeKey:(NSNotification*)notification { [self layout]; }
- (BOOL)windowShouldClose:(NSWindow*)sender {
  for (RDTab* t in [_tabs copy]) if (!t.closing) Perform(Action::Close,t.number);
  return !_tabs.count;
}
- (void)activate:(RDTab*)tab {
  if (!tab || tab.closing) return;
  [self hideHover];
  if (_video && tab != _video) [self leavePage];
  [_popover close];
  [_window makeFirstResponder:nil];
  if (tab != _first && tab != _second) _first = _second = nil;
  [self forgetSuggestions];
  _current = tab;
  [self themeFrom:tab];
  _lastQuery = nil;
  [self refresh];
  [_window makeKeyAndOrderFront:nil];
  Perform(Action::Select,tab.number);
  NSView* document = _scroll.documentView;
  for (NSView* v in document.subviews)
    if (v.tag == tab.number) { [v scrollRectToVisible:v.bounds]; break; }
}
- (void)refresh {
  RDTab* t = _current;
  NSString* url = t.url ?: @"";
  BOOL home = [url isEqual:_home] || !url.length;
  BOOL secure = [url hasPrefix:@"https://"];
  _error.hidden = t.error == 0;
  if (t.error) _error.stringValue = [NSString stringWithFormat:@"Page unavailable  ·  Error %d  ·  ⌘R to retry", t.error];
  _content.hidden = !_error.hidden;
  [self placePanes];
  _identity.image = Symbol(home ? @"magnifyingglass" : secure ? @"globe" : @"exclamationmark.triangle",13);
  _identity.contentTintColor = home || secure ? _quiet : _tint;
  if (!_address.currentEditor) _address.stringValue = home ? @"" : url;
  _address.toolTip = home ? nil : url;
  _address.placeholderString = [NSString stringWithFormat:@"Search %@ or enter address", Engines()[_engine]];
  _back.enabled = t.back;
  _forward.enabled = t.forward;
  _line.hidden = !t.busy;
  _refresh.image = Symbol(t.busy ? @"xmark" : @"arrow.clockwise");
  _bookmark.enabled = secure && !_privateMode;
  _bookmark.image = Symbol([_saved containsObject:url] ? @"bookmark.fill" : @"bookmark",14);
  _section.stringValue = [NSString stringWithFormat:@"TABS   %lu", (unsigned long)_tabs.count];
  NSView* list = _scroll.documentView;
  _selectionMark.hidden = !t;
  _selectionMark.layer.backgroundColor = _tint.CGColor;
  for (NSNumber* key in _rows.allKeys) {
    if ([self tab:key.intValue]) continue;
    NSArray* parts = _rows[key];
    [parts[0] removeFromSuperview];
    [parts[1] removeFromSuperview];
    [_rows removeObjectForKey:key];
  }
  CGFloat unit = _vertical ? 40 : MAX(126,MIN(198,floor(_scroll.bounds.size.width / MAX(_tabs.count,1ul))));
  if (!_vertical && _heldWidth > 0) unit = MIN(unit,_heldWidth);
  if (!_vertical) {
    CGFloat end = MIN(_scroll.bounds.size.width, unit * _tabs.count);
    _add.frame = NSMakeRect(NSMinX(_scroll.frame) + end + 8,6,32,32);
  }
  CGFloat height = _vertical ? MAX(_scroll.bounds.size.height,unit*_tabs.count) : 40;
  NSRect listFrame = NSMakeRect(0,0,_vertical ? 200 : MAX(_scroll.bounds.size.width,unit*_tabs.count),height);
  if (!NSEqualRects(list.frame,listFrame)) list.frame = listFrame;
  NSUInteger i = 0;
  for (RDTab* item in _tabs) {
    NSString* title = [self name:item];
    NSNumber* key = @(item.number);
    NSArray* parts = _rows[key];
    BOOL entering = !parts;
    if (!parts) {
      RDButton* button = [self button:@"globe" name:title parent:list click:@selector(choose:)];
      RDButton* x = [self button:@"xmark" name:@"Close" parent:list click:@selector(closeTab:)];
      button.tag = x.tag = item.number;
      button.image = nil;
      x.image = Symbol(@"xmark",12);
      NSImageView* glyph = [NSImageView imageViewWithImage:Symbol(@"globe")];
      glyph.frame = NSMakeRect(11,9,16,16);
      NSTextField* caption = Label(title,12.5,NSFontWeightRegular);
      [button addSubview:glyph];
      [button addSubview:caption];
      parts = @[button,x,glyph,caption];
      _rows[key] = parts;
    }
    RDButton* row = parts[0];
    RDButton* close = parts[1];
    NSImageView* icon = parts[2];
    NSTextField* text = parts[3];
    NSRect frame = _vertical ? NSMakeRect(3,height-40*(i+1)+2,194,36) : NSMakeRect(i*unit,3,unit-4,34);

    if (!NSEqualRects(row.frame,frame)) {
      row.frame = frame;
      text.hidden = close.hidden = NO;
      text.frame = NSMakeRect(34,8,MAX(0.,frame.size.width-73),19);
      close.frame = NSMakeRect(NSMaxX(frame)-34,NSMidY(frame)-16,32,32);
    }
    if (item == t) {
      // Retarget from the visible position on rapid keyboard or pointer switches.
      NSRect mark = _vertical ? NSMakeRect(0,NSMidY(frame)-9,2,18)
                              : NSMakeRect(NSMidX(frame)-14,0,28,2);
      NSRect old = _selectionMark.frame;
      if (!NSEqualRects(old,mark)) {
        CALayer* layer = _selectionMark.layer;
        CGPoint start = (layer.presentationLayer ?: layer).position;
        [layer removeAnimationForKey:@"glide"];
        _selectionMark.frame = mark;
        if (NSEqualSizes(old.size,mark.size) && !_selectionMark.inLiveResize &&
            !ReducedMotion()) {
          CABasicAnimation* glide = [CABasicAnimation animationWithKeyPath:@"position"];
          glide.fromValue = [NSValue valueWithPoint:start];
          glide.toValue = [NSValue valueWithPoint:layer.position];
          glide.timingFunction = [CAMediaTimingFunction functionWithControlPoints:.2f :.8f :.2f :1.f];
          glide.duration = MotionTime(_selectionMark,.20);
          [layer addAnimation:glide forKey:@"glide"];
        }
      }
    }
    if (entering) {
      RevealControl(row,-4);
      RevealControl(close,-4);
    }
    if (![text.stringValue isEqual:title] || !close.toolTip || [close.toolTip isEqual:@"Close"]) {
      text.stringValue = title;
      row.toolTip = nil;
      [row setAccessibilityLabel:title];
      close.toolTip = [@"Close " stringByAppendingString:title];
      [close setAccessibilityLabel:close.toolTip];
    }
    NSColor* color = item == t ? _active : NSColor.clearColor;
    if (![color isEqual:row.fill] || ![close.contentTintColor isEqual:_quiet]) {
      if (row.fill && ![row.fill isEqual:color] && !ReducedMotion()) {
        CABasicAnimation* fade = [CABasicAnimation animationWithKeyPath:@"backgroundColor"];
        fade.fromValue = (__bridge id)(row.layer.presentationLayer ?: row.layer).backgroundColor;
        fade.toValue = (__bridge id)color.CGColor;
        [row.layer removeAnimationForKey:@"hover"];
        fade.timingFunction = [CAMediaTimingFunction functionWithName:kCAMediaTimingFunctionEaseOut];
        fade.duration = MotionTime(row,.15);
        [row.layer addAnimation:fade forKey:@"selection"];
      }
      row.fill = color;
      icon.contentTintColor = item == t ? _tint : _quiet;
      text.textColor = item == t ? _ink : _quiet;
      text.font = [NSFont systemFontOfSize:12.5 weight:item == t ? NSFontWeightSemibold : NSFontWeightRegular];
      close.contentTintColor = _quiet;
    }
    NSInteger state = item.busy ? 1 : [item.url isEqual:_home] ? 2 : 3;
    if (![icon.identifier isEqual:[@(state) stringValue]]) {
      icon.identifier = [@(state) stringValue];
      icon.image = Symbol(state == 1 ? @"ellipsis" : state == 2 ? @"house.fill" : @"globe",14);
    }
    ++i;
  }
}

- (void)choose:(NSButton*)button { [self activate:[self tab:(int)button.tag]]; }
- (void)toggle:(id)sender { [self releaseTabWidth]; _vertical = !_vertical; [self persist]; [self layout];
  [_rail.layer removeAnimationForKey:@"slide"];
  [_rail.layer removeAnimationForKey:@"rail"];
  if (!ReducedMotion()) {
    CABasicAnimation* fade = [CABasicAnimation animationWithKeyPath:@"opacity"];
    fade.fromValue = @(_rail.layer.presentationLayer ? _rail.layer.presentationLayer.opacity : 0.84f);
    fade.toValue = @1;
    fade.duration = MotionTime(_rail,.18);
    CABasicAnimation* slide = [CABasicAnimation animationWithKeyPath:
        (_vertical ? @"transform.translation.x" : @"transform.translation.y")];
    slide.fromValue = _vertical ? @(-8) : @5;
    slide.toValue = @0;
    slide.timingFunction = [CAMediaTimingFunction functionWithControlPoints:.2f :.8f :.2f :1.f];
    slide.duration = MotionTime(_rail,.21);
    [_rail.layer addAnimation:slide forKey:@"slide"];
    [_rail.layer addAnimation:fade forKey:@"rail"];
  }
  for (NSView* v in [(NSView*)_scroll.documentView subviews])
    if (v.tag == _current.number) { [v scrollRectToVisible:v.bounds]; break; }
}
- (void)newTab:(id)sender { [self releaseTabWidth]; [_popover close]; Perform(Action::NewTab,_current.number); }
- (void)closeTab:(id)sender {
  int number = [sender isKindOfClass:RDButton.class] ? (int)[sender tag] : _current.number;
  // Hold the slot width during consecutive pointer closes. The next x stays under the cursor.
  if (!_vertical && [sender isKindOfClass:RDButton.class] && [sender superview] == _scroll.documentView &&
      _tabs.count > 1 && !_stripMonitor) {
    NSView* row = [_rows[@(number)] firstObject];
    _heldWidth = NSWidth(row.frame)+4;
    __weak RDShell* weakSelf = self;
    _stripMonitor = [NSEvent addLocalMonitorForEventsMatchingMask:NSEventMaskMouseMoved | NSEventMaskLeftMouseDown
        handler:^NSEvent* (NSEvent* event) {
      RDShell* owner = weakSelf;
      if (owner && (event.window != owner->_window || !NSPointInRect(
          [owner->_scroll convertPoint:event.locationInWindow fromView:nil],owner->_scroll.bounds)))
        [owner releaseTabWidth];
      return event;
    }];
  }
  [_popover close];
  [self hideHover];
  Perform(Action::Close,number);
}
- (void)reopen:(id)sender {
  if (!_closed.count) return;
  Perform(Action::NewTab,_current.number,String(_closed.lastObject));
  [_closed removeLastObject];
}
- (void)focus:(id)sender { [self leavePage]; [_window makeKeyAndOrderFront:nil]; [_address selectText:self]; }
- (void)back:(id)sender { Perform(Action::Back,_current.number); }
- (void)forward:(id)sender { Perform(Action::Forward,_current.number); }
- (void)home:(id)sender { Perform(Action::Home,_current.number); }
- (void)reload:(id)sender { Perform(_current.busy ? Action::Stop : Action::Reload,_current.number); }
- (void)animatePanel:(NSView*)panel {
  if (ReducedMotion()) return;
  panel.wantsLayer = YES;
  CABasicAnimation* expand = [CABasicAnimation animationWithKeyPath:@"transform.scale"];
  expand.fromValue = @0.94;
  expand.toValue = @1;
  CABasicAnimation* opacity = [CABasicAnimation animationWithKeyPath:@"opacity"];
  opacity.fromValue = @0;
  opacity.toValue = @1;
  expand.duration = opacity.duration = MotionTime(panel,.225);
  CAAnimationGroup* arrival = [CAAnimationGroup animation];
  arrival.animations = @[expand,opacity];
  arrival.duration = expand.duration;
  arrival.timingFunction = [CAMediaTimingFunction functionWithControlPoints:.18f :.8f :.2f :1.f];
  [panel.layer addAnimation:arrival forKey:@"panel"];
}
- (void)overview:(id)sender {
  [_popover close];
  _popover = [[NSPopover alloc] init];
  _popover.behavior = NSPopoverBehaviorTransient;
  _popover.animates = !ReducedMotion();
  NSViewController* controller = [[NSViewController alloc] init];
  CGFloat h = MIN(476., 92.*((_tabs.count+1)/2) + 112.);
  controller.view = [[NSView alloc] initWithFrame:NSMakeRect(0,0,488,h)];
  NSTextField* title = Label([NSString stringWithFormat:@"Tabs  ·  %lu",(unsigned long)_tabs.count],18,NSFontWeightSemibold);
  title.frame = NSMakeRect(18,h-39,300,25);
  [controller.view addSubview:title];
  NSButton* add = [NSButton buttonWithTitle:@"+ New tab" target:self action:@selector(newTab:)];
  add.frame = NSMakeRect(363,h-42,111,30);
  [controller.view addSubview:add];
  NSSearchField* field = [[NSSearchField alloc] initWithFrame:NSMakeRect(16,h-82,456,31)];
  field.focusRingType = NSFocusRingTypeNone;
  field.placeholderString = @"Search open tabs";
  field.sendsSearchStringImmediately = YES;
  field.target = self;
  field.action = @selector(filterTabs:);
  [controller.view addSubview:field];
  NSScrollView* list = [[NSScrollView alloc] initWithFrame:NSMakeRect(12,10,464,h-104)];
  list.drawsBackground = NO;
  list.hasVerticalScroller = YES;
  list.scrollerStyle = NSScrollerStyleOverlay;
  [controller.view addSubview:list];
  _matches = list;
  _popover.contentViewController = controller;
  [self filterTabs:field];
  [_popover showRelativeToRect:_overview.bounds ofView:_overview preferredEdge:_vertical ? NSRectEdgeMaxX : NSRectEdgeMinY];
  [self animatePanel:controller.view];
  [field.window makeFirstResponder:field];
}
- (void)filterTabs:(NSSearchField*)field {
  NSScrollView* list = _matches;
  NSMutableArray<RDTab*>* matches = [NSMutableArray array];
  for (RDTab* tab in _tabs) {
    NSString* name = [self name:tab];
    NSString* host = _privateMode ? @"" : [NSURL URLWithString:tab.url ?: @""].host;
    if (!field.stringValue.length || [name localizedCaseInsensitiveContainsString:field.stringValue] ||
        [host localizedCaseInsensitiveContainsString:field.stringValue]) [matches addObject:tab];
  }
  if (_islands && !_privateMode) {
    NSMutableOrderedSet<NSString*>* sites = [NSMutableOrderedSet orderedSet];
    NSMutableDictionary<NSString*,NSMutableArray<RDTab*>*>* groups = [NSMutableDictionary dictionary];
    for (RDTab* tab in matches) {
      NSString* key = [NSURL URLWithString:tab.url ?: @""].host.lowercaseString ?: @"";
      if (!groups[key]) { [sites addObject:key]; groups[key] = [NSMutableArray array]; }
      [groups[key] addObject:tab];
    }
    [matches removeAllObjects];
    for (NSString* site in sites) [matches addObjectsFromArray:groups[site]];
  }
  if (_popover.shown && NSApp.currentEvent.type == NSEventTypeKeyDown && NSApp.currentEvent.keyCode == 36 && matches.count) {
    [self activate:matches.firstObject];
    return;
  }
  CGFloat height = MAX(list.bounds.size.height,92.*((matches.count+1)/2));
  NSView* doc = [[NSView alloc] initWithFrame:NSMakeRect(0,0,460,height)];
  list.documentView = doc;
  NSInteger i = 0;
  for (RDTab* tab in matches) {
    NSString* name = [self name:tab];
    RDButton* row = [self button:tab == _current ? @"checkmark.circle.fill" : @"globe"
                            name:name parent:doc click:@selector(choose:)];
    row.tag = tab.number;
    CGFloat x = 4 + (i%2)*230, y = height-92*(i/2+1)+4;
    ++i;
    row.frame = NSMakeRect(x,y,222,84);
    row.layer.cornerRadius = 14;
    row.fill = tab == _current ? [_tint colorWithAlphaComponent:.16] :
        [NSColor.labelColor colorWithAlphaComponent:.055];
    row.layer.borderWidth = tab == _current ? 1.5 : 0.;
    row.layer.borderColor = _tint.CGColor;
    row.image = nil;
    NSImageView* mark = [NSImageView imageViewWithImage:Symbol(tab == _current ? @"checkmark.circle.fill" : @"globe")];
    mark.frame = NSMakeRect(12,54,18,18);
    mark.contentTintColor = tab == _current ? _tint : NSColor.secondaryLabelColor;
    [row addSubview:mark];
    NSTextField* caption = Label(name,13,NSFontWeightSemibold);
    caption.frame = NSMakeRect(12,28,198,20);
    [row addSubview:caption];
    NSString* host = _privateMode ? @"Private" : [NSURL URLWithString:tab.url ?: @""].host;
    NSTextField* source = Label(host.length ? host : @"Start page",11,NSFontWeightRegular);
    source.frame = NSMakeRect(12,9,198,17);
    source.textColor = NSColor.secondaryLabelColor;
    [row addSubview:source];
    RDButton* close = [self button:@"xmark" name:[@"Close " stringByAppendingString:name]
                          parent:doc click:@selector(closeTab:)];
    close.tag = tab.number;
    close.frame = NSMakeRect(x+186,y+49,30,30);
  }
  if (!matches.count) {
    NSTextField* empty = Label(@"No matching tabs",13,NSFontWeightMedium);
    empty.frame = NSMakeRect(10,height-28,280,22);
    [doc addSubview:empty];
  }
  [doc scrollPoint:NSMakePoint(0,height)];
}
- (NSString*)name:(RDTab*)item {
  if (!item.url.length || [item.url isEqual:_home]) return @"New tab";
  if (_privateMode) return @"Private tab";
  return item.title.length ? item.title : [NSURL URLWithString:item.url].host ?: @"Web page";
}
- (void)recent:(id)sender { Perform(Action::Recent,_current.number); }
- (void)go:(id)sender {
  NSString* dest = Destination(_address.stringValue,_engine);
  if (!dest) { NSBeep(); return; }
  [_window makeFirstResponder:nil];
  [self refresh];
  NSString* origin = RouteOrigin(dest);
  NSString* target = (!_privateMode && origin) ? _routes[origin] : nil;
  if (target && [Profiles() containsObject:target] && ![target isEqual:_profile]) {
    NSAlert* box = [[NSAlert alloc] init];
    box.messageText = [NSString stringWithFormat:@"Use %@ for %@?",target,origin];
    box.informativeText = @"Switch profiles and enter the site there. No address, cookies or sign-in details will be sent to the other profile.";
    [box addButtonWithTitle:@"Switch profile"];
    [box addButtonWithTitle:@"Cancel"];
    [box addButtonWithTitle:@"Open here"];
    RDTab* source = _current;
    NSModalResponse choice = [box runModal];
    if (source != _current || source.closing) return;
    if (choice == NSAlertFirstButtonReturn) {
      NSMenuItem* option = [[NSMenuItem alloc] init];
      option.tag = (NSInteger)[Profiles() indexOfObject:target];
      [self openProfile:option];
      return;
    }
    if (choice != NSAlertThirdButtonReturn) return;
  }
  if (!_privateMode && SafeSource(dest)) {
    RDTab* duplicate = [self resolve:dest excluding:_current];
    if (duplicate) {
      RDTab* source = _current;
      NSAlert* prompt = [[NSAlert alloc] init];
      prompt.messageText = @"Already open in another tab";
      prompt.informativeText = [NSURL URLWithString:dest].host ?: @"";
      [prompt addButtonWithTitle:@"Switch Tab"];
      [prompt addButtonWithTitle:@"Open Here"];
      [prompt addButtonWithTitle:@"Cancel"];
      NSModalResponse answer = [prompt runModal];
      if (source != _current || source.closing) return;
      if (answer == NSAlertFirstButtonReturn) {
        if ([_tabs containsObject:duplicate] && [duplicate.url isEqual:dest]) [self activate:duplicate];
        return;
      }
      if (answer != NSAlertSecondButtonReturn) return;
    }
  }
  Perform(Action::Navigate,_current.number,String(dest));
}
- (void)acceptSuggestion:(NSButton*)sender {
  if ((NSUInteger)sender.tag >= _candidates.count) return;
  NSString* phrase = _candidates[(NSUInteger)sender.tag];
  if (![phrase hasPrefix:@"https://"]) {
    NSString* query = [phrase stringByAddingPercentEncodingWithAllowedCharacters:NSCharacterSet.alphanumericCharacterSet];
    [_window makeFirstResponder:nil];
    Perform(Action::Navigate,_current.number,String([@"https://www.google.com/search?q=" stringByAppendingString:query]));
    return;
  }
  _address.stringValue = phrase;
  [self go:sender];
}
- (void)cancelOnline {
  ++_queryEpoch;
  [_suggestTask cancel];
  _suggestTask = nil;
}
- (void)forgetSuggestions {
  _recentTerm = nil;
  _recentLocal = _recentResults = nil;
}
- (void)toggleOnline:(id)sender {
  [self forgetSuggestions];
  if (_privateMode) return;
  [self cancelOnline];
  if (!_online) {
    NSAlert* ask = [[NSAlert alloc] init];
    ask.messageText = @"Enable Google suggestions?";
    ask.informativeText = @"While typing in the address bar, eligible text is sent to Google even with another search engine. Choosing a Google suggestion searches Google. Private windows stay local.";
    [ask addButtonWithTitle:@"Enable"];
    [ask addButtonWithTitle:@"Cancel"];
    if ([ask runModal] != NSAlertFirstButtonReturn) return;
  }
  _online = !_online;
  [self persist];
}
- (BOOL)stillEditing:(NSString*)term epoch:(uint64_t)epoch {
  return _online && !_privateMode && !_video && _window.isKeyWindow &&
      _address.currentEditor && epoch == _queryEpoch && [_address.stringValue isEqual:term];
}
- (void)fetchPhrases:(NSString*)term local:(NSArray<NSString*>*)local epoch:(uint64_t)epoch {
  if (![self stillEditing:term epoch:epoch]) return;
  if (!_suggestSession) {
    NSURLSessionConfiguration* config = NSURLSessionConfiguration.ephemeralSessionConfiguration;
    config.HTTPShouldSetCookies = NO;
    config.HTTPCookieStorage = nil;
    config.URLCredentialStorage = nil;
    config.URLCache = nil;
    config.timeoutIntervalForResource = 4;
    _suggestSession = [NSURLSession sessionWithConfiguration:config];
  }
  NSString* query = [term stringByAddingPercentEncodingWithAllowedCharacters:NSCharacterSet.alphanumericCharacterSet];
  NSURL* endpoint = [NSURL URLWithString:[@"https://suggestqueries.google.com/complete/search?client=firefox&q=" stringByAppendingString:query]];
  __weak RDShell* owner = self;
  _suggestTask = [_suggestSession dataTaskWithURL:endpoint completionHandler:^(NSData* bytes, NSURLResponse* response, NSError* error) {
    if (error || !bytes.length || bytes.length > 32768 || ![response.URL.host isEqual:@"suggestqueries.google.com"]) return;
    NSArray* result = [NSJSONSerialization JSONObjectWithData:bytes options:0 error:nullptr];
    if (![result isKindOfClass:NSArray.class] || [result count]<2 || ![result[0] isEqual:term] ||
        ![result[1] isKindOfClass:NSArray.class]) return;
    NSMutableArray<NSString*>* all = [local mutableCopy];
    for (NSString* phrase in result[1]) {
      if (all.count>=6) break;
      if (![phrase isKindOfClass:NSString.class] || ![phrase length] || [phrase length]>100 ||
          [phrase rangeOfString:@"^[\\p{L}\\p{M}0-9 '-]+$" options:NSRegularExpressionSearch].location == NSNotFound) continue;
      if (![all containsObject:phrase]) [all addObject:phrase];
    }
    dispatch_async(dispatch_get_main_queue(), ^{
      RDShell* host = owner;
      if (host && [host stillEditing:term epoch:epoch] && host->_highlight<0 && all.count>local.count) {
        host->_recentTerm = [term copy];
        host->_recentLocal = [local copy];
        host->_recentResults = [all copy];
        host->_recentUntil = NSProcessInfo.processInfo.systemUptime + 15;
        [host showCandidates:all];
      }
    });
  }];
  [_suggestTask resume];
}
- (void)controlTextDidChange:(NSNotification*)note {
  if (note.object != _address) return;
  [self cancelOnline];
  _highlight = -1;
  NSString* term = _address.stringValue;
  if (_privateMode || !term.length || _video) {
    _suggestions.hidden = YES;
    return;
  }
  NSMutableOrderedSet<NSString*>* matches = [NSMutableOrderedSet orderedSet];
  for (NSString* link in [_saved arrayByAddingObjectsFromArray:_history]) {
    if (![link hasPrefix:@"https://"]) continue;
    NSURL* u = [NSURL URLWithString:link];
    if (!u.host.length || u.query || u.fragment || u.user || u.password) continue;
    if ([u.host localizedCaseInsensitiveContainsString:term] || [u.path localizedCaseInsensitiveContainsString:term])
      [matches addObject:link];
    if (matches.count == 5) break;
  }
  NSArray<NSString*>* local = matches.array;
  [self showCandidates:local];
  if (_online && term.length>=3 && term.length<=64 && ![term.lowercaseString isEqual:@"localhost"] &&
      [term rangeOfString:@"^[\\p{L}\\p{M} ]+$" options:NSRegularExpressionSearch].length==term.length) {
    if ([_recentTerm isEqual:term] && [_recentLocal isEqualToArray:local] &&
        NSProcessInfo.processInfo.systemUptime < _recentUntil) {
      [self showCandidates:_recentResults];
      return;
    }
    uint64_t epoch = _queryEpoch;
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW,350*NSEC_PER_MSEC),dispatch_get_main_queue(), ^{
      [self fetchPhrases:term local:local epoch:epoch];
    });
  }
}
- (void)showCandidates:(NSArray<NSString*>*)matches {
  _candidates = [matches copy];
  if (!matches.count) { _suggestions.hidden = YES; return; }
  NSRect box = [_location convertRect:_location.bounds toView:_suggestions.superview];
  CGFloat h = matches.count * 36 + 12;
  _suggestions.frame = NSMakeRect(box.origin.x,box.origin.y-h-5,box.size.width,h);
  _suggestions.layer.backgroundColor = _base.CGColor;
  for (NSView* v in [_suggestions.subviews copy]) [v removeFromSuperview];
  NSInteger i = 0;
  for (NSString* url in _candidates) {
    RDButton* b = [self button:[_saved containsObject:url] ? @"bookmark" : @"clock"
                          name:url parent:_suggestions click:@selector(acceptSuggestion:)];
    b.tag = i++;
    b.frame = NSMakeRect(6,h-6-i*36,box.size.width-12,34);
    BOOL remote = ![url hasPrefix:@"https://"];
    if (remote) b.image = Symbol(@"magnifyingglass");
    b.title = [(remote ? @"  Google · " : @"  ") stringByAppendingString:url];
    b.imagePosition = NSImageLeading;
    b.alignment = NSTextAlignmentLeft;
    [(NSCell*)b.cell setLineBreakMode:NSLineBreakByTruncatingTail];
  }
  if (_suggestions.hidden && ![_suggestions.layer animationForKey:@"arrival"]) RevealControl(_suggestions,5);
  _suggestions.hidden = NO;
}
- (void)controlTextDidBeginEditing:(NSNotification*)note {
  if (note.object == _address) _location.layer.borderColor = _tint.CGColor;
}
- (void)controlTextDidEndEditing:(NSNotification*)note {
  if (note.object != _address) return;
  [self forgetSuggestions];
  [self cancelOnline];
  _suggestions.hidden = YES;
  _location.layer.borderColor = [_quiet colorWithAlphaComponent:.20].CGColor;
  dispatch_async(dispatch_get_main_queue(), ^{ [self refresh]; });
}
- (BOOL)control:(NSControl*)control textView:(NSTextView*)editor doCommandBySelector:(SEL)selector {
  if (control == _address && !_suggestions.hidden) {
    if (selector == @selector(moveDown:) || selector == @selector(moveUp:)) {
      NSInteger count = (NSInteger)_candidates.count;
      _highlight = selector == @selector(moveDown:) ? (_highlight+1)%count :
          (_highlight<=0 ? count-1 : _highlight-1);
      for (NSView* v in _suggestions.subviews)
        ((RDButton*)v).fill = v.tag == _highlight ? _active : NSColor.clearColor;
      return YES;
    }
    if (selector == @selector(insertNewline:) && _highlight >= 0) {
      [self acceptSuggestion:(NSButton*)_suggestions.subviews[(NSUInteger)_highlight]];
      return YES;
    }
  }
  if (selector != @selector(cancelOperation:)) return NO;
  [_window makeFirstResponder:nil];
  [self refresh];
  Perform(Action::Select,_current.number);
  return YES;
}
- (void)save:(id)sender {
  NSString* url = _current.url;
  if (_privateMode || ![url hasPrefix:@"https://"]) return;
  if ([_saved containsObject:url]) [_saved removeObject:url];
  else [_saved insertObject:url atIndex:0];
  [self persist];
  [self refresh];
}
- (void)record:(NSString*)url {
  if (_privateMode || ![url hasPrefix:@"https://"]) return;
  [_history removeObject:url];
  [_history insertObject:url atIndex:0];
  if (_history.count > 50) [_history removeLastObject];
}
- (void)rememberClosed:(NSString*)url {
  if (_privateMode || ![url hasPrefix:@"https://"]) return;
  [_closed addObject:url];
  if (_closed.count > 12) [_closed removeObjectAtIndex:0];
}
- (void)jump:(NSMenuItem*)item {
  NSInteger index = item.tag == 9 ? (NSInteger)_tabs.count-1 : item.tag-1;
  if (index >= 0 && index < (NSInteger)_tabs.count) [self activate:_tabs[index]];
}
- (void)step:(NSMenuItem*)item {
  if (!_tabs.count) return;
  NSUInteger n = [_tabs indexOfObject:_current];
  [self activate:_tabs[(n+_tabs.count+item.tag)%_tabs.count]];
}
- (void)execute:(NSMenuItem*)item {
  Perform(static_cast<Action>(item.tag),_current.number,String(item.representedObject));
}
- (void)find:(id)sender {
  [_popover close];
  _popover = [[NSPopover alloc] init];
  _popover.behavior = NSPopoverBehaviorTransient;
  _popover.animates = !ReducedMotion();
  _popover.delegate = self;
  NSViewController* controller = [[NSViewController alloc] init];
  controller.view = [[NSView alloc] initWithFrame:NSMakeRect(0,0,315,58)];
  NSSearchField* field = [[NSSearchField alloc] initWithFrame:NSMakeRect(14,14,287,30)];
  field.placeholderString = @"Find on this page";
  field.sendsSearchStringImmediately = YES;
  field.target = self;
  field.action = @selector(search:);
  [controller.view addSubview:field];
  _popover.contentViewController = controller;
  [_popover showRelativeToRect:_location.bounds ofView:_location preferredEdge:NSRectEdgeMinY];
  [self animatePanel:controller.view];
  [field.window makeFirstResponder:field];
}
- (void)search:(NSSearchField*)field {
  Action action = !field.stringValue.length ? Action::EndFind :
      [_lastQuery isEqual:field.stringValue] ? Action::FindNext : Action::Find;
  _lastQuery = field.stringValue;
  Perform(action,_current.number,String(_lastQuery));
}
- (void)popoverDidClose:(NSNotification*)notification {
  Perform(Action::EndFind,_current.number);
  _lastQuery = nil;
}
- (NSMenuItem*)add:(NSMenu*)menu title:(NSString*)title icon:(NSString*)icon
              click:(SEL)click key:(NSString*)key {
  NSMenuItem* item = [menu addItemWithTitle:title action:click keyEquivalent:key];
  if (icon.length) item.image = Symbol(icon,14);
  if (click) item.target = self;
  return item;
}
- (NSMenuItem*)command:(NSMenu*)menu title:(NSString*)title icon:(NSString*)icon
                action:(Action)action key:(NSString*)key {
  NSMenuItem* item = [self add:menu title:title icon:icon click:@selector(execute:) key:key];
  item.tag = static_cast<NSInteger>(action);
  return item;
}
- (void)show:(NSMenu*)menu at:(NSButton*)button {
  CGFloat edge = button.isFlipped ? NSMaxY(button.bounds)+5 : -5;
  [menu popUpMenuPositioningItem:nil atLocation:NSMakePoint(0,edge) inView:button];
}
- (void)shield:(id)sender {
  auto protection = Inspect(_current.number);
  NSMenu* menu = [[NSMenu alloc] init];
  NSString* name = Text(protection.host);
  [self add:menu title:@"Reddy Protection" icon:@"shield" click:nullptr key:@""];
  [self add:menu title:[NSString stringWithFormat:@"%llu ads  ·  %llu trackers this session",
      protection.ads,protection.trackers] icon:@"" click:nullptr key:@""];
  if (name.length) {
    NSMenuItem* item = [self command:menu title:[NSString stringWithFormat:@"%@ for %@",
        protection.paused ? @"Resume" : @"Pause",name] icon:@"hand.raised" action:Action::ToggleHost key:@""];
    item.representedObject = name;
  }
  NSMenuItem* strict = [self command:menu title:@"Strict · trackers, fingerprint limits, HTTPS only" icon:@""
      action:Action::Strict key:@""];
  strict.state = protection.strict ? NSControlStateValueOn : NSControlStateValueOff;
  [menu addItem:NSMenuItem.separatorItem];
  [self add:menu title:Text(reddy::NetworkLabel(reddy::ReadLinks())) icon:@"network" click:nullptr key:@""];
  [self show:menu at:_shield];
}
- (void)openSaved:(NSMenuItem*)item { Perform(Action::NewTab,_current.number,String(item.representedObject)); }
- (void)addLinks:(NSArray<NSString*>*)links to:(NSMenu*)menu {
  if (!links.count) [self add:menu title:@"No pages yet" icon:@"" click:nullptr key:@""];
  for (NSString* url in links) {
    NSString* title = url.length > 68 ? [[url substringToIndex:67] stringByAppendingString:@"…"] : url;
    NSMenuItem* item = [self add:menu title:title icon:@"globe" click:@selector(openSaved:) key:@""];
    item.representedObject = url;
  }
}
- (void)library:(id)sender {
  NSMenu* menu = [[NSMenu alloc] init];
  if (_privateMode) {
    [self add:menu title:@"Saving is off in Private" icon:@"lock" click:nullptr key:@""];
  } else {
    [self add:menu title:@"Bookmarks" icon:@"bookmark" click:nullptr key:@""];
    [self addLinks:_saved to:menu];
    NSMenuItem* history = [self add:menu title:@"Session history" icon:@"clock" click:nullptr key:@""];
    history.submenu = [[NSMenu alloc] init];
    [self addLinks:_history to:history.submenu];
    [menu addItem:NSMenuItem.separatorItem];
    [self add:menu title:@"Clear session history" icon:@"trash" click:@selector(clear:) key:@""];
  }
  [self show:menu at:_library];
}
- (void)clear:(id)sender { [_history removeAllObjects]; [_closed removeAllObjects]; }
- (void)media:(id)sender {
  NSMenu* menu = [[NSMenu alloc] init];
  [self add:menu title:@"Current tab" icon:@"" click:nullptr key:@""];
  if (!_privateMode) [self command:menu title:@"Save media…" icon:@"arrow.down.circle" action:Action::SaveMedia key:@""];
  for (NSArray* option in @[@[@"Play or pause",@"playpause",@"play"],@[@"Back 10 seconds",@"gobackward.10",@"back"],
        @[@"Forward 10 seconds",@"goforward.10",@"ahead"],@[@"Cycle playback speed",@"speedometer",@"speed"],
        @[@"Picture in Picture",@"pip",@"pip"]]) {
    NSMenuItem* item = [self command:menu title:option[0] icon:option[1] action:Action::Media key:@""];
    item.representedObject = option[2];
  }
  [self command:menu title:Inspect(_current.number).muted ? @"Unmute tab" : @"Mute tab"
           icon:@"speaker.wave.2" action:Action::Mute key:@""];
  [menu addItem:NSMenuItem.separatorItem];
  [self command:menu title:@"Toggle reading layout" icon:@"text.alignleft"
         action:Action::Read key:@""].representedObject = @"read";
  [self show:menu at:_media];
}
- (NSArray<NSNumber*>*)orderedTransfers {
  return [_transfers keysSortedByValueUsingComparator:^NSComparisonResult(NSDictionary* a, NSDictionary* b) {
    return [b[@"date"] compare:a[@"date"]];
  }];
}
- (void)saveTransfers {
  if (_privateMode) return;
  NSMutableArray* records = [NSMutableArray array];
  for (NSNumber* key in [self orderedTransfers]) {
    NSDictionary* item = _transfers[key];
    if ([item[@"running"] boolValue]) continue;
    NSMutableDictionary* metadata = [item mutableCopy];
    [metadata removeObjectForKey:@"path"];
    [records addObject:metadata];
    if (records.count == 100) break;
  }
  NSMutableDictionary* settings = [[NSUserDefaults.standardUserDefaults dictionaryForKey:_prefs] mutableCopy] ?: [NSMutableDictionary dictionary];
  settings[@"downloadHistory"] = records;
  [NSUserDefaults.standardUserDefaults setObject:settings forKey:_prefs];
}
- (void)hideTransfer:(NSButton*)button {
  NSNumber* key = @(button.tag);
  if ([_transfers[key][@"running"] boolValue]) return;
  [_transfers removeObjectForKey:key];
  [self saveTransfers];
  [self renderDownloads];
}
- (void)clearDownloads:(id)sender {
  for (NSNumber* key in _transfers.allKeys)
    if (![_transfers[key][@"running"] boolValue]) [_transfers removeObjectForKey:key];
  [self saveTransfers];
  [self renderDownloads];
}
- (void)transfer:(const Transfer&)t {
  if (_privateMode) return;
  NSString* path = Text(t.path);
  NSString* label = path.length ? path.lastPathComponent : @"Download";
  NSString* progress = t.complete ? @"Complete" : t.cancelled ? @"Cancelled" : @"Interrupted";
  if (t.running) {
    auto size = [](int64_t bytes) { return [NSByteCountFormatter stringFromByteCount:bytes
        countStyle:NSByteCountFormatterCountStyleFile]; };
    progress = size(t.received);
    if (t.total > 0) progress = [progress stringByAppendingFormat:@" of %@",size(t.total)];
    if (t.paused) progress = [progress stringByAppendingString:@" · Paused"];
    else if (t.speed > 0) {
      progress = [progress stringByAppendingFormat:@" · %@/s",size(t.speed)];
      if (t.total > t.received) progress = [progress stringByAppendingFormat:@" · %lld s left",
          (long long)((t.total-t.received)/t.speed)];
    }
  }
  NSString* host = Text(t.origin);
  if (!host.length) host = _transfers[@(t.id)][@"source"] ?: @"";
  if (!path.length && _transfers[@(t.id)]) label = _transfers[@(t.id)][@"name"];
  if (t.complete && t.received > 0)
    progress = [@"Saved  ·  " stringByAppendingString:[NSByteCountFormatter stringFromByteCount:t.received countStyle:NSByteCountFormatterCountStyleFile]];
  _transfers[@(t.id)] = @{@"date":NSDate.date, @"name":label, @"source":host, @"path":path, @"progress":progress,
      @"running":@(t.running), @"complete":@(t.complete), @"paused":@(t.paused),
      @"fraction":@(t.total>0 ? (double)t.received/(double)t.total : -1.)};
  if (_transfers.count > 100) {
    for (NSNumber* number in [[self orderedTransfers] reverseObjectEnumerator]) {
      if (![_transfers[number][@"running"] boolValue]) { [_transfers removeObjectForKey:number]; break; }
    }
  }
  if (!t.running) [self saveTransfers];
  if (_downloadList && _popover.shown && _downloadList.window && !_downloadPaintPending) {
    _downloadPaintPending = YES;
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 150 * NSEC_PER_MSEC), dispatch_get_main_queue(), ^{
      self->_downloadPaintPending = NO;
      if (self->_popover.shown && self->_downloadList.window) [self renderDownloads];
    });
  }
  BOOL running = NO;
  for (NSDictionary* item in _transfers.allValues) if ([item[@"running"] boolValue]) running = YES;
  _downloads.image = Symbol(running ? @"arrow.down.circle.fill" : @"arrow.down.circle");
  _downloads.toolTip = [NSString stringWithFormat:@"%@ · %@",label,progress];
}
- (void)operateTransfer:(NSButton*)button {
  NSNumber* key = @((uint32_t)button.tag);
  NSDictionary* entry = _transfers[key];
  if (!entry) return;
  if ([entry[@"running"] boolValue]) {
    ChangeDownload(key.unsignedIntValue,button.action == @selector(stopTransfer:) ? DownloadAction::Cancel :
        [entry[@"paused"] boolValue] ? DownloadAction::Resume : DownloadAction::Pause);
  } else if ([entry[@"complete"] boolValue] && [entry[@"path"] length]) {
    [NSWorkspace.sharedWorkspace activateFileViewerSelectingURLs:@[[NSURL fileURLWithPath:entry[@"path"]]]];
  }
}
- (void)stopTransfer:(NSButton*)button { [self operateTransfer:button]; }
- (void)renderDownloads {
  NSScrollView* list = _downloadList;
  if (!list) return;
  NSView* doc = list.documentView;
  NSPoint old = list.contentView.bounds.origin;
  CGFloat distance = MAX(0.,doc.frame.size.height - old.y - list.contentView.bounds.size.height);
  for (NSView* v in [doc.subviews copy]) [v removeFromSuperview];
  NSMutableArray* rows = [NSMutableArray array];
  CGFloat height = 0.;
  for (NSString* group in @[@"In progress",@"Completed",@"Stopped"]) {
    BOOL started = NO;
    for (NSNumber* key in [self orderedTransfers]) {
      NSDictionary* entry = _transfers[key];
      NSString* state = [entry[@"running"] boolValue] ? @"In progress" :
          [entry[@"complete"] boolValue] ? @"Completed" : @"Stopped";
      if (![group isEqual:state]) continue;
      if (!started) { [rows addObject:group]; height+=30; started=YES; }
      [rows addObject:key]; height+=70;
    }
  }
  if (!rows.count) [rows addObject:@"No downloads yet"];
  height = MAX(height,list.contentView.bounds.size.height);
  doc.frame = NSMakeRect(0,0,344,height);
  CGFloat y = height;
  for (id key in rows) {
    if ([key isKindOfClass:NSString.class]) {
      y -= 30;
      NSTextField* label = Label(key,12,NSFontWeightSemibold);
      label.frame = NSMakeRect(6,y,320,22);
      label.textColor = _quiet;
      [doc addSubview:label];
      continue;
    }
    y -= 70;
    NSDictionary* entry = _transfers[key];
    NSView* tile = Surface(doc,12);
    tile.frame = NSMakeRect(0,y+2,341,66);
    tile.layer.backgroundColor = [NSColor.labelColor colorWithAlphaComponent:.055].CGColor;
    NSTextField* name = Label(entry[@"name"],13,NSFontWeightSemibold);
    name.toolTip = entry[@"name"];
    name.frame = NSMakeRect(10,y+43,252,20);
    [doc addSubview:name];
    NSString* stamp = [NSDateFormatter localizedStringFromDate:entry[@"date"] dateStyle:NSDateFormatterShortStyle timeStyle:NSDateFormatterShortStyle];
    NSString* detail = [entry[@"source"] length] ? [NSString stringWithFormat:@"%@  ·  %@",entry[@"source"],stamp] : stamp;
    NSTextField* origin = Label(detail,11,NSFontWeightRegular);
    origin.frame = NSMakeRect(10,y+25,252,17);
    origin.textColor = NSColor.secondaryLabelColor;
    [doc addSubview:origin];
    NSTextField* progress = Label(entry[@"progress"],11,NSFontWeightRegular);
    progress.frame = NSMakeRect(10,y+5,326,18);
    [doc addSubview:progress];
    BOOL running = [entry[@"running"] boolValue], paused = [entry[@"paused"] boolValue];
    if (running && [entry[@"fraction"] doubleValue] >= 0.) {
      NSProgressIndicator* bar = [[NSProgressIndicator alloc] initWithFrame:NSMakeRect(6,y+1,330,4)];
      bar.indeterminate = NO;
      bar.minValue = 0.;
      bar.maxValue = 1.;
      bar.doubleValue = MIN(1.,[entry[@"fraction"] doubleValue]);
      bar.controlSize = NSControlSizeMini;
      [doc addSubview:bar];
    }
    if (!running) {
      RDButton* hide = [self button:@"xmark" name:@"Remove from history" parent:doc click:@selector(hideTransfer:)];
      hide.tag = [key integerValue];
      hide.frame = NSMakeRect(303,y+27,32,32);
    }
    if (running || ([entry[@"complete"] boolValue] && [entry[@"path"] length])) {
      RDButton* button = [self button:running ? (paused ? @"play" : @"pause") : @"folder"
          name:running ? (paused ? @"Resume" : @"Pause") : @"Show in Finder" parent:doc click:@selector(operateTransfer:)];
      button.tag = [key integerValue];
      button.frame = NSMakeRect(265,y+27,32,32);
      if (running) {
        RDButton* cancel = [self button:@"xmark" name:@"Cancel download" parent:doc click:@selector(stopTransfer:)];
        cancel.tag = button.tag;
        cancel.frame = NSMakeRect(303,y+27,32,32);
      }
    }
  }
  [doc scrollPoint:NSMakePoint(0,MAX(0.,height-list.contentView.bounds.size.height-distance))];
}
- (void)saveCurrentMedia:(id)sender {
  [_popover close];
  if (!_privateMode && [_current.url hasPrefix:@"https://"])
    Perform(Action::SaveMedia,_current.number);
}
- (void)downloads:(id)sender {
  [self hideHover];
  [_popover close];
  _popover = [[NSPopover alloc] init];
  _popover.behavior = NSPopoverBehaviorTransient;
  _popover.animates = !ReducedMotion();
  NSViewController* controller = [[NSViewController alloc] init];
  controller.view = [[NSView alloc] initWithFrame:NSMakeRect(0,0,380,400)];
  NSTextField* heading = Label(@"Downloads",18,NSFontWeightSemibold);
  heading.frame = NSMakeRect(18,356,340,26);
  [controller.view addSubview:heading];
  if (!_privateMode && [_current.url hasPrefix:@"https://"]) {
    heading.frame = NSMakeRect(18,356,194,26);
    NSButton* save = [NSButton buttonWithTitle:@"Save media…" target:self action:@selector(saveCurrentMedia:)];
    save.frame = NSMakeRect(218,352,148,34);
    [controller.view addSubview:save];
  }
  NSScrollView* list = [[NSScrollView alloc] initWithFrame:NSMakeRect(12,58,356,284)];
  list.drawsBackground = NO;
  list.hasVerticalScroller = YES;
  list.scrollerStyle = NSScrollerStyleOverlay;
  list.documentView = [[NSView alloc] initWithFrame:NSZeroRect];
  [controller.view addSubview:list];
  NSButton* clear = [NSButton buttonWithTitle:@"Clear history" target:self action:@selector(clearDownloads:)];
  clear.frame = NSMakeRect(236,12,132,32);
  clear.toolTip = @"Remove finished entries only. Files stay on disk.";
  [controller.view addSubview:clear];
  NSTextField* note = Label(@"Last 100 entries · This profile",11,NSFontWeightRegular);
  note.frame = NSMakeRect(18,17,214,20);
  note.textColor = NSColor.secondaryLabelColor;
  [controller.view addSubview:note];
  _downloadList = list;
  _popover.contentViewController = controller;
  [self renderDownloads];
  [_popover showRelativeToRect:_downloads.bounds ofView:_downloads preferredEdge:_vertical ? NSRectEdgeMaxY : NSRectEdgeMinY];
  [self animatePanel:controller.view];
}
- (void)changeEngine:(NSMenuItem*)item { _engine = item.tag; [self persist]; [self refresh]; }
- (void)passwords:(NSMenuItem*)item {
  NSURL* app = [NSWorkspace.sharedWorkspace URLForApplicationWithBundleIdentifier:@"com.apple.Passwords"];
  if (app) [NSWorkspace.sharedWorkspace openApplicationAtURL:app
      configuration:[NSWorkspaceOpenConfiguration configuration] completionHandler:nil];
}
- (void)cover:(id)sender {
  [self hideHover];
  [self cancelOnline];
  [_popover close];
  [_window makeFirstResponder:nil];
  _window.contentView.hidden = YES;
  [_window displayIfNeeded];
  NSAlert* box = [[NSAlert alloc] init];
  box.messageText = @"Privacy Screen";
  box.informativeText = @"Tabs and pages are hidden. Anyone can reveal this window. Lock your Mac to require authentication.";
  [box addButtonWithTitle:@"Reveal window"];
  [box runModal];
  _window.contentView.hidden = NO;
  [self layout];
}
- (void)route:(NSMenuItem*)item {
  NSString* origin = RouteOrigin(item.representedObject);
  if (_privateMode || !origin) return;
  if (item.tag < 0) [_routes removeObjectForKey:origin];
  else if (item.tag < (NSInteger)Profiles().count && (_routes[origin] || _routes.count < 64))
    _routes[origin] = Profiles()[(NSUInteger)item.tag];
  else { NSBeep(); return; }
  [self persist];
}
- (void)profileRules:(NSMenu*)menu {
  if (_privateMode) return;
  NSURLComponents* u = [NSURLComponents componentsWithString:_current.url ?: @""];
  NSString* origin = SafeSource(_current.url) && !u.port
      ? RouteOrigin([@"https://" stringByAppendingString:u.host]) : nil;
  NSMenu* rules = [[NSMenu alloc] init];
  [self add:menu title:@"Site profile rules" icon:@"arrow.triangle.branch" click:nullptr key:@""].submenu = rules;
  if (origin) {
    [self add:rules title:origin icon:@"" click:nullptr key:@""];
    NSInteger i = 0;
    for (NSString* name in Profiles()) {
      if (![name isEqual:_profile]) {
        NSMenuItem* option = [self add:rules title:[@"Suggest " stringByAppendingString:name]
            icon:@"person.crop.circle" click:@selector(route:) key:@""];
        option.representedObject = origin;
        option.tag = i;
        if ([_routes[origin] isEqual:name]) option.state = NSControlStateValueOn;
      }
      ++i;
    }
  } else [self add:rules title:@"Open an HTTPS site to add a rule" icon:@"" click:nullptr key:@""];
  if (_routes.count) [rules addItem:NSMenuItem.separatorItem];
  for (NSString* site in [_routes.allKeys sortedArrayUsingSelector:@selector(compare:)]) {
    NSString* title = [NSString stringWithFormat:@"Remove %@ → %@",site,_routes[site]];
    NSMenuItem* option = [self add:rules title:title icon:@"minus.circle" click:@selector(route:) key:@""];
    option.representedObject = site;
    option.tag = -1;
  }
}
- (void)openProfile:(NSMenuItem*)item {
  NSArray* modes = @[@"default",@"work",@"study",@"private"];
  if (item.tag < 0 || item.tag >= (NSInteger)modes.count) return;
  NSWorkspaceOpenConfiguration* config = [NSWorkspaceOpenConfiguration configuration];
  config.createsNewApplicationInstance = YES;
  config.environment = @{@"REDDY_PROFILE":modes[item.tag]};
  [NSWorkspace.sharedWorkspace openApplicationAtURL:NSBundle.mainBundle.bundleURL
      configuration:config completionHandler:^(NSRunningApplication* app,NSError* error) {
        if (error) dispatch_async(dispatch_get_main_queue(), ^{
          NSAlert* alert = [NSAlert alertWithError:error];
          [alert runModal];
        });
      }];
}
// Split two existing child views. Neither page is reloaded or reparented.
- (void)placePanes {
  BOOL split = !_video && _first && _second && (_current == _first || _current == _second);
  NSRect bounds = _content.bounds;
  // Make the incoming surface visible in its final size before hiding the old one.
  if (!split && _current.view) {
    if (!NSEqualRects(_current.view.frame,bounds)) _current.view.frame = bounds;
    if (_current.view.hidden) _current.view.hidden = NO;
  }
  for (RDTab* t in _tabs) {
    BOOL hide = split ? (t != _first && t != _second) || t.error != 0 : t != _current;
    if (t.view.hidden != hide) t.view.hidden = hide;

  }
  _leftLabel.hidden = _rightLabel.hidden = _divider.hidden = !split;
  if (!split) return;
  _error.hidden = YES;
  _content.hidden = NO;
  CGFloat span = (_stacked ? bounds.size.height : bounds.size.width) - 8;
  CGFloat firstSize = round(span * _fraction);
  NSRect first, second;
  NSDivideRect(bounds,&first,&second,firstSize,_stacked ? NSMaxYEdge : NSMinXEdge);
  NSRect bar, rest;
  NSDivideRect(second,&bar,&rest,8,_stacked ? NSMaxYEdge : NSMinXEdge);
  _divider.frame = [_content convertRect:bar toView:_divider.superview];
  _divider.vertical = !_stacked;
  _divider.layer.backgroundColor = _base.CGColor;
  for (RDTab* tab in @[_first,_second]) {
    RDButton* label = tab == _first ? _leftLabel : _rightLabel;
    NSRect header, page;
    NSDivideRect(tab == _first ? first : rest,&header,&page,30,NSMaxYEdge);
    if (!NSEqualRects(tab.view.frame,page)) tab.view.frame = page;
    label.frame = [_content convertRect:header toView:label.superview];
    label.tag = tab.number;
    NSString* host = [NSURL URLWithString:tab.url ?: @""].host;
    NSString* name = [tab.url isEqual:_home] ? @"New tab" :
        host.length ? host : @"Page";
    if (host.length && ![tab.url hasPrefix:@"https://"]) name = [@"HTTP · " stringByAppendingString:name];
    if (tab.error) name = [@"Unavailable · " stringByAppendingString:name];
    label.title = name;
    label.image = Symbol(tab == _current ? @"checkmark.circle.fill" : @"circle",12);
    label.imagePosition = NSImageLeading;
    label.contentTintColor = tab == _current ? _tint : _quiet;
    label.fill = tab == _current ? _active : _tile;
    [label setAccessibilityLabel:[@"Focus pane · " stringByAppendingString:name]];
    label.toolTip = tab.url;
  }
}
- (void)resizeSplit:(CGFloat)fraction {
  _fraction = MIN(.75, MAX(.25, fraction));
  [self placePanes];
}
- (void)pair:(RDTab*)first with:(RDTab*)second {
  if (!first || !second || first == second || first.closing || second.closing) return;
  _first = first;
  _second = second;
  [self activate:first];
}
- (void)splitWith:(NSMenuItem*)item { [self pair:_current with:[self tab:(int)item.tag]]; }
- (void)endSplit:(id)sender {
  _first = _second = nil;
  [self refresh];
}
- (void)swapPanes:(id)sender {
  RDTab* first = _first;
  _first = _second;
  _second = first;
  [self placePanes];
}
- (void)stack:(id)sender { _stacked = !_stacked; [self placePanes]; }
- (void)balance:(NSMenuItem*)item { [self resizeSplit:_fraction + item.tag / 100.]; }
- (void)otherPane:(id)sender {
  if (_first && _second) [self activate:_current == _first ? _second : _first];
}
- (void)focusedPane:(RDTab*)tab {
  if (!tab || tab == _current || tab.view.hidden || (tab != _first && tab != _second)) return;
  if (_address.currentEditor) [_window makeFirstResponder:nil];
  _current = tab;
  [_popover close];
  [self refresh];
}
- (BOOL)canSavePair {
  return !_privateMode && _first && _second && SafeSource(_first.url) && SafeSource(_second.url);
}
- (void)saveSpace:(id)sender {
  if (![self canSavePair]) return;
  RDTab* first = _first;
  RDTab* second = _second;
  NSString* a = first.url;
  NSString* b = second.url;
  NSAlert* box = [[NSAlert alloc] init];
  box.messageText = @"Save this Space";
  box.informativeText = @"Both full addresses and the split layout will be saved in this profile. Avoid links containing personal tokens.";
  NSTextField* title = [[NSTextField alloc] initWithFrame:NSMakeRect(0,0,280,26)];
  title.stringValue = @"Study";
  box.accessoryView = title;
  [box addButtonWithTitle:@"Save"];
  [box addButtonWithTitle:@"Cancel"];
  [box.window setInitialFirstResponder:title];
  if ([box runModal] != NSAlertFirstButtonReturn || ![self canSavePair] ||
      first != _first || second != _second || ![a isEqual:first.url] || ![b isEqual:second.url]) return;
  NSString* name = [title.stringValue stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
  if (!name.length || name.length > 60 || _spaces.count >= 20) { NSBeep(); return; }
  [_spaces insertObject:@{@"name":name,@"a":a,@"b":b,@"stack":@(_stacked),
      @"fraction":@(_fraction),@"second":@(_current == second)} atIndex:0];
  [self persist];
}
- (RDTab*)resolve:(NSString*)url excluding:(RDTab*)exclude {
  for (RDTab* tab in _tabs) if (tab != exclude && !tab.closing && [tab.url isEqual:url]) return tab;
  return [self tab:OpenStudyPage(String(url))];
}
- (void)openSpace:(NSMenuItem*)item {
  NSDictionary* entry = item.representedObject;
  if (_privateMode || ![_spaces containsObject:entry] || !SafeSource(entry[@"a"]) || !SafeSource(entry[@"b"])) return;
  RDTab* first = [self resolve:entry[@"a"] excluding:nil];
  RDTab* second = [self resolve:entry[@"b"] excluding:first];
  if (!first || !second) { NSBeep(); return; }
  _stacked = [entry[@"stack"] boolValue];
  [self resizeSplit:[entry[@"fraction"] doubleValue]];
  [self pair:first with:second];
  if ([entry[@"second"] boolValue]) [self activate:second];
}
- (void)removeSpace:(NSMenuItem*)item {
  if (_privateMode) return;
  [_spaces removeObjectIdenticalTo:item.representedObject];
  [self persist];
}
- (void)quickNote:(NSString*)quote {
  if (_privateMode || !SafeSource(_current.url)) return;
  NSString* url = _current.url;
  NSAlert* box = [[NSAlert alloc] init];
  box.messageText = @"Quick note";
  box.informativeText = [@"Save locally with the full address of " stringByAppendingString:[NSURL URLWithString:url].host];
  NSScrollView* scroll = [[NSScrollView alloc] initWithFrame:NSMakeRect(0,0,350,145)];
  scroll.hasVerticalScroller = YES;
  NSTextView* editor = [[NSTextView alloc] initWithFrame:scroll.bounds];
  editor.richText = NO;
  editor.font = [NSFont systemFontOfSize:15];
  editor.textContainerInset = NSMakeSize(8,8);
  editor.string = quote ?: @"";
  scroll.documentView = editor;
  box.accessoryView = scroll;
  [box addButtonWithTitle:@"Save"];
  [box addButtonWithTitle:@"Cancel"];
  [box.window setInitialFirstResponder:editor];
  if ([box runModal] != NSAlertFirstButtonReturn || !editor.string.length) return;
  if (editor.string.length > 8000 || _notes.count >= 100) { NSBeep(); return; }
  [_notes insertObject:@{@"url":url,@"text":editor.string} atIndex:0];
  [self persist];
}
- (void)newNote:(id)sender { [self quickNote:nil]; }
- (void)readNote:(NSMenuItem*)item {
  NSDictionary* note = item.representedObject;
  if (_privateMode || ![_notes containsObject:note]) return;
  NSAlert* box = [[NSAlert alloc] init];
  box.messageText = [NSURL URLWithString:note[@"url"]].host ?: @"Note";
  NSScrollView* scroll = [[NSScrollView alloc] initWithFrame:NSMakeRect(0,0,350,190)];
  scroll.hasVerticalScroller = YES;
  NSTextView* text = [[NSTextView alloc] initWithFrame:scroll.bounds];
  text.editable = NO;
  text.font = [NSFont systemFontOfSize:15];
  text.string = [NSString stringWithFormat:@"%@\n\n%@",note[@"text"],note[@"url"]];
  scroll.documentView = text;
  box.accessoryView = scroll;
  for (NSString* name in @[@"Done",@"Open source",@"Copy",@"Delete"]) [box addButtonWithTitle:name];
  NSInteger choice = [box runModal] - NSAlertFirstButtonReturn;
  if (choice == 1 && SafeSource(note[@"url"])) Perform(Action::NewTab,_current.number,String(note[@"url"]));
  if (choice == 2) {
    [NSPasteboard.generalPasteboard clearContents];
    [NSPasteboard.generalPasteboard setString:text.string forType:NSPasteboardTypeString];
  }
  if (choice == 3) { [_notes removeObjectIdenticalTo:note]; [self persist]; }
}
- (void)study:(id)sender {
  NSMenu* menu = [[NSMenu alloc] init];
  NSMenuItem* pair = [self add:menu title:@"Split with tab" icon:@"rectangle.split.2x1" click:nullptr key:@""];
  pair.submenu = [[NSMenu alloc] init];
  for (RDTab* tab in _tabs) if (tab != _current && !tab.closing)
    [self add:pair.submenu title:[self name:tab] icon:@"globe" click:@selector(splitWith:) key:@""].tag = tab.number;
  if (!pair.submenu.numberOfItems)
    [self add:pair.submenu title:@"Open another tab first" icon:@"" click:nullptr key:@""];
  if (_first && _second) {
    [self add:menu title:_stacked ? @"Side by side" : @"Stack vertically" icon:@"rectangle.split.1x2" click:@selector(stack:) key:@""];
    [self add:menu title:@"Swap panes" icon:@"arrow.left.arrow.right" click:@selector(swapPanes:) key:@""];
    [self add:menu title:@"Exit split" icon:@"rectangle" click:@selector(endSplit:) key:@""];
    if ([self canSavePair]) [self add:menu title:@"Save Space…" icon:@"square.and.arrow.down" click:@selector(saveSpace:) key:@""];
  }
  if (!_privateMode) {
    [menu addItem:NSMenuItem.separatorItem];
    if (SafeSource(_current.url)) [self add:menu title:@"Quick note…" icon:@"square.and.pencil" click:@selector(newNote:) key:@""];
    if (_notes.count) {
      NSMenu* notes = [[NSMenu alloc] init];
      [self add:menu title:@"Source notes" icon:@"note.text" click:nullptr key:@""].submenu = notes;
      for (NSDictionary* n in _notes) {
        NSString* name = [n[@"text"] componentsSeparatedByString:@"\n"].firstObject;
        if (name.length > 45) name = [[name substringToIndex:45] stringByAppendingString:@"…"];
        [self add:notes title:name.length ? name : @"Note" icon:@"doc" click:@selector(readNote:) key:@""].representedObject = n;
      }
    }
    for (NSDictionary* entry in _spaces) {
      NSMenu* sub = [[NSMenu alloc] init];
      [self add:menu title:entry[@"name"] icon:@"books.vertical" click:nullptr key:@""].submenu = sub;
      [self add:sub title:@"Open Space" icon:@"arrow.up.right" click:@selector(openSpace:) key:@""].representedObject = entry;
      [self add:sub title:@"Remove" icon:@"trash" click:@selector(removeSpace:) key:@""].representedObject = entry;
    }
  }
  [self show:menu at:_study];
}
- (void)willRemove:(RDTab*)tab {
  if (_first != tab && _second != tab) return;
  RDTab* survivor = _first == tab ? _second : _first;
  _first = _second = nil;
  if (_current == tab && !survivor.closing) [self activate:survivor];
}
- (void)copyCleanLink:(id)sender {
  NSString* original = _current.url;
  if (_privateMode || !SafeSource(original)) return;
  NSString* result = original;
  NSURLComponents* parts = [NSURLComponents componentsWithString:original];
  NSString* query = parts.percentEncodedQuery;
  NSRange mark = [original rangeOfString:@"?"];
  if (query.length && !parts.fragment && mark.location != NSNotFound &&
      ![query containsString:@";"] && ![parts.host.lowercaseString hasSuffix:@"googlevideo.com"] &&
      [parts.path.lowercaseString rangeOfString:@"auth|login|checkout|password|token|account|payment|session"
          options:NSRegularExpressionSearch].location == NSNotFound) {
    NSMutableArray<NSString*>* keep = [NSMutableArray array];
    BOOL safe = YES;
    for (NSString* pair in [query componentsSeparatedByString:@"&"]) {
      NSString* k = [pair componentsSeparatedByString:@"="].firstObject.lowercaseString;
      if ([k rangeOfString:@"%|sig|auth|code|pay|key|secret|token|session|redirect|credential|expires|state|nonce|policy|hash|checkout"
           options:NSRegularExpressionSearch].location != NSNotFound) { safe = NO; break; }
      if (![k hasPrefix:@"utm_"] && ![@[@"fbclid",@"gclid",@"msclkid",@"dclid",@"gbraid",@"wbraid",@"ttclid",@"twclid",@"mc_eid",@"mc_cid"] containsObject:k])
        [keep addObject:pair];
    }
    if (safe && [[original substringFromIndex:mark.location+1] isEqual:query]) {
      result = [original substringToIndex:mark.location];
      if (keep.count) result = [result stringByAppendingFormat:@"?%@",[keep componentsJoinedByString:@"&"]];
    }
  }
  [NSPasteboard.generalPasteboard clearContents];
  [NSPasteboard.generalPasteboard setString:result forType:NSPasteboardTypeString];
}
- (void)externalMail:(id)sender {
  if (_privateMode) return;
  NSURL* safari = [NSWorkspace.sharedWorkspace URLForApplicationWithBundleIdentifier:@"com.apple.Safari"];
  if (!safari) { NSBeep(); return; }
  NSURL* mail = [NSURL URLWithString:@"https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fmail.google.com%2F"];
  [NSWorkspace.sharedWorkspace openURLs:@[mail] withApplicationAtURL:safari
      configuration:[NSWorkspaceOpenConfiguration configuration] completionHandler:nil];
}
- (void)accounts:(id)sender {
  [self hideHover];
  [_popover close];
  NSMenu* menu = [[NSMenu alloc] init];
  if (!_privateMode) {
    for (NSArray<NSString*>* row in @[
      @[@"Choose Gmail account…",@"person.2",@"https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fmail.google.com%2F"],
      @[@"Sign in or add account…",@"person.badge.plus",@"https://accounts.google.com/AddSession?continue=https%3A%2F%2Fmail.google.com%2F"],
      @[@"Gmail",@"envelope",@"https://mail.google.com/"],
      @[@"Choose Drive account…",@"folder",@"https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fdrive.google.com%2F"],
      @[@"Classroom",@"graduationcap",@"https://classroom.google.com/"],
      @[@"Meet",@"video",@"https://meet.google.com/"]]) {
      [self add:menu title:row[0] icon:row[1] click:@selector(openSaved:) key:@""].representedObject = row[2];
    }
    [self add:menu title:@"Open Gmail in Safari (separate sign-in)" icon:@"safari" click:@selector(externalMail:) key:@""];
    [menu addItem:NSMenuItem.separatorItem];
  }
  [self add:menu title:@"Browser profiles · separate site data" icon:@"" click:nullptr key:@""];
  NSInteger index = 0;
  for (NSString* name in @[@"Personal",@"Work",@"Study",@"Private"]) {
    NSMenuItem* item = [self add:menu title:name icon:@"person.crop.circle" click:@selector(openProfile:) key:@""];
    item.tag = index++;
    if ([name isEqual:_profile]) { item.action = nullptr; item.state = NSControlStateValueOn; }
  }
  [self show:menu at:_accounts];
}
- (void)toggleIslands:(id)sender {
  _islands = !_islands;
  [self persist];
}
- (void)quickActions:(id)sender {
  if (!_current || _current.closing) return;
  [_popover close];
  NSMenu* menu = [[NSMenu alloc] initWithTitle:@"Quick Actions"];
  [self add:menu title:@"Search tabs" icon:@"square.on.square" click:@selector(overview:) key:@""];
  [self add:menu title:@"Find in page" icon:@"magnifyingglass" click:@selector(find:) key:@""];
  [self command:menu title:@"Reading layout" icon:@"text.alignleft" action:Action::Read key:@""].representedObject = @"read";
  [self command:menu title:@"Picture in Picture" icon:@"pip" action:Action::Media key:@""].representedObject = @"pip";
  [self add:menu title:@"Site protection" icon:@"shield" click:@selector(shield:) key:@""];
  if (!_privateMode) {
    [menu addItem:NSMenuItem.separatorItem];
    if (SafeSource(_current.url))
      [self add:menu title:@"Copy clean link" icon:@"link" click:@selector(copyCleanLink:) key:@""];
    [self add:menu title:@"Tab Islands" icon:@"square.grid.2x2" click:@selector(toggleIslands:) key:@""].state =
        _islands ? NSControlStateValueOn : NSControlStateValueOff;
    [self add:menu title:@"Downloads" icon:@"arrow.down.circle" click:@selector(downloads:) key:@""];
    [self add:menu title:@"Study and split view" icon:@"rectangle.split.2x1" click:@selector(study:) key:@""];
    NSMenuItem* recent = [self add:menu title:@"Recently closed" icon:@"clock" click:nullptr key:@""];
    recent.submenu = [[NSMenu alloc] init];
    [self addLinks:_closed.reverseObjectEnumerator.allObjects to:recent.submenu];
  }
  [menu popUpMenuPositioningItem:nil atLocation:NSMakePoint(0,NSMinY(_address.bounds)) inView:_address];
}
- (void)menu:(id)sender {
  NSMenu* menu = [[NSMenu alloc] init];
  [self add:menu title:[@"Reddy  ·  " stringByAppendingString:_profile] icon:@"" click:nullptr key:@""];
  [self add:menu title:@"New tab" icon:@"plus" click:@selector(newTab:) key:@"t"];
  NSMenuItem* profiles = [self add:menu title:@"Open profile" icon:@"person.crop.circle" click:nullptr key:@""];
  profiles.submenu = [[NSMenu alloc] init];
  NSInteger index = 0;
  for (NSString* name in @[@"Personal",@"Work",@"Study",@"Private"]) {
    NSMenuItem* item = [self add:profiles.submenu title:name icon:@"" click:@selector(openProfile:) key:@""];
    item.tag = index++;
    if ([name isEqual:_profile]) { item.action = nullptr; item.state = NSControlStateValueOn; }
  }
  [self profileRules:menu];
  if (!_privateMode && [NSWorkspace.sharedWorkspace URLForApplicationWithBundleIdentifier:@"com.apple.Passwords"])
    [self add:menu title:@"Open Apple Passwords" icon:@"key" click:@selector(passwords:) key:@""];

  [self add:menu title:@"Privacy Screen" icon:@"eye.slash" click:@selector(cover:) key:@"K"];
  [self add:menu title:@"Reopen closed tab" icon:@"arrow.uturn.backward" click:@selector(reopen:) key:@"T"];
  [self add:menu title:@"Floating tab list" icon:@"list.bullet" click:@selector(overview:) key:@""];
  [self add:menu title:_vertical ? @"Use horizontal tabs" : @"Show sidebar" icon:@"sidebar.left"
         click:@selector(toggle:) key:@""];
  [menu addItem:NSMenuItem.separatorItem];
  [self add:menu title:@"Bookmarks and history" icon:@"book" click:@selector(library:) key:@""];
  [self add:menu title:@"Downloads" icon:@"arrow.down.circle" click:@selector(downloads:) key:@""];
  [self add:menu title:@"Find on page" icon:@"magnifyingglass" click:@selector(find:) key:@"f"];
  [self command:menu title:@"Print…" icon:@"printer" action:Action::Print key:@"p"];
  [menu addItem:NSMenuItem.separatorItem];
  NSMenuItem* engine = [self add:menu title:@"Address bar search" icon:@"globe" click:nullptr key:@""];
  engine.submenu = [[NSMenu alloc] init];
  for (NSString* name in Engines()) {
    NSMenuItem* item = [self add:engine.submenu title:name icon:@"" click:@selector(changeEngine:) key:@""];
    item.tag = [Engines() indexOfObject:name];
    item.state = item.tag == _engine ? NSControlStateValueOn : NSControlStateValueOff;
  }
  if (!_privateMode) {
    NSMenuItem* live = [self add:menu title:@"Google suggestions" icon:@"magnifyingglass" click:@selector(toggleOnline:) key:@""];
    live.state = _online ? NSControlStateValueOn : NSControlStateValueOff;
  }
  [self add:menu title:@"About Reddy" icon:@"info.circle" click:@selector(about:) key:@""];
  [self show:menu at:_more];
}
- (void)about:(id)sender {
  [NSApp orderFrontStandardAboutPanelWithOptions:@{NSAboutPanelOptionApplicationName:@"Reddy",
      NSAboutPanelOptionApplicationVersion:@"1.0.0",NSAboutPanelOptionVersion:@"62",
      @"Copyright":@"Stable · Created by Gowtham Sree Charan Reddy\nUse sample data only. Avoid sensitive browsing."}];
}
- (void)installMenu {
  NSMenu* main = [[NSMenu alloc] init];
  NSMenu* app = [[NSMenu alloc] initWithTitle:@"Reddy"];
  NSMenu* file = [[NSMenu alloc] initWithTitle:@"File"];
  NSMenu* edit = [[NSMenu alloc] initWithTitle:@"Edit"];
  NSMenu* view = [[NSMenu alloc] initWithTitle:@"View"];
  NSMenu* tabs = [[NSMenu alloc] initWithTitle:@"Tabs"];
  NSMenu* window = [[NSMenu alloc] initWithTitle:@"Window"];
  for (NSMenu* sub in @[app,file,edit,view,tabs,window])
    [main addItemWithTitle:sub.title action:nullptr keyEquivalent:@""].submenu = sub;
  [self add:app title:@"About Reddy" icon:@"" click:@selector(about:) key:@""];
  [app addItem:NSMenuItem.separatorItem];
  [app addItemWithTitle:@"Hide Reddy" action:@selector(hide:) keyEquivalent:@"h"];
  [app addItemWithTitle:@"Quit Reddy" action:@selector(terminate:) keyEquivalent:@"q"];
  [self add:file title:@"New Tab" icon:@"" click:@selector(newTab:) key:@"t"];
  [self add:file title:@"Close Tab" icon:@"" click:@selector(closeTab:) key:@"w"];
  [self add:file title:@"Reopen Closed Tab" icon:@"" click:@selector(reopen:) key:@"T"];
  [self add:file title:@"Bookmark Page" icon:@"" click:@selector(save:) key:@"d"];
  [self command:file title:@"Print…" icon:@"" action:Action::Print key:@"p"];
  [edit addItemWithTitle:@"Undo" action:NSSelectorFromString(@"undo:") keyEquivalent:@"z"];
  [edit addItemWithTitle:@"Redo" action:NSSelectorFromString(@"redo:") keyEquivalent:@"Z"];
  [edit addItem:NSMenuItem.separatorItem];
  [edit addItemWithTitle:@"Cut" action:@selector(cut:) keyEquivalent:@"x"];
  [edit addItemWithTitle:@"Copy" action:@selector(copy:) keyEquivalent:@"c"];
  [edit addItemWithTitle:@"Paste" action:@selector(paste:) keyEquivalent:@"v"];
  [edit addItemWithTitle:@"Select All" action:@selector(selectAll:) keyEquivalent:@"a"];
  if (!_privateMode && [NSWorkspace.sharedWorkspace URLForApplicationWithBundleIdentifier:@"com.apple.Passwords"])
    [self add:edit title:@"Open Apple Passwords" icon:@"key" click:@selector(passwords:) key:@"P"];
  [self add:edit title:@"Find…" icon:@"" click:@selector(find:) key:@"f"];
  [self add:view title:@"Accounts and Profiles" icon:@"" click:@selector(accounts:) key:@"G"];
  [self add:view title:@"Quick Actions" icon:@"" click:@selector(quickActions:) key:@"k"];
  [self add:view title:@"Privacy Screen" icon:@"" click:@selector(cover:) key:@"K"];
  [self add:view title:@"Open Location" icon:@"" click:@selector(focus:) key:@"l"];
  [self add:view title:@"Back" icon:@"" click:@selector(back:) key:@"["];
  [self add:view title:@"Forward" icon:@"" click:@selector(forward:) key:@"]"];
  [self add:view title:@"Reload" icon:@"" click:@selector(reload:) key:@"r"];
  [self command:view title:@"Zoom In" icon:@"" action:Action::ZoomIn key:@"="];
  [self command:view title:@"Zoom Out" icon:@"" action:Action::ZoomOut key:@"-"];
  [self command:view title:@"Actual Size" icon:@"" action:Action::ActualSize key:@"0"];
  [view addItemWithTitle:@"Toggle Full Screen" action:@selector(toggleFullScreen:) keyEquivalent:@"f"]
      .keyEquivalentModifierMask = NSEventModifierFlagCommand | NSEventModifierFlagControl;
  [self add:tabs title:@"Spaces and Split View" icon:@"" click:@selector(study:) key:@"J"];
  [self add:tabs title:@"Focus Other Pane" icon:@"" click:@selector(otherPane:) key:@"Y"];
  [self add:tabs title:@"Shrink First Pane" icon:@"" click:@selector(balance:) key:@"<"].tag = -5;
  [self add:tabs title:@"Grow First Pane" icon:@"" click:@selector(balance:) key:@">"].tag = 5;
  [self add:tabs title:@"Exit Split" icon:@"" click:@selector(endSplit:) key:@"E"];
  [self add:tabs title:@"Switch Tab Layout" icon:@"" click:@selector(toggle:) key:@"S"];
  [self add:tabs title:@"Search Open Tabs" icon:@"" click:@selector(overview:) key:@"A"];
  [self add:tabs title:@"Previous Tab" icon:@"" click:@selector(step:) key:@"{"].tag = -1;
  [self add:tabs title:@"Next Tab" icon:@"" click:@selector(step:) key:@"}"].tag = 1;
  [self add:tabs title:@"Last Active Tab" icon:@"" click:@selector(recent:) key:@"e"];
  for (int i=1; i<=9; ++i) {
    NSString* key = @(i).stringValue;
    [self add:tabs title:i==9 ? @"Last Tab" : [@"Tab " stringByAppendingString:key]
           icon:@"" click:@selector(jump:) key:key].tag = i;
  }
  [window addItemWithTitle:@"Minimize" action:@selector(performMiniaturize:) keyEquivalent:@"m"];
  [window addItemWithTitle:@"Zoom" action:@selector(performZoom:) keyEquivalent:@""];
  NSApp.mainMenu = main;
  NSApp.windowsMenu = window;
}
@end

namespace reddy::mac {
View Content() {
  NSSize size = shell.content.bounds.size;
  return {(__bridge void*)shell.content,static_cast<int>(size.width),static_cast<int>(size.height)};
}
View Start(const std::string& profile, const std::string& start_url) {
  shell = [[RDShell alloc] init];
  shell.profile = Text(profile);
  shell.home = Text(start_url);
  [shell start];
  return Content();
}
void PageFullscreen(int number, bool enabled) {
  [shell page:[shell tab:number] fullscreen:enabled];
}
void Added(int number, void* view) {
  RDTab* tab = [[RDTab alloc] init];
  tab.number = number;
  tab.view = (__bridge NSView*)view;
  tab.view.autoresizingMask = NSViewWidthSizable | NSViewHeightSizable;
  tab.view.frame = shell.content.bounds;
  [shell.tabs addObject:tab];
  [shell activate:tab];
}
bool Select(int number) {
  RDTab* tab = [shell tab:number];
  if (!tab || tab.closing) return false;
  [shell activate:tab];
  return true;
}
void Detach(int number) {
  RDTab* tab = [shell tab:number];
  if (!tab || tab.closing) return;
  PageFullscreen(number,false);
  [shell hideHover];
  tab.closing = YES;
  dispatch_async(dispatch_get_main_queue(), ^{
    if (shell.current == tab) [shell.window makeFirstResponder:nil];
    [tab.view removeFromSuperview];
  });
}
void Removed(int number) {
  RDTab* tab = [shell tab:number];
  if (!tab) return;
  [shell willRemove:tab];
  [shell rememberClosed:tab.url];
  NSUInteger old = [shell.tabs indexOfObject:tab];
  [shell.tabs removeObject:tab];
  if (!shell.tabs.count) {
    [shell cancelOnline];
    shell.current = nil;
    [shell.window orderOut:nil];
  } else if (shell.current == tab) {
    [shell activate:shell.tabs[MIN(old,shell.tabs.count-1)]];
  } else {
    [shell refresh];
  }
}
void Address(int number, const std::string& url) {
  RDTab* tab = [shell tab:number];
  if (!tab) return;
  [shell cancelHoverForTab:number];
  tab.url = Text(url);
  tab.title = nil;
  tab.error = 0;
  if (tab == shell.current && [shell.window.firstResponder isKindOfClass:NSTextView.class])
    [shell.window makeFirstResponder:nil];
  [shell record:tab.url];
  [shell refresh];
}
void Focused(int number) { [shell focusedPane:[shell tab:number]]; }
void Quote(int number, const std::string& source, const std::string& quote) {
  if (number == shell.current.number && [shell.current.url isEqual:Text(source)])
    [shell quickNote:Text(quote)];
}
void Title(int number, const std::string& title) {
  RDTab* tab = [shell tab:number];
  if (!tab) return;
  NSString* value = Text(title);
  if ([tab.title isEqualToString:value]) return;
  tab.title = value;
  [shell themeFrom:tab];
  [shell refresh];
}
void Failure(int number, int code) {
  [shell tab:number].error = code;
  [shell refresh];
}
void Loading(int number, bool busy, bool back, bool forward) {
  RDTab* tab = [shell tab:number];
  if (!tab || (tab.busy == busy && tab.back == back && tab.forward == forward &&
      !(busy && tab.error))) return;
  if (busy) [shell hideHover];
  tab.busy = busy;
  tab.back = back;
  tab.forward = forward;
  if (busy) tab.error = 0;
  [shell refresh];
}
void DeliverHover(int id, uint64_t ticket, const unsigned char* jpeg, std::size_t length) {
  NSImage* image = [[NSImage alloc] initWithData:[NSData dataWithBytes:jpeg length:length]];
  [shell thumbnail:image number:id ticket:ticket];
}
void AskMedia(int id, const std::string& origin, bool camera, bool mic,
              std::function<void(bool)> reply) {
  NSWindow* parent = shell.window;
  if (!parent.isKeyWindow || parent.attachedSheet || !shell.current ||
      shell.current.number != id || (!camera && !mic)) {
    reply(false);
    return;
  }
  NSAlert* alert = [[NSAlert alloc] init];
  NSString* devices = camera && mic ? @"camera and microphone" : (camera ? @"camera" : @"microphone");
  alert.messageText = [NSString stringWithFormat:@"Allow %@ access?",devices];
  alert.informativeText = [NSString stringWithFormat:
      @"%@ requests access for this call. Close the tab to stop access. macOS may also ask for permission.",Text(origin)];
  [alert addButtonWithTitle:@"Block"];
  [alert addButtonWithTitle:@"Allow"];
  [alert beginSheetModalForWindow:parent completionHandler:^(NSModalResponse result) {
    reply(result == NSAlertSecondButtonReturn && shell.current && shell.current.number == id && NSApp.active);
  }];
}
void ChooseDestination(const std::string& name, const std::string& origin,
                       std::function<void(std::string)> accept) {
  NSWindow* parent = shell.window;
  if (!parent) return;
  NSSavePanel* panel = [NSSavePanel savePanel];
  panel.title = @"Save As";
  panel.message = origin.empty() ? @"Save this download?" :
      [@"Download from " stringByAppendingString:Text(origin)];
  if (RiskyName(name)) {
    panel.message = [panel.message stringByAppendingString:
      @" · Potentially dangerous file. Only save this if you trust the source."];
  }
  panel.nameFieldStringValue = DownloadName(Text(name));
  panel.extensionHidden = NO;
  panel.canCreateDirectories = YES;
  panel.directoryURL = [NSFileManager.defaultManager URLsForDirectory:NSDownloadsDirectory
                                                   inDomains:NSUserDomainMask].firstObject;
  [panel beginSheetModalForWindow:parent completionHandler:^(NSModalResponse response) {
    if (response == NSModalResponseOK && panel.URL.isFileURL) accept(String(panel.URL.path));
  }];
}
void CopyText(const std::string& value) {
  if (value.empty()) return;
  NSPasteboard* board = NSPasteboard.generalPasteboard;
  [board clearContents];
  [board setString:Text(value) forType:NSPasteboardTypeString];
}
void ImageResult(int number, const std::string& page, const unsigned char* bytes, std::size_t size, bool save) {
  if (shell.current.number != number || ![shell.current.url isEqual:Text(page)]) return;
  NSData* data = size ? [NSData dataWithBytes:bytes length:size] : nil;
  if (!data || (!save && !CopyPicture(NSPasteboard.generalPasteboard,data))) {
    NSAlert* alert = [[NSAlert alloc] init];
    alert.messageText = @"Image unavailable";
    alert.informativeText = @"Try Save Image As or open the image on its original site.";
    [alert beginSheetModalForWindow:shell.window completionHandler:nil];
    return;
  }
  if (!save) return;
  ChooseDestination("Image.png","",[data](std::string path) {
    NSError* error = nil;
    if (path.empty()) return;
    if ([data writeToFile:Text(path) options:NSDataWritingAtomic error:&error]) {
      static uint32_t imageID = 0xffffffffu;
      const int64_t size = static_cast<int64_t>(data.length);
      Download({imageID--,"",path,size,size,0,false,false,true,false});
    } else if (error) [NSApp presentError:error];
  });
}
void Download(const Transfer& transfer) { [shell transfer:transfer]; }
}  // namespace reddy::mac
