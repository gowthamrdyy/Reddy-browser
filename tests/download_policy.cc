#include "../browser/desktop/download_source.h"
#include <cassert>
#include <iostream>
int main() {
  for (auto name : {"invoice.PDF.EXE","tool.msi ","helper.pkg","readme.command","song.mp3.bat","a\xe2\x80\xae.txt"})
    assert(reddy::RiskyName(name));
  for (auto name : {"index.pdf","demo.mp4","screenshot.png","setup.exe.txt"})
    assert(!reddy::RiskyName(name));
  assert(reddy::SamePageBlob("https://news.example/a","blob:https://news.example/id"));
  assert(!reddy::SamePageBlob("https://news.example/a","blob:https://news.example.bad/id"));
  assert(!reddy::InlinePicture("data:text/html;base64,AAAA"));
  std::cout << "Download names, cross-origin blobs and inline types passed\n";
}
