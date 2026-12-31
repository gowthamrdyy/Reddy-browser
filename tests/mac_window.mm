// AppKit integration fixture with local stand-in native views. No CEF runtime,
// profile on disk, login, external pages, UI scripting or screen capture.
#import "../browser/desktop/mac_window.mm"
#include <cassert>
#include <cstdio>
#include <cstdlib>

// The fixture owns the main thread. Pump AppKit until the actual condition
// holds. A deadline is only a failure bound, never a signal to simulate CEF.
static void WaitFor(const char* phase, bool (^ready)()) {
  const auto deadline = NSProcessInfo.processInfo.systemUptime + 5.0;
  while (!ready()) {
    if (NSProcessInfo.processInfo.systemUptime >= deadline) {
      std::fprintf(stderr, "%s timed out: tabs=%lu childViews=%lu selected=%d visible=%d\n",
          phase, (unsigned long)shell.tabs.count, (unsigned long)shell.content.subviews.count,
          shell.current.number, (int)shell.window.visible);
      std::abort();
    }
    @autoreleasepool {
      NSEvent* event = [NSApp nextEventMatchingMask:NSEventMaskAny
          untilDate:[NSDate dateWithTimeIntervalSinceNow:0.01]
          inMode:NSDefaultRunLoopMode dequeue:YES];
      if (event) [NSApp sendEvent:event];
      [NSApp updateWindows];
    }
  }
}

namespace reddy::mac {
int OpenStudyPage(const std::string& url) {
  static int next = 100;
  NSView* child = [[NSView alloc] initWithFrame:shell.content.bounds];
  [shell.content addSubview:child];
  Added(next,(__bridge void*)child);
  Address(next,url);
  return next++;
}
static int selected = -1;
static int requested_media = -1;
static int asked_to_close = -1;
void Perform(Action action, int number, const std::string&) {
  if (action == Action::SaveMedia) requested_media = number;
  if (action == Action::Select) selected = number;
  if (action == Action::Close) asked_to_close = number;
}
Shield Inspect(int) { return {}; }
void RequestHover(int, uint64_t) {}
void ChangeDownload(uint32_t, DownloadAction) {}
}

int main(int argc, char** argv) {
  @autoreleasepool {
    assert([Destination(@"example.org",0) isEqual:@"https://example.org"]);
    assert([Destination(@"a & b",1) isEqual:@"https://www.google.com/search?q=a%20%26%20b"]);
    assert(!Destination(@"javascript:alert(1)",0));
    assert(!Destination(@"https://bank.example@other.example",1));
    assert(!Destination(@"file:///tmp/test",0));
    assert(!Destination(@"data:text/html,hello",0));
    assert([RouteOrigin(@"https://Campus.Example/") isEqual:@"https://campus.example"]);
    for (NSString* value in @[@"https://a@example.org",@"https://example.org/?code=12",
          @"https://example.org#token",@"https://example.org/login",@"http://example.org",
          @"https://example.org:443",@"https://localhost",@"https://127.0.0.1"])
      assert(!RouteOrigin(value));
    assert([DownloadName(@"../../Lecture 1.pdf") isEqual:@"Lecture 1.pdf"]);
    assert([DownloadName(@".hidden") isEqual:@"Download"]);
    assert([DownloadName(@"a:b.png") isEqual:@"a_b.png"]);
    puts("Mac address and profile route parsers passed");
    if (argc < 2) return 0;
    [NSApplication sharedApplication];
    [NSApp setActivationPolicy:NSApplicationActivationPolicyAccessory];
    [NSApp finishLaunching];
    std::string start = "file:///Example/ReddyStart.html#private";
    // Never replace the user's general clipboard during fixture runs.
    NSPasteboard* board = [NSPasteboard pasteboardWithUniqueName];
    NSBitmapImageRep* pixel = [[NSBitmapImageRep alloc] initWithBitmapDataPlanes:nullptr
        pixelsWide:1 pixelsHigh:1 bitsPerSample:8 samplesPerPixel:4 hasAlpha:YES
        isPlanar:NO colorSpaceName:NSDeviceRGBColorSpace bytesPerRow:4 bitsPerPixel:32];
    [pixel setColor:NSColor.redColor atX:0 y:0];
    NSData* png = [pixel representationUsingType:NSBitmapImageFileTypePNG properties:@{}];
    assert(CopyPicture(board,png));
    assert([board canReadObjectForClasses:@[NSImage.class] options:@{}]);
    assert(!CopyPicture(board,[NSData data]));
    assert([board canReadObjectForClasses:@[NSImage.class] options:@{}]);
    [board releaseGlobally];
    Start("Private",start);
    WaitFor("initial window", ^bool { return shell.window.visible; });
    assert(NSApp.mainMenu.numberOfItems >= 5);
    for (int n=1; n<=12; ++n) {
      NSView* child = [[NSView alloc] initWithFrame:shell.content.bounds];
      [shell.content addSubview:child];
      Added(n,(__bridge void*)child);
      Address(n,n==1 ? start : "https://example.org/"+std::to_string(n));
      Title(n,"Example "+std::to_string(n));
      NSButton* plus = [shell valueForKey:@"add"];
      NSScrollView* strip = [shell valueForKey:@"scroll"];
      if (n == 1) assert(NSMinX(plus.frame) == NSMinX(strip.frame) + 198 + 8);
      assert(NSMinX(plus.frame) <= NSMaxX(strip.frame) + 8);
      assert(NSMaxX(plus.frame) <= plus.superview.bounds.size.width);
      if (n == 12) assert(NSMinX(plus.frame) == NSMaxX(strip.frame) + 8);
    }
    NSDictionary* stableRows = [[shell valueForKey:@"rows"] copy];
    assert(stableRows.count == 12);
    assert(NSMinX(shell.content.frame) == 8);
    NSView* toggle = [shell valueForKey:@"side"];
    NSView* accounts = [shell valueForKey:@"accounts"];
    NSRect toggleBox = [toggle convertRect:toggle.bounds toView:nil];
    NSRect accountBox = [accounts convertRect:accounts.bounds toView:nil];
    for (int i=0; i<20; ++i) {
      int number = 1+(i*7)%12;
      assert(Select(number) && selected==number);
      for (RDTab* tab in shell.tabs) assert(tab.view.hidden == (tab.number!=number));
      if (i==9) {
        [shell toggle:nil];
        assert(NSMinX(shell.content.frame) == 212);
      }
      NSDictionary* currentRows = [shell valueForKey:@"rows"];
      NSView* indicator = [shell valueForKey:@"selectionMark"];
      NSView* selectedRow = [currentRows[@(number)] firstObject];
      NSButton* closeButton = currentRows[@(number)][1];
      assert(!closeButton.hidden && closeButton.tag == number);
      assert(NSWidth(closeButton.frame)>=32 && NSHeight(closeButton.frame)>=32);
      assert(NSContainsRect(selectedRow.frame,closeButton.frame));
      assert(NSEqualRects(toggleBox,[toggle convertRect:toggle.bounds toView:nil]));
      assert(NSEqualRects(accountBox,[accounts convertRect:accounts.bounds toView:nil]));
      NSView* addTab = [shell valueForKey:@"add"];
      assert(!NSIntersectsRect(toggleBox,[addTab convertRect:addTab.bounds toView:nil]));
      assert(!indicator.hidden);
      if (i < 9) assert(NSMidX(indicator.frame) == NSMidX(selectedRow.frame));
      else assert(NSMidY(indicator.frame) == NSMidY(selectedRow.frame));
      for (NSNumber* key in stableRows) assert(currentRows[key] == stableRows[key]);
    }
    Select(1);
    NSTextField* address = [shell valueForKey:@"address"];
    assert(!address.stringValue.length);
    Title(1,"New tab · Light #afdead");
    assert(![shell valueForKey:@"finish"]);
    assert(![[shell valueForKey:@"online"] boolValue]);
    Address(1,"https://example.org/ReddyStart.html");
    assert([address.stringValue isEqual:@"https://example.org/ReddyStart.html"]);
    [shell saveCurrentMedia:nil];
    assert(requested_media == -1);
    [shell save:nil];
    assert(![[shell valueForKey:@"saved"] count] && ![[shell valueForKey:@"history"] count]);
    [shell toggle:nil];
    [shell presentPage:shell.current];
    assert([[shell valueForKey:@"rail"] isHidden] && [shell.window standardWindowButton:NSWindowCloseButton].hidden);
    assert(NSEqualRects(shell.current.view.frame,shell.window.contentView.bounds));
    Select(2);
    assert(![[shell valueForKey:@"rail"] isHidden] && ![shell.window standardWindowButton:NSWindowCloseButton].hidden);
    Select(1);
    [shell toggle:nil];
    [shell pair:[shell tab:1] with:[shell tab:8]];
    assert(![shell tab:1].view.hidden && ![shell tab:8].view.hidden);
    assert(![shell canSavePair]);
    [shell resizeSplit:0.3];
    assert([shell tab:1].view.frame.size.width < [shell tab:8].view.frame.size.width);
    [shell stack:nil];
    assert([shell tab:1].view.frame.size.height < [shell tab:8].view.frame.size.height);
    [shell swapPanes:nil];
    assert([shell tab:1].view.frame.origin.y < [shell tab:8].view.frame.origin.y);
    // Test the actual layout independently of macOS Space animations.
    [shell presentPage:[shell tab:1]];
    [shell refresh];
    assert(NSEqualRects(shell.content.frame,shell.window.contentView.bounds));
    assert(NSEqualRects([shell tab:1].view.frame,shell.content.bounds));
    for (NSString* key in @[@"rail",@"bar",@"leftLabel",@"rightLabel",@"divider"])
      assert([[shell valueForKey:key] isHidden]);
    assert([shell tab:8].view.hidden);
    PageFullscreen(8,false);
    assert([shell tab:8].view.hidden);
    PageFullscreen(1,false);
    assert(![shell tab:8].view.hidden && ![[shell valueForKey:@"bar"] isHidden]);
    assert([shell tab:1].view.frame.origin.y < [shell tab:8].view.frame.origin.y);
    puts("Page fullscreen layout, owner and split restoration passed");
    Focused(8);
    assert(shell.current.number == 8);
    [shell otherPane:nil];
    assert(shell.current.number == 1);
    NSWindow* original = shell.window;
    NSView* closing = shell.current.view;
    assert(closing && closing.superview == shell.content);
    assert(shell.content.subviews.count == 12);
    [shell closeTab:nil];
    assert(asked_to_close==1);
    Detach(1);
    WaitFor("detach first child", ^bool { return closing.superview == nil; });
    assert(shell.content.subviews.count == 11);
    // In production OnBeforeClose follows destruction of the native view.
    closing = nil;
    Removed(1);
    assert(shell.tabs.count==11 && shell.current.number==8 && !Select(1));
    assert(![[shell valueForKey:@"closed"] count]);
    assert(shell.window == original);
    assert(shell.content.subviews.count == 11);
    for (RDTab* tab in shell.tabs) {
      assert(tab.view.superview == shell.content);
      assert(tab.view.hidden == (tab != shell.current));
    }
    WaitFor("window after close", ^bool { return original.visible; });
    [shell toggle:nil];
    assert(![[shell valueForKey:@"vertical"] boolValue]);
    NSButton* firstClose = [shell valueForKey:@"rows"][@2][1];
    NSRect slot = firstClose.frame;
    [shell closeTab:firstClose];
    assert(asked_to_close == 2);
    Detach(2);
    WaitFor("close target", ^bool { return [shell tab:2].view.superview == nil; });
    Removed(2);
    NSButton* nextClose = [shell valueForKey:@"rows"][@3][1];
    assert(NSEqualRects(slot,nextClose.frame));
    [shell releaseTabWidth];
    assert(![shell valueForKey:@"stripMonitor"]);
    [original orderOut:nil];
    auto defaults = NSUserDefaults.standardUserDefaults;
    NSString* profile = NSUUID.UUID.UUIDString;
    NSString* key = [@"Reddy." stringByAppendingString:profile];
    NSDictionary* entry = @{@"name":@"Physics", @"a":@"https://example.org/lesson?t=70",
        @"b":@"https://example.org/paper.pdf#page=9", @"stack":@YES, @"fraction":@0.35, @"second":@YES};
    [defaults setObject:@{@"spaces":@[entry]} forKey:key];
    Start(String(profile),"file:///Example/ReddyStart.html");
    [defaults removeObjectForKey:key];
    NSMenuItem* item = [[NSMenuItem alloc] init];
    item.representedObject = entry;
    [shell openSpace:item];
    assert([shell canSavePair] && shell.current.number == 101);
    [shell saveCurrentMedia:nil];
    assert(requested_media == 101);
    assert([[shell tab:100].url isEqual:entry[@"a"]] && [shell.current.url isEqual:entry[@"b"]]);
    assert([shell tab:100].view.frame.size.height < shell.current.view.frame.size.height);
    [shell openSpace:item];
    assert(shell.tabs.count == 2);
    item.representedObject = @"https://campus.example";
    item.tag = 2;
    [shell route:item];
    assert([[[defaults dictionaryForKey:key][@"siteProfiles"] objectForKey:item.representedObject] isEqual:@"Study"]);
    item.tag = -1;
    [shell route:item];
    assert(![[defaults dictionaryForKey:key][@"siteProfiles"] count]);
    [defaults removeObjectForKey:key];
    puts("Saved Space restored and both views reused");
    Title(101,"New tab · AMOLED #ffeede");
    assert(![shell valueForKey:@"finish"]);
    Address(101,"file:///Example/ReddyStart.html");
    Title(101,"New tab · Light #badxyz");
    assert(![shell valueForKey:@"finish"]);
    Title(101,"New tab · Dark #66ccff");
    assert([[shell valueForKey:@"finish"] isEqual:@"Dark"]);
    assert(![[shell valueForKey:@"online"] boolValue]);
    Download({17,"example.org","/tmp/fixture.pdf",20,100,5,false,true,false,false});
    NSDictionary* downloads = [shell valueForKey:@"transfers"];
    assert([downloads[@17][@"running"] boolValue]);
    Download({17,"example.org","/tmp/fixture.pdf",100,100,0,false,false,true,false});
    assert([downloads[@17][@"complete"] boolValue]);
    [shell persist];
    NSArray* records = [defaults dictionaryForKey:key][@"downloadHistory"];
    assert(records.count == 1 && [records.firstObject[@"name"] isEqual:@"fixture.pdf"]);
    assert(!records.firstObject[@"path"] && records.firstObject[@"date"]);
    Download({18,"example.org","/tmp/active.pdf",1,100,5,false,true,false,false});
    [shell clearDownloads:nil];
    assert(downloads.count == 1 && downloads[@18]);
    assert(![[defaults dictionaryForKey:key][@"downloadHistory"] count]);
    [defaults removeObjectForKey:key];
    puts("Mac window fixture passed with 12 tabs and 20 switches");
  }
}
