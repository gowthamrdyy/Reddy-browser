#pragma once
#include "include/views/cef_window.h"
#include "include/views/cef_window_delegate.h"
#include "include/views/cef_button_delegate.h"
#include "include/views/cef_label_button.h"
#include "include/views/cef_box_layout.h"
#include "tests/cefsimple/tab_order.h"
#include <memory>
#include "include/cef_task.h"
#include "include/views/cef_display.h"
#if defined(OS_MAC)
#include "tests/cefsimple/mac_window.h"
bool ReddyDragPoint(int& x,int& y);
#endif
#include "include/cef_image.h"

namespace reddy {
struct TabState {
  TabOrder order;
  bool saveEnergy = false;
  CefRefPtr<CefWindow> panel;
  CefRefPtr<CefRegistration> pending;
  CefRefPtr<CefLabelButton> preview;
  CefRefPtr<CefLabelButton> left, right;
  unsigned drag = 0, previewEpoch = 0;
  int focused = -1;
  SplitPair pair;
  void Stage(int id, bool second) {
    if (!left || !right || !pair.Assign(order.open,id,second)) return;
    auto label = [&](int tab) -> std::string {
      auto it = std::find(order.open.begin(),order.open.end(),tab);
      return it==order.open.end() ? "Drop tab" : "Tab "+std::to_string(it-order.open.begin()+1);
    };
    left->SetText("Left   /   "+label(pair.left));
    right->SetText("Right   /   "+label(pair.right));
    if (panel) panel->SetTitle("Reddy   /   Split layout draft");
  }
  void ClearTargets() {
    ++drag;
    pair = SplitPair{};
    focused = -1;
    left = nullptr;
    right = nullptr;
  }
  void ResetPreview() {
    ++previewEpoch;
    pending = nullptr;
    if (preview && preview->IsValid()) preview->SetImage(CEF_BUTTON_STATE_NORMAL,nullptr);
    preview = nullptr;
  }
  void ClosePanel() {
    ClearTargets();
    ResetPreview();
    auto old = panel;
    panel = nullptr;
    if (old && !old->IsClosed()) old->Close();
  }
  bool Activate(int id) {
    if (id < 0 || std::find(order.open.begin(), order.open.end(), id) == order.open.end())
      return false;
    auto browser = CefBrowserHost::GetBrowserByIdentifier(id);
    if (!browser || !browser->IsValid()) return false;
#if defined(OS_MAC)
    return mac::Select(id);
#else
    auto host = browser->GetHost();
    // Local CEF method, no remote debugging port, address injection or page script.
    if (!host->ExecuteDevToolsMethod(0, "Page.bringToFront", nullptr)) return false;
    host->SetFocus(true);
    order.Visit(id);
    return true;
#endif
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

// One hover request per panel. The observer sees only the requested method
// results. Ignore late callbacks when focus, origin or registration changes.
class HoverFrame final : public CefDevToolsMessageObserver {
 public:
  HoverFrame(CefRefPtr<CefLabelButton> target, const std::string& origin)
      : target_(target), origin_(origin) {}
#if defined(OS_MAC)
  HoverFrame(uint64_t ticket, const std::string& origin)
      : origin_(origin), ticket_(ticket) {}
#endif
  void Inspect(CefRefPtr<CefBrowser> browser) {
    auto args = CefDictionaryValue::Create();
    args->SetString("expression",
      "document.readyState==='complete' && !document.querySelector("
      "'input,textarea,form,iframe,video,canvas,object,embed,[contenteditable]') && "
      "!/sign ?in|log ?in|account|password|checkout|payment/i.test(document.title)");
    args->SetBool("returnByValue",true);
    args->SetBool("throwOnSideEffect",true);
    pending_ = browser->GetHost()->ExecuteDevToolsMethod(0,"Runtime.evaluate",args);
  }
  void OnDevToolsMethodResult(CefRefPtr<CefBrowser> browser,int id,bool ok,
                              const void* data,size_t size) override {
    if (!ok || id<=0 || id!=pending_ || size>262144 ||
        (target_ && (!target_->IsValid() || !target_->GetWindow())) || PreviewLabel(browser->GetIdentifier())!=origin_) return;
    pending_ = 0;
    auto parsed = CefParseJSON(data,size,JSON_PARSER_RFC);
    if (!parsed || parsed->GetType()!=VTYPE_DICTIONARY) return;
    auto result = parsed->GetDictionary();
    if (!capturing_) {
      auto response = result->GetDictionary("result");
      if (result->HasKey("exceptionDetails") || !response || !response->GetBool("value")) return;
      auto args = CefDictionaryValue::Create();
      auto clip = CefDictionaryValue::Create();
      clip->SetInt("x",0);
      clip->SetInt("y",0);
      clip->SetInt("width",800);
      clip->SetInt("height",480);
      clip->SetDouble("scale",0.14);
      args->SetDictionary("clip",clip);
      args->SetString("format","jpeg");
      args->SetInt("quality",70);
      args->SetBool("captureBeyondViewport",false);
      capturing_ = true;
      pending_ = browser->GetHost()->ExecuteDevToolsMethod(0,"Page.captureScreenshot",args);
      return;
    }
    auto bytes = CefBase64Decode(result->GetString("data"));
    if (!bytes || bytes->GetSize()>196608) return;
    std::vector<unsigned char> jpeg(bytes->GetSize());
    if (bytes->GetData(jpeg.data(),jpeg.size(),0)!=jpeg.size()) return;
    auto image = CefImage::CreateImage();
    if (!image->AddJPEG(1.0f,jpeg.data(),jpeg.size()) ||
        image->GetWidth()>384 || image->GetHeight()>240) return;
#if defined(OS_MAC)
    if (!target_ && ticket_) {
      mac::DeliverHover(browser->GetIdentifier(),ticket_,jpeg.data(),jpeg.size());
      return;
    }
#endif
    if (target_) target_->SetImage(CEF_BUTTON_STATE_NORMAL,image);
  }
 private:
  int pending_ = 0;
  bool capturing_ = false;
  CefRefPtr<CefLabelButton> target_;
  std::string origin_;
#if defined(OS_MAC)
  uint64_t ticket_ = 0;
#endif
  IMPLEMENT_REFCOUNTING(HoverFrame);
};

// Track only an active in-panel press. Release outside either target cancels.
// The staged pair contains IDs only and dies with the panel.
class SplitDrag final : public CefTask {
 public:
  SplitDrag(std::shared_ptr<TabState> state, int id)
      : state_(state), id_(id), serial_(++state->drag) {}
  void Execute() override {
    if (serial_ != state_->drag || !state_->panel || !state_->left ||
        !state_->right || !state_->panel->IsActive()) return;
    CefPoint point;
#if defined(OS_WIN)
    POINT pt;
    if (!GetCursorPos(&pt)) return;
    point = CefDisplay::ConvertScreenPointFromPixels(CefPoint(pt.x, pt.y));
    bool pressed = (GetKeyState(VK_LBUTTON) & 0x8000) != 0;
#elif defined(OS_MAC)
    int x = 0, y = 0;
    bool pressed = ReddyDragPoint(x, y);
    point = CefPoint(x,y);
#endif
    if (pressed) {
      started_ = true;
      CefPostDelayedTask(TID_UI,this,32);
      return;
    }
    if (!started_) return;
    if (state_->left->GetBoundsInScreen().Contains(point.x,point.y))
      state_->Stage(id_,false);
    else if (state_->right->GetBoundsInScreen().Contains(point.x,point.y))
      state_->Stage(id_,true);
  }
 private:
  std::shared_ptr<TabState> state_;
  int id_;
  unsigned serial_;
  bool started_ = false;
  IMPLEMENT_REFCOUNTING(SplitDrag);
};

class SplitButton final : public CefButtonDelegate {
 public:
  SplitButton(std::shared_ptr<TabState> state,bool right) : state_(state),right_(right) {}
  void OnButtonPressed(CefRefPtr<CefButton>) override {
    state_->Stage(state_->focused,right_);
  }
 private:
  std::shared_ptr<TabState> state_;
  bool right_;
  IMPLEMENT_REFCOUNTING(SplitButton);
};

// Crossing a row should not schedule a GPU readback for every tab.
class DeferredPreview final : public CefTask {
 public:
  DeferredPreview(const std::shared_ptr<TabState>& state, int id, const std::string& label)
      : state_(state), epoch_(state->previewEpoch), id_(id), label_(label) {}
  void Execute() override {
    auto state = state_.lock();
    if (!state || state->previewEpoch != epoch_ || state->focused != id_ ||
        state->saveEnergy || !state->panel || !state->panel->IsActive() ||
        !state->preview || !state->preview->IsValid() ||
        state->preview->GetWindow().get() != state->panel.get() ||
        PreviewLabel(id_) != label_) return;
    auto browser = CefBrowserHost::GetBrowserByIdentifier(id_);
    if (!browser || !browser->IsValid()) return;
    CefRefPtr<HoverFrame> capture = new HoverFrame(state->preview,label_);
    state->pending = browser->GetHost()->AddDevToolsMessageObserver(capture);
    if (state->pending) capture->Inspect(browser);
  }
 private:
  std::weak_ptr<TabState> state_;
  unsigned epoch_;
  int id_;
  std::string label_;
  IMPLEMENT_REFCOUNTING(DeferredPreview);
};

class TabButton final : public CefButtonDelegate {
 public:
  TabButton(std::shared_ptr<TabState> state, int id, bool rail)
      : state_(std::move(state)), id_(id), rail_(rail) {}
  void OnButtonPressed(CefRefPtr<CefButton> button) override {
    auto window = button->GetWindow();
    if (state_->Activate(id_) && !rail_ && window && !window->IsClosed()) window->Close();
  }
  void OnButtonStateChanged(CefRefPtr<CefButton> button) override {
    if (button->GetState()==CEF_BUTTON_STATE_PRESSED && !rail_)
      CefPostTask(TID_UI,new SplitDrag(state_,id_));
    if (button->GetState() == CEF_BUTTON_STATE_HOVERED) OnFocus(button);
    else if (button->GetState()==CEF_BUTTON_STATE_NORMAL && !button->HasFocus()) OnBlur(button);
  }
  void OnBlur(CefRefPtr<CefView> view) override {
    if (view->AsButton() && state_->preview.get()==view->AsButton()->AsLabelButton().get())
      state_->ResetPreview();
  }
  void OnFocus(CefRefPtr<CefView> view) override {
    auto window = view->GetWindow();
    if (!window || !view->AsButton() || window.get()!=state_->panel.get()) return;
    state_->focused = id_;
    const auto label = PreviewLabel(id_);
    window->SetTitle("Reddy   /   " + label);
    state_->ResetPreview();
    if (state_->saveEnergy) return;
    // Only root HTTPS pages with a DNS hostname can proceed to the DOM check.
    if (label.find('.') == std::string::npos || label=="Loading...") return;
    state_->preview = view->AsButton()->AsLabelButton();
    if (state_->preview)
      CefPostDelayedTask(TID_UI,new DeferredPreview(state_,id_,label),180);
  }
 private:
  std::shared_ptr<TabState> state_;
  int id_;
  bool rail_;
  IMPLEMENT_REFCOUNTING(TabButton);
};

#if defined(OS_WIN)
// Keep the native frame size fixed. Give control back immediately on input.
class PanelArrival final : public CefTask {
 public:
  explicit PanelArrival(CefRefPtr<CefWindow> window)
      : window_(window), target_(window->GetBounds()), start_(GetTickCount64()) {
    MONITORINFOEXW info{};
    info.cbSize = sizeof(info);
    DEVMODEW mode{};
    mode.dmSize = sizeof(mode);
    HMONITOR monitor = MonitorFromWindow(window->GetWindowHandle(), MONITOR_DEFAULTTONEAREST);
    if (GetMonitorInfoW(monitor, &info) &&
        EnumDisplaySettingsW(info.szDevice, ENUM_CURRENT_SETTINGS, &mode) &&
        mode.dmDisplayFrequency >= 24 && mode.dmDisplayFrequency <= 500)
      hz_ = mode.dmDisplayFrequency;
  }
  void Execute() override {
    if (!window_->IsValid() || window_->IsClosed() || (GetKeyState(VK_LBUTTON)&0x8000)) return;
    const auto now = window_->GetBounds();
    if (now.x != target_.x || now.y != target_.y + offset_ ||
        now.width != target_.width || now.height != target_.height) return;
    const double remaining = 1.0 - static_cast<double>(GetTickCount64()-start_)/195.0;
    offset_ = remaining <= 0 ? 0 : static_cast<int>(18*remaining*remaining*remaining + .5);
    window_->SetPosition(CefPoint(target_.x,target_.y+offset_));
    if (offset_) {
      const auto elapsed = GetTickCount64() - start_;
      const auto frame = elapsed * hz_ / 1000 + 1;
      const auto deadline = (frame * 1000 + hz_ - 1) / hz_;
      CefPostDelayedTask(TID_UI, this, static_cast<int64_t>(deadline - elapsed));
    }
  }
 private:
  CefRefPtr<CefWindow> window_;
  CefRect target_;
  ULONGLONG start_;
  DWORD hz_ = 60;
  int offset_ = 0;
  IMPLEMENT_REFCOUNTING(PanelArrival);
};
#endif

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
    if (!rail_) {
      auto slots = CefPanel::CreatePanel(nullptr);
      auto split = slots->SetToBoxLayout(layout);
      window->AddChildView(slots);
      for (bool second : {false,true}) {
        auto target = CefLabelButton::CreateLabelButton(
            new SplitButton(state_,second),second ? "Stage right   /   Drop tab" : "Stage left   /   Drop tab");
        target->SetMinimumSize(CefSize(140,44));
        target->SetEnabledTextColors(0xff15545a);
        target->SetBackgroundColor(0xffd7eff1);
        target->SetFocusable(true);
        slots->AddChildView(target);
        split->SetFlexForView(target,1);
        (second ? state_->right : state_->left) = target;
      }
    }
    window->CenterWindow(rail_ ? CefSize(292,610) : CefSize(800,500));
#if defined(OS_WIN)
    BOOL motion = FALSE;
    if (!state_->saveEnergy && SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION,0,&motion,0) && motion) {
      CefRefPtr<PanelArrival> arrival(new PanelArrival(window));
      arrival->Execute();
    }
#endif
    window->Show();
    if (active) active->RequestFocus();
  }
  bool OnKeyEvent(CefRefPtr<CefWindow> window,const CefKeyEvent& e) override {
    if (e.windows_key_code != 27) return false;
    window->Close();
    return true;
  }
  void OnWindowActivationChanged(CefRefPtr<CefWindow> window,bool active) override {
    if (!active && window.get()==state_->panel.get()) state_->ResetPreview();
  }
  void OnWindowDestroyed(CefRefPtr<CefWindow> window) override {
    if (state_->panel.get() == window.get()) {
      state_->ResetPreview();
      state_->ClearTargets();
      state_->panel = nullptr;
    }
  }
 private:
  std::shared_ptr<TabState> state_;
  bool rail_;
  int current_;
  IMPLEMENT_REFCOUNTING(TabPanel);
};
}
