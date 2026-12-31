import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const source = readFileSync("browser/desktop/page_tools.js","utf8");
const load = document => vm.runInNewContext("(" + source + ")", {document});
test("media targets a playing element and clamps finite seeks", () => {
  const paused = {paused:true,currentTime:50};
  const playing = {paused:false,ended:false,currentTime:6,duration:8,playbackRate:1};
  const run = load({querySelectorAll:() => [paused,playing]});
  run("ahead");
  assert.equal(playing.currentTime,8);
  run("back");
  assert.equal(playing.currentTime,0);
  assert.equal(paused.currentTime,50);
  playing.duration=Infinity;
  run("ahead");
  assert.equal(playing.currentTime,0);
  run("speed");
  assert.equal(playing.playbackRate,1.25);
  run("pip");
});
test("reading layout can be removed without replacing the article", () => {
  let style;
  const article = {querySelector:() => true, scrollIntoView() {}};
  const run = load({getElementById:() => style, querySelector:() => article,
    createElement:() => ({remove() { style = null; }}),
    head:{append(element) { style = element; }}});
  run("read");
  assert.match(style.textContent,/Georgia/);
  run("read");
  assert.equal(style,null);
});
test('controls exclude camera streams and keep rate and mute scoped to the player',()=>{
  const camera={srcObject:{},paused:false,muted:false};
  const player={paused:false,muted:false,playbackRate:2};
  const run=load({querySelectorAll:()=>[camera,player]});
  assert.equal(run('speed'),true);assert.equal(player.playbackRate,.75);
  run('mute');assert.equal(player.muted,true);assert.equal(camera.muted,false);
  assert.equal(load({querySelectorAll:()=>[camera]})('play'),false);
});
