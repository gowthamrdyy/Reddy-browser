# Verification plan

## Current evidence

Run `npm run verify`. This compiles TypeScript, builds the standalone artifact, runs Node state and React server-rendering tests, checks the script integrity declaration and exports six static HTML states. These tests do not drive a desktop browser, check pixel layout, or establish native security.

## Native checks

Run the commands in [CONTRIBUTING](../CONTRIBUTING.md). Python tests operate on synthetic CEF layout fixtures and Android manifest checks. C++ checks cover file URL construction. Java checks exercise navigation rules. None of these executes a web engine. Follow [Android device steps](../android/README.md) and the [desktop build guide](../browser/README.md) for platform verification.

## Offline preview acceptance run

Record host, theme, zoom, keyboard, pass or fail, screenshot and issue. Test 1280 × 720 and 1440 × 900 first. Expand to 1366 × 768, 1536 × 864, 1920 × 1080, 2560 × 1440, Retina and Windows high-DPI. Use only demonstration data.

| View | Steps | Expected result |
| --- | --- | --- |
| New Tab | Switch wallpaper, change dimming, toggle 24-hour time and reload | Local preferences survive when storage is enabled. Clock remains readable |
| Horizontal | Add, select, drag and close tabs. Visit both local stories and navigate back | Correct content and selection. No website requests |
| Vertical | Switch layouts, collapse, expand and change sides. Switch Spaces | Existing tabs stay in their own Space. Shared bookmarks stay available |
| Settings | Search clock, use keyboard and test all themes and opaque mode | Relevant category, visible focus and no clipped controls |
| Privacy | Choose Custom on Field Notes, toggle options, change pages, remove exception | Host-specific selection, clear preview warning, no fake counts |
| Data | Add and delete bookmarks, type a sample note and clear history | Explicit saves remain local. In-memory history resets after a reload |

Inspect focus, escape dismissal, form errors, disabled and selected controls, reduced motion and contrast. Capture five real screen images for sign-off when the permitted browser can open the build. Static views are design aids only.

## Native test expansion

Add upstream unit, component, integration, browser, visual regression, accessibility, security, private-profile, installer, update and crash-recovery tests. Compare cold and warm starts, idle and 10/20-tab memory, CPU, GPU, page loads and battery against stock Chromium on the same machine, revision, sites and profiles. Use multiple runs, report spread and document methodology.

Check search, YouTube, Gmail, Drive, Docs, GitHub, Instagram, Reddit, Wikipedia, Amazon, Microsoft 365, Canva, university portals, PDFs, conferencing and supported streaming services. Use authorized test fixtures without real purchases, credentials or private data. Classify limitations by baseline, patch, filter or licensing issue.
