#pragma once
class Downloads final : public CefDownloadHandler {
 public:
  static bool Allowed(CefRefPtr<CefBrowser> browser, const CefString& url) {
    if (!WebHost(url).empty()) return true;
    if (url.ToString().rfind("blob:", 0) != 0 || !browser || !browser->IsValid()) return false;
    auto frame = browser->GetMainFrame();
    return frame && frame->GetURL().ToString() == reddy::mac::home &&
           !browser->GetHost()->GetRequestContext()->GetCachePath().empty();
  }
  bool CanDownload(CefRefPtr<CefBrowser> browser, const CefString& url,
                   const CefString&) override {
    return Allowed(browser, url);
  }
  bool OnBeforeDownload(CefRefPtr<CefBrowser> browser, CefRefPtr<CefDownloadItem> item,
                        const CefString&,
                        CefRefPtr<CefBeforeDownloadCallback> callback) override {
    if (!item->IsValid() || !Allowed(browser, item->GetURL())) return false;
    // Always prompt for a destination. Never launch a downloaded file.
    callback->Continue(CefString(), true);
    return true;
  }
  void OnDownloadUpdated(CefRefPtr<CefBrowser>, CefRefPtr<CefDownloadItem> item,
                         CefRefPtr<CefDownloadItemCallback> callback) override {
    if (!item->IsValid()) return;
    const auto id = item->GetId();
    if (item->IsInProgress()) active[id] = callback;
    else active.erase(id);
    reddy::mac::Download({id, WebHost(item->GetURL()), item->GetFullPath().ToString(),
              item->GetReceivedBytes(), item->GetTotalBytes(), item->GetCurrentSpeed(),
              item->IsPaused(), item->IsInProgress(), item->IsComplete(), item->IsCanceled()});
  }
  std::map<uint32_t, CefRefPtr<CefDownloadItemCallback>> active;

 private:
  IMPLEMENT_REFCOUNTING(Downloads);
};
