#pragma once
#include <algorithm>
#include <vector>

namespace reddy {
// UI-thread only. IDs expire with the native browser, never with its position.
struct SplitPair {
  int left = -1, right = -1;
  bool Assign(const std::vector<int>& open, int id, bool second) {
    if (std::find(open.begin(), open.end(), id) == open.end()) return false;
    int& other = second ? left : right;
    if (other == id) other = -1;
    (second ? right : left) = id;
    return true;
  }
};
struct TabOrder {
  std::vector<int> open;
  std::vector<int> recent;
  void Remove(int id) {
    for (auto list : {&open, &recent})
      list->erase(std::remove(list->begin(), list->end(), id), list->end());
  }
  void Add(int id) {
    Remove(id);
    open.push_back(id);
  }
  void Visit(int id) {
    if (std::find(open.begin(), open.end(), id) == open.end()) return;
    recent.erase(std::remove(recent.begin(), recent.end(), id), recent.end());
    recent.insert(recent.begin(), id);
  }
  int Previous(int current) const {
    for (int id : recent) if (id != current) return id;
    return -1;
  }
};
}
