import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import { readFileSync } from 'node:fs';

const source = readFileSync(new URL('../../android/res/raw/video_pip.js',import.meta.url),'utf8');
function fixture() {
  function style(){
    const values = new Map();
    return {
      getPropertyValue: k => values.get(k)?.[0] || '',
      getPropertyPriority: k => values.get(k)?.[1] || '',
      setProperty: (k,v,p) => values.set(k,[v,p])
    };
  }
  let callback, plays = 0, pagehide;
  const wrapper = {style:style()};
  wrapper.style.setProperty('transform','scale(2)','important');
  const video = {style:style(), parentElement:wrapper, paused:false, ended:false,
    isConnected:true, readyState:4, muted:false, currentSrc:'blob:sample',
    getBoundingClientRect:()=>({left:0,right:320,top:0,bottom:180}),
    play:async()=>{plays++;}};
  const other = {...video,style:style(),getBoundingClientRect:()=>({left:0,right:40,top:0,bottom:30})};
  const page = {innerWidth:360,innerHeight:640,document:{querySelectorAll:()=>[other,video]},
    setTimeout:f=>{callback=f;return 1;},clearTimeout:()=>{callback=null;},
    addEventListener:(_,fn)=>{pagehide=fn;},removeEventListener:()=>{pagehide=null;}};
  page.window=page;
  const run=vm.runInNewContext('('+source+')',page);
  return {run, video,other,wrapper,plays:()=>plays,hide:()=>pagehide?.(),
    advance:()=>{const fn=callback;callback=null;fn?.();}};
}

test('PiP fills the viewport with the largest playing video and restores the wrapper',()=>{
  const f=fixture();
  f.run(true);f.run(true);
  assert.equal(f.video.style.getPropertyValue('width'),'100vw');
  assert.equal(f.other.style.getPropertyValue('position'),'');
  assert.equal(f.wrapper.style.getPropertyValue('transform'),'none');
  f.video.paused=true;f.advance();f.advance();
  assert.equal(f.plays(),1);
  f.run(false);
  assert.equal(f.video.style.getPropertyValue('width'),'');
  assert.equal(f.wrapper.style.getPropertyValue('transform'),'scale(2)');
  assert.equal(f.wrapper.style.getPropertyPriority('transform'),'important');
});

test('PiP leaves paused and muted media alone and cancels recovery on exit or navigation',()=>{
  for(const reason of ['paused','muted','exit','navigate','changed','ended']){
    const f=fixture();
    f.other.muted=true;
    if(reason==='paused'||reason==='muted')f.video[reason]=true;
    f.run(true);
    if(reason==='paused'||reason==='muted')assert.equal(f.video.style.getPropertyValue('width'),'');
    f.video.paused=true;
    if(reason==='exit')f.run(false);
    if(reason==='navigate')f.hide();
    if(reason==='changed')f.video.currentSrc='blob:other';
    if(reason==='ended')f.video.ended=true;
    f.advance();
    assert.equal(f.plays(),0,reason);
  }
});
