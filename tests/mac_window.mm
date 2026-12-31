// AppKit integration fixture with local stand-in native views. No CEF runtime,
// profile on disk, login, external pages, UI scripting or screen capture.
#import "../browser/desktop/mac_window.mm"
#include <cassert>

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
    std::string start = "file:///Example/ReddyStart.html#private";
    Start("Private",start);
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
    [shell closeTab:nil];
    assert(asked_to_close==1);
    Detach(1);
    [NSRunLoop.currentRunLoop runUntilDate:[NSDate dateWithTimeIntervalSinceNow:.12]];
    Removed(1);
    assert(shell.tabs.count==11 && shell.current.number==2 && !Select(1));
    assert(![[shell valueForKey:@"closed"] count]);
    assert(shell.content.subviews.count==11 && shell.window.visible);
    puts("Mac window fixture passed with 12 tabs and 20 switches");
  }
}
