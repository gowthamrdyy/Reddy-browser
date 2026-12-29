// Compiled inside the pinned distribution's cefsimple platform hosts.
// Retain upstream process setup, helpers, sandbox lifetimes and shutdown.
#include "tests/cefsimple/simple_app.h"
#include "tests/cefsimple/simple_handler.h"
#include "tests/cefsimple/file_url.h"
#include "include/cef_browser.h"
#include "include/cef_cookie.h"
#include "include/cef_parser.h"
#include "include/cef_request_context.h"
#include "tests/cefsimple/profile.h"
#include "include/cef_path_util.h"
#include "include/wrapper/cef_helpers.h"

#include "include/cef_id_mappers.h"
#include "include/cef_menu_model.h"
#include "tests/cefsimple/tab_actions.h"

namespace {
constexpr int kTabMenu = MENU_ID_USER_FIRST + 100;

constexpr int kLibrary = kTabMenu + 60;
constexpr int kAudio = kTabMenu + 61;
constexpr int kProfile = kTabMenu + 63;
constexpr int kSite = kTabMenu + 64;
constexpr int kClearHost = kTabMenu + 65;

std::string CookieHost(CefRefPtr<CefBrowser> browser, CefRefPtr<CefContextMenuParams> params) {
  const auto frame = browser->GetMainFrame();
  if (!frame) return {};
  const auto url = params->GetPageUrl();
  CefURLParts parts;
  if (!CefParseURL(url, parts)) return {};
  const std::string host = CefString(&parts.host).ToString();
  if (!reddy::CanClearHost(url.ToString(), frame->GetURL().ToString(), host)) return {};
  return host;
}

constexpr int kPage = kTabMenu + 62;
static_assert(kTabMenu + reddy::command_count < kLibrary);

class TabControls final : public CefContextMenuHandler, public CefKeyboardHandler {
 public:
  void OnBeforeContextMenu(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>,
                           CefRefPtr<CefContextMenuParams> params,
                           CefRefPtr<CefMenuModel> model) override {
    if (params->IsEditable() || (params->GetTypeFlags() & CM_TYPEFLAG_SELECTION) != 0)
      return;
    auto host = browser->GetHost();
    if (model->GetCount()) model->AddSeparator();
    auto context = host->GetRequestContext();
    if (context) {
      const std::string label = std::string("Profile: ") +
          reddy::ProfileLabel(context->GetCachePath().ToString());
      model->AddItem(kProfile, label);
      model->SetEnabled(kProfile, false);
    }
    const auto site = CookieHost(browser, params);
    if (context && !site.empty()) {
      auto controls = model->AddSubMenu(kSite, "Site cookies");
      if (controls) controls->AddItem(kClearHost, "Delete host-only cookies for " + site);
    }
    auto tabs = model->AddSubMenu(kTabMenu, "Tabs");
    if (tabs) {
      tabs->AddItem(kAudio, host->IsAudioMuted() ? "Unmute tab" : "Mute tab");
      tabs->AddSeparator();
    }
    CefRefPtr<CefMenuModel> library, page;
    for (int i = 0; i < reddy::command_count; ++i) {
      if (Command(host, i) < 0) continue;
      auto menu = tabs;
      if (i >= reddy::page_start) {
        if (!page) page = model->AddSubMenu(kPage, "Page and settings");
        menu = page;
      } else if (i >= reddy::action_count) {
        if (!library) library = model->AddSubMenu(kLibrary, "Library");
        menu = library;
      }
      if (!menu) continue;
      const auto& action = *reddy::ActionAt(i);
      const int item = kTabMenu + 1 + i;
      menu->AddItem(item, action.label);
      if (action.key) menu->SetAccelerator(item, action.key, false, false, true);
    }
  }

  bool OnContextMenuCommand(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>,
                            CefRefPtr<CefContextMenuParams> params, int id,
                            cef_event_flags_t) override {
    if (id == kClearHost) {
      auto context = browser->GetHost()->GetRequestContext();
      if (!context || CookieHost(browser, params).empty()) return true;
      auto cookies = context->GetCookieManager(nullptr);
      const auto url = params->GetPageUrl();
      if (cookies && !url.empty()) cookies->DeleteCookies(url, CefString(), nullptr);
      return true;
    }
    if (id == kAudio) {
      auto host = browser->GetHost();
      host->SetAudioMuted(!host->IsAudioMuted());
      return true;
    }
    if (id <= kTabMenu || id > kTabMenu + reddy::command_count)
      return false;
    return Run(browser, id - kTabMenu - 1);
  }

  bool OnPreKeyEvent(CefRefPtr<CefBrowser> browser, const CefKeyEvent& event,
                     CefEventHandle, bool*) override {
    if (event.type != KEYEVENT_RAWKEYDOWN && event.type != KEYEVENT_KEYDOWN)
      return false;
    constexpr unsigned int modifiers = EVENTFLAG_ALT_DOWN | EVENTFLAG_CONTROL_DOWN |
        EVENTFLAG_SHIFT_DOWN | EVENTFLAG_COMMAND_DOWN | EVENTFLAG_ALTGR_DOWN;
    const int index = reddy::ShortcutIndex(event.windows_key_code,
        (event.modifiers & modifiers) == EVENTFLAG_ALT_DOWN,
        event.focus_on_editable_field != 0);
    return index >= 0 && Run(browser, index);
  }

 private:
  static int Command(CefRefPtr<CefBrowserHost> host, int index) {
    return reddy::AvailableCommand(index,
        [](const char* name) { return cef_id_for_command_id_name(name); },
        [host](int id) { return host->CanExecuteChromeCommand(id); });
  }

  static bool Run(CefRefPtr<CefBrowser> browser, int index) {
    auto host = browser->GetHost();
    const int command = Command(host, index);
    if (command < 0) return false;
    host->ExecuteChromeCommand(command, CEF_WOD_CURRENT_TAB);
    return true;
  }

  IMPLEMENT_REFCOUNTING(TabControls);
};

// Leave CEF's lifetime, permission handling, navigation and site identity UI intact.
class ReddyClient final : public SimpleHandler {
 public:
  ReddyClient() : SimpleHandler(false), controls_(new TabControls()) {}
  CefRefPtr<CefContextMenuHandler> GetContextMenuHandler() override {
    return controls_;
  }
  CefRefPtr<CefKeyboardHandler> GetKeyboardHandler() override {
    return controls_;
  }

 private:
  CefRefPtr<TabControls> controls_;
};
}  // namespace

SimpleApp::SimpleApp() = default;

void SimpleApp::OnContextInitialized() {
  CEF_REQUIRE_UI_THREAD();
  CefWindowInfo window;
#if defined(OS_WIN)
  window.SetAsPopup(nullptr, "Reddy");
  constexpr bool mac = false;
#elif defined(OS_MAC)
  constexpr bool mac = true;
#else
#error This desktop build supports macOS and Windows.
#endif
  window.runtime_style = CEF_RUNTIME_STYLE_CHROME;
  CefString directory;
  const std::string url = CefGetPath(PK_DIR_EXE, directory)
      ? reddy::StartURL(directory.ToString(), mac) : "about:blank";
  // Use CEF's real address, certificate and tab controls for this first build.
  CefRefPtr<SimpleHandler> client(new ReddyClient());
  CefBrowserSettings options;
  if (!CefBrowserHost::CreateBrowser(window, client, url, options, nullptr,
                                     nullptr)) {
    CefQuitMessageLoop();
  }
}

CefRefPtr<CefClient> SimpleApp::GetDefaultClient() {
  return SimpleHandler::GetInstance();
}
