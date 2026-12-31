// Included by the CEF host on macOS only. No static strong CEF references.
namespace reddy::mac {
namespace {
std::string home;

void Embed(CefWindowInfo& window, View view) {
  window.SetAsChild(view.parent, CefRect(0, 0, view.width, view.height));
  window.runtime_style = CEF_RUNTIME_STYLE_ALLOY;
}

bool Open(CefRefPtr<CefClient> client, const std::string& url) {
  CefWindowInfo window;
  Embed(window, Content());
  return CefBrowserHost::CreateBrowser(window, client, url, CefBrowserSettings(),
                                       nullptr, nullptr);
}

}  // namespace

int OpenStudyPage(const std::string& url) {
  auto* client = SimpleHandler::GetInstance();
  if (!client || client->IsClosing() || url.rfind("https://", 0) != 0 || WebHost(url).empty()) return -1;
  CefWindowInfo window;
  Embed(window, Content());
  auto browser = CefBrowserHost::CreateBrowserSync(window, client, url, CefBrowserSettings(),
                                                   nullptr, nullptr);
  return browser ? browser->GetIdentifier() : -1;
}

Shield Inspect(int id) {
  auto browser = CefBrowserHost::GetBrowserByIdentifier(id);
  if (!browser || !browser->IsValid()) return {};
  auto frame = browser->GetMainFrame();
  auto client = static_cast<ReddyClient*>(SimpleHandler::GetInstance());
  if (!client) return {};
  auto& guard = client->guard();
  auto domain = frame ? WebHost(frame->GetURL()) : std::string();
  return {domain, guard.ads.load(), guard.trackers.load(), guard.strict.load(),
          guard.Paused(domain), browser->GetHost()->IsAudioMuted()};
}

void RequestHover(int id, uint64_t ticket) {
  auto* client = static_cast<ReddyClient*>(SimpleHandler::GetInstance());
  if (!client || client->IsClosing()) return;
  auto state = client->tabs()->state;
  if (state->panel) return;
  state->ResetPreview();
  if (id <= 0 || state->saveEnergy) return;
  auto label = PreviewLabel(id);
  if (label == "Loading..." || label.find('.') == std::string::npos) return;
  auto browser = CefBrowserHost::GetBrowserByIdentifier(id);
  if (!browser || !browser->IsValid()) return;
  CefRefPtr<HoverFrame> observer = new HoverFrame(ticket,label);
  state->pending = browser->GetHost()->AddDevToolsMessageObserver(observer);
  if (state->pending) observer->Inspect(browser);
}

void ChangeDownload(uint32_t id, DownloadAction action) {
  auto* client = static_cast<ReddyClient*>(SimpleHandler::GetInstance());
  if (!client) return;
  auto& active = client->downloads()->active;
  auto it = active.find(id);
  if (it == active.end()) return;
  auto callback = it->second;
  switch (action) {
    case DownloadAction::Pause: callback->Pause(); break;
    case DownloadAction::Resume: callback->Resume(); break;
    case DownloadAction::Cancel: callback->Cancel(); break;
  }
}

void Perform(Action action, int id, const std::string& value) {
  auto* client = static_cast<ReddyClient*>(SimpleHandler::GetInstance());
  if (!client || client->IsClosing()) return;
  if (action == Action::NewTab) {
    if (value.empty() || !WebHost(value).empty()) Open(client, value.empty() ? home : value);
    return;
  }
  auto browser = CefBrowserHost::GetBrowserByIdentifier(id);
  if (!browser || !browser->IsValid()) return;
  auto host = browser->GetHost();
  auto frame = browser->GetMainFrame();
  switch (action) {
    case Action::NewTab: break;
    case Action::Select:
      client->tabs()->state->order.Visit(id);
      host->SetFocus(true);
      break;
    case Action::ExitFullscreen: host->ExitFullscreen(true); break;
    case Action::Close: host->CloseBrowser(false); break;
    case Action::Back: browser->GoBack(); break;
    case Action::Forward: browser->GoForward(); break;
    case Action::Stop: browser->StopLoad(); break;
    case Action::Reload: browser->Reload(); break;
    case Action::Home: if (frame) frame->LoadURL(home); break;
    case Action::Navigate:
      if (frame && !WebHost(value).empty()) frame->LoadURL(value);
      break;
    case Action::ZoomIn: host->SetZoomLevel(std::min(6.0, host->GetZoomLevel()+1)); break;
    case Action::ZoomOut: host->SetZoomLevel(std::max(-5.0, host->GetZoomLevel()-1)); break;
    case Action::ActualSize: host->SetZoomLevel(host->GetDefaultZoomLevel()); break;
    case Action::Find:
    case Action::FindNext: host->Find(value, true, false, action == Action::FindNext); break;
    case Action::EndFind: host->StopFinding(true); break;
    case Action::Print: host->Print(); break;
    case Action::Mute: host->SetAudioMuted(!host->IsAudioMuted()); break;
    case Action::Overview: client->tabs()->Show(browser, kGrid); break;
    case Action::Recent: client->tabs()->Show(browser, kRecent); break;
    case Action::ToggleHost:
      if (frame && !value.empty() && WebHost(frame->GetURL()) == value) {
        client->guard().Toggle(value);
        ApplyStyle(frame, client->guard().Paused(value));
        browser->Reload();
      }
      break;
    case Action::Strict:
      client->guard().strict = !client->guard().strict.load();
      ApplyGuard(frame, client->guard());
      break;
    case Action::SaveMedia: client->tabs()->SyncSave(browser,true); break;
    case Action::Read:
    case Action::Media:
      if (frame && !WebHost(frame->GetURL()).empty()) {
        // A fixed set of commands. Never interpolate page text or user input.
        static constexpr char script[] =
#include "tests/cefsimple/page_tools.inc"
        ;
        for (const char* option : {"read","play","back","ahead","speed","pip"}) {
          if (value == option) {
            frame->ExecuteJavaScript(std::string(script) + "('" + option + "')", frame->GetURL(), 0);
            break;
          }
        }
      }
      break;
  }
}
}  // namespace reddy::mac
