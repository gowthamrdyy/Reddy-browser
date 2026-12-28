import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
const host = "127.0.0.1",
  port = 4177;
createServer(async (req, res) => {
  const file = req.url?.split("?")[0];
  const review =
    /^\/(Review\.html|0[123]-(crimson|graphite|glass)\.svg|16px\.svg)$/.test(
      file,
    );
  if (req.headers.host !== host + ":" + port || (!review && file !== "/"))
    return res.writeHead(404).end();
  try {
    const buf = await readFile(
      review ? "design/branding" + file : "dist/Reddy-Preview.html",
    );
    res
      .writeHead(200, {
        "Content-Type": file.endsWith(".svg")
          ? "image/svg+xml"
          : "text/html; charset=utf-8",
        "Cache-Control": "no-store",
        "X-Frame-Options": "DENY",
      })
      .end(buf);
  } catch {
    res.writeHead(503).end("Build the prototype first with npm run build.");
  }
}).listen(port, host, () =>
  console.log("Reddy preview • http://" + host + ":" + port + "/"),
);
