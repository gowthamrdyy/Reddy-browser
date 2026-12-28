// Compiled inside the pinned distribution's cefsimple platform hosts.
// Retain upstream process setup, helpers, sandbox lifetimes and shutdown.
#include "tests/cefsimple/simple_app.h"
#include "tests/cefsimple/simple_handler.h"
#include "tests/cefsimple/file_url.h"
#include "include/cef_browser.h"
#include "include/cef_path_util.h"
#include "include/wrapper/cef_helpers.h"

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
  CefRefPtr<SimpleHandler> client(new SimpleHandler(false));
  CefBrowserSettings options;
  if (!CefBrowserHost::CreateBrowser(window, client, url, options, nullptr,
                                     nullptr)) {
    CefQuitMessageLoop();
  }
}

CefRefPtr<CefClient> SimpleApp::GetDefaultClient() {
  return SimpleHandler::GetInstance();
}
