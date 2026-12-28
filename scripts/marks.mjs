import { writeFileSync as write, readFileSync as read } from "node:fs";
const out = "design/branding/";
const pair = (fragment) =>
  fragment + '<g transform="translate(100 0) scale(-1 1)">' + fragment + "</g>";
const silhouette =
  "M50 9Q38 9 29 13C16 0 0 8 5 24L10 34 4 52 11 50 5 64 14 62Q16 76 35 85Q39 94 50 94Q61 94 65 85Q84 76 86 62L95 64 89 50 96 52 90 34 95 24C100 8 84 0 71 13Q62 9 50 9Z";
const face =
  pair(
    '<path d="M12 15Q16 11 24 18L14 27Q10 20 12 15 M27 13Q30 24 44 31L36 11 M3 30L29 40Q23 31 8 26 M21 43Q33 40 42 49Q27 56 21 43 M4 50Q25 52 33 64Q17 58 6 62 M11 65Q23 62 32 71L16 72 M46 68Q37 58 31 66C27 72 33 82 41 81Q48 81 48 75L40 69Z"/>',
  ) +
  '<path d="M43 6L50 39 57 6 M39 84Q50 87 61 84Q50 95 39 84 M42 65Q50 62 58 65L50 72Z"/>';
const svg = (body) =>
  '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">' +
  body +
  "</svg>";
const mask =
  '<mask id="cut"><path fill="white" d="' +
  silhouette +
  '"/><g fill="black">' +
  face +
  "</g></mask>";
const flat = (color) =>
  svg(
    "<defs>" +
      mask +
      '</defs><path mask="url(#cut)" fill="' +
      color +
      '" d="' +
      silhouette +
      '"/>',
  );
const ink = svg(
  '<path d="' +
    silhouette +
    '" fill="#e9e9ed"/><g fill="#24252c">' +
    pair(
      '<path d="M9 32Q0 14 11 8Q20 2 31 14L22 21Q14 9 12 17L15 27Z M16 28Q22 14 39 10L46 36 32 24 26 29 42 39 46 60 36 43Z M4 54L10 34 34 48 38 55 24 51 34 64 19 56Z M6 65L14 59 28 65Q23 74 36 83Q19 80 14 68Z"/>',
    ) +
    '<path d="M44 9H56L50 32Z M40 64Q50 60 60 64L50 73Z M32 80Q44 84 50 74Q56 84 68 80Q50 106 32 80Z"/></g>',
);
const bevel = svg(
  '<defs><linearGradient id="red" x2=".3" y2="1"><stop stop-color="#ff93a4"/><stop offset=".32" stop-color="#d1385c"/><stop offset=".67" stop-color="#a41234"/><stop offset="1" stop-color="#640d29"/></linearGradient>' +
    mask +
    '</defs><path fill="#241922" d="' +
    silhouette +
    '"/><g mask="url(#cut)"><path fill="url(#red)" stroke="#ffa8ac" stroke-width="2" d="' +
    silhouette +
    '"/>' +
    pair(
      '<path fill="#fff" opacity=".12" d="M10 14Q21 3 50 13L50 55 14 29Z M3 47L43 75 35 89 8 65Z"/><path fill="#f8ebef" d="M29 53L40 56 44 65 35 62Z"/>',
    ) +
    "</g>",
);
const micro = svg(
  '<path fill="#c12b49" fill-rule="evenodd" d="M6 25Q0 -2 27 13L43 10 50 34 57 10 73 13Q100 -2 94 25L89 35 95 55 78 52 92 67 Q83 82 56 93H44Q16 81 8 67L22 52 5 55 11 35Z M15 37Q31 35 42 47Q23 53 15 37 M85 37Q69 35 58 47Q77 53 85 37 M35 62Q50 58 65 62L50 76Z"/>',
);
const marks = {
  "01-crimson": flat("#b42342"),
  "02-graphite": ink,
  "03-glass": bevel,
  "16px": micro,
  reverse: flat("#ffffff"),
  mono: flat("#17171a"),
};
for (const [name, data] of Object.entries(marks))
  write(out + name + ".svg", data);
const sheet = (large) =>
  ["light", "dark"]
    .map(
      (bg) =>
        '<section class="' +
        bg +
        '">' +
        Object.keys(marks)
          .slice(0, 3)
          .map(
            (name, i) =>
              "<article><h2>" +
              ["01 &nbsp; Crimson", "02 &nbsp; Graphite", "03 &nbsp; Glass"][
                i
              ] +
              "</h2><div>" +
              (large ? [512] : [16, 32, 64, 128])
                .map(
                  (n) =>
                    '<figure><img width="' +
                    n +
                    '" src="' +
                    name +
                    '.svg"><figcaption>' +
                    n +
                    " px</figcaption></figure>",
                )
                .join("") +
              "</div></article>",
          )
          .join("") +
        "</section>",
    )
    .join("");
write(
  out + "Review.html",
  '<!doctype html><html lang="en"><meta charset=utf-8><title>Reddy · Icon review</title><style>body{margin:0;font:14px system-ui;background:#f5f5f7;color:#17171a}header{display:flex;align-items:center;gap:24px;padding:18px 4vw}h1{font-size:20px}h2{font-size:14px;margin:0}section{display:flex;flex-wrap:wrap;justify-content:space-around;padding:32px 1vw;gap:24px}.dark{background:#151518;color:#fff}article>div{display:flex;align-items:baseline;gap:22px}figure{text-align:center;margin:18px 0 0}figcaption{margin-top:16px;font-size:12px}summary{padding:22px 4vw;cursor:pointer}</style><header><img width="32" src="01-crimson.svg"><h1>Reddy &nbsp; / &nbsp; Tiger studies</h1>Provisional · 01 &nbsp; <img width="16" src="16px.svg"> Optical size</header>' +
    sheet(false) +
    "<details><summary>Inspect 512 px originals on both surfaces</summary>" +
    sheet(true) +
    "</details></html>",
);
