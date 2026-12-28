#pragma once
#include <algorithm>
#include <string>

namespace reddy {
// Construct the URL only from a trusted installation path. No user input.
inline std::string StartURL(std::string directory, bool mac) {
  std::replace(directory.begin(), directory.end(), '\\', '/');
  if (mac) {
    const std::string bin = "/Contents/MacOS";
    if (directory.size() < bin.size() ||
        directory.compare(directory.size() - bin.size(), bin.size(), bin) != 0) {
      return "about:blank";
    }
    directory.resize(directory.size() - bin.size());
    directory += "/Contents/Resources";
  } else if (directory.size() < 3 || directory[1] != ':' || directory[2] != '/') {
    return "about:blank";
  }
  std::string result = mac ? "file://" : "file:///";
  constexpr char digits[] = "0123456789ABCDEF";
  for (const unsigned char c : directory) {
    if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') ||
        (c >= '0' && c <= '9') || c == '/' || c == ':' || c == '-' ||
        c == '.' || c == '_' || c == '~') {
      result += c;
    } else {
      result += '%';
      result += digits[c >> 4];
      result += digits[c & 15];
    }
  }
  return result + "/ReddyStart.html";
}
}  // namespace reddy
