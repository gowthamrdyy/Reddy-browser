# Privacy and network inventory

**Prototype.** The saved HTML has no application-initiated remote requests. Its assets are inline. The optional Node development server only binds to loopback. Search engine selection is visual. Website buttons, addresses and queries resolve to local demo content. No reporting, external sign-in or executable downloads. The host browser and its extensions have independent behavior.

Local storage key `reddy.preview.1` contains user-chosen appearance, engine and demo filter preferences, host exceptions, bookmarks, shortcuts, Space names, optional display name, a note and any selected wallpaper. Storage is unencrypted. Do not supply private data. Tab stacks, recent history, selected Space and recently closed tabs exist only in memory. Clearing the preview's site data removes saved preferences. Moving a standalone file can change the storage scope. A rejected write triggers a warning. The upload accepts local PNG, JPEG and WebP files up to 1.8 MB. Clipboard access occurs only on a manual copy action.

**Android test build.** Entered addresses load in Android System WebView. Submitted searches go to DuckDuckGo by default or to Google, Bing or Brave Search if selected. The engine and website text size preferences remain on device. Sites may store cookies, cache and DOM data. Android settings and the WebView provider govern additional services such as Safe Browsing. Bookmarks include full URLs and persist in app preferences. Tabs share one data store. By default tabs and up to twelve closed page addresses stay in memory. Optional restoration saves full open URLs, including query strings, in local preferences until disabled or cleared. Only the selected page reloads at startup. Android Download Manager receives confirmed download URLs separately without browser cookies. It may follow redirects and retain records and files outside the app. Clearing site data does not erase downloads. Clearing site data closes tabs and requests cookie, Web Storage and resource cache cleanup. This is not verified secure erasure. There is no private mode.

**Desktop CEF experiment.** The launch page is a bundled file with an explicit search form for DuckDuckGo (default), Google, Bing or Brave Search. The local page stores only the engine, text scale and background in reddy.start.1 when supported. Changing these has no effect on the CEF address bar. Other navigation and engine connections use the embedded Chromium runtime. The default and Work profiles request different persistent directories. Runtime separation still needs testing. The engine's own omnibox behavior and background traffic have not been measured. The build script fetches an archive and published checksum from cef-builds.spotifycdn.com only when invoked with the fetch option.

**Release review.** Before shipping, record endpoint, initiator, data fields, frequency, user control and retention. Review actual offline, startup, idle and browsing traces. A planned connection is not evidence of observed behavior.

| Connection | Expected trigger | Release condition |
| --- | --- | --- |
| Website and search | Explicit navigation or search | Keep the selected provider visible. Disable remote suggestions by default |
| Security and component updates | Version checks or manual upgrade | Verify provenance and integrity, minimize metadata and document timing |
| Filter downloads | Enabled subscription refresh | Approved source and license, bounded download, verified version and fallback |
| DNS and browser safety services | Resolution or security operation | Document provider and precise disclosures. Keep established protections intact |

No account, developer analytics, public issue upload, background screenshot capture, forced cloud sync or ongoing clipboard monitoring. For private windows exclude persistent history, session restore, site storage and thumbnails. Explain retained downloads and bookmarks. Test closure and crash paths before making privacy claims.
