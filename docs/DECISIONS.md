# Decision log

| Decision | Why | Check next |
| --- | --- | --- |
| Use the standard prebuilt CEF distribution | Avoid a Chromium source checkout and build. CEF offers a C++ host for macOS and Windows. | Verify each pinned kit and browser sandbox. Review API changes before upgrading. |
| Use Chrome-style native controls initially | Keep real site identity and navigation in the engine while the custom UI is evaluated. | Test omnibox, permissions and tab lifecycle on real systems. |
| Use Android System WebView for mobile | Keep the package small, rely on the platform engine and avoid bundling a second Chromium distribution. | Check supported devices, updates, navigation and WebView-specific site behavior. |
| Keep the React preview offline | It demonstrates designs without collecting search terms or pretending to filter network traffic. | Review both layouts, keyboard focus and high contrast. |
| Defer extensions | The initial group prioritizes browsing and usability. | Revisit after the primary browser features are reliable. |
| MIT for original source | Welcome community contributions and reuse. | Retain dependency notices and review binary redistribution separately. |
| Separate test builds from releases | Disposable Android signing keys and untested CEF hosts are unsuitable for regular updates. | Rehearse signed upgrades and security response before a stable release. |
