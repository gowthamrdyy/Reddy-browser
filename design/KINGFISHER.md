# Kingfisher · Reddy Browser 1.0.0

The R is drawn in profile. Follow the bill back to the eye and the turquoise crest. The wing curves down to form the upright, and the tail completes the diagonal. The opening below the eye stays clear at the resting angle.

## One mark, three surfaces

- [The master vector](branding/kingfisher.svg) includes the pale app tile. Run `node scripts/export-brand.mjs` from the root after editing its seven paths. It produces the website symbol, light and dark marks and native Android vectors. Keep the launcher safe zone and check circle, squircle and monochrome masks.
- The [desktop icon builder](../scripts/desktop-icons.cjs) uses the master at each target size. The desktop build installs Sharp before the native packaging step. Small icons are rendered directly at their target size.
- The [hero renderer](../docs/kingfisher.js) builds five curved surfaces and two separate eye details. Adjust both edges of each feather if the silhouette changes. An SVG occupies the same box when WebGL is unavailable. The illustration in [the Mac guide](install/drag.svg) embeds the tile, so refresh that copy as well.

## Opening sequence

On the first visit to the top of the page, layered ridges settle under a rising sun. A comet arcs out from the horizon and passes the viewer. The last second of light reveals the live page underneath. The canvas and its cached ridges are released after the sequence. The hero pauses its rendering outside the viewport, in hidden tabs and with motion reduced.

The sound effect is local and plays only after interaction. Use **Sound on** during the opening or **Replay intro** on the home screen. Escape, Skip intro and a scroll gesture dismiss the opening. Returning in the same tab and following section links go straight to the page. Reduced motion and data saver skip automatic playback.

## Review

Run the public site from the repository root with `python3 -m http.server 8080 --directory docs`. Check the following in Chrome and on a phone.

1. Load a fresh tab. Check the mountains, sunrise, comet, title and both hero buttons. Reload and confirm the tour remains accessible without a delay.
2. Try replay, mute, skip, Escape and a vertical swipe. Drag the bird horizontally and release. Use the arrows or Home with keyboard focus.
3. Try reduced motion and a browser without WebGL. Follow the download link directly. Confirm no intro blocks the link.
4. Play all three example tasks. The account and tab data are fictional. Check each installer against its exact published tag.

The original reference notes and Finder background export procedure are in [the previous design notes](ORBIT.md).
