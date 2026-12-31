#pragma once
class PictureRequest final : public CefDownloadImageCallback {
 public:
  PictureRequest(int browser, const std::string& page, bool save)
      : browser_(browser), page_(page), save_(save) {}
  void OnDownloadImageFinished(const CefString&, int, CefRefPtr<CefImage> image) override {
    CEF_REQUIRE_UI_THREAD();
    std::vector<unsigned char> bytes;
    if (image && !image->IsEmpty() && image->GetWidth() <= 8192 && image->GetHeight() <= 8192 &&
        image->GetWidth()*image->GetHeight() <= 32000000) {
      int width = 0, height = 0;
      auto png = image->GetAsPNG(1.0f,true,width,height);
      if (png && png->GetSize() <= 64*1024*1024) {
        bytes.resize(png->GetSize());
        if (png->GetData(bytes.data(),bytes.size(),0)!=bytes.size()) bytes.clear();
      }
    }
    reddy::mac::ImageResult(browser_,page_,bytes.data(),bytes.size(),save_);
  }
 private:
  int browser_;
  std::string page_;
  bool save_;
  IMPLEMENT_REFCOUNTING(PictureRequest);
};

class Downloads final : public CefDownloadHandler {
 public:
  static bool Allowed(CefRefPtr<CefBrowser> browser, const CefString& url) {
    if (!browser || !browser->IsValid()) return false;
    auto context = browser->GetHost()->GetRequestContext();
    auto frame = browser->GetMainFrame();
    if (!frame || !context || context->GetCachePath().empty()) return false;
    const auto page = frame->GetURL().ToString();
    const auto source = url.ToString();
    if (source.rfind("blob:",0)==0)
      return page==reddy::mac::home || reddy::SamePageBlob(page,source);
    return !WebHost(url).empty() || reddy::InlinePicture(source);
  }
  bool CanDownload(CefRefPtr<CefBrowser> browser, const CefString& url,
                   const CefString&) override {
    return Allowed(browser, url);
  }
  bool OnBeforeDownload(CefRefPtr<CefBrowser> browser, CefRefPtr<CefDownloadItem> item,
                        const CefString& suggested,
                        CefRefPtr<CefBeforeDownloadCallback> callback) override {
    if (!item->IsValid() || !Allowed(browser, item->GetURL())) return false;
    // Always prompt for a destination. Never launch a downloaded file.
    const auto url = item->GetURL();
    auto origin = WebHost(url);
    if (origin.empty()) origin = WebHost(browser->GetMainFrame()->GetURL());
    reddy::mac::ChooseDestination(suggested.ToString(), origin,
        [callback](std::string path) {
          if (!path.empty()) callback->Continue(path, false);
        });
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
