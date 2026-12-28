# Status · 0.2.0-dev

| Target | Evidence | Next check |
| --- | --- | --- |
| Android | Test APK compiled against API 34 with JDK 17. 32 URL checks passed. APK alignment, v2/v3 signatures and the Internet-only permission list verified. | Launch on a device or emulator. Check web navigation, bookmarks, process recovery and cookie removal. |
| macOS and Windows | Prebuilt CEF configuration, C++ app entry, startup page and manual build workflow added. Five native path checks and four Python fixture/manifest tests passed. | Build the real SDK on both platforms. Verify startup, sandbox, profile directory, redirects and bundled helper apps. |
| React preview | Type-check and both standalone builds passed. 15 tests passed, including server rendering for five themes and 21 settings categories. | Complete interactive browser testing, accessibility review and real screenshots. |

The current checks do not prove runtime isolation, website compatibility or production security. There is no stable release or extension store integration. The desktop build has not run against the actual CEF archive. GitHub-hosted workflows have not been verified.
