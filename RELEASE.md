## Reddy Browser 0.3.0 · Alpha 5

All three start pages offer Munnar, Twilight and Solid backgrounds. Android adds tab search and individual close buttons. Desktop adds a separate Work profile directory selectable with REDDY_PROFILE=work. Profile isolation is unverified.

Experimental builds for testers. Use sample data only. Avoid personal accounts, passwords and payments. No automatic security updates, ad blocker or private mode yet.

- **Android 8+** includes Find in page, Share page, bookmarks, up to 12 tabs, opt-in tab restoration, reopening closed tabs, bookmark management and site data controls. Settings include a choice of search provider and website text size. Android 10+ can queue supported public downloads after confirmation. Uses Android System WebView. The APK uses a temporary test key. It cannot update a different test build in place. Removing a prior installation deletes local data.
- **macOS Apple Silicon** and **Windows x64** use the prebuilt CEF 158.0.6 runtime. The start page offers DuckDuckGo, Google, Bing and large text. Extract the entire ZIP. Keep the helper files and notices together. These builds have no verified publisher signature or Apple notarization. If your OS blocks them, leave its protections on. Startup and sandbox behavior still require independent verification.
- **Reddy-Preview.html** is a separate offline UI prototype with sample data. It cannot load websites.

Check the file hashes in SHA256SUMS.txt. For source and build instructions see [the repository](https://github.com/gowthamrdyy/Reddy-browser). Please [report bugs](https://github.com/gowthamrdyy/Reddy-browser/issues/new/choose) with your OS, version and repeatable steps using sample data.
