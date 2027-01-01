# Reddy Browser 1.0.0 · Stable · Build 62

Created by [Gowtham Sree Charan Reddy](https://gowthamrdyy.me/).

This update keeps version 1.0.0 and ships under its own tag so that the earlier files and checksums remain available. Build 61 users should download this revision manually.

- The Orbit icon replaces the tiger on desktop and Android. Android 13+ launchers can use a themed monochrome version.
- The Apple silicon disk image now opens with a two-icon Finder layout. Drag Reddy to Applications and eject the disk. Find the bundled notices in the app under Contents/Resources/Notices.
- Reach Google’s account chooser, Gmail and study tools from the desktop start page. Google handles account selection. Signing in to a website does not sync browser data.
- Open Quick Actions with Command+K on Mac or Ctrl+K on Windows and Android. Commands vary by platform.
- On Mac, switch sidebar layouts, group related tabs by host and reopen recently closed links.
- On Android, save Session Spaces, set site text zoom and float supported videos over other tabs. Spaces share profile cookies. Use separate profiles for separate sign-ins.
- Android update checks now skip prereleases.

## Installing

Choose Reddy-Android.apk for the browser. Reddy-Sites.apk is a separate companion. Both release APKs use the project's pinned signing identity. Back up local data before upgrading. If Android reports a signature conflict, stop and check which build you installed.

Reddy-Mac-arm64.dmg is for Apple silicon. The app is ad-hoc signed and lacks Apple notarization. Reddy-Windows-x64-Setup.exe is unsigned. ZIP packages include profile launchers. Reddy-Preview.html is an offline design demo.

Compare the file digest against SHA256SUMS.txt. Keep OS security protections enabled. If installation is blocked, wait for a trusted signed build.

## Known limits

Stable identifies the release channel. There is no automatic security patch installation. Independent security review, real-device account and meeting tests, and full credential integration remain open. Use sample data and a maintained browser for sensitive activity. Browser data transfer is manual.

## Build 62 checks

[The release workflow](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53095886744) passed the desktop builds, Mac window test, disk image verification, Android 14 emulator test, both signing identity checks and checksum verification. [Download the release](https://github.com/gowthamrdyy/Reddy-browser/releases/tag/v1.0.0-build.62) or see the [Mac installation guide](README.md#install-on-mac).

## Earlier builds

### Reddy Browser 1.0.0 · Stable · Build 61

Created by [Gowtham Sree Charan Reddy](https://gowthamrdyy.me/).

- Reach Google’s account chooser, Gmail and study tools from the desktop start page. Google handles account selection. Signing in to a website does not sync browser data.
- Open Quick Actions with Command+K on Mac or Ctrl+K on Windows and Android. Commands vary by platform.
- On Mac, switch sidebar layouts, group related tabs by host and reopen recently closed links.
- On Android, save Session Spaces, set site text zoom and float supported videos over other tabs. Spaces share profile cookies. Use separate profiles for separate sign-ins.
- Android update checks now skip prereleases.

## Installing

Choose Reddy-Android.apk for the browser. Reddy-Sites.apk is a separate companion. Both release APKs use the project's pinned signing identity. Back up local data before upgrading. If Android reports a signature conflict, stop and check which build you installed.

Reddy-Mac-arm64.dmg is for Apple silicon. The app is ad-hoc signed and lacks Apple notarization. Reddy-Windows-x64-Setup.exe is unsigned. ZIP packages include profile launchers. Reddy-Preview.html is an offline design demo.

Compare the file digest against SHA256SUMS.txt. Keep OS security protections enabled. If installation is blocked, wait for a trusted signed build.

## Known limits

Stable identifies the release channel. There is no automatic security patch installation. Independent security review, real-device account and meeting tests, and full credential integration remain open. Use sample data and a maintained browser for sensitive activity. Browser data transfer is manual.

## Previous releases

## 0.8.0-alpha.9 · Build 58

- Open the tab overview for a new animation on Android, macOS and Windows. On Mac, search two-column cards by title or host and create tabs directly from the panel.
- Mac Downloads retains up to 100 finished entries per regular profile. Android shows dates and lets you clear finished history. Clearing history preserves files.
- Android reports local WebView passkey support separately from provider approval. The Mac Edit menu opens Apple Passwords where installed. Automatic macOS credential filling remains pending.
- The Android performance probe separates older builds from the newer image fixture and waits for scrolling, sleep and wake events. Performance measurements require an emulator run.
- Manual checks remain for meeting audio and video, third-party credential providers, sharing to another app, downloaded files and signed upgrades. Use disposable accounts.

## 0.8.0-alpha.9 · Meetings and sign-in

- Android and macOS ask before granting a matching HTTPS site camera or microphone access. Android also requires system permission. Windows uses Chrome-style prompts. Private sessions reject capture. Closing the tab ends access. Check calls with disposable accounts on all three platforms.
- Android enables system Autofill on eligible pages. On Android 14+ browser WebAuthn also needs compatible WebView and credential-provider approval. Profile lock supports strong biometrics or device credentials on Android 11+. Windows exposes password saving and address Autofill settings if supported. Apple Passwords remains a shortcut on macOS.
- Android 8 and 9 now queue supported direct HTTPS downloads to app-specific storage. Uninstallation removes these files. Android 10+ continues to use public Downloads. Signed-in transfers and streaming manifests remain outside this path.
- Build Tools 35.0.0 and a digest-checked AndroidX WebKit dependency support the new APK. The performance comparison reports missing Android launch timers as unknown. The emulator probe checks read-only image handling inside the app.
- Pending release checks include recipient-app paste/share, physical download and upgrade tests, OS permission revocation, provider enrollment, calls, sandbox checks, battery measurements and independent security review. See docs/PRIVACY.md.

## 0.8.0-alpha.8 · Site controls and mobile downloads

- On Android, hold an HTTPS link or image. Linked images can present both sets of actions. Background tabs load when selected. Text selection keeps the native menu. Private sessions do not expose these download, copy or share actions.
- Download image/link uses Android 10+ Downloads for supported direct files. Extensionless URLs require a suitable HEAD response. No automatic credential forwarding. See Downloads for HTTP and storage errors and a confirmed retry for known types.
- Site controls and Settings → Website restrictions manage network images, Autofill and downloads. Camera, microphone and location stay blocked. Settings → Cookies and storage controls the current profile. Private sessions can expire after five minutes away.
- On desktop, right-click an HTTPS page for Site permissions and cookies. Block or reset individual content settings and reload the site. macOS and Windows warn on common executable suffixes. These checks do not scan file contents.
- CEF 158.0.7 (Chromium 158.0.8127.108) for macOS ARM64 and Windows x64. CI compares the pin to shared stable kits. Android uses the installed WebView provider.
- Release checks outstanding: real image paste and sharing, authenticated downloads, native save/cancel and upgrade tests, credential-provider behavior, cache cleanup, browser engine sandbox verification, physical performance and battery. No claims of a completed external security audit or universal media saving.

## 0.8.0-alpha.6 · Mac download and clipboard hotfix

- Control-click or right-click an image for Copy Image, Copy Image Address or Save Image As. Links have separate Copy Link Address and Save Link As commands. Image copying requests the decoded picture, separate from copying its URL.
- Regular profiles accept same-origin HTTPS blob downloads alongside normal web files and local start-page exports. An AppKit Save As sheet selects the destination before CEF writes the file. Private profiles do not offer the new file-save actions.
- No changes to streaming extraction or site codecs. Check on macOS with an ordinary image, a PDF link, a generated file and a cancelled save. Sites that suppress the context menu or draw images into a canvas may not expose an image source.

## 0.8.0-alpha.6 · Media detection, file saving and playback fallback (4–6)

- Detect direct HTTPS audio/video and player source alternatives without requiring a separate download anchor. Observe nested player changes. Keep the control out of video fullscreen, PiP and Private. Manual access is available from Mac Downloads and Media, desktop context menus and the Android browser menu.
- Right-click a browser-saveable HTTPS player on desktop for a native original download. Same-origin files use the normal download flow. Cross-origin player files use a user-selected destination when available and require server permission for the fetch. Open original is the fallback. Android 10+ asks for confirmation before submitting a validated direct file URL to DownloadManager.
- Preview errors leave the original file available. YouTube streams offer help locating the site's own offline control. No separate local MP4 is produced from YouTube streams. No HLS/DASH extraction, DRM handling or transcoding. Site WebCodecs failures require a reproducing page. Test actual CEF/WebView transfers, codec support and prompt behavior before release.

## 0.8.0-alpha.3 · Combined Alpha 1–3

- Standard ships 3,850 local domain rules and blocks listed ad redirects, scripted cross-site windows without a matching click, and transparent full-window ad links. The per-site pause remains available for sign-in and other compatibility issues. Rules are refreshed at build review, with attribution in THIRD_PARTY_NOTICES.md. No remote code runs.
- Strict adds main-page limits on canvas export, WebGL renderer disclosure and direct WebRTC connections. These are best-effort page scripts. Earlier scripts, subframes and other APIs can still fingerprint. Pause and reload if a call or editor fails.
- Desktop Strict rejects HTTP navigations and mixed HTTP requests. The page context menu offers DNS-over-HTTPS presets only where CEF exposes writable global preferences outside private mode. Checkmarks describe configured preferences, not verified resolver traffic. Android retains HTTPS-only browsing and opens system Private DNS settings on supported devices.
- Meadow is the initial wallpaper for fresh regular profiles. Existing choices and private backgrounds are preserved.
- Native checks pending for real ads and playback, DNS behavior, login windows, calls and all three installers. Cookie consent stays user-controlled. No automatic rule subscription or custom desktop resolver editor yet.

## 0.7.0-alpha.15 · Combined Alpha 7, 13, 14 and 15

- Scrolling uses native trackpad momentum and vertical mouse wheels can move overflowing Mac tab rows. Android coalesces preview work after a scroll and requests an available same-resolution higher cadence while interacting, subject to OS policy and power settings. The desktop start gallery supports keyboard travel, contained scrolling and reduced motion.
- The download panel recognizes explicit same-origin media alternatives associated by accessibility attributes. Newly listed qualities keep the existing preview. Mac adds progress bars and limits redraw frequency. Android groups transfers and shows sampled rate and estimated time when available. Windows uses CEF's download UI. No streaming extraction or conversion.
- Three original 3840 × 2160 landscapes join the 19 existing photos. Zenith, Zephyr and Zinnia are rendered from paths. Reproduce with Node and sharp via scripts/vector_themes.cjs. Lantern remains the default. The existing photos are still upscaled in packaging.
- Hidden tabs stop polling for YouTube skip controls. Twelve idle players now share one download-link query per refresh. The Android performance job uses Alpha 12 as the baseline, one and ten tabs, five runs each. Its frame timings are not physical FPS or battery measurements.
- Release checklist still needs this revision's native CI and manual hardware checks for gestures, video resizing, playback and upgrades. This build is an alpha, not a verified stable release.

## 0.7.0-alpha.12 · Playback, downloads and verification (10–12)

- The Save media panel separates video from available audio files and sorts labeled qualities highest first. It shows browser-reported dimensions and duration, publisher-supplied size when available, and a fallback for failed previews. No conversion, manifest capture or streaming-site extraction. Fullscreen, PiP, private sessions and encrypted media stay excluded.
- macOS Media, Windows right-click Playback and Android menu Playback support play/pause, speed and 10-second seeks on standard HTML media. Camera streams are excluded. PiP support depends on the player and platform. Android samples the active video aspect ratio for the floating window and can retry failed media transfers. File names are sanitized.
- Lantern is the fresh install default on Android and desktop. Explicit wallpaper choices persist. No artwork changes.
- CI checks real Chrome downloads via a disposable HTTPS fixture for video and audio, plus desktop packaging and Android tests. Verify actual site support, long playback, slow connections, PiP and power usage on devices before release. Alpha 7 remains separate.

## 0.7.0-alpha.9 · Alpha 8 and 9 only

- Save media appears at the bottom right for eligible HTTPS media. The control uses same-origin download links matching the player, grouped links in a figure, publisher data-download or data-media-for attributes, and direct media documents. Quality labels come from the source. Audio requires a separate downloadable file. No conversion or extraction.
- Tap to preview and choose a file. Downloads use the existing platform flow. Android 10+ requires a supported media MIME type. A server that requires session cookies or returns an unsupported type may prevent saving.
- The panel closes on fullscreen, PiP or tab hiding. Streaming manifests, blob players, encrypted media, nodownload and private sessions are excluded. Android settings persist per profile and site. Desktop right-click → Protection controls are session-only. Hide on this page lasts until reload.
- Native playback, real site coverage, system fullscreen and device download behaviour still require verification. Alpha 7 is separate.

### Alpha 6 appearance update

The desktop search field stays horizontally centered for every wallpaper. New desktop profiles start with Lantern. Existing selections, manual accent overrides and private mode remain separate. Mac tints the native tab strip and toolbar. Windows uses the palette on the start page. Android samples the wallpaper hue for its controls.

The CI jobs render all 19 wallpapers at a minimum of 3840 × 2160 before packaging, preserving aspect ratios. The sources range from 735 to 2048 pixels wide. These are sharpened upscales. Native detail still depends on the original. Android chooses a decode size based on screen and heap. Local builds without the render step keep the original images.

## 0.7.0-alpha.6 · Combined Alpha 4–6 preview

- Alpha 4 · Mac top tabs have one New Tab button beside the last tab. It stays at the visible edge on overflow. The selection indicator retargets during rapid switching. Native hover, tab entrance and rail transitions respect Reduce Motion. Only the controls animate. Android adds selected-chip motion. Windows and Mac share new tab page transitions.
- Alpha 5 · Mac and Android reuse one matching Google suggestion response for up to 15 seconds within an editing session. Online suggestions still require opt-in. On desktop, dwelling on a bundled theme for 160 ms starts one local image decode. Leaving the control or hiding the page drops the reference. No speculative visits to external sites.
- Alpha 6 · Desktop appearance settings can reduce new tab effects and disable theme preloading. Android can follow system Battery Saver in addition to manual Energy Saver. Both new options default off.
- Verification · Check one and twelve tabs, repeated keyboard switches, sidebar changes, media playback, Reduce Motion and private browsing on actual devices. Frame pacing and energy impact remain unmeasured.

## 0.7.0-alpha.3 · Combined Alpha 1–3 performance preview

- Startup: Android defers page CSS, player filtering, video timing and PiP helpers until needed. The desktop start page begins decoding a selected bundled image before the personal gallery is ready.
- Memory: Android caps preview allocations according to the device and Java heap, drops the hidden wallpaper under memory pressure and rotates through eligible background pages one document check per scan. Timeouts are minimum idle times. More eligible tabs can take additional scan intervals. The existing protection checks and 12-tab limit remain. Task Manager separates loaded, sleeping and deferred tabs.
- CPU and rendering: hidden start pages stop their display timers. Study schedules ticks only during a focus session. Mac skips redundant title, loading and list-size updates and skips hover captures in Low Power Mode. The CEF tab panel waits 180 ms before requesting an eligible thumbnail and rechecks focus, privacy and cancellation. Android media polling reuses the installed document helper.
- Verification: compare cold/warm launch and switching on the same hardware, with one and ten tabs. Check media, unsaved forms, private restore, wallpaper recovery, and hover cancellation. These are scheduling and cache changes. Native frame time, process memory, battery and GPU savings are unmeasured. Desktop tab discarding remains engine-managed. Existing 0.6 release blockers remain open.

## 0.6.0-alpha.15 · Combined Alpha 14 and 15

Test build only. Use sample data. No stable tag, Apple notarization or Windows publisher signature.

- Mac starts with top tabs. Switch to the 56-point rail or use the floating tab list to keep page width fixed. Fullscreen uses a single target frame. Recheck live YouTube playback, visual quality and flashes on hardware.
- Android and desktop ship 19 local themes. Customize → My wallpapers on desktop, Settings → Background on Android. Private windows use neutral backgrounds. Artwork is distributed with the owner's permission and is excluded from the code licence.
- Desktop Customize → Encrypted link transfer and Android Profiles → Import encrypted backup support file-based transfer. Use a unique passphrase and send it separately. Desktop imports up to six safe links into free shortcut slots. Link-only imports on Android leave history, settings and sessions intact. Older builds cannot read link-only exports.
- Android offers manual recovery after a foreground renderer crash. PiP recovery stops at four seconds. Test artifacts keep temporary signatures. Never uninstall an existing profile to work around an update error.

Before stable, verify the persistent Android identity and an actual previous-version upgrade, physical device playback and power, desktop launch, private cleanup and recovery. QR pairing, full desktop profile restore, desktop automatic updates and a hosted VPN remain outside this build. See [signing setup](docs/RELEASE_SIGNING.md).

## 0.6.0-alpha.13 · Combined Alpha 12 and 13 test build

- Android Settings → Browser updates offers optional daily GitHub checks and a manual check. The system handles installation. No silent updates. Checks stay off in Private and locked profiles.
- Android Profiles → Export encrypted backup saves bookmarks, folders, tab URLs with groups and pins, Study items, saved history when enabled, search engine and selected display preferences. Use a unique passphrase of at least 12 characters. Quick Share can transfer the encrypted file. Send the password separately. Import merges bookmarks and replaces listed settings, Study and the tab backup after confirmation. Choose Restore backup to open imported tabs. Photos, web data, passwords, downloads, lock state and site rules are excluded.
- Failed supported downloads can restart from the beginning. Android adjusts foreground media polling and PiP recovery. YouTube ad telemetry rules respect site exceptions. Check real playback, pauses and buffering before relying on it.
- Desktop changes include lazy photo thumbnails, an opaque first-run dialog and shorter Mac selection transitions. The release workflow collects the Apple Silicon DMG, Windows user installer and portable ZIPs. No Apple notarization or Windows publisher signing.
- Actions test APKs still have temporary identities. Never remove an old installation with valuable data to resolve a signature error. Published APKs require a persistent signer. See [release setup](docs/RELEASE_SIGNING.md).
- Still open: direct QR pairing, full cross-platform backup, desktop automatic updates, real-device privacy and media checks, battery benchmarks and wider safe previews. Existing preview restrictions remain.

## 0.6.0-alpha.11 · Personalization

- Mac and Windows start pages now offer first-use setup, a filter for Customize, four finishes, custom accent contrast, reorderable start-page tools and optional local shortcut icons. The nickname does not create a new profile.
- On Mac, the bundled start page can tint the native frame. Hover previews reuse the guarded CEF home-page capture path. Private, loading and sensitive pages stay masked. The Downloads popover shows session transfers, rates and controls.
- On Android, the setup row is dismissible. Settings can match the toolbar and active tab to the photo or disable tab motion.
- Optional Google suggestions in Mac and Android address bars send eligible input to Google after a short pause. This stays off initially and in Private. Results open a Google search. Local matches remain available if the service fails. Windows and the desktop start-page search retain local matches.
- Test before release. Check a fresh profile, restart, imported photos, Private, keyboard navigation, reduced motion, pausing a transfer and switching tabs during hover. Check network traffic with suggestions disabled and enabled. Verify that old results disappear on blur or profile changes. Native builds, smoothness and online suggestions need runtime verification.

## 0.6.0-alpha.10 · Personal wallpaper gallery and Mac tab performance

- Desktop start page. Use Customize → Add photos. Up to 20 PNG, JPEG or WebP files stay in the local profile. Import the personal pack with unchanged names for curated typography and accents. The pack is distributed separately. Private does not open the gallery. Settings JSON includes shortcut URLs and excludes photos, passwords and history. Keep it private.
- Mac. Reuse tab controls on loading events, respect Reduce Motion, and suggest matching HTTPS bookmarks and visited pages without queries or fragments. Downloads group by status in the current session.
- Android. Choose a document under Background → Choose photo. Keep the original file available. The title and search surface adapt to the photo.
- Check before release. Switch 20 times with 12 tabs and compare control identity. Test both layouts, keyboard suggestion selection, completed and cancelled downloads, and private mode. Check profile isolation and restart with photo storage disabled. Native measurements, complete browser backups and device pairing remain pending.
- v0.7 planning targets macOS, Windows and Android. iOS and iPadOS are out of scope.

## 0.6.0-alpha.9 · Profiles and Mac video fullscreen

Local AppKit tests passed for both tab layouts, fullscreen content bounds, stale exits, switching away, split restoration and exact-origin profile rules. These fixtures use native stand-in views. Actual YouTube playback, the macOS Space animation and CEF integration require a built DMG. JavaScript, Python, Android model tests, APK assembly and portable desktop checks passed.

The [alpha.8 desktop build](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52918573549) passed. The [Android emulator](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52918573482) exposed the launcher instead of Example Domain after navigation. The cause remains unknown. The next run uses an explicit memory size, non-incremental install and numeric exit diagnostics. All page assertions remain in place.

## 0.6.0-alpha.8 · Study Spaces

The Mac fixture passed 20 selections across 12 native stand-ins, a split closure, private save refusal and a saved layout reload with URL positions and reuse. The desktop controller tests cover conflict detection, private startup, preview dismissal, denied capture and scaled blackout coordinates with a simulated canvas. Android model tests cover paired URLs, capacity, private gates and pinned notes. Local development APKs assembled. Full CEF and phone checks remain open. See [Study checks](RELEASE.md).

The [alpha.7 Mac build](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52917133604) succeeded after the property fix. Older entries below describe earlier revisions.

## 0.6.0-alpha.7 · Mac window and desktop start

[The Mac tab lifecycle test and Windows build passed](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52916011200). Xcode stopped the Mac build on 16 implicit Objective-C properties. The three AppKit classes now explicitly synthesize those properties. The standalone window test also enforces the Xcode property warning. Verify the new CEF build and DMG on Actions.

Local checks passed for the AppKit test window with twelve stand-in views, twenty selections and one closure, the address parser, desktop policies, JavaScript, Python, Android logic and development APK assembly. A sandboxed local screenshot attempt produced no image. The AppKit test does not run Chromium. Verify the new CEF artifact, website compatibility and rendering on a Mac before sign-off. See [Mac test steps](docs/BUILD_MACOS.md).

## 0.6.0-alpha.6 · Selected sites and network status

Install the matching Android browser and Reddy Sites builds. Include only Reddy Sites in an existing per-app VPN. Use Shield → VPN and network → Selected sites in Personal. Desktop Protection now reports local interface evidence. No hosted VPN or system kill switch. Review [coverage and pending tests](docs/NETWORK_SCOPE.md).

## 0.6.0-alpha.5 · Android VPN feasibility

Open Shield → VPN and network for local route and DNS information, optional app-wide traffic measurement and separate WireGuard and WARP launchers. Hosting is deferred. Android consent and route setup belong exclusively to the disposable lab app. See the [decision and remaining tests](docs/VPN_PILOT.md).

# Status · 0.6.0-alpha.4

Local APK and synthetic probe builds, JVM, C++, Python and Node checks passed. Review Android menu placement at large font sizes, live playback on Home and screen lock, YouTube ad formats and desktop CEF builds before sign-off. No remote filter updates.

# Status · 0.6.0-alpha.3

Local test APK, both comparison fixture APKs, JVM, C++, Python and preview checks passed. The previous Android run returned to the launcher after loading example.org. Preview capture changed and crash logging was expanded. The cause and fix remain unverified. Review the new CI runs independently. See [measurements and platform limitations](docs/PERFORMANCE.md).

# Status · 0.6.0-alpha.2

Local APK, synthetic probe APK, JVM policy and session checks, Python fixtures, C++ tab order tests and preview checks passed. The Android switcher uses a bounded in-process viewport cache. Site classification is conservative but cannot guarantee detection of every dynamic sensitive page. Device review remains open.

CEF Views adds an independent grid and resizable vertical window alongside Chrome-style tabs. Keyboard focus and hover request one transient thumbnail on eligible root pages. Verify the packaged hosts, focus and activation on both systems. The grid can stage two tab IDs for a later split. Verify pointer release, scaling and thumbnail reliability on real systems. Review Android emulator recordings and manual gesture, rotation, lock and accessibility results before sign-off.

# Status · 0.6.0-alpha.1

Local developer checks passed for WebView APK building, alignment and signing, the separate test-only APK build, JVM logic including directory cleanup, 24 Node tests, 11 Python tests and 57 C++ assertions. The previous 0.5.0-alpha.4 emulator, project checks and desktop builds passed on a92e2ab.

Verify the current emulator and native CEF builds in Actions. Still pending are physical device and desktop runtime checks, private profile residue inspection across WebView versions, memory pressure and visual accessibility checks. Cloudflare handoff needs testing with and without the official app installed. No public release or stable signing keys.

## Previous evidence · 0.3.0-alpha.1

| Target | Evidence | Next check |
| --- | --- | --- |
| Android | Test APK compiled against API 34 with JDK 17. 32 URL checks passed. APK alignment, v2/v3 signatures and the Internet-only permission list verified. | [Android 14 emulator passed](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52459389864) for launch, tabs, HTTPS, opening Find and bookmark recovery. Test physical devices, process recovery and cookie removal. |
| macOS and Windows | [Release builds and output checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354261347) passed on Apple Silicon and Windows x64 with the prebuilt CEF 158.0.6 SDK. Five native path checks and four Python fixture/manifest tests passed. | Verify startup, sandbox, profile directory, redirects and bundled helper apps. |
| React preview | Type-check and both standalone builds passed. 15 tests passed, including server rendering for five themes and 21 settings categories. | Complete interactive browser testing, accessibility review and real screenshots. |

The current checks do not prove runtime isolation, website compatibility or production security. There is no stable release or extension store integration. [Project checks](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354061981) built the Android APK and exercised the automated tests. The manual alpha workflow packages both desktop apps with their notices. There are no signed desktop installers.
