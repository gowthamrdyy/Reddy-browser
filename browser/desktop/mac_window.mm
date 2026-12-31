// The AppKit frame and its actions are outside the renderer. This file can
// also be compiled with the command line SDK and a local test driver.
#import <AppKit/AppKit.h>
#import <QuartzCore/QuartzCore.h>
#include "mac_window.h"
#include "network_status.h"

using namespace reddy::mac;
namespace {
NSString* Text(const std::string& s) {
  return [[NSString alloc] initWithBytes:s.data() length:s.size()
                                encoding:NSUTF8StringEncoding] ?: @"";
}
std::string String(NSString* s) { return s.UTF8String ?: ""; }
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
- (void)mouseEntered:(NSEvent*)event {
  if (self.enabled) self.layer.backgroundColor =
      [NSColor.labelColor colorWithAlphaComponent:.12].CGColor;
}
- (void)mouseExited:(NSEvent*)event { self.layer.backgroundColor = self.fill.CGColor; }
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
@end

static RDShell* shell;

@implementation RDShell {
  NSView *_bar, *_rail, *_location, *_line;
  NSScrollView* _scroll;
  NSView* _suggestions;
  NSArray<NSString*>* _candidates;
  NSInteger _highlight;
  NSMutableDictionary<NSNumber*,NSArray*>* _rows;
  __weak NSScrollView* _matches;
  NSTextField *_address, *_brand, *_section, *_profileName, *_error;
  NSImageView *_logo, *_identity;
  RDButton *_side, *_back, *_forward, *_refresh, *_homeButton, *_bookmark, *_shield,
           *_more, *_add, *_overview, *_library, *_downloads, *_media;
  NSPopover* _popover;
  NSMutableArray<NSString*> *_saved, *_closed, *_history;
  NSMutableDictionary<NSNumber*, NSDictionary*>* _transfers;
  NSColor *_base, *_tint, *_tile, *_ink, *_quiet, *_active;
  BOOL _vertical, _privateMode;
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
  _engine = [settings[@"engine"] integerValue];
  if (_engine < 0 || _engine >= 4) _engine = 0;
  _vertical = ![settings[@"horizontal"] boolValue];
  _saved = [settings[@"saved"] mutableCopy] ?: [NSMutableArray array];
  _spaces = [settings[@"spaces"] mutableCopy] ?: [NSMutableArray array];
  _notes = [settings[@"notes"] mutableCopy] ?: [NSMutableArray array];
  _fraction = .5;
  _closed = [NSMutableArray array];
  _history = [NSMutableArray array];
  _transfers = [NSMutableDictionary dictionary];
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
  _scroll = [[NSScrollView alloc] initWithFrame:NSZeroRect];
  _scroll.drawsBackground = NO;
  _scroll.scrollerStyle = NSScrollerStyleOverlay;
  _scroll.documentView = [[NSView alloc] initWithFrame:NSZeroRect];
  [_rail addSubview:_scroll];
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
    [NSUserDefaults.standardUserDefaults setObject:@{@"saved":_saved, @"engine":@(_engine),
      @"siteProfiles":_routes, @"spaces":_spaces, @"notes":_notes, @"horizontal":@(!_vertical)} forKey:_prefs];
}
- (void)layout {
  const BOOL dark = [[_window.effectiveAppearance bestMatchFromAppearancesWithNames:
      @[NSAppearanceNameAqua,NSAppearanceNameDarkAqua]] isEqual:NSAppearanceNameDarkAqua];
  _base = RGB(dark ? 0x171819 : 0xf2f1ee);
  _ink = RGB(dark ? 0xf4f3ef : 0x272727);
  _quiet = RGB(dark ? 0xa9a9ae : 0x68686f);
  _tile = RGB(dark ? 0x27282b : 0xffffff);
  _tint = RGB(_privateMode ? (dark ? 0xcab6ff : 0x6849be) : (dark ? 0xffbc84 : 0xa24718));
  _active = RGB(dark ? 0x393a3d : 0xffffff);
  _window.backgroundColor = _base;
  _location.layer.backgroundColor = _tile.CGColor;
  _suggestions.hidden = YES;
  _location.layer.borderColor = [_quiet colorWithAlphaComponent:.20].CGColor;
  _location.layer.borderWidth = 1;
  _section.textColor = _quiet;
  _profileName.textColor = _tint;
  _add.fill = [_tint colorWithAlphaComponent:.12];
  _add.contentTintColor = _tint;
  _shield.contentTintColor = _tint;
  for (RDButton* b in @[_side,_back,_forward,_refresh,_homeButton,_more,_bookmark,
                          _overview,_library,_downloads,_media]) b.contentTintColor = _ink;
  CGFloat w = _window.contentView.bounds.size.width, h = _window.contentView.bounds.size.height;
  CGFloat left = _vertical ? 212 : 8, top = _vertical ? 56 : 97;
  _rail.frame = _vertical ? NSMakeRect(0,0,left,h) : NSMakeRect(0,h-44,w,44);
  _bar.frame = NSMakeRect(left,h-top,w-left-8,54);
  _content.frame = NSMakeRect(left,8,w-left-8,h-top-8);
  _bar.hidden = _rail.hidden = _video != nil;
  for (NSWindowButton kind : {NSWindowCloseButton, NSWindowMiniaturizeButton, NSWindowZoomButton})
    [_window standardWindowButton:kind].hidden = _video != nil;
  _content.layer.cornerRadius = _video ? 0 : 13;
  if (_video) _content.frame = _window.contentView.bounds;
  _exitHint.frame = NSMakeRect(round((w-430)/2),h-82,430,26);
  _error.frame = NSMakeRect(left,round(h/2),w-left-8,26);
  _logo.hidden = _brand.hidden = _section.hidden = !_vertical;
  _logo.frame = NSMakeRect(12,h-84,35,35);
  _brand.frame = NSMakeRect(52,h-79,140,26);
  _profileName.frame = _vertical ? NSMakeRect(20,20,100,19) : NSMakeRect(w-238,10,77,20);
  _section.frame = NSMakeRect(20,h-174,120,16);
  _add.frame = _vertical ? NSMakeRect(12,h-138,188,36) : NSMakeRect(w-281,6,32,32);
  _add.title = _vertical ? @"  New tab     ⌘T" : @"";
  _add.imagePosition = _vertical ? NSImageLeading : NSImageOnly;
  _overview.frame = _vertical ? NSMakeRect(168,h-181,30,30) : NSMakeRect(w-48,6,32,32);
  _library.frame = _vertical ? NSMakeRect(125,14,32,32) : NSMakeRect(w-126,6,32,32);
  _downloads.frame = _vertical ? NSMakeRect(164,14,32,32) : NSMakeRect(w-87,6,32,32);
  _scroll.frame = _vertical ? NSMakeRect(8,56,196,h-242) : NSMakeRect(88,2,w-377,40);
  _scroll.hasVerticalScroller = _vertical;
  _scroll.hasHorizontalScroller = !_vertical;
  CGFloat width = _bar.bounds.size.width;
  CGFloat x = 0;
  for (NSButton* b in @[_side,_back,_forward,_refresh,_homeButton]) {
    b.frame = NSMakeRect(x,11,31,32);
    x += 33;
  }
  _location.frame = NSMakeRect(x+6,9,width-x-157,36);
  _identity.frame = NSMakeRect(11,10,16,16);
  _address.frame = NSMakeRect(34,8,_location.bounds.size.width-72,19);
  _bookmark.frame = NSMakeRect(_location.bounds.size.width-33,3,30,30);
  _study.frame = NSMakeRect(width-143,11,32,32);
  _study.contentTintColor = _tint;
  _shield.frame = NSMakeRect(width-107,11,32,32);
  _media.frame = NSMakeRect(width-71,11,32,32);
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
  if (_video && tab != _video) [self leavePage];
  [_popover close];
  [_window makeFirstResponder:nil];
  if (tab != _first && tab != _second) _first = _second = nil;
  _current = tab;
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
  for (NSNumber* key in _rows.allKeys) {
    if ([self tab:key.intValue]) continue;
    NSArray* parts = _rows[key];
    [parts[0] removeFromSuperview];
    [parts[1] removeFromSuperview];
    [_rows removeObjectForKey:key];
  }
  CGFloat unit = _vertical ? 40 : MAX(126,MIN(198,floor(_scroll.bounds.size.width / MAX(_tabs.count,1ul))));
  CGFloat height = _vertical ? MAX(_scroll.bounds.size.height,unit*_tabs.count) : 40;
  list.frame = NSMakeRect(0,0,_vertical ? 196 : MAX(_scroll.bounds.size.width,unit*_tabs.count),height);
  NSUInteger i = 0;
  for (RDTab* item in _tabs) {
    NSString* title = [self name:item];
    NSNumber* key = @(item.number);
    NSArray* parts = _rows[key];
    if (!parts) {
      RDButton* button = [self button:@"globe" name:title parent:list click:@selector(choose:)];
      RDButton* x = [self button:@"xmark" name:@"Close" parent:list click:@selector(closeTab:)];
      button.tag = x.tag = item.number;
      button.image = nil;
      x.image = Symbol(@"xmark",10);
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
    NSRect frame = _vertical ? NSMakeRect(3,height-40*(i+1)+2,190,36) : NSMakeRect(i*unit,3,unit-4,34);
    if (!NSEqualRects(row.frame,frame)) {
      row.frame = frame;
      text.frame = NSMakeRect(34,8,frame.size.width-65,19);
      close.frame = NSMakeRect(NSMaxX(frame)-27,NSMidY(frame)-11,22,22);
    }
    if (![text.stringValue isEqual:title] || !close.toolTip || [close.toolTip isEqual:@"Close"]) {
      text.stringValue = row.toolTip = title;
      [row setAccessibilityLabel:title];
      close.toolTip = [@"Close " stringByAppendingString:title];
      [close setAccessibilityLabel:close.toolTip];
    }
    NSColor* color = item == t ? _active : NSColor.clearColor;
    if (![color isEqual:row.fill] || ![close.contentTintColor isEqual:_quiet]) {
      if (row.fill && !NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceMotion) {
        CABasicAnimation* fade = [CABasicAnimation animationWithKeyPath:@"backgroundColor"];
        fade.fromValue = (__bridge id)row.fill.CGColor;
        fade.toValue = (__bridge id)color.CGColor;
        fade.duration = .14;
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
- (void)toggle:(id)sender { _vertical = !_vertical; [self persist]; [self layout];
  if (!NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceMotion) {
    CABasicAnimation* fade = [CABasicAnimation animationWithKeyPath:@"opacity"];
    fade.fromValue = @0.68;
    fade.toValue = @1;
    fade.duration = .16;
    [_rail.layer addAnimation:fade forKey:@"rail"];
  }
  for (NSView* v in [(NSView*)_scroll.documentView subviews])
    if (v.tag == _current.number) { [v scrollRectToVisible:v.bounds]; break; }
}
- (void)newTab:(id)sender { Perform(Action::NewTab,_current.number); }
- (void)closeTab:(id)sender {
  int number = [sender isKindOfClass:RDButton.class] ? (int)[sender tag] : _current.number;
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
- (void)overview:(id)sender {
  [_popover close];
  _popover = [[NSPopover alloc] init];
  _popover.behavior = NSPopoverBehaviorTransient;
  NSViewController* controller = [[NSViewController alloc] init];
  CGFloat h = MIN(400., 42.*_tabs.count + 75.);
  controller.view = [[NSView alloc] initWithFrame:NSMakeRect(0,0,330,h)];
  NSSearchField* field = [[NSSearchField alloc] initWithFrame:NSMakeRect(14,h-45,302,30)];
  field.placeholderString = @"Search open tabs";
  field.sendsSearchStringImmediately = YES;
  field.target = self;
  field.action = @selector(filterTabs:);
  [controller.view addSubview:field];
  NSScrollView* list = [[NSScrollView alloc] initWithFrame:NSMakeRect(10,10,310,h-68)];
  list.drawsBackground = NO;
  list.hasVerticalScroller = YES;
  list.scrollerStyle = NSScrollerStyleOverlay;
  [controller.view addSubview:list];
  _matches = list;
  _popover.contentViewController = controller;
  [self filterTabs:field];
  [_popover showRelativeToRect:_overview.bounds ofView:_overview preferredEdge:NSRectEdgeMaxX];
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
  if (_popover.shown && NSApp.currentEvent.type == NSEventTypeKeyDown && NSApp.currentEvent.keyCode == 36 && matches.count) {
    [self activate:matches.firstObject];
    return;
  }
  CGFloat height = MAX(list.bounds.size.height,42.*matches.count);
  NSView* doc = [[NSView alloc] initWithFrame:NSMakeRect(0,0,305,height)];
  list.documentView = doc;
  NSInteger i = 0;
  for (RDTab* tab in matches) {
    NSString* name = [self name:tab];
    RDButton* row = [self button:tab == _current ? @"checkmark.circle.fill" : @"globe"
                            name:name parent:doc click:@selector(choose:)];
    row.tag = tab.number;
    row.frame = NSMakeRect(0,height-42*(++i),303,39);
    row.title = [@"   " stringByAppendingString:name];
    row.imagePosition = NSImageLeading;
    row.alignment = NSTextAlignmentLeft;
    [(NSCell*)row.cell setLineBreakMode:NSLineBreakByTruncatingTail];
    if (tab == _current) row.fill = [_tint colorWithAlphaComponent:.16];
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
  Perform(Action::Navigate,_current.number,String(dest));
}
- (void)acceptSuggestion:(NSButton*)sender {
  if ((NSUInteger)sender.tag >= _candidates.count) return;
  _address.stringValue = _candidates[(NSUInteger)sender.tag];
  [self go:sender];
}
- (void)controlTextDidChange:(NSNotification*)note {
  if (note.object != _address) return;
  _suggestions.hidden = YES;
  _highlight = -1;
  NSString* term = _address.stringValue;
  if (_privateMode || !term.length || _video) return;
  NSMutableOrderedSet<NSString*>* matches = [NSMutableOrderedSet orderedSet];
  for (NSString* link in [_saved arrayByAddingObjectsFromArray:_history]) {
    NSURL* u = [NSURL URLWithString:link];
    if (!u.host.length || u.query || u.fragment || u.user || u.password) continue;
    if ([u.host localizedCaseInsensitiveContainsString:term] || [u.path localizedCaseInsensitiveContainsString:term])
      [matches addObject:link];
    if (matches.count == 5) break;
  }
  _candidates = matches.array;
  if (!matches.count) return;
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
    b.title = [@"  " stringByAppendingString:url];
    b.imagePosition = NSImageLeading;
    b.alignment = NSTextAlignmentLeft;
    [(NSCell*)b.cell setLineBreakMode:NSLineBreakByTruncatingTail];
  }
  _suggestions.hidden = NO;
}
- (void)controlTextDidBeginEditing:(NSNotification*)note {
  if (note.object == _address) _location.layer.borderColor = _tint.CGColor;
}
- (void)controlTextDidEndEditing:(NSNotification*)note {
  if (note.object != _address) return;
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
  NSMenuItem* strict = [self command:menu title:@"Strict tracker blocking" icon:@""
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
- (void)transfer:(const Transfer&)t {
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
  _transfers[@(t.id)] = @{@"name":label, @"source":Text(t.origin), @"path":path, @"progress":progress,
      @"running":@(t.running), @"complete":@(t.complete), @"paused":@(t.paused)};
  if (_transfers.count > 24) {
    for (NSNumber* number in [_transfers.allKeys sortedArrayUsingSelector:@selector(compare:)]) {
      if (![_transfers[number][@"running"] boolValue]) { [_transfers removeObjectForKey:number]; break; }
    }
  }
  _downloads.image = Symbol(t.running ? @"arrow.down.circle.fill" : @"arrow.down.circle");
  _downloads.toolTip = [NSString stringWithFormat:@"%@ · %@",label,progress];
}
- (void)manage:(NSMenuItem*)item {
  ChangeDownload([item.representedObject unsignedIntValue],static_cast<DownloadAction>(item.tag));
}
- (void)reveal:(NSMenuItem*)item {
  [NSWorkspace.sharedWorkspace activateFileViewerSelectingURLs:@[[NSURL fileURLWithPath:item.representedObject]]];
}
- (void)downloads:(id)sender {
  NSMenu* menu = [[NSMenu alloc] init];
  if (!_transfers.count) [self add:menu title:@"No downloads this session" icon:@"arrow.down.circle" click:nullptr key:@""];
  for (NSString* group in @[@"In progress",@"Completed",@"Stopped"]) {
    NSMenu* section = [[NSMenu alloc] initWithTitle:group];
    for (NSNumber* key in [[_transfers.allKeys sortedArrayUsingSelector:@selector(compare:)] reverseObjectEnumerator]) {
    NSDictionary* entry = _transfers[key];
    NSString* category = [entry[@"running"] boolValue] ? @"In progress" :
        [entry[@"complete"] boolValue] ? @"Completed" : @"Stopped";
    if (![group isEqual:category]) continue;
    [self add:section title:[NSString stringWithFormat:@"%@ · %@",entry[@"name"],entry[@"source"]]
         icon:@"doc" click:nullptr key:@""];
    [self add:section title:entry[@"progress"] icon:@"" click:nullptr key:@""];
    if ([entry[@"running"] boolValue]) {
      BOOL paused = [entry[@"paused"] boolValue];
      NSMenuItem* item = [self add:section title:paused ? @"Resume" : @"Pause" icon:paused ? @"play" : @"pause"
                             click:@selector(manage:) key:@""];
      item.tag = static_cast<NSInteger>(paused ? DownloadAction::Resume : DownloadAction::Pause);
      item.representedObject = key;
      NSMenuItem* cancel = [self add:section title:@"Cancel" icon:@"xmark" click:@selector(manage:) key:@""];
      cancel.tag = static_cast<NSInteger>(DownloadAction::Cancel);
      cancel.representedObject = key;
    } else if ([entry[@"complete"] boolValue] && [entry[@"path"] length]) {
      [self add:section title:@"Show in Finder" icon:@"folder" click:@selector(reveal:) key:@""].representedObject = entry[@"path"];
    }
  }
    if (section.numberOfItems)
      [self add:menu title:group icon:@"folder" click:nullptr key:@""].submenu = section;
  }
  [self show:menu at:_downloads];
}
- (void)changeEngine:(NSMenuItem*)item { _engine = item.tag; [self persist]; [self refresh]; }
- (void)passwords:(NSMenuItem*)item {
  NSURL* app = [NSWorkspace.sharedWorkspace URLForApplicationWithBundleIdentifier:@"com.apple.Passwords"];
  if (app) [NSWorkspace.sharedWorkspace openApplicationAtURL:app
      configuration:[NSWorkspaceOpenConfiguration configuration] completionHandler:nil];
}
- (void)cover:(id)sender {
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
  for (RDTab* t in _tabs) {
    BOOL hide = split ? (t != _first && t != _second) || t.error != 0 : t != _current;
    if (t.view.hidden != hide) t.view.hidden = hide;
    if (!split && t == _current && !NSEqualRects(t.view.frame,bounds)) t.view.frame = bounds;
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
    tab.view.frame = page;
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
  [self add:menu title:_vertical ? @"Use horizontal tabs" : @"Use vertical tabs" icon:@"sidebar.left"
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
  [self add:menu title:@"About Reddy" icon:@"info.circle" click:@selector(about:) key:@""];
  [self show:menu at:_more];
}
- (void)about:(id)sender {
  [NSApp orderFrontStandardAboutPanelWithOptions:@{NSAboutPanelOptionApplicationName:@"Reddy",
      NSAboutPanelOptionApplicationVersion:@"0.6.0-alpha.10",NSAboutPanelOptionVersion:@"",
      @"Copyright":@"Developer preview · Use sample data only"}];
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
  [self add:edit title:@"Find…" icon:@"" click:@selector(find:) key:@"f"];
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
  [shell tab:number].title = Text(title);
  [shell refresh];
}
void Failure(int number, int code) {
  [shell tab:number].error = code;
  [shell refresh];
}
void Loading(int number, bool busy, bool back, bool forward) {
  RDTab* tab = [shell tab:number];
  tab.busy = busy;
  tab.back = back;
  tab.forward = forward;
  if (busy) tab.error = 0;
  [shell refresh];
}
void Download(const Transfer& transfer) { [shell transfer:transfer]; }
}  // namespace reddy::mac
