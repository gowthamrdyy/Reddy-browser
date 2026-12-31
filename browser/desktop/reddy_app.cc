// Compiled inside the pinned distribution's cefsimple platform hosts.
// Retain upstream process setup, helpers, sandbox lifetimes and shutdown.
#include "tests/cefsimple/simple_app.h"
#include "tests/cefsimple/simple_handler.h"
#include "tests/cefsimple/file_url.h"
#include "include/cef_browser.h"
#include "include/cef_cookie.h"
#include "include/cef_permission_handler.h"
#include "include/cef_parser.h"
#include "include/cef_preference.h"
#include "include/cef_request_context.h"
#include "include/cef_request_handler.h"
#include "include/cef_resource_request_handler.h"
#include "tests/cefsimple/protection.h"
#include "tests/cefsimple/network_status.h"
#include <cstdlib>
#include <set>
#include "tests/cefsimple/tab_panel.h"
#include "tests/cefsimple/profile.h"
#include "include/cef_path_util.h"
#include "include/wrapper/cef_helpers.h"

#include "include/cef_id_mappers.h"
#include "include/cef_menu_model.h"
#include "include/cef_download_handler.h"
#include "tests/cefsimple/download_source.h"
#include "tests/cefsimple/tab_actions.h"
#if defined(OS_MAC)
#include "tests/cefsimple/mac_window.h"
#include "include/cef_image.h"
#include <vector>
#include <map>
namespace reddy::mac {
namespace {
extern std::string home;
void Embed(CefWindowInfo& window, View view);
bool Open(CefRefPtr<CefClient> client, const std::string& url);
}
}
#endif

namespace {
constexpr int kTabMenu = MENU_ID_USER_FIRST + 100;

constexpr int kLibrary = kTabMenu + 60;
constexpr int kAudio = kTabMenu + 61;
constexpr int kProfile = kTabMenu + 63;
constexpr int kSite = kTabMenu + 64;
constexpr int kClearHost = kTabMenu + 65;
constexpr int kSiteRule = kTabMenu + 120;
struct SiteRule { cef_content_setting_types_t type; const char* label; };
constexpr SiteRule site_rules[] = {
  {CEF_CONTENT_SETTING_TYPE_COOKIES, "cookies"},
  {CEF_CONTENT_SETTING_TYPE_IMAGES, "images"},
  {CEF_CONTENT_SETTING_TYPE_NOTIFICATIONS, "notifications"},
  {CEF_CONTENT_SETTING_TYPE_MEDIASTREAM_CAMERA, "camera"},
  {CEF_CONTENT_SETTING_TYPE_MEDIASTREAM_MIC, "microphone"},
};
constexpr int kSiteRuleCount = static_cast<int>(sizeof(site_rules)/sizeof(site_rules[0]));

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

constexpr int kProtection = kTabMenu + 66;
constexpr int kStats = kTabMenu + 67;
constexpr int kToggle = kTabMenu + 68;
constexpr int kNetwork = kTabMenu + 70;
constexpr int kStrict = kTabMenu + 69;
constexpr int kPage = kTabMenu + 62;
static_assert(kTabMenu + reddy::command_count < kLibrary);

#if defined(OS_WIN)
constexpr int kFill = kTabMenu + 76;
constexpr const char* kFillKeys[] = {"credentials_enable_service", "autofill.profile_enabled"};
constexpr const char* kFillLabels[] = {"Offer to save passwords", "Address Autofill"};
#endif
constexpr int kDns = kTabMenu + 71;
constexpr char kMode[] = "dns_over_https.mode";
constexpr char kTemplates[] = "dns_over_https.templates";
constexpr const char* kResolvers[] = {"", "https://cloudflare-dns.com/dns-query",
    "https://dns.google/dns-query", "https://dns.quad9.net/dns-query"};

CefRefPtr<CefPreferenceManager> DnsPreferences() {
  auto prefs = CefPreferenceManager::GetGlobalPreferenceManager();
  if (!prefs || !prefs->HasPreference(kMode) || !prefs->HasPreference(kTemplates) ||
      !prefs->CanSetPreference(kMode) || !prefs->CanSetPreference(kTemplates)) return nullptr;
  return prefs;
}

bool ChooseDns(int index) {
  auto prefs = DnsPreferences();
  if (!prefs || index < 0 || index > 3) return false;
  const auto previous = prefs->GetPreference(kTemplates);
  auto value = CefValue::Create();
  CefString error;
  if (index) value->SetString(kResolvers[index]);
  if (!prefs->SetPreference(kTemplates, index ? value : CefRefPtr<CefValue>(), error)) return false;
  auto mode = CefValue::Create();
  if (index) mode->SetString("secure");
  if (prefs->SetPreference(kMode, index ? mode : CefRefPtr<CefValue>(), error)) return true;
  prefs->SetPreference(kTemplates, previous, error);
  return false;
}

std::string WebHost(const CefString& url) {
  CefURLParts parts;
  if (!CefParseURL(url, parts)) return {};
  const auto scheme = CefString(&parts.scheme).ToString();
  if (scheme != "http" && scheme != "https") return {};
  return reddy::CanonicalHost(CefString(&parts.host).ToString());
}

void ApplyPlayerFilter(CefRefPtr<CefFrame> frame, bool paused) {
  const auto host = WebHost(frame->GetURL());
  if (!reddy::Protection::Youtube(host) ||
      host.find_first_not_of("abcdefghijklmnopqrstuvwxyz0123456789.-") != std::string::npos) return;
  static constexpr char filter[] =
#include "tests/cefsimple/player_filter.inc"
  ;
  frame->ExecuteJavaScript(std::string(filter) + (paused ? "(false,'" : "(true,'") + host + "')",
                           frame->GetURL(), 0);
}

void ApplyGuard(CefRefPtr<CefFrame> frame, const reddy::Protection& guard) {
  if (!frame || !frame->IsMain()) return;
  const auto host = WebHost(frame->GetURL());
  if (host.empty() || host.find_first_not_of("abcdefghijklmnopqrstuvwxyz0123456789.-") != std::string::npos) return;
  static constexpr char script[] =
#include "tests/cefsimple/page_guard.inc"
  ;
  const bool paused = guard.Paused(host);
  frame->ExecuteJavaScript(std::string(script) + "('" + host + "'," +
      (paused ? "false,false)" : guard.strict.load() ? "true,true)" : "true,false)"), frame->GetURL(), 0);
}

void ApplyStyle(CefRefPtr<CefFrame> frame, bool paused) {
  if (!frame || !frame->IsMain() || WebHost(frame->GetURL()).empty()) return;
  ApplyPlayerFilter(frame, paused);
  static constexpr char add[] =
#include "tests/cefsimple/site_style.inc"
  ;
  frame->ExecuteJavaScript(paused ? "document.querySelector('style#reddy-local-filter')?.remove()" : add,
                           frame->GetURL(), 0);
}

class CancelLoad final : public CefResourceRequestHandler {
 public:
  ReturnValue OnBeforeResourceLoad(CefRefPtr<CefBrowser>, CefRefPtr<CefFrame>,
                                   CefRefPtr<CefRequest>, CefRefPtr<CefCallback>) override {
    return RV_CANCEL;
  }
 private:
  IMPLEMENT_REFCOUNTING(CancelLoad);
};

#if defined(OS_MAC)
#include "tests/cefsimple/mac_downloads.h"
constexpr int kCopyPicture = kTabMenu + 101;
constexpr int kPictureAddress = kTabMenu + 102;
constexpr int kSavePicture = kTabMenu + 103;
constexpr int kLinkAddress = kTabMenu + 104;
constexpr int kSaveLink = kTabMenu + 105;
constexpr int kCopySelection = kTabMenu + 106;
#endif

class FilterHandler final : public CefRequestHandler {
 public:
  static reddy::Rules LoadRules() {
    static constexpr struct { const char* host; reddy::Category kind; } entries[] = {
#include "tests/cefsimple/protection.inc"
    };
    reddy::Rules rules;
    rules.reserve(sizeof(entries) / sizeof(entries[0]));
    for (const auto& entry : entries) rules.emplace(entry.host, entry.kind);
    return rules;
  }
  FilterHandler() : protection(LoadRules()) {}

  bool OnBeforeBrowse(CefRefPtr<CefBrowser>, CefRefPtr<CefFrame> frame,
                      CefRefPtr<CefRequest> request, bool, bool redirect) override {
    if (!frame || !frame->IsMain()) return false;
    const auto top = WebHost(frame->GetURL());
    const auto target = WebHost(request->GetURL());
    if (target.empty()) return false;
    if (protection.strict.load() && request->GetURL().ToString().rfind("http://",0)==0 &&
        !protection.Paused(top) && !protection.Paused(target)) return true;
    if (!redirect && (request->GetTransitionType() & TT_SOURCE_MASK) == TT_EXPLICIT) return false;
    return protection.AdNavigation(top, target);
  }

  CefRefPtr<CefResourceRequestHandler> GetResourceRequestHandler(
      CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>, CefRefPtr<CefRequest> request,
      bool, bool download, const CefString&, bool&) override {
    if (download || !browser || request->GetResourceType() == RT_MAIN_FRAME) return nullptr;
    const auto top = browser->GetMainFrame();
    if (!top) return nullptr;
    CefURLParts parts;
    if (!CefParseURL(request->GetURL(),parts)) return nullptr;
    const std::string scheme = CefString(&parts.scheme).ToString();
    if (scheme != "http" && scheme != "https") return nullptr;
    const auto target = reddy::CanonicalHost(CefString(&parts.host).ToString());
    if (scheme == "http" && top->GetURL().ToString().rfind("https://",0)==0 &&
        protection.strict.load() && !protection.Paused(WebHost(top->GetURL()))) return new CancelLoad();
    if (!protection.Block(WebHost(top->GetURL()), target, false,
                          CefString(&parts.path).ToString()))
      return nullptr;
    return new CancelLoad();
  }

#if defined(OS_MAC)
  bool OnOpenURLFromTab(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>,
                        const CefString& url, WindowOpenDisposition, bool user_gesture) override {
    auto main = browser->GetMainFrame();
    if (main && user_gesture && !WebHost(url).empty() &&
        !protection.AdNavigation(WebHost(main->GetURL()), WebHost(url)))
      reddy::mac::Open(SimpleHandler::GetInstance(), url.ToString());
    return true;
  }
#endif
  reddy::Protection protection;
 private:
  IMPLEMENT_REFCOUNTING(FilterHandler);
};

constexpr int kGrid = kTabMenu + 80;
constexpr int kRail = kGrid + 1;
constexpr int kRecent = kGrid + 2;
constexpr int kPower = kGrid + 3;
class TabControls final : public CefContextMenuHandler, public CefKeyboardHandler, public CefFocusHandler {
  bool dns_failed_ = false;
 public:
  explicit TabControls(CefRefPtr<FilterHandler> filter) : filter_(filter) {}

  std::shared_ptr<reddy::TabState> state = std::make_shared<reddy::TabState>();
  // Keep download visibility preferences in this browser session only.
  bool save_enabled = true;
  bool save_changed = false;
  std::set<std::string> hidden_sites;
  void SyncSave(CefRefPtr<CefBrowser> browser, bool manual = false) {
    if (!browser || !browser->IsValid()) return;
    auto frame = browser->GetMainFrame();
    auto context = browser->GetHost()->GetRequestContext();
    if (!frame || !context || context->GetCachePath().empty() ||
        frame->GetURL().ToString().rfind("https://", 0) != 0) return;
    static constexpr char script[] =
#include "tests/cefsimple/media_save.inc"
    ;
    const bool show = save_enabled && !hidden_sites.count(WebHost(frame->GetURL()));
    frame->ExecuteJavaScript(manual ? std::string(script) + "(true,true)" :
        show ? std::string(script) + "(true)" :
        "window[Symbol.for('reddy.save.media.1')]?.(false)", frame->GetURL(), 0);
  }
  void OnGotFocus(CefRefPtr<CefBrowser> browser) override {
    state->order.Visit(browser->GetIdentifier());
    if (save_changed) SyncSave(browser);
#if defined(OS_MAC)
    reddy::mac::Focused(browser->GetIdentifier());
#endif
  }
  bool Show(CefRefPtr<CefBrowser> browser, int item) {
    int current = browser->GetIdentifier();
    state->ClosePanel();
    if (item == kRecent) return state->Activate(state->order.Previous(current));
    CefWindow::CreateTopLevelWindow(new reddy::TabPanel(state,item==kRail,current));
    return true;
  }
  static bool CanSaveSource(CefRefPtr<CefBrowser> browser, CefRefPtr<CefContextMenuParams> params) {
    const auto type = params->GetMediaType();
    if ((type != CM_MEDIATYPE_VIDEO && type != CM_MEDIATYPE_AUDIO) ||
        !(params->GetMediaStateFlags() & CM_MEDIAFLAG_CAN_SAVE)) return false;
    const auto context = browser->GetHost()->GetRequestContext();
    const auto url = params->GetSourceUrl();
    CefURLParts parts;
    return context && !context->GetCachePath().empty() &&
           params->GetPageUrl().ToString().rfind("https://",0)==0 &&
           url.ToString().rfind("https://",0)==0 && CefParseURL(url,parts) &&
           !parts.username.length && !parts.password.length && parts.host.length;
  }
  void OnBeforeContextMenu(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>,
                           CefRefPtr<CefContextMenuParams> params,
                           CefRefPtr<CefMenuModel> model) override {
#if defined(OS_MAC)
    const auto source = params->GetSourceUrl();
    const auto link = params->GetLinkUrl();
    const auto picture = params->GetMediaType() == CM_MEDIATYPE_IMAGE;
    if (picture && Downloads::Allowed(browser,source)) {
      model->AddItem(kCopyPicture, "Copy Image");
      if (!WebHost(source).empty()) model->AddItem(kPictureAddress, "Copy Image Address");
      model->AddItem(kSavePicture, "Save Image As…");
    }
    if (!WebHost(link).empty()) model->AddItem(kLinkAddress, "Copy Link Address");
    if (Downloads::Allowed(browser,link)) model->AddItem(kSaveLink, "Save Link As…");
    if (!params->IsEditable() && !params->GetSelectionText().empty() &&
        model->GetIndexOf(MENU_ID_COPY)<0)
      model->AddItem(kCopySelection, "Copy");
    if (!params->IsEditable() && !params->GetSelectionText().empty() &&
        !browser->GetHost()->GetRequestContext()->GetCachePath().empty() &&
        params->GetPageUrl().ToString().rfind("https://",0)==0) {
      model->AddItem(kTabMenu + 90, "Save selection to source note…");
    }
#endif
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
    if (CanSaveSource(browser,params)) model->AddItem(kTabMenu + 88, "Download original media…");
    if (context && !context->GetCachePath().empty() && params->GetPageUrl().ToString().rfind("https://",0)==0)
      model->AddItem(kTabMenu + 89, "Save media…");
#if defined(OS_WIN)
    if (auto playback = model->AddSubMenu(kTabMenu + 93, "Playback")) {
      playback->AddItem(kTabMenu + 94, "Play or pause");
      playback->AddItem(kTabMenu + 95, "Back 10 seconds");
      playback->AddItem(kTabMenu + 96, "Forward 10 seconds");
      playback->AddItem(kTabMenu + 97, "Cycle playback speed");
      playback->AddItem(kTabMenu + 98, "Mute or unmute");
      playback->AddItem(kTabMenu + 99, "Picture in Picture");
    }
#endif
    auto panel = model->AddSubMenu(kProtection, "Protection");
    if (panel) {
      const auto& guard = filter_->protection;
      panel->AddItem(kStats, "Session blocked: " + std::to_string(guard.ads.load()) +
          " ads, " + std::to_string(guard.trackers.load()) + " trackers");
      panel->SetEnabled(kStats, false);
      panel->AddItem(kNetwork, reddy::NetworkLabel(reddy::ReadLinks()));
      panel->SetEnabled(kNetwork, false);
      if (context && !context->GetCachePath().empty()) {
#if defined(OS_WIN)
        for (int i = 0; i < 2; ++i) {
          if (!context->HasPreference(kFillKeys[i])) continue;
          auto pref = context->GetPreference(kFillKeys[i]);
          if (!pref || pref->GetType() != VTYPE_BOOL) continue;
          panel->AddCheckItem(kFill+i, kFillLabels[i]);
          panel->SetChecked(kFill+i, pref->GetBool());
          panel->SetEnabled(kFill+i, context->CanSetPreference(kFillKeys[i]));
        }
#endif
        auto prefs = DnsPreferences();
        auto dns = panel->AddSubMenu(kDns, dns_failed_ ? "DNS change failed · Retry" : "Secure DNS · All profiles");
        if (dns && prefs) {
          const auto mode = prefs->GetPreference(kMode);
          const auto urls = prefs->GetPreference(kTemplates);
          const char* names[] = {"Reset to browser defaults", "Cloudflare", "Google", "Quad9"};
          for (int i = 0; i < 4; ++i) {
            dns->AddCheckItem(kDns + i + 1, names[i]);
            dns->SetChecked(kDns + i + 1, i && mode && urls && mode->GetString() == "secure" &&
                urls->GetString() == kResolvers[i]);
          }
        } else {
          panel->SetLabel(kDns, "Secure DNS · Managed by system or browser");
          panel->SetEnabled(kDns, false);
        }
      }
      if (context && !context->GetCachePath().empty()) {
        panel->AddCheckItem(kTabMenu + 91, "Save media button (session)");
        panel->SetChecked(kTabMenu + 91, save_enabled);
        const auto site_host = WebHost(browser->GetMainFrame()->GetURL());
        if (!site_host.empty() && save_enabled) {
          panel->AddCheckItem(kTabMenu + 92, "Show on " + site_host);
          panel->SetChecked(kTabMenu + 92, !hidden_sites.count(site_host));
        }
      }
      panel->AddCheckItem(kStrict,"Strict · trackers, fingerprint limits, HTTPS only");
      panel->SetChecked(kStrict,guard.strict.load());
      const auto domain = WebHost(params->GetPageUrl());
      if (!domain.empty()) {
        const std::string verb = guard.Paused(domain) ? "Resume for " : "Pause for ";
        panel->AddItem(kToggle, verb + domain);
      }
    }
    const auto site = CookieHost(browser, params);
    if (context && !site.empty()) {
      auto controls = model->AddSubMenu(kSite, "Site permissions and cookies");
      if (controls) {
        controls->AddItem(kClearHost, "Delete host-only cookies for " + site);
        const auto url = params->GetPageUrl();
        for (int i=0; i<kSiteRuleCount; ++i) {
          const auto& rule = site_rules[i];
          const bool blocked = context->GetContentSetting(url,url,rule.type)==CEF_CONTENT_SETTING_VALUE_BLOCK;
          const std::string verb = blocked ? "Reset to default: " : "Block: ";
          controls->AddItem(kSiteRule + 2*i + (blocked?1:0),verb + rule.label);
        }
      }
    }
    auto tabs = model->AddSubMenu(kTabMenu, "Tabs");
    if (tabs) {
      tabs->AddItem(kGrid,"All tabs");
      tabs->SetAccelerator(kGrid,'G',false,false,true);
      tabs->AddItem(kRail,"Vertical tab panel");
      tabs->SetAccelerator(kRail,'V',false,false,true);
      if (state->order.Previous(browser->GetIdentifier()) >= 0) {
        tabs->AddItem(kRecent,"Last active tab");
        tabs->SetAccelerator(kRecent,'Q',false,false,true);
      }
      tabs->AddSeparator();
      tabs->AddCheckItem(kPower,"Energy Saver (skip thumbnail capture)");
      tabs->SetChecked(kPower,state->saveEnergy);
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
#if defined(OS_MAC)
    if (id == kCopySelection) {
      if (!params->IsEditable()) reddy::mac::CopyText(params->GetSelectionText().ToString());
      return true;
    }
    if (id == kPictureAddress || id == kLinkAddress) {
      const auto url = id == kPictureAddress ? params->GetSourceUrl() : params->GetLinkUrl();
      if (!WebHost(url).empty()) reddy::mac::CopyText(url.ToString());
      return true;
    }
    if (id == kSaveLink || id == kSavePicture || id == kCopyPicture) {
      if (id != kSaveLink && params->GetMediaType()!=CM_MEDIATYPE_IMAGE) return true;
      const auto url = id == kSaveLink ? params->GetLinkUrl() : params->GetSourceUrl();
      auto main = browser->GetMainFrame();
      if (!main || !Downloads::Allowed(browser,url)) return true;
      if (id == kCopyPicture || (id == kSavePicture && reddy::InlinePicture(url.ToString()))) {
        auto request = new PictureRequest(browser->GetIdentifier(),main->GetURL().ToString(),id == kSavePicture);
        browser->GetHost()->DownloadImage(url,false,8192,false,request);
      } else {
        browser->GetHost()->StartDownload(url);
      }
      return true;
    }
    if (id == kTabMenu + 90) {
      reddy::mac::Quote(browser->GetIdentifier(),params->GetPageUrl().ToString(),
                        params->GetSelectionText().ToString());
      return true;
    }
#endif
    if (id == kTabMenu + 88) {
      if (CanSaveSource(browser,params)) browser->GetHost()->StartDownload(params->GetSourceUrl());
      return true;
    }
    if (id == kTabMenu + 89) { SyncSave(browser,true); return true; }
#if defined(OS_WIN)
    if (id >= kTabMenu + 94 && id <= kTabMenu + 99) {
      auto frame = browser->GetMainFrame();
      if (frame && !WebHost(frame->GetURL()).empty()) {
        static constexpr char script[] =
#include "tests/cefsimple/page_tools.inc"
        ;
        static constexpr const char* commands[] = {"play","back","ahead","speed","mute","pip"};
        frame->ExecuteJavaScript(std::string(script) + "('" + commands[id - kTabMenu - 94] + "')",
                                 frame->GetURL(), 0);
      }
      return true;
    }
#endif
    if (id == kTabMenu + 91 || id == kTabMenu + 92) {
      const auto site_host = WebHost(browser->GetMainFrame()->GetURL());
      save_changed = true;
      if (id == kTabMenu + 91) save_enabled = !save_enabled;
      else if (!site_host.empty() && !hidden_sites.erase(site_host)) hidden_sites.insert(site_host);
      SyncSave(browser);
      return true;
    }
    if (id >= kGrid && id <= kRecent) return Show(browser,id);
    if (id == kPower) {
      state->saveEnergy = !state->saveEnergy;
      state->ResetPreview();
      return true;
    }
#if defined(OS_WIN)
    if (id == kFill || id == kFill+1) {
      auto context = browser->GetHost()->GetRequestContext();
      const auto key = kFillKeys[id-kFill];
      if (!context || context->GetCachePath().empty() ||
          !context->HasPreference(key) || !context->CanSetPreference(key)) return true;
      auto pref = context->GetPreference(key);
      if (pref && pref->GetType() == VTYPE_BOOL) {
        auto value = CefValue::Create();
        value->SetBool(!pref->GetBool());
        CefString error;
        context->SetPreference(key,value,error);
      }
      return true;
    }
#endif
    if (id > kDns && id <= kDns + 4) {
      if (!browser->GetHost()->GetRequestContext()->GetCachePath().empty())
        dns_failed_ = !ChooseDns(id - kDns - 1);
      return true;
    }
    if (id==kStrict) {
      filter_->protection.strict = !filter_->protection.strict.load();
      ApplyGuard(browser->GetMainFrame(),filter_->protection);
      return true;
    }
    if (id == kToggle) {
      const auto main = browser->GetMainFrame();
      const auto domain = WebHost(params->GetPageUrl());
      if (main && domain == WebHost(main->GetURL())) {
        filter_->protection.Toggle(domain);
        ApplyGuard(main,filter_->protection);
        ApplyStyle(main, filter_->protection.Paused(domain));
      }
      return true;
    }
    if (id >= kSiteRule && id < kSiteRule + 2*kSiteRuleCount) {
      auto context = browser->GetHost()->GetRequestContext();
      if (!context || CookieHost(browser,params).empty()) return true;
      const auto url = params->GetPageUrl();
      const int offset = id-kSiteRule;
      context->SetContentSetting(url,url,site_rules[offset/2].type,
          offset%2 ? CEF_CONTENT_SETTING_VALUE_DEFAULT : CEF_CONTENT_SETTING_VALUE_BLOCK);
      return true;
    }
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
#if defined(OS_MAC)
    if (event.windows_key_code == 27 && browser->GetHost()->IsFullscreen()) {
      browser->GetHost()->ExitFullscreen(true);
      return true;
    }
#endif
    constexpr unsigned int modifiers = EVENTFLAG_ALT_DOWN | EVENTFLAG_CONTROL_DOWN |
        EVENTFLAG_SHIFT_DOWN | EVENTFLAG_COMMAND_DOWN | EVENTFLAG_ALTGR_DOWN;
#if defined(OS_WIN)
    if (event.type == KEYEVENT_RAWKEYDOWN && event.windows_key_code == 'K' &&
        (event.modifiers & modifiers) == EVENTFLAG_CONTROL_DOWN) {
      if ((event.modifiers & EVENTFLAG_IS_REPEAT) != 0) return true;
      return QuickActions(browser);
    }
#endif
    if (event.type == KEYEVENT_RAWKEYDOWN && !event.focus_on_editable_field &&
        (event.modifiers & modifiers) == EVENTFLAG_ALT_DOWN) {
      if (event.windows_key_code == 'G') return Show(browser,kGrid);
      if (event.windows_key_code == 'V') return Show(browser,kRail);
      if (event.windows_key_code == 'Q') return Show(browser,kRecent);
    }
    const int index = reddy::ShortcutIndex(event.windows_key_code,
        (event.modifiers & modifiers) == EVENTFLAG_ALT_DOWN,
        event.focus_on_editable_field != 0);
    return index >= 0 && Run(browser, index);
  }

 private:
#if defined(OS_WIN)
  static constexpr int kGoogle = kTabMenu + 170;
  static constexpr const char* google_urls[] = {
    "https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fmail.google.com%2F",
    "https://accounts.google.com/AddSession?continue=https%3A%2F%2Fmail.google.com%2F",
    "https://mail.google.com/", "https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fdrive.google.com%2F",
    "https://classroom.google.com/", "https://meet.google.com/"};
  bool QuickActions(CefRefPtr<CefBrowser> browser) {
    auto host = browser->GetHost();
    HWND owner = GetAncestor(host->GetWindowHandle(), GA_ROOT);
    if (!owner || owner != GetForegroundWindow()) return false;
    HMENU menu = CreatePopupMenu();
    if (!menu) return false;
    AppendMenuW(menu, MF_STRING, kGrid, L"&All tabs");
    AppendMenuW(menu, MF_STRING, kRail, L"&Vertical tabs");
    if (state->order.Previous(browser->GetIdentifier()) >= 0)
      AppendMenuW(menu, MF_STRING, kRecent, L"&Last active tab");
    AppendMenuW(menu, MF_STRING, kAudio, host->IsAudioMuted() ? L"&Unmute tab" : L"&Mute tab");
    AppendMenuW(menu, MF_STRING | (state->saveEnergy ? MF_CHECKED : MF_UNCHECKED),
                kPower, L"&Energy Saver");
    if (!host->GetRequestContext()->GetCachePath().empty()) {
      HMENU accounts = CreatePopupMenu();
      if (accounts) {
        int id = kGoogle;
        for (auto title : {L"Choose Gmail account", L"Sign in or add account", L"Gmail",
                           L"Choose Drive account", L"Classroom", L"Meet"})
          AppendMenuW(accounts, MF_STRING, static_cast<UINT_PTR>(id++), title);
        if (!AppendMenuW(menu, MF_POPUP, reinterpret_cast<UINT_PTR>(accounts),
                         L"&Google accounts (current tab)")) DestroyMenu(accounts);
      }
    }
    HMENU commands = nullptr;
    for (int i = 0; i < reddy::command_count; ++i) {
      if (i == reddy::action_count || i == reddy::page_start) commands = nullptr;
      if (Command(host,i) < 0) continue;
      if (!commands) {
        commands = CreatePopupMenu();
        if (!commands) break;
        const wchar_t* title = i < reddy::action_count ? L"&Tabs" :
            i < reddy::page_start ? L"&Library" : L"&Page and settings";
        if (!AppendMenuW(menu,MF_POPUP,reinterpret_cast<UINT_PTR>(commands),title)) {
          DestroyMenu(commands);
          break;
        }
      }
      AppendMenuA(commands, MF_STRING, static_cast<UINT_PTR>(i+1), reddy::ActionAt(i)->label);
    }
    RECT rect{};
    GetWindowRect(owner,&rect);
    const int choice = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_NONOTIFY | TPM_CENTERALIGN,
                                      rect.left+(rect.right-rect.left)/2, rect.top+64, 0, owner, nullptr);
    DestroyMenu(menu);
    if (!choice || !browser->IsValid() || !IsWindow(owner) || GetForegroundWindow()!=owner) return true;
    if (choice >= kGoogle && choice < kGoogle+6) {
      auto frame = browser->GetMainFrame();
      if (frame && !host->GetRequestContext()->GetCachePath().empty())
        frame->LoadURL(google_urls[choice-kGoogle]);
      return true;
    }
    if (choice >= kGrid && choice <= kRecent) Show(browser,choice);
    else if (choice == kAudio) host->SetAudioMuted(!host->IsAudioMuted());
    else if (choice == kPower) {
      state->saveEnergy = !state->saveEnergy;
      state->ResetPreview();
    } else if (choice <= reddy::command_count) Run(browser,choice-1);
    return true;
  }
#endif
  static int Command(CefRefPtr<CefBrowserHost> host, int index) {
#if defined(OS_MAC)
    // Chrome command IDs are not valid for an embedded Alloy browser.
    return -1;
#else
    const auto* action = reddy::ActionAt(index);
    if (action && std::string(action->command) == "IDC_SHOW_PASSWORD_MANAGER" &&
        host->GetRequestContext()->GetCachePath().empty()) return -1;
    return reddy::AvailableCommand(index,
        [](const char* name) { return cef_id_for_command_id_name(name); },
        [host](int id) { return host->CanExecuteChromeCommand(id); });
#endif
  }

  static bool Run(CefRefPtr<CefBrowser> browser, int index) {
    auto host = browser->GetHost();
    const int command = Command(host, index);
    if (command < 0) return false;
    host->ExecuteChromeCommand(command, CEF_WOD_CURRENT_TAB);
    return true;
  }

  CefRefPtr<FilterHandler> filter_;
  IMPLEMENT_REFCOUNTING(TabControls);
};

#if defined(OS_MAC)
constexpr bool kEmbedded = true;
#else
constexpr bool kEmbedded = false;
#endif
#if defined(OS_WIN)
class WindowsDownloads final : public CefDownloadHandler {
 public:
  bool OnBeforeDownload(CefRefPtr<CefBrowser> browser, CefRefPtr<CefDownloadItem> item,
                        const CefString& suggested, CefRefPtr<CefBeforeDownloadCallback>) override {
    if (!browser || !browser->IsValid() || !item || !item->IsValid()) return true;
    const auto host = browser->GetHost();
    const auto context = host->GetRequestContext();
    if (!context || context->GetCachePath().empty()) return true;
    if (!reddy::RiskyName(suggested.ToString())) return false;
    // Cancel unless explicitly approved. Keep Chrome's usual checks and save UI.
    const int result = ::MessageBoxW(host->GetWindowHandle(),
        L"This file type can run software. Continue only if you trust its source.",
        L"Reddy - Potentially dangerous download", MB_YESNO | MB_ICONWARNING | MB_DEFBUTTON2);
    return result != IDYES;
  }
 private:
  IMPLEMENT_REFCOUNTING(WindowsDownloads);
};
#endif
#if defined(OS_WIN)
class MeetingPermissions final : public CefPermissionHandler {
 public:
  bool OnRequestMediaAccessPermission(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>,
      const CefString&, uint32_t, CefRefPtr<CefMediaAccessCallback> callback) override {
    CEF_REQUIRE_UI_THREAD();
    if (browser && browser->IsValid()) {
      const auto context = browser->GetHost()->GetRequestContext();
      if (context && !context->GetCachePath().empty()) return false;  // Chrome prompt.
    }
    callback->Cancel();
    return true;
  }
 private:
  IMPLEMENT_REFCOUNTING(MeetingPermissions);
};
#elif defined(OS_MAC)
std::string MeetingOrigin(const CefString& url) {
  CefURLParts parts;
  if (!CefParseURL(url,parts) || parts.username.length || parts.password.length ||
      CefString(&parts.scheme) != "https" || !parts.host.length) return {};
  std::string origin = "https://" + CefString(&parts.host).ToString();
  const std::string port = CefString(&parts.port).ToString();
  if (!port.empty() && port != "443") origin += ":" + port;
  return origin;
}

class MeetingPermissions final : public CefPermissionHandler {
 public:
  std::map<int,uint64_t> documents;
  bool OnRequestMediaAccessPermission(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame> frame,
      const CefString& requesting, uint32_t requested, CefRefPtr<CefMediaAccessCallback> callback) override {
    CEF_REQUIRE_UI_THREAD();
    constexpr uint32_t camera = CEF_MEDIA_PERMISSION_DEVICE_VIDEO_CAPTURE;
    constexpr uint32_t mic = CEF_MEDIA_PERMISSION_DEVICE_AUDIO_CAPTURE;
    const auto origin = MeetingOrigin(requesting);
    if (!browser || !browser->IsValid() || !frame || !frame->IsMain() || origin.empty() ||
        !requested || (requested & ~(camera | mic)) || origin != MeetingOrigin(frame->GetURL())) {
      callback->Cancel();
      return true;
    }
    const auto context = browser->GetHost()->GetRequestContext();
    if (!context || context->GetCachePath().empty() ||
        ((requested & camera) && context->GetContentSetting(requesting,requesting,
          CEF_CONTENT_SETTING_TYPE_MEDIASTREAM_CAMERA)==CEF_CONTENT_SETTING_VALUE_BLOCK) ||
        ((requested & mic) && context->GetContentSetting(requesting,requesting,
          CEF_CONTENT_SETTING_TYPE_MEDIASTREAM_MIC)==CEF_CONTENT_SETTING_VALUE_BLOCK)) {
      callback->Cancel();
      return true;
    }
    const int id = browser->GetIdentifier();
    const auto generation = documents[id];
    const auto page = frame->GetURL().ToString();
    CefRefPtr<MeetingPermissions> self(this);
    reddy::mac::AskMedia(id,origin,(requested & camera)!=0,(requested & mic)!=0,
        [self,id,generation,page,frame,browser,callback,requested](bool allowed) {
          const auto found = self->documents.find(id);
          if (allowed && found!=self->documents.end() && found->second==generation &&
              browser->IsValid() && frame->IsValid() && frame->IsMain() &&
              frame->GetURL().ToString()==page) callback->Continue(requested);
          else callback->Cancel();
        });
    return true;
  }
 private:
  IMPLEMENT_REFCOUNTING(MeetingPermissions);
};
#endif
class ReddyClient final : public SimpleHandler {
 public:
  ReddyClient() : SimpleHandler(kEmbedded), filter_(new FilterHandler()), controls_(new TabControls(filter_)) {}
#if defined(OS_MAC)
  reddy::Protection& guard() { return filter_->protection; }
  TabControls* tabs() { return controls_.get(); }
  Downloads* downloads() { return downloads_.get(); }
#endif
  CefRefPtr<CefPermissionHandler> GetPermissionHandler() override { return meetings_; }
  CefRefPtr<CefDownloadHandler> GetDownloadHandler() override { return downloads_; }
  bool OnBeforePopup(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame>, int,
                     const CefString& url, const CefString&, WindowOpenDisposition,
                     bool gesture, const CefPopupFeatures&, CefWindowInfo& window,
                     CefRefPtr<CefClient>&, CefBrowserSettings&,
                     CefRefPtr<CefDictionaryValue>&, bool*) override {
    if (!gesture || (!url.empty() && url != "about:blank" && WebHost(url).empty()))
      return true;
    const auto main = browser->GetMainFrame();
    if (!main) return true;
    const auto top = WebHost(main->GetURL());
    auto& guard = filter_->protection;
    const auto target = WebHost(url);
    if (guard.AdNavigation(top,target)) return true;
    if (!top.empty() && !guard.Paused(top) && guard.strict.load() &&
        url.ToString().rfind("http://",0)==0) return true;
    if (!top.empty() && !guard.Paused(top) && (url.empty() || url == "about:blank")) return true;
#if defined(OS_MAC)
    reddy::mac::Embed(window, reddy::mac::Content());
#else
    (void)window;
#endif
    return false;
  }
#if defined(OS_MAC)
  void OnFullscreenModeChange(CefRefPtr<CefBrowser> browser, bool fullscreen) override {
    reddy::mac::PageFullscreen(browser->GetIdentifier(), fullscreen);
  }
  void OnTitleChange(CefRefPtr<CefBrowser> browser, const CefString& title) override {
    reddy::mac::Title(browser->GetIdentifier(), title.ToString());
  }
  void OnLoadingStateChange(CefRefPtr<CefBrowser> browser, bool loading,
                            bool back, bool forward) override {
    if (loading) ++meetings_->documents[browser->GetIdentifier()];
    reddy::mac::Loading(browser->GetIdentifier(), loading, back, forward);
  }
  void OnLoadError(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame> frame,
                   ErrorCode error, const CefString&, const CefString&) override {
    if (frame && frame->IsMain() && error != ERR_ABORTED)
      reddy::mac::Failure(browser->GetIdentifier(), static_cast<int>(error));
  }
  bool DoClose(CefRefPtr<CefBrowser> browser) override {
    // A default Alloy close targets the entire parent NSWindow. Release only
    // the approved child after the beforeunload check has completed.
    SimpleHandler::DoClose(browser);
    reddy::mac::Detach(browser->GetIdentifier());
    return true;
  }
#endif
  void OnLoadStart(CefRefPtr<CefBrowser>, CefRefPtr<CefFrame> frame, cef_transition_type_t) override {
    ApplyGuard(frame,filter_->protection);
    if (frame && frame->IsMain())
      ApplyPlayerFilter(frame, filter_->protection.Paused(WebHost(frame->GetURL())));
  }
  void OnLoadEnd(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame> frame, int) override {
    ApplyGuard(frame,filter_->protection);
    if (frame && frame->IsMain()) controls_->SyncSave(browser);
    if (frame && frame->IsMain())
      ApplyStyle(frame, filter_->protection.Paused(WebHost(frame->GetURL())));
  }
  void OnAfterCreated(CefRefPtr<CefBrowser> browser) override {
    SimpleHandler::OnAfterCreated(browser);
    controls_->state->ClosePanel();
    controls_->state->order.Add(browser->GetIdentifier());
#if defined(OS_MAC)
    reddy::mac::Added(browser->GetIdentifier(), browser->GetHost()->GetWindowHandle());
#endif
  }
  void OnBeforeClose(CefRefPtr<CefBrowser> browser) override {
    controls_->state->ClosePanel();
    controls_->state->order.Remove(browser->GetIdentifier());
#if defined(OS_MAC)
    meetings_->documents.erase(browser->GetIdentifier());
    reddy::mac::Removed(browser->GetIdentifier());
#endif
    SimpleHandler::OnBeforeClose(browser);
  }
  void OnAddressChange(CefRefPtr<CefBrowser> browser, CefRefPtr<CefFrame> frame, const CefString& url) override {
#if defined(OS_MAC)
    if (frame->IsMain()) reddy::mac::Address(browser->GetIdentifier(), url.ToString());
#else
    (void)browser;
    (void)url;
#endif
    if (frame->IsMain()) controls_->state->ClosePanel();
  }
  CefRefPtr<CefFocusHandler> GetFocusHandler() override { return controls_; }
  CefRefPtr<CefRequestHandler> GetRequestHandler() override { return filter_; }
  CefRefPtr<CefContextMenuHandler> GetContextMenuHandler() override {
    return controls_;
  }
  CefRefPtr<CefKeyboardHandler> GetKeyboardHandler() override {
    return controls_;
  }

 private:
  CefRefPtr<FilterHandler> filter_;
  CefRefPtr<TabControls> controls_;
  CefRefPtr<MeetingPermissions> meetings_{new MeetingPermissions()};
#if defined(OS_MAC)
  CefRefPtr<Downloads> downloads_{new Downloads()};
#else
  CefRefPtr<WindowsDownloads> downloads_{new WindowsDownloads()};
#endif
};
}  // namespace

#if defined(OS_MAC)
#include "tests/cefsimple/mac_host.inc"
#endif

SimpleApp::SimpleApp() = default;

void SimpleApp::OnContextInitialized() {
  CEF_REQUIRE_UI_THREAD();
  CefWindowInfo window;
#if defined(OS_WIN)
  window.SetAsPopup(nullptr, "Reddy");
  window.runtime_style = CEF_RUNTIME_STYLE_CHROME;
  constexpr bool mac = false;
  wchar_t mode[16] = {};
  const DWORD count = GetEnvironmentVariableW(L"REDDY_PROFILE", mode, 16);
  const bool requested_private = count == 7 && std::wstring(mode, count) == L"private";
#elif defined(OS_MAC)
  constexpr bool mac = true;
  const char* mode = std::getenv("REDDY_PROFILE");
  const bool requested_private = mode && std::string(mode) == "private";
#else
#error This desktop build supports macOS and Windows.
#endif
  const auto context = CefRequestContext::GetGlobalContext();
  if (!context || (requested_private && !context->GetCachePath().empty())) {
    CefQuitMessageLoop();
    return;
  }
  if (requested_private) {
    for (const char* key : {"credentials_enable_service", "profile.password_manager_enabled",
                            "autofill.profile_enabled", "autofill.credit_card_enabled"}) {
      if (!context->HasPreference(key) || !context->CanSetPreference(key)) continue;
      auto off = CefValue::Create();
      off->SetBool(false);
      CefString error;
      context->SetPreference(key,off,error);
    }
  }
  CefString directory;
  std::string url = CefGetPath(PK_DIR_EXE, directory)
      ? reddy::StartURL(directory.ToString(), mac) : "about:blank";
  if (requested_private && url != "about:blank") url += "#private";
#if defined(OS_MAC)
  if (url == "about:blank") {
    CefQuitMessageLoop();
    return;
  }
  reddy::mac::home = url;
  reddy::mac::Embed(window, reddy::mac::Start(
      reddy::ProfileLabel(context->GetCachePath().ToString()), url));
#endif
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
