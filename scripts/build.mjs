import { build } from "esbuild";
import {
  readFileSync as read,
  writeFileSync as write,
  mkdirSync,
} from "node:fs";
import { createHash } from "node:crypto";
const inline = (path, type) =>
  "data:image/" + type + ";base64," + read(path).toString("base64");
const assets = Object.fromEntries(
  ["Twilight", "Munnar"].map((n) => [
    n,
    inline("design/wallpapers/" + n + ".png", "png"),
  ]),
);
for (const [k, file] of Object.entries({
  tiger: "kingfisher",
  small: "16px",
  white: "reverse",
}))
  assets[k] = inline("design/branding/" + file + ".svg", "svg+xml");
const notices = ["react", "react-dom", "scheduler", "lucide-react"]
  .map((pkg) => pkg + "\n" + read("node_modules/" + pkg + "/LICENSE", "utf8"))
  .join("\n");
const out = await build({
  bundle: true,
  write: false,
  minify: true,
  entryPoints: ["prototype/src/start.tsx"],
  format: "iife",
  target: "es2022",
  define: { "process.env.NODE_ENV": '"production"' },
  legalComments: "inline",
});
const code = (
  "const art=" +
  JSON.stringify(assets) +
  ";" +
  out.outputFiles[0].text
).replace(/<\/script/gi, "<\\/script");
const hash = createHash("sha256").update(code).digest("base64");
const css = ["base", "pages"]
  .map((p) => read("prototype/src/" + p + ".css", "utf8"))
  .join("\n");
mkdirSync("dist", { recursive: true });
write(
  "dist/Reddy-Preview.html",
  `<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; script-src 'sha256-${hash}'; base-uri 'none'; form-action 'none'; object-src 'none'">
<link rel="icon" href="${assets.small}"><title>Reddy · Design prototype</title><style>${css}</style></head>
<body><div id="root">Open this local preview in a desktop browser with JavaScript enabled.</div><script>${code}</script><!--${notices.replaceAll("--", "–")}--></body></html>`,
);
console.log("Built dist/Reddy-Preview.html");
