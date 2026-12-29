# Status · 0.5.0-alpha.4

The local Android test APK passed signing and alignment checks. JVM checks include 59 navigation cases plus session metadata, tab ordering, bookmark folder, recent history and download checks. The React preview and desktop controller passed 23 Node tests. Ten Python tests passed, including simulated restart test sequencing and failure classification. Forty-five C++ URL, profile and command checks passed.

The previous 0.4.0-alpha.4 Android emulator run passed on commit 8b2b30e after waiting for input focus and exact address entry. Both desktop builds passed on 03ead9a. Alpha 3 adds profile smoke coverage. Verify cookies, local storage, service workers and desktop private session cleanup before relying on isolation. Android Personal, Work and Study profiles persist. Alpha 4 private session cleanup, device lock and desktop cookie scope require native verification.

Pending: native macOS and Windows compilation and launch, Android device testing, visual checks of tab transitions, memory pressure and keyboard accessibility. Custom desktop tab cards remain an offline study. Public download links still target 0.3.0-alpha.1. Android test builds use disposable signing keys.

## Previous evidence · 0.3.0-alpha.1

| Target | Evidence | Next check |
| --- | --- | --- |
| Android | Test APK compiled against API 34 with JDK 17. 32 URL checks passed. APK alignment, v2/v3 signatures and the Internet-only permission list verified. | [Android 14 emulator passed](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52459389864) for launch, tabs, HTTPS, opening Find and bookmark recovery. Test physical devices, process recovery and cookie removal. |
| macOS and Windows | [Release builds and output checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354261347) passed on Apple Silicon and Windows x64 with the prebuilt CEF 158.0.6 SDK. Five native path checks and four Python fixture/manifest tests passed. | Verify startup, sandbox, profile directory, redirects and bundled helper apps. |
| React preview | Type-check and both standalone builds passed. 15 tests passed, including server rendering for five themes and 21 settings categories. | Complete interactive browser testing, accessibility review and real screenshots. |

The current checks do not prove runtime isolation, website compatibility or production security. There is no stable release or extension store integration. [Project checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354061981) built the Android APK and exercised the automated tests. The manual alpha workflow packages both desktop apps with their notices. There are no signed desktop installers.
