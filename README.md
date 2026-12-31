<p align="center"><img src="design/branding/01-crimson.svg" width="86" alt="Reddy tiger"></p>

<h1 align="center">Reddy Browser</h1>
<p align="center"><strong>Simple. Private. Yours.</strong></p>
<p align="center">An open-source browser project for macOS, Windows and Android.</p>

Reddy aims to make everyday browsing feel personal without requiring an account. The desktop experiment uses prebuilt Chromium Embedded Framework (CEF) binaries. Android uses the device's WebView. Both focus on familiar navigation, local preferences and a small set of controls.

**Developer preview.** Use test data only. [macOS and Windows builds](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354261347) and the [Android APK build](https://github.com/gowthamrdyy/Reddy-browser/actions/runs/52354061981) passed. Desktop startup and Android behavior on physical devices still need testing. Version 0.6 adds private sessions and local request filtering. Native privacy verification is ongoing and there are no automatic security updates. Please keep using a maintained browser for sensitive work.

[Download test builds](https://github.com/gowthamrdyy/Reddy-browser/releases) · [Read the alpha notes](RELEASE.md)

## Privacy and connection

On Android, use the shield next to the address bar. On macOS use the toolbar shield. On either desktop you can also right-click a page and choose **Protection**. Filtering is on by default. View actual counts and pause filtering for a host if a site breaks.

On Android 9+, open the browser menu, tap the profile name and choose **Private**. On desktop use **Reddy Private** from the extracted package. Read the [session boundaries, test steps and network options](docs/PRIVACY.md).

## Pick a starting point

| Project | What you can work on | Instructions |
| --- | --- | --- |
| Android | HTTPS navigation, four search engines, tabs, bookmarks and site-data controls | [Build a test APK](android/README.md) |
| Desktop | AppKit on Mac, native CEF controls on Windows, a local start page and platform builds | [Build with CEF](browser/README.md) |
| Design preview | Custom tab layouts, Glass and opaque themes, Spaces and the privacy panel using local sample content | [Run the preview](#run-the-preview) |

macOS uses an AppKit window with embedded CEF pages. Windows retains the Chrome-style CEF window. The React preview explores future UI and cannot open real websites. Extension support is outside the first milestone.

## Run the preview

Use Node 22.16 or a compatible newer version and npm.

```sh
npm ci --ignore-scripts
npm run verify
```

Open `dist/Reddy-Preview.html` locally or use `npm start` and visit [the loopback server](http://127.0.0.1:4177/). The second artifact, `dist/Reddy-Screen-Review.html`, has six static interface views. Compare tiger artwork in `design/branding/Review.html`.

Select the Munnar sample, switch layouts using the sidebar button and try **Settings → Appearance**. The shield panel simulates protection preferences. It cannot filter requests.

## Help build Reddy

Read the [contribution guide](CONTRIBUTING.md) and [roadmap](ROADMAP.md). Good first contributions include testing the Android tab switcher with TalkBack, improving desktop keyboard focus in the preview and documenting the first CEF launch. Small, focused pull requests are welcome.

[Project status](STATUS.md) · [Architecture](docs/ARCHITECTURE.md) · [Privacy](docs/PRIVACY.md) · [Security](SECURITY.md) · [Notices](THIRD_PARTY_NOTICES.md)

Created by Gowtham Sree Charan Reddy. Original project code is available under the [MIT License](LICENSE). Third-party software and marks retain their own terms.
