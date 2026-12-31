import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";
const controller = readFileSync("browser/desktop/start.js", "utf8");
function launch(storage, hash = "", source = controller, timers = {}) {
  const nodes = {};
  const walls = ["Bengal", "Twilight", "Solid"].map((value) => ({
    value,
    checked: value === "Bengal",
  }));
  const choices = ["DuckDuckGo", "Google", "Bing", "Brave"].map(provider => ({
    dataset: { provider }, setAttribute() {}, focus() { this.focused = true; },
  }));
  nodes["choices"] = choices;
  nodes.finish = ["Glass","Light","Dark","AMOLED"].map(textContent=>({textContent,setAttribute(){}}));
  nodes.first = ["Google","DuckDuckGo","Bing","Brave"].map(textContent=>({textContent,setAttribute(){}}));
  const one = (key) =>
    (nodes[key] ??= { value: "DuckDuckGo", focus() {}, setAttribute() {}, style: {setProperty() {}},
       classList: {toggle() {}}, getBoundingClientRect: () => ({top:230, bottom:296}) });
  const document = {
    querySelector: one,
    querySelectorAll: (selector) =>
      selector === "#finish button" ? nodes.finish :
      selector === "#firstEngine button" ? nodes.first :
      selector === "#picker button" ? choices :
      selector.includes("wallpaper") ? walls : [],
    addEventListener(name,fn) { if(name==="visibilitychange") timers.visibility=hidden=>{document.hidden=hidden; fn();}; },
    documentElement: { dataset: {}, style: { setProperty() {} } },
    body: { classList: { toggle() {} } },
  };
  vm.runInNewContext(source, {
    document,
    localStorage: storage,
    location: { hash },
    innerHeight: 768, URL, setTimeout:timers.set || (()=>0), clearTimeout:timers.clear || (()=>{}),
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
  assert.equal(page("#accent").value, "Amber");
  page("#accent").value = "Ocean";
  page("#accent").onchange();
  assert.equal(launch(storage)("#accent").value, "Ocean");
  page("#reset").onclick();
  assert.equal(launch(storage)("#accent").value, "Amber");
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

test("start picker selects with keyboard, closes and persists a validated provider", () => {
  let saved = "";
  const storage = {getItem: () => saved, setItem: (_, v) => (saved = v)};
  const page = launch(storage);
  const picker = page("#picker"), options = page("choices");
  page("#engine").onkeydown({key:"ArrowDown",preventDefault() {}});
  assert.equal(picker.hidden,false);
  picker.onkeydown({key:"End",target:options[0],preventDefault() {}});
  assert.equal(options[3].focused,true);
  options[3].onclick();
  assert.equal(picker.hidden,true);
  assert.equal(launch(storage)("#engine").value,"Brave");
  page("#engine").onclick();
  picker.onkeydown({key:"Escape"});
  assert.equal(picker.hidden,true);
});

test("custom shortcuts reject unsafe targets and credentials", () => {
  let writes = 0;
  const page = launch({getItem: () => null, setItem: () => ++writes});
  page("#shortcutName").value = "News";
  for (const url of ["javascript:alert(1)", "file:///private", "https://host@invalid.test/"]) {
    page("#shortcutURL").value = url;
    page("#saveLink").onclick();
    assert.match(page("#linkError").textContent, /HTTPS/);
  }
  assert.equal(writes,0);
});

test("profile badges stay local to each start page store and never appear in Private",()=>{
  const stores = ["Personal","Study","Work"].map(()=> {
    let data="";
    return {getItem:()=>data,setItem:(_,v)=>{data=v;}};
  });
  const names=["Home","Class","Team"];
  stores.forEach((store,i)=>{
    const p=launch(store);
    p("#identity").close=()=>{};
    p("#alias").value=names[i];
    p("#badge"+i).onclick();
    p("#saveBadge").onclick();
  });
  stores.forEach((store,i)=>{
    assert.equal(launch(store)("#badge").textContent.slice(3),names[i]);
    assert.equal(launch(store,"#private")("#badge").hidden,true);
  });
  const p=launch(stores[1]);
  p("#identity").close=()=>{};
  p("#clearBadge").onclick();
  p("#saveBadge").onclick();
  assert.equal(launch(stores[1])("#badge").textContent,"✦");
  assert.equal(launch(stores[0])("#badge").textContent,"✦  Home");
});

test("private mode never initializes wallpaper storage", () => {
  const guarded = controller.replace("(() => {",
    'Object.defineProperty(globalThis,"indexedDB",{get(){throw Error("private storage read")}}); (() => {');
  launch({getItem(){throw Error("unexpected read")}}, "#private", guarded);
});

test("finish and custom accent survive reopening, reset clears custom appearance",()=>{
  let data="";
  const storage={getItem:()=>data,setItem:(_,v)=>data=v};
  const page=launch(storage);
  page("finish")[3].onclick();
  page("#customColor").onchange({target:{value:"#5932ac"}});
  assert.equal(JSON.parse(data).finish,"AMOLED");
  assert.equal(launch(storage)("#customColor").value,"#5932ac");
  assert.equal(launch(storage)("#follow").checked,false);
  page("#reset").onclick();
  assert.equal(JSON.parse(data).finish,"Glass");
  assert.equal(JSON.parse(data).customColor,"");
});
test("reject unknown toolbar entries, duplicate tools and invalid colours",()=>{
  let data=JSON.stringify({finish:"bad",toolOrder:["size","size","script"],customColor:"url(bad)"});
  const page=launch({getItem:()=>data,setItem:(_,v)=>data=v});
  page("#size").onclick();
  assert.deepEqual(JSON.parse(data).toolOrder,["size","connect","study","badge"]);
  assert.equal(JSON.parse(data).customColor,"");
  assert.equal(JSON.parse(data).finish,"Glass");
});
test("setup commits engine and nickname only on completion",()=>{
  let data="";
  const page=launch({getItem:()=>data,setItem:(_,v)=>data=v});
  page("#welcome").close=()=>{};
  page("#firstName").value="  Study  ";
  page("first")[0].onclick();
  assert.equal(data,"");
  page("#finishSetup").onclick();
  assert.equal(JSON.parse(data).engine,"Google");
  assert.equal(JSON.parse(data).alias,"Study");
});
test("private tab never asks to set up or saves custom colours",()=>{
  let writes=0;
  const page=launch({getItem(){throw Error()},setItem(){writes++}},"#private");
  page("#customColor").onchange({target:{value:"#226655"}});
  page("finish")[1].onclick();
  assert.equal(page("#finishSetup").onclick,undefined);
  assert.equal(writes,0);
});

test("clock wakes at the next minute, stops in hidden tabs and resumes once", () => {
  const waiting = new Map();
  let seq=0;
  const timers={set(fn,delay){waiting.set(++seq,{fn,delay});return seq;},clear(id){waiting.delete(id);}};
  const ui=launch({getItem:()=>null,setItem(){}}, "",controller,timers);
  assert.equal(waiting.size,1);
  const [{delay}]=waiting.values();
  assert.ok(delay>0 && delay<=60020);
  timers.visibility(true);
  assert.equal(waiting.size,0);
  timers.visibility(false); timers.visibility(false);
  assert.equal(waiting.size,1);
  ui("#timeVisible").checked=false;
  ui("#timeVisible").onchange();
  assert.equal(waiting.size,0);
});

test("focus timer is idle until started and catches up on visibility",()=>{
  const js=readFileSync("browser/desktop/study.js","utf8");
  const nodes={}, el=id=>nodes[id]??={};
  let now=0, next=null, visibility;
  const document={hidden:false,addEventListener(name,fn){if(name==="visibilitychange")visibility=fn;}};
  vm.runInNewContext(js.slice(js.indexOf("let endTime"),js.indexOf('const canvas = el("shot")')),{
    el,document,Date:{now:()=>now},setTimeout(fn){next=fn;return 1;},
    clearTimeout(){next=null;},status:msg=>{nodes.message=msg;}
  });
  assert.equal(next,null);
  el("focusClock").onclick();
  assert.equal(typeof next,"function");
  document.hidden=true;visibility();
  assert.equal(next,null);
  now=1501000;document.hidden=false;visibility();
  assert.equal(el("study").textContent,"Study");
  assert.equal(nodes.message,"Focus session complete.");
  assert.equal(next,null);
});
test("new tab energy mode is opt-in, resettable and isolated from private windows", () => {
  let data = "";
  const store = {getItem:()=>data,setItem:(_,value)=>{data=value;}};
  const first = launch(store);
  assert.equal(first("#eco").checked,false);
  first("#eco").checked=true;
  first("#eco").onchange();
  assert.equal(launch(store)("#eco").checked,true);
  assert.equal(launch(store,"#private")("#eco").checked,false);
  assert.equal(launch(store)("#eco").checked,true);
  first("#reset").onclick();
  assert.equal(launch(store)("#eco").checked,false);
});
test("photo palette separates warm and cool accents, ignoring transparent pixels", () => {
  const from = controller.indexOf("function photoAccent(");
  const palette = vm.runInNewContext("("+controller.slice(from,controller.indexOf("const faces =",from))+")");
  assert.equal(palette([255,0,0,255]),"ef6868");
  assert.equal(palette([0,255,0,255]),"68ef68");
  assert.equal(palette([255,0,0,0,0,0,255,255]),"6868ef");
  assert.equal(palette([130,130,130,255]),"bcc7d3");
});
