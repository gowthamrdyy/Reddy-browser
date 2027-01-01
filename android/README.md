# Android developer build

The Android target uses native Java views and Android System WebView. The operating system supplies and updates the web engine. There is no Chromium checkout, CEF runtime or JavaScript-to-native interface in this target.

## Build on macOS or Linux

Install JDK 17, the Android SDK with platform 34 and Build Tools 35.0.0, Bash, zip and OpenSSL. Set `ANDROID_HOME` to the SDK root and make the JDK 17 tools available on PATH. These versions match the inspected developer build. The script uses SDK command-line tools directly and downloads a SHA-256 pinned AndroidX WebKit 1.14.0 AAR from Google Maven.

```sh
bash android/check.sh
bash android/build.sh
```

The second command produces `android/build/Reddy-Android-test.apk`. It signs with a fresh temporary development key, verifies the signature and checks alignment. The secret is discarded. Each build has a new identity and cannot update an earlier installation in place. Use an isolated test device or emulator. Removing an earlier test installation deletes its local data. No Play Store or stable signing configuration is included.

## Try it with sample data

1. Use Android 8.0 or newer with an up-to-date WebView. Start Reddy. The local clock and wallpaper should appear without an external request by the start screen.
2. Type `example.org` and confirm the visible HTTPS origin. Tap the address to view its full URL. Use the star, open a second tab and visit Bookmarks. Test Back, Forward and Reload.
3. Use the numbered button to select or close tabs. Up to twelve in-memory tabs share one website data store. The Reddy symbol returns the current tab to its start screen and discards that tab's navigation history.
4. Choose **Settings → Clear site data** with disposable data only. Confirm that tabs close, bookmarks remain and session cookies disappear. Cookie and web-storage cleanup is asynchronous and needs device verification.

Under Browser menu → Settings, choose DuckDuckGo (default), Google, Bing or Brave Search and adjust website text from 80% to 200%. These preferences persist across launches. Plain HTTP addresses entered into the bar are upgraded to HTTPS. Internet access is required for browsing. Network state access lets the protection panel inspect the default network for a VPN transport. It disables cleartext traffic, mixed content, third-party cookies and local content/file access. Regular HTTPS sites may ask for camera and microphone access. Site controls can block either device. Private sessions block both. Location stays blocked. See [privacy controls](../docs/PRIVACY.md) for private sessions, WARP and request filtering. The UI, site behavior and privacy protections still require device testing. Do not enter sensitive information.

## Alpha 2 and 3 checks

- Enable Restore tabs from the browser menu with two sample pages. Stop and restart the app. Verify only the selected tab loads until you switch. Turn restoration off and restart to check that the list is gone.
- Close a page and use Reopen closed tab. Clear site data and confirm the closed list is empty. Try Bookmarks → Manage, cancel once and then remove selected entries.
- On Android 10+, test a public HTTPS PDF, plain text, JPEG, PNG or WebP attachment. Cancel and verify nothing was queued. Confirm and check Downloads. Verify APK and HTTP requests are refused. File types are based on reported MIME, not content inspection. Transfers can fail for signed-in pages. On Android 8 and 9 repeat the test in Reddy Downloads. These app-specific files are removed on uninstall.

## Automated device check

The **Android emulator** workflow builds a fresh APK and launches it on an Android 14 virtual device. The test exercises the tab switcher, loads the public example.org page over HTTPS, saves a bookmark and reopens it. It requires network access. To repeat on a clean emulator with the APK already installed, set `ANDROID_SERIAL` to its emulator ID and run `python3 scripts/android_smoke.py` with ADB on PATH. Do not use a personal profile.

## 0.4.0 Alpha 4

Settings → Address bar moves the URL field and progress indicator together. Reopen closed tab reuses a lone blank start page unless pinned or grouped. The smoke test checks for one tab immediately after reopen and again after force-stop. It also checks that the address bar preference survives.

## 0.4.0 Alpha 3

- Browser menu → Library → History lists the last 100 distinct addresses. Long press to forget one. Keep after restart is off by default. Clearing this list preserves open tabs and their Back lists.
- In Bookmarks, select Manage, check links and choose Move. Folders appear when populated. Move the final link out to remove a folder.
- Library → Downloads shows up to 50 transfers returned by Android for this app. Open the system Downloads folder for files. Android handles scheduling. Reddy does not implement manual pause or resume.
- Tap the tab counter → Organize or long press a tab title. Pinned tabs sort first, then named groups and ungrouped tabs. Duplicating loads the address without copying form values or Back history. Per-tab audio mute is desktop-only.

## 0.4.0 Alpha 2 checks

With two tabs, use the strip to switch and close tabs. Check that the active tab stays in view. Toggle **Settings → Tab strip** and restart. Confirm the counter and the swipe gesture still work with the strip hidden.

After enabling restoration, wait until the confirmation closes and verify **Restore tabs · On** before force-stop. On restart check the origin and bookmark before checking the page content. Repeat with restoration disabled and verify a fresh start page.

## 0.4.0 Alpha 1 checks

Tap the engine name below home search and select Google. Check the next search and restart. Swipe left and right across the tab count to cycle through pages. Long press to reopen the last closed page. Check that switching never shows an old page under a new address. Repeat at 200% font size, with TalkBack, with a keyboard open, on slow pages, and with twelve tabs. Check memory use, video pause and renderer recovery. The switcher uses labels without page screenshots.

## 0.3.0 Alpha 5 checks

Choose Munnar, Twilight or Solid under Settings → Background, then restart to confirm the selection. Open a page in the first tab and a new tab in the second. Filter by page title or domain and close the first tab from its row. Confirm the second tab remains selected and the first page can be reopened. With restoration enabled, check that closing a background tab also updates the saved list.
