#pragma once
#include <string>

namespace reddy {
inline bool RiskyName(std::string name) {
  for (auto& c : name) if (c>='A' && c<='Z') c=static_cast<char>(c-'A'+'a');
  if (name.find("\xe2\x80\xae")!=std::string::npos) return true;
  while (!name.empty() && (name.back()==' ' || name.back()=='.')) name.pop_back();
  const auto dot=name.rfind('.');
  if (dot==std::string::npos) return false;
  const auto ext=name.substr(dot);
  for (const char* type : {".app",".pkg",".dmg",".command",".sh",".zsh",".bash",".scpt",
       ".exe",".msi",".bat",".cmd",".ps1",".jar",".scr",".lnk",".js",".vbs",".apk"})
    if (ext==type) return true;
  return false;
}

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
