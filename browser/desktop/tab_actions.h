#pragma once

namespace reddy {
struct TabAction {
  const char* command;
  const char* label;
  int key;
};

// Key codes are the Windows-compatible codes carried by CefKeyEvent on both hosts.
inline constexpr TabAction actions[] = {
    {"IDC_TAB_SEARCH", "Search tabs", 'A'},
    {"IDC_SELECT_PREVIOUS_TAB", "Previous tab", 0xDB},
    {"IDC_SELECT_NEXT_TAB", "Next tab", 0xDD},
    {"IDC_DUPLICATE_TAB", "Duplicate tab", 0},
    {"IDC_RESTORE_TAB", "Reopen closed tab", 0},
    {"IDC_TOGGLE_VERTICAL_TABS", "Toggle vertical tabs", 0},
    {"IDC_TOGGLE_VERTICAL_TABS_COLLAPSE", "Collapse or expand tabs", 0},
    {"IDC_NEW_SPLIT_TAB", "New split view", 0},
};
inline constexpr int action_count = sizeof(actions) / sizeof(actions[0]);

inline int ShortcutIndex(int code, bool alt_only, bool editing) {
  if (!alt_only || editing || !code) return -1;
  for (int i = 0; i < action_count; ++i)
    if (actions[i].key == code) return i;
  return -1;
}

template <typename Resolve, typename Enabled>
int AvailableCommand(int index, Resolve resolve, Enabled enabled) {
  if (index < 0 || index >= action_count) return -1;
  const int id = resolve(actions[index].command);
  return id > 0 && enabled(id) ? id : -1;
}
}  // namespace reddy
