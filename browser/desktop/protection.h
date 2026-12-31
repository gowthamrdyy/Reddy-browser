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

  static bool Youtube(const std::string& host) {
    for(const std::string base : {"youtube.com","youtube-nocookie.com"}) {
      if (host==base || (host.size()>base.size() &&
          host.compare(host.size()-base.size()-1,base.size()+1,"."+base)==0)) return true;
    }
    return false;
  }
  bool AdNavigation(const std::string& top, const std::string& target) {
    if (top.empty() || top == target || Match(target) != Category::ad || Paused(top)) return false;
    ++ads;
    return true;
  }

  bool Block(const std::string& top, const std::string& target, bool main_frame,
             const std::string& path = {}) {
    if (main_frame || target.empty()) return false;
    auto category = target==top ? Category::allow : Match(target);
    auto under=[&](const std::string& prefix) {
      return path==prefix || path.rfind(prefix+"/",0)==0;
    };
    if (Youtube(top) && Youtube(target)) {
      if (under("/pagead") || under("/api/stats/ads") || under("/get_midroll_info") ||
          under("/youtubei/v1/player/ad_break")) category=Category::ad;
      if (strict && (under("/api/stats/qoe") || under("/youtubei/v1/log_event")))
        category=Category::tracker;
    }
    if (strict && target!=top && ((target=="www.facebook.com" && under("/tr")) ||
        (target=="www.googletagmanager.com" && under("/gtag/js")) ||
        (target=="connect.facebook.net" && path.size()>=12 &&
         path.compare(path.size()-12,12,"/fbevents.js")==0))) category=Category::tracker;
    if (category == Category::allow || Paused(top)) return false;
    if (category == Category::ad) ++ads;
    else ++trackers;
    return true;
  }

  std::atomic<bool> strict{false};
  std::atomic<unsigned long long> ads{0};
  std::atomic<unsigned long long> trackers{0};

 private:
  const Rules rules_;
  mutable std::mutex lock_;
  std::unordered_set<std::string> exceptions_;
};
}  // namespace reddy
