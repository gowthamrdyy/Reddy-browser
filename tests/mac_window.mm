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
static int selected = -1;
static int asked_to_close = -1;
void Perform(Action action, int number, const std::string&) {
  if (action == Action::Select) selected = number;
  if (action == Action::Close) asked_to_close = number;
}
Shield Inspect(int) { return {}; }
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
    puts("Mac address parser passed");
    if (argc < 2) return 0;
    [NSApplication sharedApplication];
    [NSApp setActivationPolicy:NSApplicationActivationPolicyAccessory];
    [NSApp finishLaunching];
    std::string start = "file:///Example/ReddyStart.html#private";
    Start("Private",start);
    WaitFor("initial window", ^bool { return shell.window.visible; });
    assert(NSApp.mainMenu.numberOfItems >= 5);
    for (int n=1; n<=12; ++n) {
      NSView* child = [[NSView alloc] initWithFrame:shell.content.bounds];
      [shell.content addSubview:child];
      Added(n,(__bridge void*)child);
      Address(n,n==1 ? start : "https://example.org/"+std::to_string(n));
      Title(n,"Example "+std::to_string(n));
    }
    for (int i=0; i<20; ++i) {
      int number = 1+(i*7)%12;
      assert(Select(number) && selected==number);
      for (RDTab* tab in shell.tabs) assert(tab.view.hidden == (tab.number!=number));
      if (i==9) [shell toggle:nil];
    }
    Select(1);
    NSTextField* address = [shell valueForKey:@"address"];
    assert(!address.stringValue.length);
    Address(1,"https://example.org/ReddyStart.html");
    assert([address.stringValue isEqual:@"https://example.org/ReddyStart.html"]);
    [shell save:nil];
    assert(![[shell valueForKey:@"saved"] count] && ![[shell valueForKey:@"history"] count]);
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
    assert(shell.tabs.count==11 && shell.current.number==2 && !Select(1));
    assert(![[shell valueForKey:@"closed"] count]);
    assert(shell.window == original);
    assert(shell.content.subviews.count == 11);
    for (RDTab* tab in shell.tabs) {
      assert(tab.view.superview == shell.content);
      assert(tab.view.hidden == (tab != shell.current));
    }
    WaitFor("window after close", ^bool { return original.visible; });
    puts("Mac window fixture passed with 12 tabs and 20 switches");
  }
}
