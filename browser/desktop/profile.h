#pragma once
#include <string>

namespace reddy {
// Environment input selects a fixed profile. It never becomes a path component.
inline std::string MacProfile(const std::string& home, const std::string& mode) {
  if (home.empty() || home.front() != '/') return {};
  const auto base = home + "/Library/Application Support/ReddyDev";
  if (mode.empty() || mode == "default") return base;
  if (mode == "study") return base + "-Study";
  if (mode == "private") return base + "-Private";
  if (mode == "work") return base + "-Work";
  return {};
}

inline std::wstring WindowsProfile(const std::wstring& local, const std::wstring& mode) {
  if (local.empty()) return {};
  if (mode.empty() || mode == L"default") return local + L"\\ReddyDev\\User Data";
  if (mode == L"study") return local + L"\\ReddyDev-Study\\User Data";
  if (mode == L"private") return local + L"\\ReddyDev-Private\\User Data";
  if (mode == L"work") return local + L"\\ReddyDev-Work\\User Data";
  return {};
}
// Use the actual CEF context, never page-provided text, for the menu label.
inline const char* ProfileLabel(std::string path) {
  if (path.empty()) return "Private (experimental)";
  for (char& ch : path) if (ch == '\\') ch = '/';
  const auto start = path.rfind("/ReddyDev");
  if (start == std::string::npos) return "Browser";
  const auto root = path.substr(start, path.find('/', start + 1) - start);
  if (root == "/ReddyDev-Study") return "Study";
  if (root == "/ReddyDev-Work") return "Work";
  if (root == "/ReddyDev") return "Personal";
  return "Persistent session";
}
}  // namespace reddy
