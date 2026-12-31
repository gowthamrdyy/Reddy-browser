# Architecture and feasibility

## Prototype boundary

React and TypeScript render a local state model. esbuild produces one self-contained file. A second build renders static markup from the same components for design review. Neither artifact is a privileged process, native web browser, extension, embedded browser or proxy. User input becomes escaped text or a local route. There is no fetch of a typed address. The HTML uses a content security policy with a build-specific script digest and data-image sources. This is a design aid and does not replace the browser sandbox.

## Current native architecture

The C++ desktop host uses the precompiled standard CEF kit. An isolated build directory receives the Reddy entry point and local start page. A single hash-pinned script updates the clock and preferences without a native bridge. CEF supplies the platform bootstrap, Chromium runtime, renderer processes and shutdown. Windows uses the CEF Chrome-style frame. macOS embeds one Alloy child view per tab in a native AppKit window. Only an exact match to the bundled start URL receives a blank address field. The two initial SDK targets are macOS ARM64 and Windows x64. Review [build details](../browser/README.md) before fetching a kit.

Android has an independent Java activity with native controls. Each active page uses the system WebView with JavaScript and DOM storage, without a JavaScript bridge. Tabs share cookies and site storage. Bookmarks are local preferences. The mobile product does not depend on CEF.

## Future design constraints

| Boundary | Planned responsibility | Rule |
| --- | --- | --- |
| Browser process | AppKit or CEF window, native menus, tabs and site identity | Keep origin and permission controls outside web content |
| Internal pages | Local, unprivileged start page and native settings panels | Use reviewed controllers, explicit origin checks, CSP and permission checks for each operation. Evaluate reddy:// only after an isolation review |
| Web content | Upstream Blink and V8, sandboxed renderers and network service | Keep site isolation, TLS validation, same-origin checks and download protections intact |
| Profile services | Existing preference, bookmark, history and password managers, with OS credential protection | Each profile has its own root. Spaces organize tabs within a profile. No durable private sessions |
| Filtering | Evaluate a Rust engine behind a small policy interface for each profile | Validate list provenance, compile away from interactive threads, swap atomically and retain a known-good ruleset |

Keep downloaded CEF archives outside version control. Pin the SDK version, review platform-specific hashes and keep the host overlay minimal. Retest launch and shutdown on every engine upgrade.

## Candidate assessment

- [Chromium source license](https://chromium.googlesource.com/chromium/src/+/main/LICENSE) has BSD-style terms. Review all shipped third-party components, codecs, fonts, lists and notices independently.
- [adblock-rust](https://github.com/brave/adblock-rust) is an MPL-2.0 candidate for network and cosmetic rules. Compare supported filter syntax, exclusions, memory, update cadence, native build integration and FFI maintenance against the [Ghostery engine](https://github.com/ghostery/adblocker), also MPL-2.0, which adds a JavaScript integration decision. Neither is adopted.
- [EasyList and EasyPrivacy terms](https://easylist.to/pages/licence.html) generally provide GPL v3+ or CC BY-SA 3.0+ choices. Inspect exceptions and each regional list separately. Resolve attribution, file changes and distribution obligations before bundling anything.
- Evaluate filtering with deterministic first-party, third-party, exception, cosmetic and broken-site cases. Test YouTube playback separately, without a universal ad-blocking claim. Increment counts only from actual accepted block events.
- [Chromium API keys](https://www.chromium.org/developers/how-tos/api-keys/) and [Google OAuth policies](https://developers.google.com/identity/protocols/oauth2/policies) distinguish web login, OAuth client configuration and restricted Chrome APIs. Verify normal website sign-in independently of browser-level sync. Never borrow a credential, embed a controlled Google OAuth flow or promise Chrome Sync.
- [Extension distribution](https://developer.chrome.com/docs/extensions/how-to/distribute) documents Chrome rules. Test supported extension APIs, signatures, install, permission, update and removal separately. Store access in the CEF host is unresolved.
- [Media configurations](https://www.chromium.org/audio-video/) and [Widevine](https://developers.google.com/widevine/drm/overview) require separate compatibility and rights reviews. Start with permitted codecs. Do not bundle a CDM or proprietary media binaries without rights.

The desktop SDK version is pinned in the build script. No filtering dependency has been adopted. Recheck maintenance, advisories and license conditions at selection time.
