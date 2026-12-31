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
  let plays=0, pagehide, time=0, input;
  const wrapper = {style:style()};
  wrapper.style.setProperty('transform','scale(2)','important');
  const video = {tagName:'VIDEO',style:style(), parentElement:wrapper, paused:false, ended:false,
    isConnected:true, readyState:4, muted:false, currentSrc:'blob:sample',
    getBoundingClientRect:()=>({left:0,right:320,top:0,bottom:180}),
    play:async()=>{plays++;video.paused=false;},pause:()=>{video.paused=true;}};
  const other = {...video,style:style(),getBoundingClientRect:()=>({left:0,right:40,top:0,bottom:30})};
  const page = {innerWidth:360,innerHeight:640,document:{querySelectorAll:()=>[other,video]},
    performance:{now:()=>time},
    addEventListener:(k,fn)=>{if(k==='pagehide')pagehide=fn;if(k==='pointerdown')input=fn;},
    removeEventListener:k=>{if(k==='pagehide')pagehide=null;}};
  page.window=page;
  const run=vm.runInNewContext('('+source+')',page);
  return {run, video,other,wrapper,plays:()=>plays,hide:()=>pagehide?.(),
    touch:()=>input({isTrusted:true}),advance:(ms=650)=>{time+=ms;run('recover');}};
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

test('Home pause before entry and delayed pauses recover, manual pause wins',()=>{
  const f=fixture();
  assert.equal(f.run('probe'),2);
  f.video.paused=true;
  f.run('enter');
  f.advance();
  assert.equal(f.plays(),1);
  f.video.paused=true;f.advance(1100);
  assert.equal(f.plays(),2);
  f.run('pause');f.advance();
  assert.equal(f.video.paused,true);
  f.run('play');
  assert.equal(f.video.paused,false);
  f.run(false);
});

test('recovery expires and does not override a trusted interaction or changed source',()=>{
  for(const reason of ['timeout','input','source']){
    const f=fixture();
    f.run('fullscreen');
    assert.equal(f.video.style.getPropertyValue('position'),'');
    f.video.paused=true;
    if(reason==='source')f.video.currentSrc='blob:other';
    if(reason==='input')f.touch();
    f.advance(reason==='timeout'?4000:650);
    assert.equal(f.plays(),0);
  }
});

test('timing separates load delay from play wait and resets for the next source',()=>{
  const script=readFileSync(new URL('../../android/res/raw/video_timing.js',import.meta.url),'utf8');
  let time=0;
  const events={},video={tagName:'VIDEO',isConnected:true};
  const window={};
  vm.runInNewContext(script,{window,performance:{now:()=>time},document:{
    addEventListener:(name,listener)=>{events[name]=listener;}
  }});
  const read=window[Symbol.for('reddy.video.timing.v1')];
  const send=(type,ms)=>{time=ms;events[type]({target:video,type});};
  assert.equal(read(),null);
  send('loadstart',0);send('play',500);send('waiting',750);send('playing',20000);
  assert.deepEqual([...read()],[20000,19500,1,1]);
  send('loadstart',21000);
  assert.deepEqual([...read()],[0,-1,0,0]);
});
test('single PiP sample distinguishes audio, portrait, landscape and wide video',()=>{
  const f=fixture();f.other.muted=true;
  for(const [w,h,ratio] of [[1080,1920,563],[1920,1080,1778],[4000,1000,2380],[90,1000,420]]){
    f.video.videoWidth=w;f.video.videoHeight=h;
    assert.equal(f.run('sample'),ratio);
  }
  f.video.tagName='AUDIO';assert.equal(f.run('sample'),1);
  f.video.paused=true;assert.equal(f.run('sample'),0);
});
