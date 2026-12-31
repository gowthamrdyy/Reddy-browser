// Keep the same media element in its player. Reparenting it can reset playback.
enter => {
  'use strict';
  const key = Symbol.for('reddy.video.pip.v1');
  if (typeof window[key] === 'function') return window[key](enter);
  if (enter === false) return;
  let video, source, layout=false, auto=false, sampled=-Infinity, entered=0;
  const now=()=>performance.now();
  function input(e){
    if(e.isTrusted){auto=false;sampled=-Infinity;}
  }
  window.addEventListener('pointerdown',input,true);
  window.addEventListener('keydown',input,true);
  function probe(){
    if(layout)return video && !video.paused ? 2 : 0;
    let largest=0, selected, audio=0;
    for(const m of document.querySelectorAll('video,audio')){
      if(m.paused || m.ended || m.muted || m.error || (m.readyState<2 && !(m===video && m.currentSrc===source)))continue;
      audio=1;
      if(m.tagName!=='VIDEO')continue;
      const r=m.getBoundingClientRect();
      const area=Math.max(0,Math.min(innerWidth,r.right)-Math.max(0,r.left)) *
        Math.max(0,Math.min(innerHeight,r.bottom)-Math.max(0,r.top));
      if(area>largest && r.right-r.left>=120 && r.bottom-r.top>=68){selected=m;largest=area;}
    }
    video=selected;
    source=video && video.currentSrc;
    sampled=now();
    return video ? 2 : audio;
  }
  function valid(){
    return video && video.isConnected && source && video.currentSrc===source &&
      !video.ended && !video.error && !video.muted;
  }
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
  function exit() {
    auto=layout=false;
    while(restore.length)restore.pop()();
    video=source=null;
    delete window[key];
    window.removeEventListener('pagehide',exit);
    window.removeEventListener('pointerdown',input,true);
    window.removeEventListener('keydown',input,true);
  }
  function control(action){
    if(action===false){exit();return;}
    if(action==='probe')return probe();
    // A single bridge result: 0 idle, 1 audio, otherwise video aspect ratio in thousandths.
    if(action==='sample'){
      const state=probe();
      if(state!==2)return state;
      return video.videoWidth && video.videoHeight ?
        Math.max(420,Math.min(2380,Math.round(video.videoWidth*1000/video.videoHeight))) : 1778;
    }
    if(action==='play'||action==='pause'||action==='recover'){
      if(!layout || !valid())return;
      if(action==='recover'){
        if(!auto || now()-entered>=4000)return;
      }else auto=false;
      if(action==='pause')video.pause();
      else if(video.paused)video.play().catch(()=>{});
      return;
    }
    if(layout)return;
    // Home can pause media before Android delivers the PiP callback.
    if(!valid() || now()-sampled>3100)probe();
    if(!valid())return;
    entered=now();
    auto=layout=true;
    if(document.fullscreenElement || action==='fullscreen')return;
    try {
      // Transformed player wrappers otherwise clip a fixed-position video.
      for (let node = video.parentElement; node; node = node.parentElement) {
        apply(node, {transform:'none', filter:'none', perspective:'none', contain:'none',
          'will-change':'auto', 'clip-path':'none', overflow:'visible'});
      }
      apply(video, {position:'fixed', top:'0', left:'0', width:'100vw', height:'100vh',
        'max-width':'none', 'max-height':'none', 'min-width':'0', 'min-height':'0',
        margin:'0', transform:'none', 'object-fit':'contain', visibility:'visible',
        'z-index':'2147483647', 'background-color':'black'});
    } catch (_) { exit(); }
  }
  window[key]=control;
  window.addEventListener('pagehide',exit);
  return control(enter);
}
