import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const script=readFileSync('android/res/raw/media_save.js','utf8');
const base='https://example.org/';
function page(options={}){
  const events={};
  class Node {
    constructor(tag){Object.assign(this,{tag,style:{},children:[],dataset:{},selectedIndex:0});}
    append(child){this.children.push(child);child.parent=this;child.isConnected=true;}
    remove(){this.isConnected=false;if(this.parent)this.parent.children=this.parent.children.filter(x=>x!==this);}
    get firstChild(){return this.children[0];}
    replaceChildren(){this.children=[];}
    setAttribute(k,v){this[k]=v;}
    removeAttribute(k){delete this[k];}
    attachShadow(){return this.shadow=new Node('shadow');}
    focus(){} pause(){} load(){} addEventListener(){}
    closest(){return null;}
    getAttribute(k){return this[k];}
    hasAttribute(k){return k in this;}
  }
  class Media extends Node {}
  const body=new Node('body'),media=new Media('video');
  Object.assign(media,{currentSrc:base+'video.mp4',id:'film',videoHeight:720,paused:false,
    getClientRects:()=>[1],querySelectorAll:s=>s==='source[src]'?[{src:base+'hd.mp4',dataset:{quality:'1080p'},getAttribute(){}}]:[]},options);
  body.append(media);
  const links=['video.mp4','hd.mp4','song.m4a','evil.apk','https://other.example/a.mp4'].map(name=>{
    const link=new Node('a');link.href=new URL(name,base).href;link.dataset.mediaFor='film';return link;
  });
  const document={body,baseURI:base,createElement:t=>new Node(t),querySelectorAll:s=>s==='video,audio'?[media]:links,
    addEventListener:(n,f)=>events[n]=f};
  const window={addEventListener:(n,f)=>events[n]=f,matchMedia:()=>({matches:false})};
  window.top=window;
  const run=vm.runInNewContext(script,{window,location:new URL(base),document,HTMLMediaElement:Media,URL,
    screen:{width:1440,height:900},innerHeight:720,innerWidth:1280,requestAnimationFrame:f=>f(),setTimeout:f=>f()});
  const fire=type=>events[type]({type,target:media});
  return {run,document,window,links,fire,media,root:()=>body.children[1]?.shadow};
}
test('only matching same-site download links, actual quality and audio, no automatic save',()=>{
  const p=page();p.run(true);
  const [,open,panel]=p.root().children;
  const [,,,modes,preview,select,,save]=panel.children;
  assert.equal(preview.children.length,0);
  open.onclick();
  assert.deepEqual(select.children.map(c=>c.textContent),['Video · 1080p · MP4','Video · 720p · MP4']);
  assert.equal(save.href,base+'hd.mp4');
  select.selectedIndex=1;select.onchange();
  assert.equal(save.href,base+'video.mp4');
  modes.children[1].onclick();
  assert.equal(select.children[0].textContent,'Audio · Original · M4A');
  assert.equal(preview.firstChild.tag,'audio');
  assert.equal(save.href,base+'song.m4a');
  p.links.splice(2);let stopped=false;
  save.onclick({isTrusted:true,preventDefault(){stopped=true;}});
  assert.ok(stopped);
  assert.equal(preview.children.length,0);
});
test('fullscreen and PiP dismiss, exit leaves only the icon, session toggle is reversible',()=>{
  const p=page();p.run(true);
  for(const [k,ev] of [['fullscreenElement','fullscreenchange'],['pictureInPictureElement','enterpictureinpicture']]){
    p.root().children[1].onclick();
    p.document[k]=p.media;p.fire(ev);assert.equal(p.root(),undefined);
    p.document[k]=null;p.fire(ev==='fullscreenchange'?ev:'leavepictureinpicture');
    assert.ok(p.root().children[2].hidden);
  }
  p.run(false);assert.equal(p.root(),undefined);p.run(true);assert.ok(p.root());
  p.fire('encrypted');assert.equal(p.root(),undefined);
});
test('exclude streaming, protected, credential URLs, non-downloadable and private pages',()=>{
  for(const attrs of [{srcObject:{}},{mediaKeys:{}},{controlslist:'nodownload'},{currentSrc:'blob:1'},
    {currentSrc:base+'index.m3u8'},{currentSrc:'https://u:p@example.org/a.mp4'}]){
    const p=page(attrs);p.run(true);assert.equal(p.root(),undefined);
  }
  const p=page();p.run(false);assert.equal(p.root(),undefined);
  p.links.length=0;p.run(true);assert.equal(p.root(),undefined);
});
test('metadata and filename follow current selection, changing source invalidates the panel',()=>{
  const p=page();p.links[0].dataset.bytes='2097152';p.run(true);
  p.root().children[1].onclick();
  const [,,,,preview,,,save]=p.root().children[2].children;
  const picker=p.root().children[2].children[5];picker.selectedIndex=1;picker.onchange();
  const player=preview.firstChild;
  Object.assign(player,{videoWidth:1280,videoHeight:720,duration:125});player.onloadedmetadata();
  assert.equal(p.root().children[2].children[6].textContent,'MP4 · 1280 × 720 · 2:05 · 2.0 MiB (site estimate)');
  assert.equal(save.download,'video.mp4');
  p.media.currentSrc='blob:next';p.fire('emptied');assert.equal(p.root(),undefined);
});
test('multi-format chooser makes no requests during normal playback',()=>{
  const p=page();p.run(true);
  for(let i=0;i<100;i++){p.fire('play');p.fire('pause');}
  assert.equal(p.document.body.children.length,2);
  assert.equal(p.root().children[2].children[4].children.length,0);
  p.document.hidden=true;p.fire('visibilitychange');assert.equal(p.root(),undefined);
});
test('ARIA-linked audio alternatives stay scoped to the player and origin',()=>{
  const p=page();
  for(const link of p.links){link.dataset.mediaFor='';link.getAttribute=k=>k==='aria-controls'?'clip2 film':null;}
  p.run(true);p.root().children[1].onclick();
  const panel=p.root().children[2];
  panel.children[3].children[1].onclick();
  assert.equal(panel.children[5].children.length,1);
  assert.equal(panel.children[7].href,base+'song.m4a');
});
test('idle streaming players skip the download-link query entirely',()=>{
  const p=page({paused:true,currentSrc:'blob:movie'});
  const query=p.document.querySelectorAll;
  p.document.querySelectorAll=q=>{assert.equal(q,'video,audio');return query(q);};
  p.run(true);
  for(let i=0;i<100;i++)p.fire('resize');
  assert.equal(p.root(),undefined);
});
test('a gallery with twelve idle video players queries the download list once per refresh',()=>{
  const p=page({paused:true});
  const players=Array.from({length:12},(_,i)=>Object.assign(Object.create(p.media),{id:'clip'+i}));
  let queries=0;
  p.document.querySelectorAll=selector=>{
    if(selector==='video,audio')return players;
    queries++;return [];
  };
  p.run(true);
  assert.equal(queries,1);
  assert.equal(p.root(),undefined);
});
test('adding a quality while the panel is open preserves the current preview',()=>{
  const p=page();
  const hd=p.links.splice(1,1)[0];
  p.run(true);p.root().children[1].onclick();
  const panel=p.root().children[2],preview=panel.children[4].firstChild;
  p.links.push(hd);p.fire('resize');
  assert.equal(panel.children[5].children.length,2);
  assert.equal(panel.children[5].selectedIndex,1);
  assert.equal(panel.children[4].firstChild,preview);
  assert.equal(panel.children[7].href,base+'video.mp4');
});
