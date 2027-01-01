<p align="center">
  <a href="https://reddy-browser.vercel.app/"><img src="docs/social.jpg" width="100%" alt="Reddy Browser 1.0.0 for macOS, Windows and Android"></a>
</p>

<div align="center">

# Reddy Browser

**1.0.0 Stable · Build 63**　 /　 Created by [Gowtham Sree Charan Reddy](https://gowthamrdyy.me/)

[Try the interactive tour](https://reddy-browser.vercel.app/#features)　 ·　 [Download](#download)　 ·　 [▶ Mac install video · 0:42](#install-on-mac)　 ·　 [Contribute](#contribute)

</div>

Keep your lecture playing while you write notes. Pull a reading list back together after a break. Switch from college mail to personal mail without losing your place. Reddy brings those everyday tasks into an open-source browser with local profiles and a customizable start page.

> [!IMPORTANT]
> The Mac app is ad-hoc signed and has no Apple notarization. The Windows installer is unsigned. Security updates require manual installation and independent review is pending. Use sample data and keep sensitive work in a maintained browser.

## Download

Use the package and checksum list from **the same build**. This revision keeps the public version at 1.0.0 and gives the updated binaries their own release tag. If you have Build 61 or 62, back up your profile and install Build 63 manually.

| Device | Package | What you get |
| --- | --- | --- |
| Apple silicon Mac | [Reddy-Mac-arm64.dmg](https://github.com/gowthamrdyy/Reddy-browser/releases/download/v1.0.0-build.63/Reddy-Mac-arm64.dmg) | [Watch setup](#install-on-mac) · [Mac warning at 0:16](https://reddy-browser.vercel.app/mac-first-launch.mp4#t=16) |
| Windows x64 | [Reddy-Windows-x64-Setup.exe](https://github.com/gowthamrdyy/Reddy-browser/releases/download/v1.0.0-build.63/Reddy-Windows-x64-Setup.exe) | A per-user installer |
| Android 8 or later | [Reddy-Android.apk](https://github.com/gowthamrdyy/Reddy-browser/releases/download/v1.0.0-build.63/Reddy-Android.apk) | The signed browser APK for a device with an up-to-date WebView |

[All Build 63 files and release notes](https://github.com/gowthamrdyy/Reddy-browser/releases/tag/v1.0.0-build.63) · [SHA-256 checksums](https://github.com/gowthamrdyy/Reddy-browser/releases/download/v1.0.0-build.63/SHA256SUMS.txt) · [Earlier builds](https://github.com/gowthamrdyy/Reddy-browser/releases)

The desktop ZIPs include profile launchers. **Reddy-Sites.apk** is a separate Android companion. **Reddy-Preview.html** is an offline design prototype with sample pages.

## Install on Mac

**[▶ Watch the Mac installation and first launch](https://reddy-browser.vercel.app/mac-first-launch.mp4)** · 42 seconds · Captioned MP4

Already seeing **“Reddy” Not Opened**? [Jump to the macOS warning at 0:16](https://reddy-browser.vercel.app/mac-first-launch.mp4#t=16). The recording shows an earlier Reddy icon.

1. Download the DMG from the release above. Open Terminal in the download folder and run `shasum -a 256 Reddy-Mac-arm64.dmg`. Compare the entire result with the DMG entry in the published checksum list. Stop if the values differ.
2. Open the disk image. Drag **Reddy** onto **Applications**, wait for the copy to finish, then eject the Reddy Browser disk.
3. Open **Finder → Applications → Reddy**. Launch the installed copy when testing updates and Keychain access.

<p align="center"><a href="https://reddy-browser.vercel.app/mac-first-launch.mp4"><img src="design/install/drag.svg" width="720" alt="Watch the Mac setup video showing how to drag Reddy into Applications and review the first-launch warning"></a></p>

### If macOS cannot verify the developer

This build has no Developer ID signature or notarization. A matching checksum helps detect a changed download. It cannot establish that the app is safe.

If the only warning concerns an unidentified developer and you have verified the source and decided to trust the app, Apple provides an app-specific option in **System Settings → Privacy &amp; Security**. After a blocked launch, find the Reddy entry and review **Open Anyway**. Confirm only if the name and source match what you intended to open. Leave the app blocked if you are unsure or your device is managed by an organization.

**Stop if macOS reports malware, damage or a revoked signature.** Keep Gatekeeper and quarantine protections enabled. Never grant screen recording, camera, microphone or Keychain access just to install the app. [Apple’s guide to opening apps safely](https://support.apple.com/en-us/102445) explains the different messages.

<details>
<summary><strong>Install on Windows</strong></summary>

Download the x64 setup file. From PowerShell in the download folder run `Get-FileHash .\Reddy-Windows-x64-Setup.exe -Algorithm SHA256` and compare the hash with the matching release entry. The installer has no Authenticode signature. If Windows blocks it, keep the protection enabled and wait for a trusted signed build.

The setup installs for your current Windows account. To run the portable package, extract the entire ZIP before opening Reddy. Keep the runtime, locales and resource folders together.

</details>

<details>
<summary><strong>Install on Android</strong></summary>

Use the signed browser APK above. Keep Android System WebView updated. Confirm the source before opening the file, follow the Android installation prompt and leave Play Protect enabled. If you allowed your file manager to install this APK, revoke that source permission afterwards.

You can check the public signing identity with the Android SDK Build Tools.

```sh
apksigner verify --print-certs Reddy-Android.apk
```

Both published Android packages in Build 63 have the same signer. Match the certificate SHA-256 digest below as well as the individual file checksum above. Repackaged or locally built APKs can use a different identity.

```text
fda777cb2ddba5fc5e6219d3c6b70b9c7646d05aa5256a3ee0f0ff3b592cb7c2
```

If an update reports a signing conflict, stop. A CI test APK uses an ephemeral key and cannot update a release build. Uninstalling can delete your local profile and app-specific files. Make a backup before changing builds.

</details>

## Inside Reddy

<p align="center"><img src="design/screens/start.jpg" width="100%" alt="The packaged Reddy desktop start page with the Lantern wallpaper, search and account shortcuts"></p>

**Start a search.** Choose DuckDuckGo, Google, Bing or Brave Search. Select a bundled wallpaper and adjust the appearance of the desktop start page. Use the shortcuts to open Gmail, the Google account chooser and study tools. Google handles sign-in to its services.

**Keep identities apart.** Use separate profiles when you want separate site data. A saved set of tabs shares its profile’s cookies. Switching the active Google account changes the website session and does not sync Reddy.

**Get back to work.** On Mac, open the tab overview and turn on Tab Islands to organize pages by host. Use split view for a reference and your notes. On Android, save a group of pages under College, Personal or Entertainment. Switching Spaces replaces the current pages after confirmation.

**Keep a video in view.** On Android, use **Playback → Float across tabs** on a supported video. Tap the mini player to return to its page. Leaving the app dismisses that player. System picture-in-picture is a separate feature.

| Action | Where to find it |
| --- | --- |
| Find a command | <kbd>⌘</kbd> <kbd>K</kbd> on Mac. <kbd>Ctrl</kbd> <kbd>K</kbd> on Windows or Android with a keyboard. Android also has **Menu → Quick Actions**. |
| Restore a closed page | Recently Closed on Mac or the recent list in Android Tabs. Restoring a URL may not restore unsaved form entries. |
| Adjust one site | Use the shield to inspect filtering. Android supports a text zoom override for one HTTPS origin. |
| Save a file | Check the download prompt and destination. Android uses the system download manager. Some signed-in and streaming resources cannot be saved. |
| Transfer data | Export and import a password-protected archive manually. Automatic cross-device sync is pending. |

For a practice exam or a video call, test your actual provider first. Check the approved browser list for any proctored exam. Passkeys and autofill depend on the platform and credential provider.

## Privacy and updates

- Local request filters are enabled by default. Pause protection for a host if filtering breaks a page.
- The search provider receives your submitted query. Online suggestions and release checks can create additional network requests when enabled.
- On Android 9 and newer, choose **Private** from the profile menu. In a desktop ZIP, use the **Reddy Private** launcher. Close all private windows to end the session. Files you saved remain on disk. Sites and network operators can still observe activity.
- Install new releases manually. Check the [release notes](RELEASE.md), [privacy boundaries](docs/PRIVACY.md) and [security policy](SECURITY.md) before you rely on a feature.

## What we tested for Build 63

The [release run](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53105109975) records the checks for the [source used for the installers](https://github.com/gowthamrdyy/Reddy-browser/tree/b2120f4220f12f52239bac3c01d50cf25a001c73).

| Check | What passed |
| --- | --- |
| [Mac window](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53105109975/job/164450486535) | Tab lifecycle with twelve local views |
| [Mac disk image](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53105109975/job/164450486926) | Mounted the image and checked the app, background, icon locations and Applications link |
| [Windows](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53105109975/job/164450486589) | Built the native x64 host and packaged the installer |
| [Android](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53105109975/job/164450486500) | Launched the browser and exercised controls on an Android 14 emulator |
| [Release files](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/53105109975/job/164454803096) | Checked the Android signing identity and verified SHA-256 checksums for all seven packages |

Physical device coverage, account sign-in, meeting providers and independent security review are still open. See [project status](STATUS.md) for limits and past results.

## Build and test

| Target | Implementation | Start here |
| --- | --- | --- |
| macOS | AppKit controls hosting Chromium Embedded Framework pages | [Mac prerequisites](docs/BUILD_MACOS.md) |
| Windows | CEF with Chrome-style native controls | [Windows prerequisites](docs/BUILD_WINDOWS.md) |
| Android | Java views and the device’s Android System WebView | [Android build and emulator](android/README.md) |
| Website | HTML, CSS, JavaScript and a locally rendered WebGL symbol with a static fallback | [Site source](docs/index.html) |

### Desktop

Use Python 3.12+, CMake 3.21+ and Xcode or Visual Studio 2022 with C++ tools. Run the command for your platform from the repository root. The fetch step retrieves a prebuilt CEF SDK. Allow several GB of disk space.

```sh
# Apple silicon
python3 browser/desktop/build.py --target macosarm64 --fetch
```

```powershell
# Windows x64
python browser/desktop/build.py --target windows64 --fetch
```

See the [desktop guide](browser/README.md) for runtime checks and [packaging notes](docs/DISTRIBUTION.md) for the Finder image.

### Android

Use JDK 17, Android SDK Platform 34 and Build Tools 35.0.0. Set `ANDROID_HOME` and run the following from the repository root on macOS or Linux.

```sh
bash android/check.sh
bash android/build.sh
```

The local APK is signed with a one-use test key. Use a disposable emulator for `scripts/android_smoke.py`.

### Offline UI and website

With Node 22.16 and npm, run the design prototype and tests separately from the native browser.

```sh
npm ci --ignore-scripts
npm run verify
npm start
```

Open [the local prototype](http://127.0.0.1:4177/). To view the public site locally, serve the docs directory instead.

```sh
python3 -m http.server 8080 --bind 127.0.0.1 --directory docs
```

Open [the local website](http://127.0.0.1:8080/). Use Replay intro to hear the flight sound. Try dragging the Kingfisher symbol, the keyboard launcher, the product tour and the reduced-motion control. The site’s sample inbox and tab examples use fictional data.

## Contribute

Pick a small change, say how to reproduce it, and include device details and a before-and-after example. Never post credentials or personal browsing data. Report security concerns privately as described in [SECURITY.md](SECURITY.md).

[Tab motion and accessibility](https://github.com/gowthamrdyy/Reddy-browser/issues/4) · [Campus workflows](https://github.com/gowthamrdyy/Reddy-browser/issues/5) · [Signing and upgrades](https://github.com/gowthamrdyy/Reddy-browser/issues/6) · [Downloads and transfer](https://github.com/gowthamrdyy/Reddy-browser/issues/7)

[Contribution guide](CONTRIBUTING.md) · [Architecture](docs/ARCHITECTURE.md) · [Kingfisher design notes](design/KINGFISHER.md) · [Project status](STATUS.md) · [Change history](CHANGELOG.md) · [Third-party notices](THIRD_PARTY_NOTICES.md)

Built in India by [Gowtham Sree Charan Reddy](https://gowthamrdyy.me/). Original project code is available under the [MIT License](LICENSE). Third-party software and marks retain their respective terms.
