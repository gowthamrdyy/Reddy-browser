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

## Alpha 3 profile checks

1. With test data, set a distinct cookie and local storage value on the same controlled HTTPS origin in Personal, Work and Study. Revisit each, restart the app and verify that each sees only its own values. Repeat with a service worker and cached response.
2. Change engine and bookmarks in Work. Check Personal and Study before and after clearing Work data. The shared system Downloads folder is outside this boundary.
3. Save a grouped, pinned tab backup, open another page and restore. Check the selected tab and group. Repeat at the tab limit and confirm no tabs are lost.
4. On desktop, check each packaged launcher and native profile menu entry. Close every Private window, wait for process exit, reopen and verify no previous cookies, local storage, history or saved start page settings are visible. Check the private root for retained data.
5. On Android 8 verify only Personal can run. On Android 9+ verify separate tasks, process death and reentry via the app icon.

## Alpha 4 controls

- Use a test phone with a screen lock. Enable a profile lock, switch tasks, cancel the prompt and verify the profile stays closed. Check successful reentry and that another profile opens independently.
- Test Private in a fresh process, after normal exit and after process death. Check cookies, local storage, cache and recovery with sample data. Check the task switcher and keyboard suggestions.
- Pause visits for one HTTPS origin, visit a subdomain and a different port, and confirm only the intended origin is skipped. Forget visits and verify backups and bookmarks remain.
- Download an allowed sample file. Check size and type, open it through the chooser, hide the entry and verify that the file remains.
- Desktop: use test host-only and domain cookies. Check host-only deletion leaves domain cookies and unrelated sites intact. Navigate away while the menu is open and check that the action is ignored.
