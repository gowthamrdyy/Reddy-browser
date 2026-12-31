#pragma once
#include <string>

namespace reddy {
// CEF treats an empty URL as "all cookies". Never dispatch an empty or stale target.
inline bool CanClearHost(const std::string& menu_url, const std::string& current_url,
                         const std::string& host) {
  return menu_url == current_url && menu_url.rfind("https://", 0) == 0 &&
         !host.empty() && host.size() <= 253 &&
         host.find_first_not_of("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.-:[]") ==
             std::string::npos;
}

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
    {"IDC_WINDOW_PIN_TAB", "Pin or unpin tab", 0},
    {"IDC_WINDOW_GROUP_TAB", "Group tab", 0},
    {"IDC_CREATE_NEW_TAB_GROUP", "New tab group", 0},
    {"IDC_ADD_NEW_TAB_TO_GROUP", "Add tab to group", 0},
    {"IDC_FOCUS_NEXT_TAB_GROUP", "Next group", 0},
    {"IDC_FOCUS_PREV_TAB_GROUP", "Previous group", 0},
};
inline constexpr TabAction library[] = {
    {"IDC_SHOW_HISTORY", "History", 0},
    {"IDC_SHOW_DOWNLOADS", "Downloads", 0},
    {"IDC_SHOW_BOOKMARK_MANAGER", "Manage bookmarks and folders", 0},
    {"IDC_BOOKMARK_THIS_TAB", "Bookmark this tab", 0},
    {"IDC_BOOKMARK_ALL_TABS", "Bookmark all tabs", 0},
    {"IDC_SHOW_BOOKMARK_BAR", "Toggle bookmarks bar", 0},
};
inline constexpr int library_count = sizeof(library) / sizeof(library[0]);
inline constexpr TabAction page[] = {
    {"IDC_ZOOM_PLUS", "Zoom in", 0},
    {"IDC_ZOOM_MINUS", "Zoom out", 0},
    {"IDC_ZOOM_NORMAL", "Reset zoom", 0},
    {"IDC_FIND", "Find in page", 0},
    {"IDC_PRINT", "Print", 0},
    {"IDC_FULLSCREEN", "Toggle full screen", 0},
    {"IDC_CLEAR_BROWSING_DATA", "Clear browsing data...", 0},
    {"IDC_SHOW_PASSWORD_MANAGER", "Password manager", 0},
    {"IDC_PERFORMANCE", "Performance and memory settings", 0},
    {"IDC_TASK_MANAGER", "Task manager", 0},
    {"IDC_OPTIONS", "Settings", 0},
};
inline constexpr int action_count = sizeof(actions) / sizeof(actions[0]);

inline constexpr int page_start = action_count + library_count;
inline constexpr int command_count = page_start + sizeof(page) / sizeof(page[0]);

inline int ShortcutIndex(int code, bool alt_only, bool editing) {
  if (!alt_only || editing || !code) return -1;
  for (int i = 0; i < action_count; ++i)
    if (actions[i].key == code) return i;
  return -1;
}

inline const TabAction* ActionAt(int index) {
  if (index < 0 || index >= command_count) return nullptr;
  if (index >= page_start) return &page[index - page_start];
  return index < action_count ? &actions[index] : &library[index - action_count];
}

template <typename Resolve, typename Enabled>
int AvailableCommand(int index, Resolve resolve, Enabled enabled) {
  const TabAction* action = ActionAt(index);
  if (!action) return -1;
  const int id = resolve(action->command);
  return id > 0 && enabled(id) ? id : -1;
}
}  // namespace reddy
