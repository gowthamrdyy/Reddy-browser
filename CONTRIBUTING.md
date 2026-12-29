# Contributing to Reddy

Pick one platform or the standalone interface study. You do not need to download Chromium source or build every target to contribute.

## First pull request

1. Check existing issues for related work. Open a feature proposal before a broad dependency, permission, engine or architecture change.
2. Fork the repository, create a topic branch and make one focused change. Keep generated builds and private files out of Git.
3. Run the checks for your area. Add a regression test for a bug fix where practical. For UI work, include the device, scale and a screenshot with only sample data.
4. Open a pull request describing the change, the test result and anything still unverified. Do not post credentials, personal URLs, device identifiers or security-sensitive reports.

| Area | Checks from the root |
| --- | --- |
| Offline UI | `npm ci --ignore-scripts` followed by `npm run verify` |
| Android | `bash android/check.sh` with a JDK. See [Android](android/README.md) for a full test build |
| Desktop | `python3 -m unittest discover -s tests -v` and `c++ -std=c++17 tests/file_url.cc -o /tmp/reddy-url-check && /tmp/reddy-url-check` on a POSIX machine |
| User-facing changes | Test both reduced motion and system text scaling. Follow the relevant checklist in [Testing](docs/TESTING.md) |

## Small starter tasks

- Verify that closing the active Android tab selects the expected neighbor at 200% text size. Add a reproducible test case.
- Add a keyboard-accessible shortcut for tab search in the design preview and document conflicts with the host browser.
- Test the standalone CEF start page at small window sizes and improve input focus visibility.
- Add a Windows path fixture for the start page helper, including Unicode and spaces.

Use the MIT license for original contributions. Keep license notices intact, identify third-party work and do not commit signing keys, SDKs, downloaded binaries or browser data. Be kind in review, focus on specific behavior and respect contributors' time. Report security concerns according to [SECURITY.md](SECURITY.md).

## Cutting the next alpha

On main, update package.json, package-lock.json, the Android version code and name, About text, RELEASE.md and CHANGELOG.md together. Use a new version such as 0.3.0-alpha.2. Run **Actions → Publish alpha → Run workflow** on main. Only the publish job has write permission. It waits for project checks, both desktop archives and the emulator test of the exact APK. Existing tags are never replaced. Check the published files and SHA256SUMS.txt before updating any download links.
