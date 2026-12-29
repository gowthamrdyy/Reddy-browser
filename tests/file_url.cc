#include "../browser/desktop/file_url.h"
#include "../browser/desktop/profile.h"
#include <cassert>
#include <iostream>
int main() {
  using reddy::StartURL;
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
  std::cout << "5 start URL and 7 profile checks passed\n";
}
