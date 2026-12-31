# Reddy 0.9.0 • build 59

Integration branch based on build 58. No publication or release signing here.

## Try it

- On Android open Menu → Quick Actions or press Ctrl+K. Search for Reader, Session Spaces, Downloads or Tab Islands. On a supported playing video choose Playback → Float across tabs. Tap the mini player to return. Leaving the app dismisses this in-app player. System PiP remains separate.
- In Android Tabs, Recent reuses up to three eligible in-memory thumbnails. Private, restricted, sensitive, edited and excluded pages are masked. Android 13+ is required for these screenshots. Site controls can override text zoom for one HTTPS origin. Clear overrides with Use browser default.
- College, Entertainment and Personal are explicitly saved tab sets. They include full URLs and share the current profile's cookies. Switching replaces current pages after confirmation. Use separate profiles for separate sign-ins. Forget each saved set separately.
- On Mac use Command+K. Enable Tab Islands to group the overview by host. Reading layout, split view, protection, clean copy and recently closed links are in the menu. Command+Shift+K retains Privacy Screen.
- On Windows press Ctrl+K in a web page for tab, library, zoom, energy and other available native commands. The tab panel follows the current monitor's configured frequency and honors the energy setting. This is timer pacing, not a guaranteed refresh rate.

## Verification before release

Run bash android/check.sh and inspect the integration workflow for native results. The workflow uses disposable test keys. No production credentials are needed.

1. Measure cold and warm launch, navigation and tab switching with 1, 6 and 12 tabs under matched cache, network and power conditions. Capture frame times and memory on 60/90/120 Hz devices. Android Performance gives a short Choreographer estimate only. Compare Mac and Safari on the same hardware with Instruments before claiming a speed advantage.
2. Check disabled motion, low power, interrupted gestures, screen changes, locked profiles, data clearing, process death, camera permission revocation and form restoration. Confirm floating content never appears in another tab's thumbnail.
3. Exercise Meet, Teams, Zoom, SRM and permitted practice exam sites with disposable accounts. Check provider autofill, biometrics, WebAuthn and media playback with real providers.
4. Verify downloaded images and videos on compatible content providers. Transfers on Android still use system DownloadManager. Manual pause and resume need additional work.
5. Platform parity, full Apple credential integration, live encrypted pairing and cross-device sync, broad browser imports and independent security review remain open. Existing password-protected archive transfer is manual.
