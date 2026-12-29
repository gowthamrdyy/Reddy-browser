import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";
const controller = readFileSync("browser/desktop/start.js", "utf8");
function launch(storage, hash = "") {
  const nodes = {};
  const walls = ["Munnar", "Twilight", "Solid"].map((value) => ({
    value,
    checked: value === "Munnar",
  }));
  const one = (key) =>
    (nodes[key] ??= { value: "DuckDuckGo", focus() {}, setAttribute() {} });
  const document = {
    querySelector: one,
    querySelectorAll: (selector) =>
      selector === "#engines button" ? [] : walls,
    documentElement: { dataset: {}, style: { setProperty() {} } },
    body: { classList: { toggle() {} } },
  };
  vm.runInNewContext(controller, {
    document,
    localStorage: storage,
    location: { hash },
    setInterval() {},
  });
  return one;
}
test("desktop launch remembers provider, never saves search text", () => {
  let data = "";
  const storage = { getItem: () => data, setItem: (_, v) => (data = v) };
  const page = launch(storage);
  assert.equal(page("form").action, "https://duckduckgo.com/");
  page("input[type=search]").value = "do not save";
  for (const [name, url] of [
    ["Google", "www.google.com"],
    ["Bing", "www.bing.com"],
    ["Brave", "search.brave.com"],
  ]) {
    page("#engine").value = name;
    page("#engine").onchange();
    assert.equal(launch(storage)("form").action, "https://" + url + "/search");
    assert.ok(!data.includes("do not save"));
  }
});
test("desktop provider rejects unknown values and works without storage", () => {
  const page = launch({
    getItem: () => '{"engine":"https://example.org"}',
    setItem() {
      throw new Error("blocked");
    },
  });
  assert.equal(page("form").action, "https://duckduckgo.com/");
  page("#engine").value = "Google";
  page("#engine").onchange();
  assert.equal(page("form").action, "https://www.google.com/search");
  assert.match(page("#hint").textContent, /only/);
});

test("appearance survives reopening and reset keeps the search provider", () => {
  let data = "";
  const storage = { getItem: () => data, setItem: (_, v) => (data = v) };
  const start = launch(storage);
  start("#engine").value = "Google";
  start("#timeVisible").checked = false;
  start("#dim").value = 40;
  start("#blur").value = 7;
  start("#dim").onchange();
  const again = launch(storage);
  assert.equal(again("#clock").hidden, true);
  assert.equal(again("#dim").value, 40);
  assert.equal(again("#blur").value, 7);
  again("#reset").onclick();
  assert.equal(again("#clock").hidden, false);
  assert.equal(again("#engine").value, "Google");
  assert.equal(again("#blur").value, 0);
});

test("desktop accent is validated, retained and reset", () => {
  let data = '{"accent":"unknown"}';
  const storage = { getItem: () => data, setItem: (_, v) => (data = v) };
  const page = launch(storage);
  assert.equal(page("#accent").value, "Rose");
  page("#accent").value = "Ocean";
  page("#accent").onchange();
  assert.equal(launch(storage)("#accent").value, "Ocean");
  page("#reset").onclick();
  assert.equal(launch(storage)("#accent").value, "Rose");
});

test("minimal layout preserves clock preferences across layout changes", () => {
  let data = '{"layout":"unknown"}';
  const storage = { getItem: () => data, setItem: (_, v) => (data = v) };
  const start = launch(storage);
  assert.equal(start("#layout").value, "Center");
  start("#layout").value = "Minimal";
  start("#layout").onchange();
  const page = launch(storage);
  assert.equal(page("#clock").hidden, true);
  assert.equal(page("#timeVisible").disabled, true);
  page("#layout").value = "Split";
  page("#layout").onchange();
  assert.equal(page("#clock").hidden, false);
  assert.equal(launch(storage)("#layout").value, "Split");
  page("#reset").onclick();
  assert.equal(launch(storage)("#layout").value, "Center");
});

test("engine shortcuts only change the submitted search", () => {
  let data = "";
  const page = launch({ getItem: () => data, setItem: (_, v) => (data = v) });
  const field = page("input[type=search]");
  const form = page("form");
  for (const [prefix, target] of [
    ["!g", "https://www.google.com/search"],
    ["!br", "https://search.brave.com/search"],
    ["!b", "https://www.bing.com/search"],
    ["!D", "https://duckduckgo.com/"],
  ]) {
    field.value = prefix;
    field.oninput();
    assert.equal(page("#engines").hidden, false);
    let blocked = false;
    form.onsubmit({
      preventDefault() {
        blocked = true;
      },
    });
    assert.equal(blocked, true);
    field.value = prefix + "   video & audio";
    form.onsubmit({
      preventDefault() {
        assert.fail();
      },
    });
    assert.equal(form.action, target);
    const values = new Map();
    form.onformdata({ formData: values });
    assert.equal(values.get("q"), "video & audio");
    assert.equal(page("#engine").value, "DuckDuckGo");
    assert.equal(data, "");
  }
  field.value = "!github cats";
  field.oninput();
  assert.equal(form.action, "https://duckduckgo.com/");
  assert.equal(page("#engines").hidden, true);
});

test("private start page avoids persistent preferences and exposes session guidance", () => {
  let accessed = false;
  const page = launch(
    {
      getItem() {
        accessed = true;
      },
      setItem() {
        accessed = true;
      },
    },
    "#private",
  );
  page("#engine").value = "Google";
  page("#engine").onchange();
  assert.equal(page("form").action, "https://www.google.com/search");
  assert.equal(page("#privateNote").hidden, false);
  assert.equal(accessed, false);
  let open = false;
  page("#connection").showModal = () => {
    open = true;
  };
  page("#connection").close = () => {
    open = false;
  };
  page("#connect").onclick();
  assert.equal(open, true);
  page("#closeConnect").onclick();
  assert.equal(open, false);
});
