#pragma once
#include <string>

namespace reddy {
// Inputs are canonical URLs from Chromium, never filesystem paths.
inline bool SamePageBlob(const std::string& page, const std::string& url) {
  if (page.rfind("https://",0)!=0 || url.rfind("blob:https://",0)!=0) return false;
  const auto origin = page.substr(0,page.find_first_of("/?#",8));
  const auto prefix = "blob:" + origin + "/";
  return origin.size()>8 && origin.find_first_of("@\\")==std::string::npos &&
         url.compare(0,prefix.size(),prefix)==0 && url.size()>prefix.size();
}

inline bool InlinePicture(const std::string& url) {
  if (url.size()>16*1024*1024) return false;
  for (const char* type : {"png","jpeg","gif","webp","avif","bmp"}) {
    const auto prefix = std::string("data:image/")+type+";base64,";
    if (url.compare(0,prefix.size(),prefix)==0 && url.size()>prefix.size()) return true;
  }
  return false;
}
}
