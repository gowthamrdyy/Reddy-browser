import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const source = readFileSync("browser/desktop/study.js","utf8");
const markup = readFileSync("browser/desktop/start.html","utf8");
function desk(hash="", store=new Map()) {
  const nodes = {}, pixels = new Uint32Array(16);
  const ctx = {
    drawImage() { pixels.fill(0xffff00ff); },
    fillRect(x,y,w,h) {
      assert.equal(this.fillStyle,"#000");
      for(let i=y;i<y+h;i++) pixels.fill(0xff000000,i*4+x,i*4+x+w);
    }
  };
  function node() {
    return {value:"",style:{},hidden:true,children:[],
      setAttribute(){}, focus(){}, append(...items){this.children.push(...items);},
      replaceChildren(){this.children=[];}, showModal(){this.open=true;},
      close(){this.open=false;this.onclose();},getContext(){return ctx;},
      setPointerCapture(){},getBoundingClientRect(){return {left:0,top:0,width:8,height:8};}
    };
  }
  function el(id) {
    assert.ok(markup.includes('id="'+id+'"'),id);
    return nodes[id] ??= node();
  }
  const timers = new Map();
  let visibility, timerId = 0;
  const document = {
    hidden:false,getElementById:el,createElement:node,querySelectorAll:()=>[],
    addEventListener(name,fn){if(name==="visibilitychange")visibility=fn;}
  };
  vm.runInNewContext(source,{
    location:{hash},URL,document,
    window:{addEventListener(){}},setTimeout(fn){timers.set(++timerId,fn);return timerId;},clearTimeout(id){timers.delete(id);},confirm:()=>true,
    localStorage:{getItem:k=>store.get(k),setItem:(k,v)=>store.set(k,v)},
    navigator:{mediaDevices:{getDisplayMedia:async opts=>{
      assert.equal(opts.audio,false); throw Error("denied");
    }}}, createImageBitmap:async ()=>({width:4,height:4,close(){}})
  });
  return {nodes,el,pixels,store,timers,hide(hidden){document.hidden=hidden;visibility();}};
}

test("Study restores a pinned note and exact source URLs, dismisses preview and detects conflicting edits",()=>{
  const {el,store}=desk();
  el("study").onclick();
  el("spaceTitle").value="Physics";
  el("note").value="Energy";
  el("lecture").value="https://user@example.org";
  el("saveSpace").onclick();
  assert.equal(store.size,0);
  el("lecture").value="https://example.org/?t=73";
  el("paper").value="https://example.org/a.pdf#page=9";
  el("pinNote").onclick();
  el("saveSpace").onclick();
  const second=desk("",store).el;
  second("study").onclick();
  for(const id of ["lecture","paper","note"]) assert.equal(second(id).value,el(id).value);
  assert.equal(second("pinNote").textContent,"Pinned");
  second("openPaper").onclick();
  assert.equal(second("previewHost").textContent,"https://example.org");
  second("desk").oncancel({preventDefault(){}});
  assert.ok(second("linkCard").hidden && second("desk").open);
  el("note").value="New";
  el("saveSpace").onclick();
  second("saveSpace").onclick();
  assert.match(second("deskStatus").textContent,/another tab/);
  assert.deepEqual(desk("#private",store).nodes,{});
});

test("Study cancels capture and blackens all touched pixels at scaled coordinates",async()=>{
  const {el,pixels,store}=desk();
  el("study").onclick();
  el("captureMode").onclick();
  await el("takeShot").onclick();
  assert.match(el("deskStatus").textContent,/cancelled/);
  assert.ok(el("editShot").hidden);
  await el("localShot").onchange({target:{files:[{type:"image/png",size:100}]}});
  const canvas=el("shot");
  canvas.onpointerdown({isPrimary:true,clientX:5.5,clientY:5.5});
  canvas.onpointerup({isPrimary:true,clientX:2.4,clientY:2.4});
  for(let i=0;i<16;i++) assert.equal(pixels[i],[5,6,9,10].includes(i)?0xff000000:0xffff00ff);
  el("deskClose").onclick();
  assert.equal(canvas.width,1);
  assert.equal(store.size,0);
});

test("Study timer pauses work while hidden and resumes without duplicating callbacks",()=>{
  const {el,timers,hide}=desk();
  assert.equal(timers.size,0);
  el("focusClock").onclick();
  assert.equal(timers.size,1);
  hide(true);
  assert.equal(timers.size,0);
  hide(false);hide(false);
  assert.equal(timers.size,1);
  el("focusClock").onclick();
  assert.equal(timers.size,0);
});
