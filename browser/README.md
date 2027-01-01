# Prebuilt CEF desktop host

The project uses the [Chromium Embedded Framework](https://github.com/chromiumembedded/cef) standard binary distribution. The precompiled engine is downloaded only for an explicit desktop build. CMake compiles the C++ wrapper and app, using the upstream platform hosts for framework loading, process startup, helpers and shutdown.

## Build

Use Python 3.12+, CMake 3.21+ and either full Xcode on macOS or Visual Studio 2022 with C++ support on Windows. See [Mac details](../docs/BUILD_MACOS.md) and [Windows details](../docs/BUILD_WINDOWS.md). From the repository root, run the command for your machine only.

```sh
python3 browser/desktop/build.py --target macosarm64 --fetch
```

```powershell
python browser/desktop/build.py --target windows64 --fetch
```

This retrieves the standard SDK from the [CEF automated builds](https://cef-builds.spotifycdn.com/), checks its published archive checksum and extracts it under `build/<target>/`. Allow several GB of workspace for the SDK, debug files and compilation. Actual size depends on the kit. A full Chromium source tree is unnecessary. Never place personal data in the disposable build directory.

Mac uses a Reddy AppKit window with Alloy child views. Windows uses Chrome-style CEF controls. The local start page uses a bundled image and a search form with DuckDuckGo, Google, Bing and Brave Search. Enter sends the query to the selected provider. Large text applies only to this start page. The React study is separate. Development profiles use ReddyDev-specific data directories. For current installers and signing limitations, see the [distribution notes](../docs/DISTRIBUTION.md).

## Verification

Run the manual **Desktop CEF build** workflow or use `python scripts/inspect_desktop.py <target>` after compiling. The workflow builds on macOS and Windows, checks expected files and uploads a report and a test archive. Review runtime licenses, signatures and sandbox behavior before distributing any binaries. [Both native builds and the Mac window checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53095886744) passed for Build 62. Launch and sandbox behavior still need validation.

The pin in `desktop/build.py` follows the [upstream example](https://github.com/chromiumembedded/cef-project/blob/master/CMakeLists.txt) inspected during development. Confirm the version is maintained and available for every target before testing with live sites. The upstream checksum checks for corruption. It is not an independent release signature. Before shipping, lock independently reviewed SHA-256 values per platform, include notices and test updates.

## Desktop tab controls

Right-click a non-editable page area with no selection. Tabs provides per-tab audio mute. Additional pin, group and navigation commands depend on the current CEF host. Library routes to available built-in history, download and bookmark managers. Test tab search, previous, next, duplicate, reopen, vertical tab toggles and split view individually. While page content has focus outside input fields, try Alt+A for search and Alt+[ or Alt+] for adjacent tabs (Option on Mac). Check keyboard layout conflicts. On macOS the sidebar button changes tab layout in the same window. Command-Shift-A searches tabs. Option-G opens the older CEF preview grid. Chrome commands are available only on Windows.

## Profiles and appearance

Use Customize at the bottom of the start page and Aa at the top. The launch page saves those choices and the search provider when local storage works. Use Customize for the background and Aa for large text. The Mac toolbar menu has a separate Address bar search preference. Run `python3 scripts/render_start.py` to inspect the local launch page without CEF. The three backgrounds are bundled with the application.

A second development profile uses the sibling ReddyDev-Work directory. Close Reddy before switching. On macOS, from the directory containing Reddy.app, run `REDDY_PROFILE=work ./Reddy.app/Contents/MacOS/Reddy`. In Windows PowerShell, from the extracted program directory, run the following.

```powershell
$env:REDDY_PROFILE = "work"
try { Start-Process .\Reddy.exe -Wait } finally { Remove-Item Env:REDDY_PROFILE }
```

Launch normally for Personal. Personal, Work and Study persist. Launch Reddy Private to request an in-memory CEF browser context. Private launch stops before showing a page if the global context has a persistent cache path. See [privacy controls](../docs/PRIVACY.md). Verify cookie and storage separation with a disposable local fixture before relying on it. Unknown profile names stop startup.
