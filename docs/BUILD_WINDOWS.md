# Windows with prebuilt CEF

Use Windows 11 x64, Visual Studio 2022 with Desktop development with C++, Windows SDK, CMake 3.21+ and Python 3.12+. Check the [CEF platform requirements](https://github.com/chromiumembedded/cef-project) against the selected version.

From a developer shell run `python browser/desktop/build.py --target windows64 --fetch` and inspect the output with `python scripts/inspect_desktop.py windows64`. Preserve the CEF sandbox bootstrap and application DLL, runtime libraries, locales and resources as a unit. Do not distribute a lone executable.

Verify that the development profile is under %LOCALAPPDATA%/ReddyDev/User Data. Test first launch, multiple windows, keyboard navigation, high DPI, permissions, Snap Layouts, file selection and subsequent updates on a clean system. No Windows installer or signing infrastructure is supplied.
