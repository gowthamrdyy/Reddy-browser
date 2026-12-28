# Offline design preview inventory

This table describes the design study. Refer to [project status](../STATUS.md) for actual native integration progress.

| Area | Preview behavior | Production work |
| --- | --- | --- |
| Window | Create, close, reopen, cycle, switch and reorder tabs. Move between horizontal and collapsible vertical layouts | Native windows, drag between windows, tab groups, pinning, muting, restore and shortcut editor |
| Address | Local suggestions, Command Bar, sample address and history navigation | Chromium omnibox, real navigation, trusted origin display, permissions and configurable suggestions |
| New Tab | Clock, date, optional greeting, shortcuts, two landscapes, solid colors, local upload, dim and blur | High-resolution library, rotation, automatic contrast and optional local widgets |
| Settings | 21 searchable categories, five themes, accent, density, sidebar position, accessibility and appearance reset | Connect each native preference, including search providers and import/export |
| Privacy | Global defaults, Custom switches, per-host preferences and temporary panel pause | Actual request filtering, cookie policies, reporting, HTTPS-first, DNS and permissions |
| Personal data | Bookmark list, note, local session history, named Spaces, simulated site pages | Multiple profiles, isolated storage, private sessions, SQLite as needed, OS-protected credentials |
| Utilities | Downloads empty state, profile name, local text copy | Download controls, Split View, private window, full profile picker, Link Preview and session manager |

Later optional work includes temporary tabs with unsaved-work warnings, focus and visual masking modes, local screenshots with irreversible export redaction, media controls, Cinema Mode, optional video cosmetics, opt-in history thumbnails, reading list and Saved Items. Avoid automatic clipboard capture. Never persist a private session.
