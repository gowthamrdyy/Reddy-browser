# Engineering guide

Read README, STATUS, ROADMAP, SECURITY and docs/DECISIONS before major changes. Use professional English for code, documentation and interface text. Preserve the three separate targets.

- Desktop uses prebuilt CEF. Do not clone Chromium or compile the engine for routine changes.
- Android uses the platform WebView. Keep native controls outside untrusted page content.
- Keep the React design study offline and label simulated behavior.

Keep sandboxing, TLS checks and process isolation intact. Avoid mandatory accounts, AI services, sponsored UI, developer telemetry and paid core dependencies. Do not include personal data, signing keys, profiles, binaries or generated build trees in commits. Large local downloads, public binary releases and account settings changes need owner authorization.

Use the contribution guide to select checks. Keep STATUS.md current and record limitations openly.
