import { build } from "esbuild";
import {
  readFileSync as read,
  mkdirSync,
  writeFileSync as write,
} from "node:fs";
import { createRequire } from "node:module";
import { resolve } from "node:path";
import { renderToStaticMarkup } from "react-dom/server";
import { createElement } from "react";
import { fileURLToPath } from "node:url";
export async function renderKit() {
  const { outputFiles } = await build({
    stdin: {
      contents:
        "export {App} from './prototype/src/main.tsx'; export {sections} from './prototype/src/settings.tsx'; export {defaults,article} from './prototype/src/model.ts'",
      resolveDir: process.cwd(),
      loader: "tsx",
    },
    write: false,
    bundle: true,
    external: ["react", "react/*"],
    platform: "node",
    format: "cjs",
    jsx: "automatic",
  });
  const exports = {};
  const art = {
    tiger: "tiger.svg",
    small: "16px.svg",
    Twilight: "Twilight.png",
    Munnar: "Munnar.png",
  };
  const mod = { exports };
  // Execute our local component bundle with deterministic asset references.
  new Function("module", "exports", "require", "art", outputFiles[0].text)(
    mod,
    exports,
    createRequire(import.meta.url),
    art,
  );
  const { App, sections, defaults, article } = mod.exports;
  return {
    sections,
    article,
    render: (initial = {}, prefs = {}) =>
      renderToStaticMarkup(
        createElement(App, {
          ...initial,
          preferences: { ...defaults, ...prefs },
        }),
      ),
  };
}
if (resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const { render, article } = await renderKit();
  const panels = [
    ["New Tab", {}, {}],
    ["Horizontal", { start: article }, { theme: "Light" }],
    [
      "Vertical",
      { start: "New Tab" },
      { theme: "Glass", side: true, wallpaper: "Munnar", dim: 38 },
    ],
    ["Settings", { start: "Settings" }, { theme: "Light" }],
    ["Privacy", { start: article, opened: "privacy" }, { theme: "Dark" }],
    ["Customize", { opened: "custom" }, { theme: "Midnight" }],
  ];
  let css = ["base", "pages"]
    .map((s) => read("prototype/src/" + s + ".css", "utf8"))
    .join("\n");
  const assets = [
    ["Twilight.png", "wallpapers/Twilight.png"],
    ["Munnar.png", "wallpapers/Munnar.png"],
    ["tiger.svg", "branding/kingfisher.svg"],
    ["16px.svg", "branding/16px.svg"],
  ];
  let cards = panels
    .map(
      ([name, state, prefs], i) =>
        '<section class="proof" id="view' +
        i +
        '"><div class="caption">0' +
        (i + 1) +
        " / 06 &nbsp; " +
        name +
        " &nbsp; · &nbsp; " +
        (prefs.theme || "Glass") +
        '</div><div class="sheet" inert>' +
        render(state, prefs).replaceAll(/<link[^>]*>/g, "") +
        "</div></section>",
    )
    .join("");
  for (const [search, file] of assets) {
    const mime = file.endsWith(".png") ? "png" : "svg+xml";
    const uri =
      "data:image/" +
      mime +
      ";base64," +
      read("design/" + file).toString("base64");
    if (mime === "png") {
      const key = search.split(".")[0];
      css +=
        ":root{--" +
        key +
        ':url("' +
        uri +
        '")}.photo' +
        key +
        "{width:100%;aspect-ratio:2.62;background-image:var(--" +
        key +
        ");background-size:cover;background-position:center}";
      cards = cards
        .replaceAll("url(&quot;" + search + "&quot;)", "var(--" + key + ")")
        .replaceAll(
          '<img src="' + search + '" alt="',
          '<div class="photo' + key + '" role="img" aria-label="',
        )
        .replaceAll('morning mist"/>', 'morning mist"></div>')
        .replaceAll('Mountains at dusk"/>', 'Mountains at dusk"></div>');
    } else cards = cards.replaceAll(search, uri);
  }
  mkdirSync("dist", { recursive: true });
  write(
    "dist/Reddy-Screen-Review.html",
    `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:"><title>Reddy · Six static UI states</title><style>${css}
 body{background:#dcdde1;padding:2.5vw;color:#1c1c21}.review{display:flex;gap:18px;align-items:center;flex-wrap:wrap}.review a{color:#851a34;text-decoration:none}.proof{margin:20px auto 4vw;max-width:1700px}.caption{padding:10px 0;font-weight:600}.sheet{position:relative;overflow:hidden;border-radius:13px;box-shadow:0 7px 26px #20212621}.sheet .app{position:relative;height:clamp(680px,62.5vw,1040px)}.sheet .float{animation:none;max-height:90%}.sheet .dismiss{position:absolute}.sheet .scene{position:absolute}.sheet .tab.selected{color:var(--text)}.sheet .toolbar{position:relative}.sheet .privacy{top:94px}.sheet .custom{bottom:13px} @media print{body{padding:0}.review{display:none}.proof{break-after:page}.sheet .app{height:720px}*{print-color-adjust:exact}}
 </style><div class="review"><h1>Reddy</h1>Static component views · Scroll to compare ${panels.map(([n], i) => '<a href="#view' + i + '">' + n + "</a>").join("")}</div>${cards}</html>`,
  );
  console.log("Rendered 6 script-free component views.");
}
