# Distribution and release checks

The public [release history](https://github.com/gowthamrdyy/Reddy-browser/releases) is separate from the short-lived CI artifacts. Build 63 keeps the app version at 1.0.0 and has its own tag, `v1.0.0-build.63`. Keep earlier releases intact so users can verify old downloads. Update the app, manifests, checksum links and release tests together.

## Apple silicon disk image

After the native build on macOS, inspect and package the app. The image builder uses Finder metadata and does not require Finder automation.

```sh
python3 scripts/inspect_desktop.py macosarm64
python3 scripts/package_desktop.py macosarm64
python3 -m venv ../reddy-dmg-venv
../reddy-dmg-venv/bin/python -m pip install dmgbuild==1.6.7 ds-store==1.3.1 mac-alias==2.2.2
../reddy-dmg-venv/bin/python scripts/mac_image.py
```

The image contains the signed application and a link to Applications. The app carries legal notices in Contents/Resources/Notices. The script signs nested code before the main bundle, builds the image, attaches it read-only, checks the verification result, Finder coordinates, multi-resolution background, volume icon, symlink and signed application, then detaches.

CI uses ad-hoc signing. To select a local identity, set `REDDY_MAC_SIGN_IDENTITY` to the 40-character fingerprint of an installed signing certificate. This does not notarize the app. Before claiming verified publisher status, complete Developer ID signing, appropriate hardened runtime and entitlement checks, [Apple notarization](https://developer.apple.com/documentation/security/notarizing-macos-software-before-distribution), stapling and a clean Gatekeeper launch.

## Android and Windows

Android test builds use temporary keys. Only the release job may re-sign the tested packages with the configured project identity. Verify both package IDs, version codes, alignment, APK signatures and the pinned certificate before publication. Keep all signing secrets outside the repository.

The Windows setup is unsigned. Test install, launch, uninstall and upgrade under a standard user. Publisher verification needs Authenticode and a timestamp. Preserve platform protections.

## Updates

Back up non-sensitive test profiles and check migration before replacing an earlier app. Manual archive transfer is separate from profile sync. There is no automatic security patch installation. Test with one clean profile, one upgraded profile and private sessions before announcing wider compatibility. Review the [privacy scope](PRIVACY.md) and [security policy](../SECURITY.md).
