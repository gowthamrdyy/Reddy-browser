#include "../browser/desktop/download_source.h"
#include "../browser/desktop/tab_order.h"
#include "../browser/desktop/tab_actions.h"
#include "../browser/desktop/file_url.h"
#include "../browser/desktop/profile.h"
#include "../browser/desktop/protection.h"
#include <fstream>
#include <cassert>
#include <iostream>
int main() {
  assert(reddy::RiskyName("holiday.jpg.EXE "));
  assert(reddy::RiskyName("Update.pkg"));
  assert(reddy::RiskyName("start.command"));
  assert(!reddy::RiskyName("my.app.notes.pdf"));
  const std::string page = "https://campus.example:8443/files?x";
  assert(reddy::SamePageBlob(page,"blob:https://campus.example:8443/test-id"));
  for (const auto* unsafe : {"blob:null/a","blob:https://campus.example/id",
       "blob:https://campus.example:8443.evil/id","blob:https://campus.example:8443@evil/id",
       "blob:https://campus.example:8443/","file:///tmp/image.png","data:text/html;base64,WA=="})
    assert(!reddy::SamePageBlob(page,unsafe));
  assert(reddy::InlinePicture("data:image/png;base64,AA=="));
  assert(!reddy::InlinePicture("data:image/svg+xml;base64,AA=="));
  assert(!reddy::InlinePicture("data:text/html;base64,AA=="));
  assert(!reddy::InlinePicture("data:image/jpeg;base64,"));
  assert(!reddy::InlinePicture("https://example.org/data:image/png;base64,AA=="));
  reddy::TabOrder order;
  for (int i=1; i<=12; ++i) order.Add(i);
  reddy::SplitPair draft;
  assert(draft.Assign(order.open,1,false) && draft.Assign(order.open,2,true));
  assert(draft.left==1 && draft.right==2);
  assert(!draft.Assign(order.open,42,false));
  assert(draft.Assign(order.open,1,true) && draft.left==-1 && draft.right==1);
  int previous=-1;
  for (int i=0;i<20;++i) {
    const int current=(5*i)%12+1;
    order.Visit(current);
    order.Visit(current);
    assert(order.Previous(current)==previous);
    previous=current;
  }
  order.Remove(previous);
  order.Visit(previous);
  assert(order.open.size()==11 && order.recent.size()==11);
  using reddy::StartURL;
  assert(reddy::ShortcutIndex('A',true,false) == 0);
  assert(reddy::ShortcutIndex(0xDB,true,false) == 1);
  assert(reddy::ShortcutIndex(0xDD,true,false) == 2);
  assert(reddy::ShortcutIndex('A',true,true) == -1);
  assert(reddy::ShortcutIndex('A',false,false) == -1);
  assert(reddy::ShortcutIndex(0,true,false) == -1);
  const auto resolve = [](const char*) { return 51; };
  const auto enabled = [](int id) { return id == 51; };
  assert(reddy::AvailableCommand(-1,resolve,enabled) == -1);
  assert(reddy::AvailableCommand(reddy::command_count,resolve,enabled) == -1);
  assert(std::string(reddy::ActionAt(reddy::action_count)->command) == "IDC_SHOW_HISTORY");
  assert(std::string(reddy::ActionAt(reddy::action_count+1)->command) == "IDC_SHOW_DOWNLOADS");
  assert(reddy::AvailableCommand(reddy::action_count+2,resolve,enabled) == 51);
  assert(std::string(reddy::ActionAt(reddy::page_start)->command) == "IDC_ZOOM_PLUS");
  assert(std::string(reddy::ActionAt(reddy::command_count-1)->command) == "IDC_OPTIONS");
  assert(reddy::AvailableCommand(reddy::page_start,resolve,[](int){return false;}) == -1);
  const int performance=reddy::command_count-3;
  assert(std::string(reddy::ActionAt(performance)->command)=="IDC_PERFORMANCE");
  assert(std::string(reddy::ActionAt(performance+1)->command)=="IDC_TASK_MANAGER");
  assert(reddy::AvailableCommand(performance,resolve,[](int){return false;})==-1);
  assert(reddy::AvailableCommand(performance+1,resolve,enabled)==51);
  assert(reddy::ActionAt(-1) == nullptr);
  assert(reddy::AvailableCommand(0,resolve,enabled) == 51);
  assert(reddy::AvailableCommand(0,resolve,[](int){ return false; }) == -1);
  assert(reddy::AvailableCommand(0,[](const char*){ return -1; },enabled) == -1);
  assert(StartURL("/Applications/Reddy Browser.app/Contents/MacOS", true) ==
         "file:///Applications/Reddy%20Browser.app/Contents/Resources/ReddyStart.html");
  assert(StartURL(R"(D:\Apps\Reddy #1)", false) ==
         "file:///D:/Apps/Reddy%20%231/ReddyStart.html");
  assert(StartURL("C:/100%/Café", false) ==
         "file:///C:/100%25/Caf%C3%A9/ReddyStart.html");
  assert(StartURL("https://example.org", false) == "about:blank");
  assert(StartURL("/tmp", true) == "about:blank");
  assert(reddy::MacProfile("/Users/test", "") == "/Users/test/Library/Application Support/ReddyDev");
  assert(reddy::MacProfile("/Users/test", "work") == "/Users/test/Library/Application Support/ReddyDev-Work");
  assert(reddy::MacProfile("relative", "work").empty());
  assert(reddy::MacProfile("/Users/test", "../other").empty());
  assert(reddy::WindowsProfile(L"C:\\Local", L"default") == L"C:\\Local\\ReddyDev\\User Data");
  assert(reddy::WindowsProfile(L"C:\\Local", L"work") == L"C:\\Local\\ReddyDev-Work\\User Data");
  assert(reddy::WindowsProfile(L"C:\\Local", L"..\\other").empty());
  assert(reddy::MacProfile("/Users/test", "study") == "/Users/test/Library/Application Support/ReddyDev-Study");
  assert(reddy::MacProfile("/Users/test", "private") == "/Users/test/Library/Application Support/ReddyDev-Private");
  assert(reddy::WindowsProfile(L"C:\\Local", L"study") == L"C:\\Local\\ReddyDev-Study\\User Data");
  assert(reddy::WindowsProfile(L"C:\\Local", L"private") == L"C:\\Local\\ReddyDev-Private\\User Data");
  assert(std::string(reddy::ProfileLabel("")) == "Private");
  assert(std::string(reddy::ProfileLabel("/home/ReddyDev-Private")) == "Persistent session");
  assert(std::string(reddy::ProfileLabel("C:\\Local\\ReddyDev-Study\\User Data")) == "Study");
  assert(std::string(reddy::ProfileLabel("/home/ReddyDev-Work")) == "Work");
  assert(std::string(reddy::ProfileLabel("/Users/ReddyDev-Work/Library/ReddyDev/Default")) == "Personal");
  const std::string url = "https://example.org/a";
  assert(reddy::CanClearHost(url,url,"example.org"));
  assert(!reddy::CanClearHost("","",""));
  assert(!reddy::CanClearHost(url,"https://other.example","example.org"));
  assert(!reddy::CanClearHost(url,url,""));
  assert(!reddy::CanClearHost(url,url,"user@host"));
  assert(!reddy::CanClearHost("file:///a","file:///a","a"));
  std::ifstream source("android/res/raw/protection.txt");
  reddy::Rules rules;
  std::string kind, host;
  while (source >> kind >> host)
    rules[host] = kind == "ad" ? reddy::Category::ad : reddy::Category::tracker;
  assert(rules.size() >= 2000);
  reddy::Protection filter(rules);
  const std::string ad = "ads.doubleclick.net";
  const std::string top = "news.example";
  assert(!filter.Block(top,ad,true));
  assert(!filter.Block(ad,ad,false));
  assert(!filter.Block(top,"fakedoubleclick.net",false));
  assert(!filter.Block(top,"doubleclick.net.example",false));
  assert(filter.Block(top,ad,false));
  assert(filter.Block(top,reddy::CanonicalHost("www.google-analytics.com."),false));
  assert(filter.Block(top,"stats.g.doubleclick.net",false));
  filter.Toggle(top);
  assert(!filter.Block(top,ad,false));
  assert(filter.Block("other.example",ad,false));
  filter.Toggle(top);
  assert(filter.Block(top,ad,false));
  assert(filter.ads.load()==3 && filter.trackers.load()==2);
  assert(filter.AdNavigation(top,"cdn.popcash.net"));
  assert(!filter.AdNavigation(top,"popcash.net.example"));
  assert(!filter.AdNavigation("","popcash.net"));
  filter.Toggle(top);
  assert(!filter.AdNavigation(top,"popcash.net"));
  const std::string yt="m.youtube.com";
  assert(filter.Block(yt,yt,false,"/api/stats/ads"));
  assert(!filter.Block(yt,yt,true,"/api/stats/ads"));
  assert(!filter.Block(yt,yt,false,"/youtubei/v1/player"));
  assert(!filter.Block(yt,"r1.googlevideo.com",false,"/videoplayback"));
  assert(!filter.Block(yt,"notyoutube.com",false,"/pagead/a"));
  assert(!filter.Block(yt,yt,false,"/api/stats/qoe"));
  filter.strict=true;
  assert(filter.Block(yt,yt,false,"/api/stats/qoe"));
  filter.Toggle(yt);
  assert(!filter.Block(yt,yt,false,"/pagead/a"));
  std::cout << "12 protection checks, 24 desktop action, 5 start URL and 16 profile checks passed\n";
}
