#include "../browser/desktop/file_url.h"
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
  std::cout << "5 start URL checks passed\n";
}
