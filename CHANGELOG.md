# Reddy Browser 1.0.0 · Stable · Build 63

- New blue and turquoise Kingfisher R for Android launchers, Mac and Windows, the website and the illustrated installation guide.
- Added a mountain sunrise and an interactive Kingfisher to the public homepage. Skipping the intro, opening a direct link or preferring reduced motion takes visitors straight to the site.
- Refreshed screenshots, keyboard controls, touch interactions and the release links. Manual installation is required. Build 62 remains available.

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

# Changes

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

- Hide Mac tabs, toolbar, window buttons and split controls during page fullscreen and restore the layout on exit.
- Add profile badges to desktop start pages, Mac origin suggestions and a manual privacy cover. Expose password manager shortcuts when available.
- Add Android profile appearance, reset preview, exact-origin switch confirmations, Autofill controls and a manual or timed Privacy Screen.

## 0.6.0-alpha.8 · Study Spaces

- Add resizable Mac split panes, named HTTPS layouts and source notes.
- Add paired Android tabs with capacity checks, a focus timer, notes and visible-page capture.
- Add desktop start-page notebooks with search, Markdown export, a timer and local screenshot editing.

## 0.6.0-alpha.7 · Mac window and desktop start

- Embed CEF Alloy tabs in AppKit with native navigation, tab search, layout switching, protection, profile launch, bookmarks, current-page tools and session transfers.
- Replace the start page selectors with a keyboard picker, theme samples, accent swatches and segmented controls. Add editable shortcuts.
- Supply Windows IP Helper prerequisites and exercise the Mac frame in CI.

## 0.6.0-alpha.6 · Selected sites and network status

Install the matching Android browser and Reddy Sites builds. Include only Reddy Sites in an existing per-app VPN. Use Shield → VPN and network → Selected sites in Personal. Desktop Protection now reports local interface evidence. No hosted VPN or system kill switch. Review [coverage and pending tests](docs/NETWORK_SCOPE.md).

## 0.6.0-alpha.5 · Android VPN feasibility

Open Shield → VPN and network for local route and DNS information, optional app-wide traffic measurement and separate WireGuard and WARP launchers. Hosting is deferred. Android consent and route setup belong exclusively to the disposable lab app. See the [decision and remaining tests](docs/VPN_PILOT.md).

## 0.6.0-alpha.4.3 · Development

- Add Android PiP Play and Pause actions. Remember the active video before Home, recover transition pauses during a bounded window and stop retrying after user input.
- Return local empty results for selected blocked YouTube ad and telemetry requests instead of HTTP 403. Keep player and media requests untouched. Show observed startup and buffering events in Shield.
- Exercise the playback clock after Home in the disposable Android probe. Live YouTube latency and phone-specific PiP behavior still need device verification.

## 0.6.0-alpha.4.2 · Development

- Add a per-host Android ad switch to Shield, keeping tracker controls separate.
- Parse each Android request URL once and avoid rescanning JSON text in the shared player filter.
- Frame the playing video in Android picture in picture, restore the layout on exit, and try one resume after a transition pause. Fullscreen video uses the native custom view.
- Test Home, PiP exit, manual pause and playback startup on a device. Site restrictions and WebView behavior can still stop playback.

## 0.6.0-alpha.4.1 · Development

- Filter recognized YouTube player responses and use visible skip controls on Android and desktop. Reload after pausing protection.
- Refresh eligible Android previews before the grid takes focus. Restore checks on resume and same-document navigation. Add directional tab transitions and a miniature start page.
- Live YouTube coverage, Android visual review and packaged desktop behavior need device checks.

## 0.6.0-alpha.4 · Development

- Refresh the Android start page, lower menu, settings and typography. Bundle Inter on Android and the desktop start page.
- Add Android video fullscreen handling, optional picture in picture and background playback for supported sites.
- Share ad placement CSS and expand local rules on Android and desktop. Add strict tracking protection and Android clean sharing.

## 0.6.0-alpha.3 · Development

- Defer the Android start surface until needed. Add opt-in static article sleeping, site exceptions, wake, Energy Saver and measured app diagnostics.
- Use asynchronous, bounded viewport copies on Android 13+ and neutral cards on older secure windows.
- Expose supported CEF task and performance commands and an option to skip desktop hover capture.
- Add paired Android performance probes and a reproducible session decode benchmark.

## 0.6.0-alpha.2 · Development

- Replace the Android tab list with a searchable grid, gesture controls, selection and memory-only previews.
- Add a CEF Views tab picker, keyboard navigation and recent-tab tracking.
- Add a test-only 12-page emulator exercise and light and dark screen recording workflow.

## 0.6.0-alpha.1 · Development

- Share bundled host rules across WebView and CEF. Count blocked subrequests and support session exceptions.
- Isolate Android private session storage. Support JavaScript, first-party cookies, temporary site storage and optional background exit.
- Check for a nonpersistent desktop private context before launch. Skip private start page preference writes.
- Add an Android connection panel and user-initiated Cloudflare WARP handoffs on all three platforms.

## 0.5.0-alpha.4 · Development

- Android adds optional device credential gates, experimental restricted private sessions and controls for visit history by HTTPS origin.
- Review download progress, open supported files and hide entries without deleting files.
- Desktop adds a host-only cookie removal action and an engine-provided browsing data dialog where supported.

## 0.5.0-alpha.3 · Development

- Switch Personal, Work and Study on Android 9+. Save and restore a manual tab backup per profile.
- Desktop archives add profile launchers and an experimental in-memory CEF browsing mode.
- Android smoke coverage now includes profile settings, bookmarks and manual backup recovery.

## 0.5.0-alpha.2 · Development

Type `!` in the Android address bar or desktop start page to choose a provider for one search. Use `!g` for Google, `!d` for DuckDuckGo, `!b` for Bing or `!br` for Brave, followed by a space and your query. The default provider stays unchanged.

Android shows up to five local bookmark and history matches after two characters. Tap a result to open it or use the arrow to edit its address. Addresses with queries or fragments are excluded. Turn this feature off in Settings → Local suggestions. No suggestion requests are sent to search providers. Desktop history and bookmarks remain in the native CEF address bar.

## 0.5.0-alpha.1 · Development

Android adds a high-contrast new tab button, an active tab highlight and short incoming tab motion. History, bookmarks and downloads are one tap away in the menu.

On macOS and Windows, choose Center, Split or Minimal under Customize → Layout. Split places the clock beside search on wide screens. Minimal keeps clock preferences for later. The native CEF tab bar and address bar are unchanged.

## 0.4.0-alpha.4 · Local development

- Reopening the last closed Android page reuses a single empty, unpinned, ungrouped start tab. Smoke checks verify the tab count before saving and after relaunch.
- Android Settings can move the address bar and loading indicator above or below the page. The preference survives restarts.
- macOS and Windows add a Page and settings menu for supported native commands. The start page remembers Rose, Ocean or Forest accents.

## 0.4.0-alpha.3 · Local development

- Android Library includes searchable recent history, saved bookmark folders and live system download status. Keeping recent addresses across launches is optional.
- Organize Android tabs by pinning, duplicating and grouping. Restore tabs retains group and pin metadata.
- The macOS and Windows page context menus expose supported native Library and group commands plus per-tab mute.

## 0.4.0-alpha.2 · Local development

- Android saves the restoration choice and tab snapshot together before dismissing confirmation. The emulator test now distinguishes missing session data from a failed page load and tests disabling restoration.
- Android adds a scrollable tab strip with individual close controls and a setting to hide it. The tab overview scrolls to the active tab.
- macOS and Windows add a contextual Tabs submenu and keyboard controls for supported CEF actions. Start page settings now control clock visibility, time format, dimming and blur.

## 0.4.0-alpha.1 · Local development

- Android keeps open WebViews attached, pauses and hides inactive pages and shows tab origins and close actions in a light switcher. Swipe the count for adjacent tabs. Settings and browser tools use grouped panels.
- Android and desktop start pages offer Google, DuckDuckGo, Bing and Brave Search. Desktop preferences use local storage when available. The desktop host uses a light background before page paint.
- Offline UI study only: Alt+A opens a searchable card overview. Use arrows and Enter to switch, close individual tabs or reopen the last tab. Alt+[ and Alt+] cycle through the current Space.

## 0.3.0-alpha.5 · Local development

- Android, macOS and Windows start pages offer Munnar, Twilight and Solid. Android remembers the selection.
- The desktop hosts accept a fixed Work profile at launch. Storage isolation still needs runtime testing.
- Android can filter tabs by title or origin and close background tabs without switching.

## 0.3.0-alpha.4 · Local test build

- On macOS and Windows, choose a search provider at submission and switch to large text on the start page. Desktop builds now run on relevant main branch pushes.
- Select a search provider and adjust website text across open and future tabs in Android Settings.

## 0.3.0-alpha.3 · Local test build

- Android 10 and later can confirm selected HTTPS downloads in a native dialog. Android Download Manager handles transfers. No extra app permissions.
- Improved desktop start page keyboard navigation and narrow window layout.
- Redesigned the project site with original tiger artwork, a self-hosted Inter font and a responsive layout.

## 0.3.0-alpha.2 · Local test build

- Added optional tab recovery, in-memory reopening of closed pages and bulk bookmark removal on Android.
- Restored pages load only when selected. Site cleanup clears both tab lists and keeps bookmarks.

## 0.3.0-alpha.1

- Added Find in page and Share page to Android.
- Added a device test for navigation, tabs, bookmarks and the find dialog.
- Added desktop archives, an Android APK, an offline UI study and checksums to the gated GitHub prerelease workflow.

## 0.2.0-dev

- Adopted prebuilt CEF for macOS and Windows and added a separate Android System WebView application.
- Added Android HTTPS navigation, a local New Tab screen, tabs, bookmarks and data cleanup.
- Added an MIT license, community documentation, issue forms, tests and GitHub Actions workflows.

## 0.1.0

Added a separate React and TypeScript interaction study, original tiger studies and icon exports, bundled landscapes, local demonstration pages and automated checks.
