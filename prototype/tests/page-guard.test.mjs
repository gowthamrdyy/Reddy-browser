import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';

const source = readFileSync(new URL('../../android/res/raw/page_guard.js', import.meta.url),'utf8');
function page() {
  const events = new Map();
  const window = {
    open: url => url,
    addEventListener: (type, fn) => events.set(fn,type),
    removeEventListener: (_,fn) => events.delete(fn),
    HTMLCanvasElement: class {toDataURL(){return 'ok'}},
    WebGLRenderingContext: class {getExtension(name){return name}},
    RTCPeerConnection: class {constructor(options){this.options = options}}
  };
  const navigator = {userActivation:{isActive:true}};
  const location = new URL('https://video.example/watch');
  const guard = vm.runInNewContext('('+source+')',{window,location,URL,navigator,setTimeout,DOMException,innerWidth:800,innerHeight:600,getComputedStyle:a=>a.style});
  return {window,events,navigator,apply:(ads,strict)=>guard(location.hostname,ads,strict)};
}
test('Play clicks cannot authorize cross-site scripts, trusted links still work',()=>{
  const {window,events,apply} = page();
  const original = window.open;
  apply(true,false);
  apply(true,false);
  assert.equal(events.size,2);
  assert.equal(window.open('https://pop.example/'),null);
  assert.equal(window.open('about:blank'),null);
  assert.equal(window.open('/login'),'https://video.example/login');
  const href = 'https://docs.example/';
  for(const fn of events.keys())fn({isTrusted:true,target:{closest:()=>({href,hasAttribute:()=>false})}});
  assert.equal(window.open(href),href);
  assert.equal(window.open(href),null);
  let stopped = false;
  for(const fn of events.keys())fn({isTrusted:false,target:{closest:()=>({href,target:'_blank',origin:'https://docs.example',hasAttribute:()=>false})},preventDefault(){stopped=true}});
  assert.equal(stopped,true);
  apply(false,false);
  assert.equal(window.open,original);
  assert.equal(events.size,0);
});
test('Strict limits canvas, WebGL and direct calls until paused',()=>{
  const {window,navigator,apply} = page();
  const canvas = new window.HTMLCanvasElement();
  const gl = new window.WebGLRenderingContext();
  const peer = window.RTCPeerConnection;
  apply(true,true);
  assert.equal(gl.getExtension('WEBGL_debug_renderer_info'),null);
  assert.equal(gl.getExtension('other'),'other');
  assert.equal(canvas.toDataURL(),'ok');
  navigator.userActivation.isActive=false;
  assert.throws(()=>canvas.toDataURL(),{name:'SecurityError'});
  assert.equal(new window.RTCPeerConnection({iceTransportPolicy:'all'}).options.iceTransportPolicy,'relay');
  apply(false,false);
  assert.equal(window.RTCPeerConnection,peer);
  assert.equal(canvas.toDataURL(),'ok');
  assert.equal(gl.getExtension('WEBGL_debug_renderer_info'),'WEBGL_debug_renderer_info');
});

test('a transparent overlay cannot redirect a trusted tap',()=>{
  const {events,apply,window} = page();
  apply(true,false);
  const anchor = {href:'https://ad.example/',origin:'https://ad.example',style:{opacity:'0.01'},
    getBoundingClientRect:()=>({width:800,height:600}),hasAttribute:()=>false};
  let stopped = false;
  for(const fn of events.keys())fn({isTrusted:true,detail:1,target:{closest:()=>anchor},
    preventDefault(){stopped=true},stopImmediatePropagation(){}});
  assert.equal(stopped,true);
  assert.equal(window.open(anchor.href),null);
});

test('named targets and cross-site synthetic download links cannot spawn popups',()=>{
  const {events,apply}=page();
  apply(true,false);
  function blocked(target,download,origin){
    let stopped=false;
    const a={origin,target,hasAttribute:k=>download && k==='download'};
    for(const fn of events.keys())fn({isTrusted:false,target:{closest:()=>a},preventDefault(){stopped=true}});
    return stopped;
  }
  assert.equal(blocked('promo',false,'https://ad.example'),true);
  assert.equal(blocked('_blank',true,'https://ad.example'),true);
  assert.equal(blocked('_blank',true,'https://video.example'),false);
  assert.equal(blocked('_self',false,'https://external.example'),false);
});
