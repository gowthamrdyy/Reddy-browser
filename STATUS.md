# Status · 0.3.0-alpha.5

Local Android builds through alpha 5 use disposable signing keys. Alpha 5 passed 45 navigation checks, session and download tests, 15 preview tests, 5 Python tests and 12 C++ URL and profile path checks. macOS and Windows host changes have only been checked with fixtures locally. Native builds require the desktop workflow. Navigation, session and download policy checks run on the JVM. Device tests for restart, cleanup and downloads are pending. Desktop source changed since the last build. Public links still point to alpha 1.

## Previous evidence · 0.3.0-alpha.1

| Target | Evidence | Next check |
| --- | --- | --- |
| Android | Test APK compiled against API 34 with JDK 17. 32 URL checks passed. APK alignment, v2/v3 signatures and the Internet-only permission list verified. | [Android 14 emulator passed](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52459389864) for launch, tabs, HTTPS, opening Find and bookmark recovery. Test physical devices, process recovery and cookie removal. |
| macOS and Windows | [Release builds and output checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354261347) passed on Apple Silicon and Windows x64 with the prebuilt CEF 158.0.6 SDK. Five native path checks and four Python fixture/manifest tests passed. | Verify startup, sandbox, profile directory, redirects and bundled helper apps. |
| React preview | Type-check and both standalone builds passed. 15 tests passed, including server rendering for five themes and 21 settings categories. | Complete interactive browser testing, accessibility review and real screenshots. |

The current checks do not prove runtime isolation, website compatibility or production security. There is no stable release or extension store integration. [Project checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354061981) built the Android APK and exercised the automated tests. The manual alpha workflow packages both desktop apps with their notices. There are no signed desktop installers.
