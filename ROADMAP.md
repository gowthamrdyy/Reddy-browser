# Roadmap

## Now · 0.6 developer builds

- Keep the pinned CEF builds working on Apple Silicon and Windows x64. Run the first-launch checklist, check helper processes, confirm the sandbox and verify isolated profile paths.
- Exercise Android 8+ on real devices or emulators. Start with HTTPS redirects, history navigation, keyboard focus, tab closure, cookie cleanup, downloads and certificate errors. Verify no page is trusted as native UI.
- Keep the interface preview separate. Confirm layout, contrast and keyboard behavior in a desktop browser before transferring controls to production.
- Welcome small public contributions through the issue forms and pull request template.

## Next · dependable browsing

Test permission denial, Android session recovery and confirmed downloads on devices. Add separate profiles and explicit private-window deletion checks. Validate every release against current CEF and WebView security updates. Avoid a custom password store. Test supported website login flows separately from browser account integration.

## Later · privacy and productivity

Expand the initial network rules with reviewed licensed lists, signed updates and cosmetic filtering. Test rollback with local fixtures. Display real event counts only. Add Spaces, Split View and notes progressively. Benchmark cold and warm startup, battery and equal tab loads. Extensions are a low priority.

## Before a stable build

Document network traffic, account for all third-party licenses, verify signatures, test clean install and upgrade, and rehearse an urgent engine update on every supported platform. Run a small pilot before recommending daily use. Source availability does not establish binary safety.
