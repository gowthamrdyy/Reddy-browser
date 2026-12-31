// Called in the main document only. No native bridge, storage or network access.
(enabled, expectedHost) => {
  'use strict';
  if (window !== window.top || location.protocol !== 'https:' ||
      location.hostname !== expectedHost ||
      !/^(?:(?:www|m|music)\.)?youtube(?:-nocookie)?\.com$/.test(expectedHost)) return;
  const key = Symbol.for('reddy.player.filter.v1');
  if (window[key]) {
    window[key](enabled);
    return;
  }
  if (!enabled) return;

  let active = true;
  function clean(value) {
    if (!active || !value || typeof value !== 'object') return value;
    try {
      if (!Array.isArray(value) && !value.playerResponse && !value.playabilityStatus) return value;
      const array = Array.isArray(value);
      const limit = array ? Math.min(value.length,16) : 1;
      for (let i=0; i<limit; i++) {
        const row = array ? value[i] : value;
        if (!row || typeof row !== 'object') continue;
        const player = row.playerResponse || row;
        if (!player.playabilityStatus || !(player.videoDetails || player.streamingData)) continue;
        for (const field of ['adPlacements', 'playerAds', 'adSlots']) {
          if (Array.isArray(player[field])) Reflect.deleteProperty(player, field);
        }
      }
    } catch (_) { /* Leave unknown or read-only structures alone. */ }
    return value;
  }

  // The first watch page embeds a player object. Later navigations can use
  // JSON from fetch, or parse a text response containing a player envelope.
  const initial = 'ytInitialPlayerResponse';
  const descriptor = Object.getOwnPropertyDescriptor(window, initial);
  let current = clean(window[initial]);
  if (!descriptor || (descriptor.configurable && descriptor.writable)) {
    Object.defineProperty(window, initial, {
      configurable: true, enumerable: true,
      get: () => current, set: value => { current = clean(value); }
    });
  }
  const parse = JSON.parse;
  JSON.parse = function (...args) {
    const result = Reflect.apply(parse, this, args);
    // Check the parsed object shape instead of scanning the full JSON again.
    return active ? clean(result) : result;
  };
  function playerEndpoint(response) {
    if (!active || !response.url || !response.url.includes('/youtubei/v1/')) return false;
    try {
      const url = new URL(response.url);
      return url.origin === location.origin && /^\/youtubei\/v1\/(player|next|reel\/reel_item_watch)\/?$/.test(url.pathname);
    } catch (_) { return false; }
  }
  const json = Response.prototype.json;
  Response.prototype.json = function (...args) {
    const result = Reflect.apply(json, this, args);
    return playerEndpoint(this) ? result.then(clean) : result;
  };

  // Some clients request responseType=json instead of calling JSON.parse.
  if (typeof XMLHttpRequest !== 'undefined') {
    const proto = XMLHttpRequest.prototype;
    const native = Object.getOwnPropertyDescriptor(proto, 'response');
    if (native && native.configurable && native.get) {
      Object.defineProperty(proto, 'response', { ...native, get() {
        const result = native.get.call(this);
        if (active && this.responseType === 'json' && this.readyState === 4 &&
            playerEndpoint({url:this.responseURL})) return clean(result);
        return result;
      }});
    }
  }

  // If the player already started before installation, use only its visible
  // skip control. Never seek the underlying video or click ad destinations.
  let last;
  function skip() {
    if (!active || document.hidden) return;
    const player = document.querySelector('#movie_player.ad-showing, #movie_player.ad-interrupting');
    const button = player && player.querySelector('button.ytp-skip-ad-button, button.ytp-ad-skip-button, button.ytp-ad-skip-button-modern, .ytp-ad-skip-button-container button.ytp-skip-ad-button-modern');
    if (!button || button.disabled || button.getAttribute('aria-disabled') === 'true' ||
        !button.getClientRects().length) { last = null; return; }
    const style = getComputedStyle(button);
    if (style.visibility !== 'visible' || style.opacity === '0' || style.pointerEvents === 'none' || button === last) return;
    last = button;
    button.click();
  }
  let timer;
  function syncTimer(){
    if (!active || document.hidden) {
      if(timer)clearInterval(timer);
      timer=null;
    } else if (!timer) timer=setInterval(skip,750);
  }
  document.addEventListener?.('visibilitychange',syncTimer);
  window[key] = on => {
    active = on;
    if(!on)last=null;
    else if(!timer)clean(window[initial]);
    syncTimer();
  };
  window[key](true);
}
