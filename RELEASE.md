# Reddy Browser 1.0.0 · Stable · Build 63

Created by [Gowtham Sree Charan Reddy](https://gowthamrdyy.me/).

This update keeps version 1.0.0 and ships under its own tag so that the earlier files and checksums remain available. Build 61 and 62 users should download this revision manually.

- The blue and turquoise Kingfisher R is the new app and installer icon on desktop and Android. Android 13+ launchers can use a themed monochrome version.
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
