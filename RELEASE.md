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

### Mac Keychain and local packaging

The CI disk image still uses ad-hoc signing. On a trusted Mac, run `security find-identity -v -p codesigning` and set `REDDY_MAC_SIGN_IDENTITY` to the 40-character fingerprint of your installed signing identity before running `python scripts/mac_image.py`. Reuse that identity for the framework, helpers and app across builds. An unavailable identity fails packaging. This does not notarize the build.

Keychain controls access to Chromium Safe Storage. A changed app or an existing entry owned by another app can trigger a prompt even with consistent signing. Verify the app before granting access. Keep the entry intact. Test an upgrade with a sample profile.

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

## Reddy Browser 0.6.0-alpha.9 · Profiles and Mac video fullscreen

Use sample data only. Test the following before sign-off.

- Mac video. In both tab layouts, start a YouTube video and use the player fullscreen button or F. After the escape hint fades, only the page should remain. Try Esc, the player button, switching tabs and closing the owner. Repeat from an existing macOS fullscreen window and from a split. Check the original window, divider and active page after exit.
- Profiles. On desktop, choose the star beside Study to set a local nickname and badge. The actual profile remains in the native menus. On Mac, open Site profile rules in the main menu. A typed HTTPS origin can suggest a different profile. Enter the site in that profile manually. Command-Shift-K covers the window until revealed.
- Android. Choose Browser menu → Switch profile → Manage. Try a nickname, colour, Android Autofill, the one-minute idle cover and the reset preview. The cover is visual only. Use the separate device lock setting for authentication. A reset keeps the fixed profile slot. Downloaded files and OS credentials remain outside the reset.
- Use three disposable identities and compare cookies, tabs, notes, settings and bookmarks after restart. Reset one Android profile and recheck the others. Try cancellation at both origin prompts. Only a bare HTTPS DNS origin can be offered. Private, redirects, paths, queries, fragments, credentials and explicit ports are excluded.
- Keep camera, microphone and location blocked on Android. Test Autofill disabled and device lock cancellation. Check for leaks in Recents, notifications and previews.

### Still open

Full device isolation and reset verification, desktop profile deletion, Windows site routing, timed desktop masking, passkey integration, breach alerts and granular site permission grants remain open. Opening Apple Passwords or a supported Windows browser password manager does not verify sign-in integration.

## Reddy Browser 0.6.0-alpha.8 · Study Spaces

Development builds only. Use disposable links. Spaces share the current profile's cookies. Explicit saves include full addresses, including query strings. Avoid sensitive or signed links.

### Try a study session

1. On Mac, open a lecture and an HTTPS reference in separate tabs. Choose the books button or Command-Shift-J, then Split with tab. Resize, stack or swap. Command-Shift-Y changes the active pane. Command-Shift-E exits the split.
2. Save Space, quit and reopen the named Space from the books menu. Compare the addresses, active side, divider and orientation. Close one pane and check that the other stays open. Try Quick note or select text on an HTTPS page and use the context menu. Private sessions should have no save actions.
3. On Android, choose More → Study → Save tab pair. Hold the tab count to switch. Reopen both tabs from Study after restarting. Try Unpair tabs to release the pair without closing either tab. Test at the 12-tab limit. Check that selected-site routes stay in their separate app.
4. On the desktop start page, choose Study. Save two links and a note, pin it, reopen, search and export Markdown. Preview displays the address locally. Escape should dismiss it without a request. Keep the tab open during the focus timer.
5. In Capture & redact, cancel the chooser, then import a synthetic PNG. Drag to cover a coloured square, crop and export. Decode the saved PNG independently and check that every covered pixel is opaque black. Outline is decoration only. Android supports visible-page capture, blackout and outline on eligible pages. Check cancellation, rotation and navigation during capture on device.

### Limits

Mac native layouts and source notes are separate from the desktop start-page notebook. Windows gets the notebook. Native saved splits are Mac-only. Android shows one page at a time. Reopening preserves explicit URL timestamps and PDF fragments. Actual playback and viewer state depend on the site and engine. Screen selection depends on host support. Real CEF downloads, device capture and exported pixels still need verification.

Linked scrolling, automatic position capture, group restoration, command search, full-page capture and external search or translation providers remain open. No optional provider receives notes or images from these tools.

## Reddy Browser 0.6.0-alpha.7 · Mac window

Use the Apple Silicon test DMG from the matching Desktop CEF build. Quit the old app first. The test build has an ad hoc signature and no notarization. Keep Gatekeeper enabled. Use disposable data only.

- Mac now opens in a Reddy window with native sidebar tabs. Use Command-Shift-S for horizontal tabs, Command-Shift-A for tab search, Command-L for the address bar and Command-Shift-T to reopen a recently closed HTTPS address.
- Use the shield for session counts and per-host filtering. Open the menu to change address bar search or open a different profile. The start page has its own search preference.
- Use Customize to choose Bengal, Twilight or Slate. Right-click a personal shortcut or press F2 on it to edit. Enter ! to search once with another engine.
- Mac provides a session history, local HTTPS bookmarks, current-page media actions, a reading layout and a download menu. Site support varies. Imports from the old Chromium bookmark store, full reader extraction, playlists, PDF position recovery and cross-session download resume remain open. Windows keeps its existing browser frame. Android has a version bump only.

## 0.6.0-alpha.6 · Selected sites and network status

Install the matching Android browser and Reddy Sites builds. Include only Reddy Sites in an existing per-app VPN. Use Shield → VPN and network → Selected sites in Personal. Desktop Protection now reports local interface evidence. No hosted VPN or system kill switch. Review [coverage and pending tests](docs/NETWORK_SCOPE.md).

## 0.6.0-alpha.5 · Android VPN feasibility

Open Shield → VPN and network for local route and DNS information, optional app-wide traffic measurement and separate WireGuard and WARP launchers. Hosting is deferred. Android consent and route setup belong exclusively to the disposable lab app. See the [decision and remaining tests](docs/VPN_PILOT.md).

## Reddy Browser 0.6.0 · Alpha 4

Android now opens the menu above the bottom toolbar. Use Settings → Background playback for supported videos in regular unlocked profiles. Start a video and press Home, or tap Picture in picture in the menu. A floating page can include surrounding content. Playback while locked depends on the device and site.

Use Protection to change filtering and reload the page. Standard includes ad rules and cosmetic filtering. Strict adds tracker paths. Android also has custom controls and a clean sharing preview. Video ads may remain.

## Reddy Browser 0.6.0 · Alpha 3

Android users can open Settings → Performance to opt into Memory Saver, choose an idle interval, exempt the current site, pause background checks and view Task manager. Tap a sleeping tab to reload. Pin important work. A reload needs connectivity and can change the reading position.

On desktop, check Page and settings for supported engine performance controls and Task manager. Tabs → Energy Saver suppresses hover thumbnail capture for this session. Desktop sleep and restoration behaviour depends on the engine. Use disposable test data and keep prior profiles backed up. Device measurements remain pending.

## Reddy Browser 0.6.0 · Alpha 2

Android now has a full-screen tab overview. Tap a card, swipe to close a normal card, tap Undo close, or hold a card to organise tabs. Hold the favicon to drag. Select multiple tabs to group or close them. Recent shows eligible closed origins. Undo reopens an address and restores pin and group metadata, not unsaved form state.

On desktop, open Tabs from the page menu. Try Alt+G for a grid, Alt+V for a resizable vertical panel and Alt+Q for the previous active page. Use Tab, Enter and Escape in the panel. Drag a tab onto Stage left or Stage right to draft a pair, or focus a tab and activate a side button. The selection expires with the panel. Opening two live panes belongs to a later release. A thumbnail may appear on hover or keyboard focus for eligible HTTPS homepages. Test with disposable data. Android debug keys may differ between builds.

## Reddy Browser 0.6.0 · Alpha 1

Use the shield on Android or the page context menu on desktop to review blocked ads and trackers. Host exceptions last for the session. Reddy uses 100 built-in rules and sends no filter lookups to a server.

Private now supports first-party sign-ins, JavaScript and site storage. Android 9+ starts a fresh WebView directory for each private process. Use End Private or close the last tab. On desktop, launch Reddy Private and close every private window to exit. Check the native profile menu. Use test accounts only.

Open Cloudflare WARP separately for device routing. Reddy does not enable a VPN or change DNS. Read [privacy and network details](docs/PRIVACY.md) in the repository before testing.

## Reddy Browser 0.5.0 · Alpha 4

On Android 9+, open Profiles → Private for a restricted session that ends when the activity stops. Cookies, scripts, DOM storage, downloads and session restore are off. Some pages will not work. WebView may leave traces. This mode cannot hide traffic from websites or network operators.

Profiles → Lock uses the device credential. A locked profile closes its window when stopped. Save tabs first. The lock does not encrypt profile files or restrict other people who can unlock the phone.

On an Android page, open Site controls to inspect restrictions, pause recording new visits to this origin for this session, or remove recent visits and closed tab entries. Open tabs, Back lists, bookmarks, backups, cookies and site storage remain. Profile-wide cleanup is a separate confirmed action. Share page is now in Site controls.

Downloads shows byte counts and details. Hiding a transfer keeps the file and leaves any transfer running. Completed files with matching supported MIME types can open through the device chooser.

On desktop, right-click an HTTPS page → Site cookies to request deletion of host-only cookies for the named host. Domain cookies and site storage remain. Page and settings → Clear browsing data is available when supported by the host.

## Reddy Browser 0.5.0 · Alpha 3

On Android 9 and later, tap the profile in the browser menu or hold the tiger icon. Personal keeps the original data. Work and Study each use a dedicated app process, WebView directory and preferences. Android 8 supports Personal only. Profiles share the same OS account, permissions and system Downloads folder. The browser download list includes items tracked since this update.

Save a tab backup from Profiles to keep one manual snapshot per profile. This stores full URLs locally, including searches. Restore adds the tabs without replacing open pages, subject to the 12-tab limit. Clearing profile site data removes the backup. Turning off automatic restore leaves manual backups intact.

Desktop packages include Personal, Work, Study and experimental Private launchers (.command on Mac and .cmd on Windows). Keep them beside the app. Right-click a page to check the active profile. Private leaves the CEF browser cache path empty. Installation data and downloaded files can remain. Use sample data until native isolation and cleanup tests pass. Android profiles are persistent and do not provide private browsing.

## Reddy Browser 0.5.0 · Alpha 2

Type `!` in the Android address bar or desktop start page to choose a provider for one search. Use `!g` for Google, `!d` for DuckDuckGo, `!b` for Bing or `!br` for Brave, followed by a space and your query. The default provider stays unchanged.

Android shows up to five local bookmark and history matches after two characters. Tap a result to open it or use the arrow to edit its address. Addresses with queries or fragments are excluded. Turn this feature off in Settings → Local suggestions. No suggestion requests are sent to search providers. Desktop history and bookmarks remain in the native CEF address bar.

## Reddy Browser 0.5.0 · Alpha 1

Android adds a high-contrast new tab button, an active tab highlight and short incoming tab motion. History, bookmarks and downloads are one tap away in the menu.

On macOS and Windows, choose Center, Split or Minimal under Customize → Layout. Split places the clock beside search on wide screens. Minimal keeps clock preferences for later. The native CEF tab bar and address bar are unchanged.

## Previous changes

Android now reuses the empty start tab when undoing a last-tab close. Tap Settings → Address bar to switch positions. On macOS and Windows, try Customize → Accent colour and right-click a page for supported zoom, find, print, full screen and settings commands.

Android adds Library and tab organization. On desktop, right-click a page outside text fields to access the available Library and Tabs commands. Native desktop verification is pending.

All three start pages offer Munnar, Twilight and Solid backgrounds. Android adds a scrollable tab strip, light menu panels, an engine shortcut, searchable tab cards and switching by swiping across the tab count. Desktop adds a separate Work profile directory selectable with REDDY_PROFILE=work. Profile isolation is unverified.

Experimental builds for testers. Use sample data only. Avoid personal accounts, passwords and payments. No automatic security updates, ad blocker or private mode yet.

- **Android 8+** includes Find in page, Share page, bookmarks, up to 12 tabs, opt-in tab restoration, reopening closed tabs, bookmark management and site data controls. Settings include a choice of search provider and website text size. Android 10+ can queue supported public downloads after confirmation. Uses Android System WebView. The APK uses a temporary test key. It cannot update a different test build in place. Removing a prior installation deletes local data.
- **macOS Apple Silicon** and **Windows x64** use the prebuilt CEF 158.0.6 runtime. The redesigned start page has a local clock, large text and a picker for DuckDuckGo, Google, Bing or Brave Search. Right-click a page to see available tab actions. The CEF address bar remains independent. Extract the entire ZIP. Keep the helper files and notices together. These builds have no verified publisher signature or Apple notarization. If your OS blocks them, leave its protections on. Startup and sandbox behavior still require independent verification.
- **Reddy-Preview.html** is a separate offline UI prototype with sample data. It cannot load websites.

Check the file hashes in SHA256SUMS.txt. For source and build instructions see [the repository](https://github.com/gowthamrdyy/Reddy-browser). Please [report bugs](https://github.com/gowthamrdyy/Reddy-browser/issues/new/choose) with your OS, version and repeatable steps using sample data.
