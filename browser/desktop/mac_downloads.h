#pragma once
class Downloads final : public CefDownloadHandler {
 public:
  bool CanDownload(CefRefPtr<CefBrowser>, const CefString& url,
                   const CefString&) override {
    return !WebHost(url).empty();
  }
  bool OnBeforeDownload(CefRefPtr<CefBrowser>, CefRefPtr<CefDownloadItem> item,
                        const CefString&,
                        CefRefPtr<CefBeforeDownloadCallback> callback) override {
    if (!item->IsValid() || WebHost(item->GetURL()).empty()) return false;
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
