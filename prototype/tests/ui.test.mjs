import test from "node:test";
import assert from "node:assert/strict";
import { renderKit } from "../../scripts/snapshots.mjs";
import { readFileSync } from "node:fs";
import { createHash } from "node:crypto";
const { render, sections, article } = await renderKit();
for (const theme of ["Light", "Dark", "Glass", "Midnight", "System"])
  test(
    theme +
      " renders the New Tab and native-style control labels in both layouts",
    () => {
      for (const side of [false, true]) {
        const text = render({}, { theme, side });
        assert.ok(text.includes('aria-label="Address bar"'));
        assert.ok(text.includes('aria-label="Privacy Protection"'));
        assert.ok(text.includes("Customize"));
        assert.equal(text.includes('class="side"'), side);
        assert.ok(!text.includes("Gowtham"));
        assert.match(text, /Twilight.png/);
      }
    },
  );
test("every settings category renders its expected title", () => {
  assert.equal(sections.length, 21);
  for (const category of sections) {
    const body = render({ start: "Settings", category });
    assert.ok(
      body.includes("<h1>" + category.replaceAll("&", "&amp;") + "</h1>"),
      category,
    );
  }
});
test("privacy choices are contextual and include no invented metrics", () => {
  const local = render({ opened: "privacy" });
  const remote = render(
    { start: article, opened: "privacy" },
    { exceptions: { "fieldnotes.example": "Custom" } },
  );
  assert.doesNotMatch(local, /Disabled for this website/);
  assert.match(remote, /Disabled for this website/);
  assert.match(remote, /Ad Blocking/);
  assert.match(remote, /Tracking Protection/);
  assert.match(remote, /No requests are filtered/);
  assert.doesNotMatch(remote, /\d+ (ads|trackers)/i);
});
test("all overlays and empty states render locally", () => {
  for (const opened of [
    "menu",
    "tabs",
    "commands",
    "custom",
    "address",
    "bookmark",
    "info",
    "engines",
    "spaces",
    "shortcut",
  ]) {
    assert.match(render({ opened }), /class="float /, opened);
  }
  for (const start of [
    "Quick Notes",
    "History",
    "Downloads",
    "Bookmarks",
    "https://example.org",
    "<script>sample</script>",
  ]) {
    const text = render({ start });
    assert.doesNotMatch(text, /<script>|<iframe|<img[^>]+src="https?:/i);
  }
});
test("offline bundle has a matching CSP script hash and no remote subresources", () => {
  const src = readFileSync("dist/Reddy-Preview.html", "utf8");
  const code = src.match(/<script>([\s\S]+?)<\/script>/)[1];
  const hash = createHash("sha256").update(code).digest("base64");
  assert.ok(src.includes("script-src 'sha256-" + hash + "'"));
  assert.ok(src.includes("default-src 'none'"));
  assert.doesNotMatch(
    src,
    /<(?:iframe|link|script|img)\b[^>]*\b(?:src|href)="https?:/i,
  );
});
test("tab overview offers keyboard filtering, direct close and restore", () => {
  const html = render({ opened: "tabs" });
  assert.match(html, /aria-label="Tab overview"/);
  assert.match(html, /aria-label="Search open tabs"/);
  assert.equal((html.match(/aria-label="Close tab /g) || []).length, 3);
  assert.match(html, /Reopen last tab/);
  assert.match(html, /Current/);
});
test("available search engines appear in the picker and home prompt", () => {
  for (const engine of ["Google", "DuckDuckGo", "Bing", "Brave"]) {
    const html = render({ opened: "engines" }, { engine });
    assert.ok(html.includes("Search " + engine + " or enter a URL"));
    assert.ok(html.includes(">" + engine + "<"));
  }
});
