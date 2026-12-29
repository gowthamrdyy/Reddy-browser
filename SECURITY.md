# Security and reporting

Reddy is experimental. No stable builds are supported yet. Avoid personal accounts, payments, credentials and other sensitive browsing. Keep the operating system and WebView updated. The local host list has limited coverage. Private browsing cannot guarantee erasure of all device traces. See [privacy boundaries](docs/PRIVACY.md).

## Report a concern

Use GitHub's private vulnerability reporting option under Security if it is enabled. If that option is unavailable, ask a maintainer for a private reporting channel without including sensitive details. Do not post exploit details, private URLs, credentials, cookies, dumps or user data in public issues. Report upstream engine concerns to the engine maintainer.

## Release requirements

1. Preserve renderer sandboxing, site isolation, TLS validation, permissions, safe download behavior and privilege separation. Never turn off security controls to resolve a build problem. Keep the WebView free of native JavaScript bridges.
2. Do not reuse another browser's profile. Keep credentials out of source, build scripts, CI logs and test reports. Never use an ephemeral Android signing key for a stable release.
3. Before distributing a maintained version, assign an update owner. Monitor [Chromium releases](https://chromereleases.googleblog.com/), CEF and Android WebView. Track the exact SDK version, source and per-platform digest. Rebuild promptly for applicable fixes and pause affected builds when a timely update is unavailable.
4. Test clean install, supported upgrades, deletion, isolation, permission handling, downloads and recovery. Verify the actual sandbox, network behavior, publisher signatures and update integrity per platform. Document limitations and known failures openly.
5. Keep public pull request jobs read-only without secrets, deployment access or privileged triggers. Review workflow and dependency updates separately. Do not publish CI output as a trusted release.
