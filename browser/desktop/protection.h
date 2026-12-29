#pragma once
#include <atomic>
#include <mutex>
#include <string>
#include <unordered_map>
#include <unordered_set>

namespace reddy {
enum class Category { allow, ad, tracker };
using Rules = std::unordered_map<std::string, Category>;

// CEF supplies canonical, lower-case ASCII host names, never entire URLs.
inline std::string CanonicalHost(std::string host) {
  if (!host.empty() && host.back() == '.') host.pop_back();
  return host;
}

class Protection {
 public:
  explicit Protection(const Rules& rules) : rules_(rules) {}

  Category Match(std::string host) const {
    while (!host.empty()) {
      const auto rule = rules_.find(host);
      if (rule != rules_.end()) return rule->second;
      const auto dot = host.find('.');
      if (dot == std::string::npos) break;
      host.erase(0, dot + 1);
    }
    return Category::allow;
  }

  bool Paused(const std::string& host) const {
    std::lock_guard<std::mutex> guard(lock_);
    return exceptions_.count(host) != 0;
  }

  void Toggle(const std::string& host) {
    if (host.empty()) return;
    std::lock_guard<std::mutex> guard(lock_);
    if (!exceptions_.erase(host)) exceptions_.insert(host);
  }

  bool Block(const std::string& top, const std::string& target, bool main_frame) {
    if (main_frame || target.empty() || target == top) return false;
    const auto category = Match(target);
    if (category == Category::allow || Paused(top)) return false;
    if (category == Category::ad) ++ads;
    else ++trackers;
    return true;
  }

  std::atomic<unsigned long long> ads{0};
  std::atomic<unsigned long long> trackers{0};

 private:
  const Rules rules_;
  mutable std::mutex lock_;
  std::unordered_set<std::string> exceptions_;
};
}  // namespace reddy
