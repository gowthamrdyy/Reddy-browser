// Keep the same media element in its player. Reparenting it can reset playback.
enter => {
  'use strict';
  const key = Symbol.for('reddy.video.pip.v1');
  if (!enter) {
    if (typeof window[key] === 'function') window[key]();
    return;
  }
  if (window[key]) return;
  let video, largest = 0;
  for (const candidate of document.querySelectorAll('video')) {
    if (candidate.paused || candidate.ended || candidate.muted || candidate.readyState < 2) continue;
    const r = candidate.getBoundingClientRect();
    const area = Math.max(0, Math.min(innerWidth,r.right) - Math.max(0,r.left)) *
      Math.max(0, Math.min(innerHeight,r.bottom) - Math.max(0,r.top));
    if (area > largest) { video = candidate; largest = area; }
  }
  if (!video || document.fullscreenElement) return;
  const restore = [];
  function apply(node, rules) {
    const style = node.style;
    for (const [name, value] of Object.entries(rules)) {
      const old = style.getPropertyValue(name), priority = style.getPropertyPriority(name);
      style.setProperty(name, value, 'important');
      const applied = style.getPropertyValue(name);
      restore.push(() => {
        if (style.getPropertyValue(name) === applied && style.getPropertyPriority(name) === 'important')
          style.setProperty(name, old, priority);
      });
    }
  }
  let retry;
  function exit() {
    clearTimeout(retry);
    for (const undo of restore.reverse()) undo();
    delete window[key];
    window.removeEventListener('pagehide',exit);
  }
  window[key] = exit;
  window.addEventListener('pagehide',exit);
  try {
    // Transformed player wrappers otherwise clip a fixed-position video.
    for (let node = video.parentElement; node; node = node.parentElement) {
      apply(node, {transform:'none', filter:'none', perspective:'none', contain:'none',
        'will-change':'auto', 'clip-path':'none', overflow:'visible', visibility:'hidden'});
    }
    apply(video, {position:'fixed', top:'0', left:'0', width:'100vw', height:'100vh',
      'max-width':'none', 'max-height':'none', 'min-width':'0', 'min-height':'0',
      margin:'0', transform:'none', 'object-fit':'contain', visibility:'visible',
      'z-index':'2147483647', 'background-color':'black'});
    // Only recover a transition pause on this same, previously playing source.
    const source = video.currentSrc;
    retry = setTimeout(() => {
      if (window[key] === exit && video.isConnected && video.paused && !video.ended &&
          !video.error && source && video.currentSrc === source && !video.muted) {
        video.play().catch(() => {});
      }
    }, 350);
  } catch (_) { exit(); }
}
