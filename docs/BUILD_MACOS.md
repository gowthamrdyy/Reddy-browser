# macOS with prebuilt CEF

Use an Apple Silicon Mac, a compatible full Xcode installation with Command Line Tools, Python 3.12+ and CMake 3.21+. Follow the [CEF project requirements](https://github.com/chromiumembedded/cef-project). Check that `xcodebuild -version`, `cmake --version` and `python3 --version` report the intended tools. Apple Command Line Tools alone cannot provide the Xcode generator.

From the project root run `python3 browser/desktop/build.py --target macosarm64 --fetch`. An Intel Mac may try `macosx64` only when the selected SDK supports it. The script retrieves a prebuilt SDK and compiles the wrapper and application under the ignored build tree. Check for Reddy.app with `python3 scripts/inspect_desktop.py macosarm64`.

Verify the app's main executable, helper processes, start page, window controls, keyboard shortcuts and separate development profile under ~/Library/Application Support/ReddyDev. Inspect sandbox behavior and code signing on a real host. Do not bypass Gatekeeper. Record which SDK, Xcode, OS version and CEF digest passed.
