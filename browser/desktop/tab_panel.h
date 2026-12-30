#pragma once
#include "include/views/cef_window.h"
#include "include/views/cef_window_delegate.h"
#include "include/views/cef_button_delegate.h"
#include "include/views/cef_label_button.h"
#include "include/views/cef_box_layout.h"
#include "tests/cefsimple/tab_order.h"
#include <memory>

namespace reddy {
struct TabState {
  TabOrder order;
  CefRefPtr<CefWindow> panel;
  void ClosePanel() {
    auto old = panel;
    panel = nullptr;
    if (old && !old->IsClosed()) old->Close();
  }
  bool Activate(int id) {
    if (id < 0 || std::find(order.open.begin(), order.open.end(), id) == order.open.end())
      return false;
    auto browser = CefBrowserHost::GetBrowserByIdentifier(id);
    if (!browser || !browser->IsValid()) return false;
    auto host = browser->GetHost();
    // Local CEF method, no remote debugging port, address injection or page script.
    if (!host->ExecuteDevToolsMethod(0, "Page.bringToFront", nullptr)) return false;
    host->SetFocus(true);
    order.Visit(id);
    return true;
  }
};

// Hover and keyboard focus share a single deliberately conservative preview.
// Don't copy a page-controlled title, path, favicon or pixels into an OS window.
inline std::string PreviewLabel(int id) {
  auto b = CefBrowserHost::GetBrowserByIdentifier(id);
  if (!b || !b->IsValid()) return "Closed";
  auto context = b->GetHost()->GetRequestContext();
  if (!context || context->GetCachePath().empty()) return "Private tab";
  auto frame = b->GetMainFrame();
  if (!frame || b->IsLoading()) return "Loading...";
  CefURLParts parts;
  if (!CefParseURL(frame->GetURL(), parts) || CefString(&parts.scheme) != "https" ||
      parts.query.length || parts.fragment.length || parts.username.length ||
      parts.password.length || CefString(&parts.path) != "/") return "Preview hidden";
  std::string host = CefString(&parts.host).ToString();
  for (auto key : {"auth","login","account","bank","pay","secure","mail","portal","private"})
    if (host.find(key) != std::string::npos) return "Preview hidden";
  return host;
}

class TabButton final : public CefButtonDelegate {
 public:
  TabButton(std::shared_ptr<TabState> state, int id, bool rail)
      : state_(std::move(state)), id_(id), rail_(rail) {}
  void OnButtonPressed(CefRefPtr<CefButton> button) override {
    if (state_->Activate(id_) && !rail_) button->GetWindow()->Close();
  }
  void OnButtonStateChanged(CefRefPtr<CefButton> button) override {
    if (button->GetState() == CEF_BUTTON_STATE_HOVERED) OnFocus(button);
  }
  void OnFocus(CefRefPtr<CefView> view) override {
    auto window = view->GetWindow();
    if (window) window->SetTitle("Reddy   /   " + PreviewLabel(id_));
  }
 private:
  std::shared_ptr<TabState> state_;
  int id_;
  bool rail_;
  IMPLEMENT_REFCOUNTING(TabButton);
};

class TabPanel final : public CefWindowDelegate {
 public:
  TabPanel(std::shared_ptr<TabState> state, bool rail, int current)
      : state_(std::move(state)), rail_(rail), current_(current) {}
  void OnWindowCreated(CefRefPtr<CefWindow> window) override {
    state_->panel = window;
    window->SetTitle(rail_ ? "Reddy   /   Vertical tabs" : "Reddy   /   All tabs");
    window->SetBackgroundColor(0xfff4f6f8);
    CefBoxLayoutSettings layout;
    layout.horizontal = false;
    layout.inside_border_insets = CefInsets(12,12,12,12);
    layout.between_child_spacing = 8;
    auto outer = window->SetToBoxLayout(layout);
    layout.horizontal = true;
    layout.inside_border_insets = CefInsets();
    CefRefPtr<CefPanel> row;
    CefRefPtr<CefBoxLayout> line;
    CefRefPtr<CefLabelButton> active;
    int n = 0;
    for (int id : state_->order.open) {
      if (rail_ || n % 3 == 0) {
        row = CefPanel::CreatePanel(nullptr);
        line = row->SetToBoxLayout(layout);
        window->AddChildView(row);
        outer->SetFlexForView(row,1);
      }
      auto button = CefLabelButton::CreateLabelButton(
          new TabButton(state_,id,rail_),std::to_string(++n)+"    "+PreviewLabel(id));
      button->SetBackgroundColor(id==current_ ? 0xff22313a : 0xffe0e9ed);
      button->SetEnabledTextColors(id==current_ ? 0xffffffff : 0xff192b37);
      button->SetMinimumSize(CefSize(90,rail_ ? 34 : 64));
      button->SetFocusable(true);
      row->AddChildView(button);
      line->SetFlexForView(button,1);
      if (id == current_) active = button;
    }
    window->CenterWindow(rail_ ? CefSize(292,610) : CefSize(800,500));
    window->Show();
    if (active) active->RequestFocus();
  }
  bool OnKeyEvent(CefRefPtr<CefWindow> window,const CefKeyEvent& e) override {
    if (e.windows_key_code != 27) return false;
    window->Close();
    return true;
  }
  void OnWindowDestroyed(CefRefPtr<CefWindow> window) override {
    if (state_->panel.get() == window.get()) state_->panel = nullptr;
  }
 private:
  std::shared_ptr<TabState> state_;
  bool rail_;
  int current_;
  IMPLEMENT_REFCOUNTING(TabPanel);
};
}
