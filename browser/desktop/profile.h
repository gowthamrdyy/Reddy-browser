#pragma once
#include <string>

namespace reddy {
// Environment input selects a fixed profile. It never becomes a path component.
inline std::string MacProfile(const std::string& home, const std::string& mode) {
  if (home.empty() || home.front() != '/') return {};
  const auto base = home + "/Library/Application Support/ReddyDev";
  if (mode.empty() || mode == "default") return base;
  if (mode == "work") return base + "-Work";
  return {};
}

inline std::wstring WindowsProfile(const std::wstring& local, const std::wstring& mode) {
  if (local.empty()) return {};
  if (mode.empty() || mode == L"default") return local + L"\\ReddyDev\\User Data";
  if (mode == L"work") return local + L"\\ReddyDev-Work\\User Data";
  return {};
}
}  // namespace reddy
