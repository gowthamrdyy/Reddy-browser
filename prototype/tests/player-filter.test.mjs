import { test } from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import { readFileSync } from 'node:fs';

const source = readFileSync(new URL('../../android/res/raw/player_filter.js', import.meta.url), 'utf8');
const host = 'm.youtube.com';
const playback = () => ({
  playabilityStatus: { status: 'OK' }, videoDetails: { videoId: 'abc' },
  streamingData: { formats: [{url: 'https://example.org/video'}] },
  adPlacements: [1], adSlots: [2], playerAds: [3]
});

function fixture(name = host) {
  let tick;
  const page = {
    URL, location: new URL('https://' + name + '/watch?v=abc'),
    XMLHttpRequest: class {
      responseURL = page.location.origin + '/youtubei/v1/player';
      responseType = 'json';
      readyState = 4;
      get response() { return playback(); }
    },
    Response: class {
      constructor(path) { this.url = new URL(path, page.location).href; }
      json() { return Promise.resolve(playback()); }
    },
    document: {querySelector: () => null},
    getComputedStyle: b => b.style,
    setInterval: fn => { tick = fn; return 1; },
    clearInterval: () => { tick = undefined; },
    ytInitialPlayerResponse: playback()
  };
  page.window = page.top = page;
  const run = vm.runInNewContext('(' + source + ')', page);
  return {page, toggle: on => run(on, name), poll: () => tick?.(),
    parse: data => vm.runInContext('JSON.parse', page)(JSON.stringify(data))};
}

test('player filter handles initial and later video data without touching media', async () => {
  const {page, toggle, parse} = fixture();
  toggle(true);
  const check = obj => {
    assert.equal(obj.adSlots, undefined);
    assert.equal(obj.playerAds, undefined);
    assert.equal(obj.adPlacements, undefined);
    assert.equal(obj.streamingData.formats[0].url, 'https://example.org/video');
    assert.equal(obj.playabilityStatus.status, 'OK');
  };
  check(page.ytInitialPlayerResponse);
  page.ytInitialPlayerResponse = playback();
  check(page.ytInitialPlayerResponse);
  const xhr = new page.XMLHttpRequest();
  check(xhr.response);
  xhr.responseURL = page.location.origin + '/unrelated';
  assert.ok(xhr.response.adSlots);
  check(parse([{playerResponse: playback()}])[0].playerResponse);
  check(await new page.Response('/youtubei/v1/player?x=2').json());
  assert.ok((await new page.Response('/other').json()).adSlots);
  assert.ok((await new page.Response('https://other.example/youtubei/v1/player').json()).adSlots);
  assert.ok(parse({adSlots:[1]}).adSlots);
  assert.ok(parse({playabilityStatus:{status:'ERROR'},adSlots:[1]}).adSlots);
  toggle(false);
  assert.ok(parse(playback()).adSlots);
  assert.ok((await new page.Response('/youtubei/v1/player').json()).adSlots);
  toggle(true);
  check(parse(playback()));
});

test('player filter ignores lookalikes and subframes', () => {
  const other = fixture('notyoutube.com');
  other.toggle(true);
  assert.ok(other.parse(playback()).adSlots);
  const frame = fixture();
  frame.page.top = {};
  frame.toggle(true);
  assert.ok(frame.page.ytInitialPlayerResponse.adSlots);
});

test('skip only once on an enabled visible player button and stop on pause', () => {
  const {page, toggle, poll} = fixture();
  let clicks = 0;
  const button = {disabled:true, getAttribute:()=>null, getClientRects:()=>[1],
    style:{visibility:'hidden',opacity:'1'}, click:()=>clicks++};
  page.document.querySelector = q => q.includes('#movie_player.ad-showing') ?
    {querySelector: s => s.includes('button.ytp-skip-ad-button') ? button : null} : null;
  toggle(true); poll();
  button.disabled = false; poll();
  assert.equal(clicks,0);
  button.style.visibility='visible'; poll(); poll();
  assert.equal(clicks,1);
  toggle(false); poll();
  assert.equal(clicks,1);
});
test('hidden tabs stop skip polling and toggling off prevents a visibility restart',()=>{
  const {page,toggle,poll}=fixture();let visibility;let scans=0;
  page.document.addEventListener=(name,fn)=>{if(name==='visibilitychange')visibility=fn;};
  page.document.querySelector=()=>{scans++;return null;};
  toggle(true);poll();assert.equal(scans,1);
  page.document.hidden=true;visibility();page.document.hidden=false;poll();assert.equal(scans,1);
  visibility();poll();assert.equal(scans,2);
  toggle(false);visibility();poll();assert.equal(scans,2);
});
