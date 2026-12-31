#pragma once
#include <cstdint>
#include <cstddef>
#include <string>
#include <functional>

// UI thread only. The native window owns the controls. No page or renderer
// can call these functions. Browser identifiers are stable across reordering.
namespace reddy::mac {
struct View {
  void* parent;
  int width;
  int height;
};
enum class Action {
  NewTab, Select, Close, Back, Forward, Reload, Stop, Home, Navigate,
  ZoomIn, ZoomOut, ActualSize, Find, FindNext, EndFind, Print, Mute,
  ToggleHost, Strict, Overview, Recent, Media, Read, ExitFullscreen, SaveMedia
};
struct Shield {
  std::string host;
  unsigned long long ads;
  unsigned long long trackers;
  bool strict;
  bool paused;
  bool muted;
};
struct Transfer {
  uint32_t id;
  std::string origin;
  std::string path;
  int64_t received;
  int64_t total;
  int64_t speed;
  bool paused;
  bool running;
  bool complete;
  bool cancelled;
};
enum class DownloadAction { Pause, Resume, Cancel };

// Implemented by the CEF host.
int OpenStudyPage(const std::string& url);
void Focused(int number);
void Quote(int number, const std::string& source, const std::string& quote);
void Perform(Action action, int id, const std::string& value = {});
Shield Inspect(int id);
void RequestHover(int id, uint64_t ticket);
void DeliverHover(int id, uint64_t ticket, const unsigned char* jpeg, std::size_t length);
void ChangeDownload(uint32_t id, DownloadAction action);

// Implemented by AppKit.
View Start(const std::string& profile, const std::string& start_url);
View Content();
void PageFullscreen(int id, bool enabled);
void Added(int id, void* view);
void Detach(int id);
void Removed(int id);
bool Select(int id);
void Address(int id, const std::string& url);
void Loading(int id, bool busy, bool back, bool forward);
void Title(int id, const std::string& title);
void Failure(int id, int code);
void AskMedia(int id, const std::string& origin, bool camera, bool mic,
              std::function<void(bool)> reply);
void ChooseDestination(const std::string& name, const std::string& origin, std::function<void(std::string)> accept);
void CopyText(const std::string& value);
void ImageResult(int number, const std::string& page, const unsigned char* bytes, std::size_t size, bool save);
void Download(const Transfer& transfer);
}  // namespace reddy::mac
