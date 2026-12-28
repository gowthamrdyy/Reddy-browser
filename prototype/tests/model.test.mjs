import test from "node:test";
import assert from "node:assert/strict";
import {
  closeTab,
  tab,
  visit,
  page,
  reorder,
  address,
  interpret,
  domain,
  article,
  journal,
  load,
  defaults,
  toggle,
} from "../src/model.ts";
test("navigating after Back drops only the forward entries", () => {
  const s = visit(visit(tab(10), article), journal);
  const branch = visit({ ...s, index: 1 }, "Settings");
  assert.deepEqual(branch.stack, ["New Tab", article, "Settings"]);
  assert.equal(page(s), journal);
  assert.equal(visit(s, journal), s);
});
test("close selects the adjacent tab and respects Spaces", () => {
  const ts = [tab(1), tab(2, article), tab(3, journal, "College"), tab(4)];
  assert.equal(closeTab(ts, 2, 2, 5).active, 4);
  assert.equal(closeTab(ts, 4, 4, 5).active, 2);
  assert.equal(closeTab(ts, 1, 4, 5).active, 1);
  const { tabs, active } = closeTab(ts, 3, 3, 5);
  assert.equal(active, 5);
  assert.equal(tabs.at(-1).space, "College");
  assert.equal(page(tabs.at(-1)), "New Tab");
});
test("reorder preserves other tabs and denies cross-Space drops", () => {
  const ts = [tab(1), tab(2), tab(3, "New Tab", "College")];
  assert.deepEqual(
    reorder(ts, 1, 2).map((t) => t.id),
    [2, 1, 3],
  );
  assert.deepEqual(reorder(ts, 3, 2), ts);
  assert.deepEqual(reorder(ts, 0, 2), ts);
});
test("bookmarks toggle without duplication", () => {
  assert.deepEqual(toggle([article], article), []);
  assert.deepEqual(toggle([], article), [article]);
});
test("demo pages have stable addresses without external navigation", () => {
  assert.equal(interpret(address(article)), article);
  assert.equal(interpret("REDDY://SETTINGS"), "Settings");
  assert.equal(interpret("youtube.com"), "YouTube");
  assert.equal(domain(article), "fieldnotes.example");
  assert.equal(domain("Settings"), "");
  assert.equal(domain("sample search"), "");
  assert.equal(address("constructor"), "constructor");
});
test("settings load valid local preferences and recover from storage errors", () => {
  let json = JSON.stringify({
    ...defaults,
    theme: "Light",
    bookmarks: ["one"],
    custom: "https://invalid.example/image.png",
  });
  Object.defineProperty(globalThis, "localStorage", {
    configurable: true,
    value: { getItem: () => json },
  });
  assert.equal(load().theme, "Light");
  assert.deepEqual(load().bookmarks, ["one"]);
  assert.equal(load().custom, "");
  json = "{";
  assert.deepEqual(load(), defaults);
  delete globalThis.localStorage;
  assert.deepEqual(load(), defaults);
});
