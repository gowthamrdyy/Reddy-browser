# macOS with prebuilt CEF

Use an Apple Silicon Mac, a compatible full Xcode installation with Command Line Tools, Python 3.12+ and CMake 3.21+. Follow the [CEF project requirements](https://github.com/chromiumembedded/cef-project). Check that `xcodebuild -version`, `cmake --version` and `python3 --version` report the intended tools. Apple Command Line Tools alone cannot provide the Xcode generator.

From the project root run `python3 browser/desktop/build.py --target macosarm64 --fetch`. An Intel Mac may try `macosx64` only when the selected SDK supports it. The script retrieves a prebuilt SDK and compiles the wrapper and application under the ignored build tree. Check for Reddy.app with `python3 scripts/inspect_desktop.py macosarm64`.

Verify the app's main executable, helper processes, start page, window controls, keyboard shortcuts and separate development profile under ~/Library/Application Support/ReddyDev. Inspect sandbox behavior and code signing on a real host. Do not bypass Gatekeeper. Record which SDK, Xcode, OS version and CEF digest passed.

## Alpha 7 window checklist

The command line SDK can compile the AppKit fixture without fetching CEF. Run it in a graphical login session.

```sh
clang++ -std=c++20 -fobjc-arc -mmacosx-version-min=13.0 -Wall -Wextra -Werror -Wobjc-missing-property-synthesis -Wshorten-64-to-32 -Wno-unused-parameter \
  tests/mac_window.mm browser/desktop/network_status.cc -framework AppKit -framework QuartzCore \
  -o /tmp/reddy-mac-window-test
/tmp/reddy-mac-window-test --views
```

The fixture uses ordinary NSViews and synthetic URLs. Separately test the installed CEF app.

1. Launch with a fresh profile. Check the Reddy menu, start page and empty address bar. Visit an HTTPS address ending with ReddyStart.html and verify the entire URL remains visible. Check redirects and certificate rejection.
2. Check Command-L, T, W, Shift-T, 1–9, Shift-S and Shift-A in both layouts. Try popups, background navigation and a page with unsaved edits. Cancel a close prompt, then approve it. Other tabs should remain open. Quit and reopen.
3. Check session counters and the origin of a per-site shield exception. Try two simultaneous downloads, cancellation, pause, resume and Show in Finder. Transfers require a destination prompt. Never launch downloaded code.
4. Try the current-page tools with local sample media and an article. Picture in Picture depends on the site, permissions and engine. Test with both macOS appearances, VoiceOver, reduced motion and narrow windows.
5. Open Work, Study and Private through the Reddy menu. Verify actual profile labels and storage separation. Check that Private cannot write bookmarks, recent addresses or shortcuts. Restart to check for residue.
