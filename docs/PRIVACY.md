# Privacy and connections in 0.8

## Private sessions

Use disposable data until the desktop and physical device checks are complete. Private sessions separate browsing state. Sites, networks, search providers, keyboards, extensions outside the browser and system services may still observe activity.

- **Android 9+** — Menu → profile name → Private. Tabs in one private process share first-party cookies and temporary site storage. JavaScript is on. Third-party cookies, Reddy history, session restore, tab backups, bookmarks and downloads are off. Android 8 does not offer this mode.
- Tap the close icon and confirm, choose End Private, or close the last private tab. Switching profiles or opening another app leaves the private session open by default. To end it on backgrounding, turn on **End in background** in Private session details. This preference lasts for one session.
- Android uses a fresh, randomly named WebView data-directory suffix for each private process. WebView may write data to disk during browsing. A separate process tries to remove expired, marked Chromium directories after exit and on later startup. A live file lock prevents sweeping the active session. Force-stop, crashes and vendor-specific directory layouts can delay or prevent cleanup. A new session never deliberately reuses an expired directory. This is not secure erasure.
- **macOS and Windows** — run the Reddy Private launcher beside the app. Confirm the profile in the native right-click menu. Private startup requires an empty CEF browser cache path. Close all private windows to end the session. Installation data, downloaded files and OS records can remain.

## Request filtering

Reddy's own starter list in `android/res/raw/protection.txt` contains 110 ad and analytics host rules. Desktop packaging derives its rules from the same source. The list ships with the app. There are no online lookups or page content uploads. The shield on Android and the Protection context menu on desktop show totals from the current activity or browser client. Counts represent intercepted requests, not unique trackers or bytes saved.

Rules match host names and subdomains at DNS label boundaries. Main navigations are excluded. Selected same-host YouTube ad paths are filtered. Strict adds analytics paths. A pause applies to the exact page host within the activity or client. Reload after changes. Both engines insert local CSS to hide known ad slots. Counts exclude cosmetic changes. Some redirects, service-worker requests and embedded video ads can escape filtering. No remote filter updates are enabled.

On the main HTTPS YouTube, mobile, music and privacy-enhanced player pages, ad filtering also runs a bundled local script. It removes known ad arrays in recognized player responses and can press the visible player skip button. It has no native bridge, telemetry or remote code source. Pause protection for that host and reload to return to unmodified page behavior. Injection timing varies and video ads can remain.

Android's Shield offers an Ad blocker switch for the current exact host in this session. It overrides the ad request, player and cosmetic rules together. Tracker preferences remain separate. Pause protection disables both layers. Changing the switch reloads the current page unless editing, capture or transfers were detected. Other open tabs may need a reload.

On regular unlocked Android YouTube pages, Shield shows in-memory media event timing and waiting counts. These values cover observed video events only and may include an ad or a user pause. They are discarded with the document. Reddy sends no measurements to a server. Selected blocked ad and analytics endpoints receive an empty response locally.

Android checks the selected page for playing media locally when background playback is enabled. Leaving a regular unlocked profile during video may show the page in a floating window, including surrounding content. Turn off Background playback in Settings to disable automatic picture in picture. Site and OS restrictions can still stop playback. Clean sharing offers removal of common tracking parameters with a choice to keep the original URL. Check the destination before sharing.

## Selected sites

Personal can send a chosen HTTPS address, including its query and fragment, to the matching Reddy Sites application. Choices stay in memory for the current window. The companion uses separate persistent web storage and the external VPN operator may see destination addresses, timing and DNS traffic. Desktop interface checks run locally without network requests. Read [coverage and limitations](NETWORK_SCOPE.md).

## Android network panel

Shield and Settings show Android's current network transport, default routes, DNS server count and Private DNS state when available. No external test is sent. An optional local meter shows changes to the app UID byte counters, which combine every profile including Private. It requires confirmation, is unavailable inside restricted profiles and ends when the panel closes. WireGuard and WARP are separate applications. Reddy provides no VPN gateway or keys. See the [pilot decision](VPN_PILOT.md).

## Cloudflare WARP

Reddy does not run a tunnel or automatically change network settings. Use the [official Cloudflare app](https://one.one.one.one/) on networks where its use is permitted. Cloudflare handles enrollment, consent and connections under its own terms. DNS-only mode resolves names. Device routing requires a connected VPN and depends on the app, platform and network policy. No game, streaming service or latency outcome is guaranteed.

- **Android** — tap the shield. Reddy checks the default network for a VPN transport locally, using ACCESS_NETWORK_STATE. This cannot identify the provider or prove another app is covered. The WARP action opens the official app if installed or its Google Play listing. Verify connection status inside Cloudflare.
- **macOS and Windows** — use the Open Cloudflare WARP launcher in the archive to open the standard application location or Cloudflare's setup page. The start page also links to the official site. No background installation, account registration or automatic connection.

## Verification

1. Run the JVM tests, including a lock-held cleanup attempt, an abandoned session, a symbolic link to a persistent profile, deceptive host suffixes and paused hosts. Verify the C++ tests against the same rules.
2. Android CI uses the normal signed test APK first. A second disposable test-only package serves synthetic responses inside WebView. It checks fresh state, cookie and local storage retention on reload, a blocked ad request, normal exit and process death. No test route is in the distributed APK.
3. Test sign-in isolation with a controlled HTTPS origin and synthetic credentials on each supported platform. Inspect WebView and CEF storage after normal closure, forced termination and restart. Repeat with IndexedDB, cache storage and service workers. Confirm the persistent profiles are unchanged.
4. Check that optional background exit does not affect regular profiles. Test WARP installed, absent, disconnected, connected and with a different VPN provider. Confirm a browser launch never toggles a VPN.

## Other data and network inventory

**Prototype.** The saved HTML has no application-initiated remote requests. Its assets are inline. The optional Node development server only binds to loopback. Search engine selection is visual. Website buttons, addresses and queries resolve to local demo content. No reporting, external sign-in or executable downloads. The host browser and its extensions have independent behavior.

Local storage key `reddy.preview.1` contains user-chosen appearance, engine and demo filter preferences, host exceptions, bookmarks, shortcuts, Space names, optional display name, a note and any selected wallpaper. Storage is unencrypted. Do not supply private data. Tab stacks, recent history, selected Space and recently closed tabs exist only in memory. Clearing the preview's site data removes saved preferences. Moving a standalone file can change the storage scope. A rejected write triggers a warning. The upload accepts local PNG, JPEG and WebP files up to 1.8 MB. Clipboard access occurs only on a manual copy action.

**Android persistent profiles.** Entered addresses load in Android System WebView. Submitted searches go to DuckDuckGo by default or to Google, Bing or Brave Search if selected. The engine and website text size preferences remain on device. Sites may store cookies, cache and DOM data. Android settings and the WebView provider govern additional services such as Safe Browsing. Bookmarks include full URLs and folder names and persist in app preferences. Up to 100 distinct recent page addresses are held in memory by default. Keep after restart saves them in local preferences, including searches. Turning this off removes the saved history list. Clear site data also clears recent history. History deletion does not erase active tabs, bookmark records, download records or independent WebView data. Optional tab recovery includes group names and pin flags. Tabs in the same profile share one data store. By default tabs and up to twelve closed page addresses stay in memory. Optional restoration saves full open URLs, including query strings, in local preferences until disabled or cleared. Only the selected page reloads at startup. Android Download Manager receives confirmed download URLs separately without browser cookies. It may follow redirects and retain records and files outside the app. Clearing site data does not erase downloads. Clearing site data closes tabs and requests cookie, Web Storage and resource cache cleanup. This is not verified secure erasure.

**Desktop CEF experiment.** The launch page is a bundled file with an explicit search form for DuckDuckGo (default), Google, Bing or Brave Search. The local page stores only the engine, text scale, clock appearance and background settings in reddy.start.1 when supported. Changing these has no effect on the CEF address bar. Other navigation and engine connections use the embedded Chromium runtime. The Personal, Work and Study profiles request different persistent directories. Runtime separation still needs testing. The engine's own omnibox behavior and background traffic have not been measured. The build script fetches an archive and published checksum from cef-builds.spotifycdn.com only when invoked with the fetch option.

**Release review.** Before shipping, record endpoint, initiator, data fields, frequency, user control and retention. Review actual offline, startup, idle and browsing traces. A planned connection is not evidence of observed behavior.

| Connection | Expected trigger | Release condition |
| --- | --- | --- |
| Website and search | Explicit navigation or search | Keep the selected provider visible. Disable remote suggestions by default |
| Security and component updates | Version checks or manual upgrade | Verify provenance and integrity, minimize metadata and document timing |
| Filter downloads | Enabled subscription refresh | Approved source and license, bounded download, verified version and fallback |
| DNS and browser safety services | Resolution or security operation | Document provider and precise disclosures. Keep established protections intact |

No account, developer analytics, public issue upload, background screenshot capture, forced cloud sync or ongoing clipboard monitoring. For private windows exclude persistent history, session restore, site storage and thumbnails. Explain retained downloads and bookmarks. Test closure and crash paths before making privacy claims.

### Tab overview in 0.6.0-alpha.2

The Android grid may draw the last eligible normal viewport into a small bitmap. The cache belongs to one activity, has a 3 MiB limit and is cleared on navigation, tab disposal, profile lock, stop and memory pressure. No bitmap is written into session data, history or backups. The grid conceals private and credential-gated tabs, skipped sites and suspected sensitive pages. A local page check reads form and media presence without transmitting content. Dynamic site changes and custom login interfaces may escape detection. Use Private or a locked profile when content must stay out of previews. Recent Android versions disable system task screenshots, and older versions use secure windows.

Desktop tab panels start with a conservative origin or neutral label. Hover and keyboard focus can request one small in-memory JPEG via local CEF DevTools methods for a regular HTTPS root page after a DOM check. No remote debugging port is opened. Navigation or panel closure cancels pending callbacks. Form and media pages fall back to labels. This heuristic cannot guarantee detection of all sensitive content. The browser engine's own tabs and OS previews need separate device review. The automated recordings use a disposable test APK and generated pages only.

### Performance settings in 0.6.0-alpha.3

An explicit Stay Awake choice stores the site origin in this profile’s local preferences. Remove it in Performance. Private browsing never restores sessions or saves these exceptions. Sleeping stores a regular tab’s scroll offset in memory only. A wake reloads its URL. Task measurements stay local. Automatic thumbnail capture uses Android PixelCopy on Android 13 and later. Older secure windows use a neutral fallback.

## Sharing and site restrictions

On Android, preview, copy and share request the image separately over HTTPS without forwarding the WebView cookie jar. Images that require login, redirects, inline data or blob URLs can fail. Limit 12 MiB compressed and 16,384 pixels per axis. Copied and shared images use a decoded PNG up to 2,048 pixels per edge, possibly a single frame. Download image requests the original instead.

An explicit copy or share creates a random, temporary read-only content URI. The provider denies new opens after 15 minutes and attempts deletion then or on a later regular startup. Recipient apps can retain copies. Private mode omits these export actions. Clipboard and system Downloads are outside profile storage.

The Android cookie switch applies to the current WebView profile. Session cookie deletion does not clear persistent cookies or local storage. Cookie controls do not remove existing login tokens held by a running page. Private timeout is opt-in per session. Android may suspend background timers, so the app checks the elapsed time again on return.

Site image restrictions apply to WebView network images. They do not remove rendered content. Autofill preferences tell the OS whether to offer a provider for a view. Reddy does not store passwords. Desktop Private requests disabling password saving, address and card Autofill where CEF exposes writable preferences. Test the installed provider before relying on this behavior.

## Classroom calls and credentials in 0.8 Alpha 9

Android checks the requesting HTTPS origin against the selected tab and current WebView, including any non-default port. The browser asks before requesting a missing Android permission. The request is dropped on navigation, tab disposal or activity stop. The Android prompt covers only the requested microphone and camera. The tab stays out of previews and sleep after approval until navigation or closure. Site controls block future requests. Close an active call tab to stop capture.

macOS requires an active main-frame HTTPS request and a native approval sheet. Windows delegates regular prompts to Chromium. Private profiles reject camera and microphone requests on all platforms. Embedded meetings on another origin may require opening the meeting site directly. Screen sharing has no custom grant path.

Android Autofill is on by default in ordinary profiles and can be blocked per site or profile. The OS provider decides when to suggest or fill credentials. Reddy does not inject passwords into pages or submit forms. Android 14+ WebAuthn in browser mode requires a compatible WebView and a credential provider that recognizes the browser identity. Test with a disposable account and the intended signing certificate. Biometric profile unlock is independent of site sign-in.

### Verification before release

1. Try voice only, camera only and both on test accounts. Deny once, revoke system permission, then block in Site controls. Test switching and navigating during prompts. Check the OS capture indicator after closing the tab.
2. Check Autofill on two unrelated origins. Try cancellation, profile switching, Private, a blocked site and a saved test passkey. Verify the provider displays the correct site. Test biometric cancellation and device-credential fallback.
3. Share a synthetic image with a separate recipient, test copying, and retry the URI after 15 minutes. Test download success, cancel, interrupted retry and file opening on each OS. Verify no permission, form values or private URLs appear in diagnostics.

## Alpha 9 build 58 review

- macOS records up to 100 finished transfers per regular profile in local preferences. Metadata includes the displayed filename, host when available, date, progress and final status. The history excludes full source URLs and local paths. Show in Finder uses the in-memory path for this session. Clear history keeps files and live transfers. Private mode skips persistence. Profile names separate local preferences within one operating-system account. Anyone with access to that account may read the metadata.
- Android tracks OS download IDs per profile. Dates and progress come from DownloadManager. Clearing finished entries leaves device files and the system list intact. Private mode hides the panel. Windows continues to use the Chromium Downloads command.
- The Mac disk image uses ad-hoc signatures unless an identity is configured. Chromium Safe Storage may need renewed consent after installation or an update. Verify the app source before granting access. Never send a Keychain password to support. A signing check verifies integrity and the bundle identifier, without establishing developer trust or notarization.
- Static review covered WebView settings, native capture permissions, shared image URI grants, profile storage, desktop sandbox configuration and APK signer checks. Automated checks do not establish runtime isolation or third-party provider approval. An independent security assessment is outstanding.
