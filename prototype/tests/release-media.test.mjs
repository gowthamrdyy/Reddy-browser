import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';

test('PiP keeps the buffering source, honours pause, and never restarts a changed source',()=>{
  const video={currentSrc:'blob:a',tagName:'VIDEO',readyState:4,isConnected:true,paused:false,
    getBoundingClientRect:()=>({left:0,top:0,right:500,bottom:300}),
    async play(){this.paused=false},pause(){this.paused=true}};
  const window={addEventListener(){},removeEventListener(){}};
  let now=0;
  const enter=vm.runInNewContext(readFileSync('android/res/raw/video_pip.js','utf8'),{
    window,document:{querySelectorAll:()=>[video]},innerWidth:500,innerHeight:300,performance:{now:()=>now}});
  assert.equal(enter('probe'),2);
  video.readyState=1;
  assert.equal(enter('probe'),2);
  enter('fullscreen');
  video.paused=true; now=3900;
  enter('recover');assert.equal(video.paused,false);
  video.paused=true; now=4000;
  enter('recover');assert.equal(video.paused,true);
  enter('play');assert.equal(video.paused,false);
  video.currentSrc='blob:b';video.paused=true;
  enter('recover');assert.equal(video.paused,true);
  video.currentSrc='blob:a';enter('pause');enter('recover');assert.equal(video.paused,true);
  enter(false);
});

test('published download picker skips incomplete releases and prefers installers',async()=>{
  const source=readFileSync('docs/site.js','utf8');
  const links=['Reddy-Android.apk','Reddy-Mac-arm64.dmg Reddy-macosarm64.zip','Reddy-Windows-x64-Setup.exe Reddy-windows64.zip'].map(files=>({dataset:{files}}));
  const assets=['Reddy-Android.apk','Reddy-Mac-arm64.dmg','Reddy-Windows-x64-Setup.exe','SHA256SUMS.txt'].map(name=>({name,size:500,state:'uploaded'}));
  const run=vm.runInNewContext(source.slice(source.indexOf('async function publishedDownloads'),source.indexOf('publishedDownloads().catch'))+'publishedDownloads',{
    document:{querySelectorAll:()=>links},one:()=>({}),
    fetch:async()=>({ok:true,json:async()=>[{tag_name:'v0.6.0-alpha.14',assets:assets.slice(0,2)},{tag_name:'v0.6.0-alpha.13',assets}]})});
  await run();
  links.forEach((link,i)=>assert.equal(link.href,'https://github.com/gowthamrdyy/Reddy-browser/releases/download/v0.6.0-alpha.13/'+assets[i].name));
});
