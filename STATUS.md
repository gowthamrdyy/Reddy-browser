# Status · 0.3.0-alpha.1

| Target | Evidence | Next check |
| --- | --- | --- |
| Android | Test APK compiled against API 34 with JDK 17. 32 URL checks passed. APK alignment, v2/v3 signatures and the Internet-only permission list verified. | Launch on a device or emulator. Check web navigation, bookmarks, process recovery and cookie removal. |
| macOS and Windows | [Release builds and output checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354261347) passed on Apple Silicon and Windows x64 with the prebuilt CEF 158.0.6 SDK. Five native path checks and four Python fixture/manifest tests passed. | Verify startup, sandbox, profile directory, redirects and bundled helper apps. |
| React preview | Type-check and both standalone builds passed. 15 tests passed, including server rendering for five themes and 21 settings categories. | Complete interactive browser testing, accessibility review and real screenshots. |

The current checks do not prove runtime isolation, website compatibility or production security. There is no stable release or extension store integration. [Project checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354061981) built the Android APK and exercised the automated tests. The manual alpha workflow packages both desktop apps with their notices. There are no signed desktop installers.
