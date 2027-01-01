# Orbit · Reddy 1.0.0

The small symbol and the interactive model use the same three shapes. A warm sun sits between two tapered arcs. On a phone, a dark background separates the arcs from a busy wallpaper. The larger website version uses depth, reflections and a turntable interaction to make that geometry easier to see.

## Artwork

Edit [orbit.svg](branding/orbit.svg) in its original 128-unit viewBox. With Node, Inkscape 1.x and ImageMagick 6 available, run `node scripts/export-brand.mjs` from the repository root. The exporter writes the website mark, monochrome variants, the multi-resolution Windows and macOS icons and the Android foreground. The Android icon uses a separate background layer. Check circular, squircle and monochrome launchers and inspect the smallest Windows size before committing.

The desktop app and the website use local assets. The [WebGL renderer](../docs/orbit.js) shapes the two arcs along Bézier curves. Changing the mark's contours also requires updating the renderer and fallback. When WebGL is unavailable, the [static render](../docs/orbit.webp) occupies the same layout box. The tour and downloads remain functional.

The installer uses a 720 × 460 point Finder window. Its [layout source](install/layout.svg) uses an Inter typeface and a local JPEG conversion of the [dawn artwork](../docs/dawn.webp). To regenerate the two-times background with Inter installed, run the following from the project root.

```sh
mkdir -p out
convert docs/dawn.webp -quality 98 out/dawn-source.jpg
inkscape design/install/layout.svg -o out/bg.png
convert out/bg.png -sampling-factor 4:4:4 -quality 95 design/install/window.jpg
```

Keep the icon centers at (180, 236) and (540, 236). Finder draws both icons, their labels and the copy action. The animation embedded in the README illustrates the gesture.

## Interaction references

The following ten references span portfolios, service studios, campaigns, products and software. Reddy uses its own meshes, code, page layouts and artwork.

| Reference | What to examine | Application in Reddy |
| --- | --- | --- |
| [Active Theory](https://www.awwwards.com/sites/active-theory-v5) | A studio represented by a place | One landscape connects the website, release cover and installer. |
| [Quynh Folio](https://www.awwwards.com/sites/quynh-folio) | Personal work as a playground | Let visitors rotate the symbol. Keep one creator portrait. |
| [Cuberto](https://www.awwwards.com/sites/cuberto) | Scroll transitions between projects | The browser tilts into view as the title leaves. |
| [Watson Design Group](https://www.awwwards.com/sites/watson-design-group) | Cursor feedback | The cursor changes on demo actions. Native focus and touch remain available. |
| [The Year of Greta](https://www.awwwards.com/sites/the-year-of-greta) | Timeline driven by scrolling | Three moments in a student's day connect the feature examples. |
| [AirPods Pro](https://www.awwwards.com/sites/apple-airpods-pro) | Keeping an object in frame as the story changes | One sticky stage for tabs, accounts and floating playback. |
| [The Content Architecture](https://www.awwwards.com/sites/the-content-architecture) | Product showreel and working examples | A short guided reel sits alongside hands-on controls. |
| [Autopilot](https://www.awwwards.com/sites/autopilot) | A scroll sequence and a distinct ending | The mark turns again as the visitor reaches the footer. |
| [Linear](https://linear.app/) | Workflows grouped by task | Steps describe what a student can do and on which device. |
| [Stripe](https://stripe.com/) | Navigation by use case | Quick Actions accepts task names such as “Gmail” or “download”. |

## Review before deployment

- Test the site by keyboard, touch and mouse. Open the reel, skip a scene, pause and close it. Confirm that focus returns to its trigger.
- Use reduced motion and disable WebGL. All content must remain readable. Check the 320 px layout and short landscape windows.
- Compare the official tag, package metadata and checksum file. Never use a temporary CI APK as a public download.
- Confirm the real start page separately from the website illustrations. Do not use the sample inbox to claim that a provider supports a particular sign-in flow.
