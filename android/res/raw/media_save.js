// Shared by Android WebView and CEF. No native bridge or stream inspection.
(function mediaSave(enabled) {
  'use strict';
  const key = Symbol.for('reddy.save.media.1');
  if (typeof window[key] === 'function') { window[key](enabled); return; }
  if (!enabled || location.protocol !== 'https:' || window !== window.top || !document.body) return;

  const encrypted = new WeakSet();
  const types = {mp4:'video',webm:'video',m4v:'video',mov:'video',mp3:'audio',m4a:'audio',ogg:'audio',oga:'audio',wav:'audio',aac:'audio'};
  function file(value) {
    if (!value || value.length > 8192) return null;
    try {
      const url = new URL(value, document.baseURI);
      const ext = /[.]([a-z0-9]+)$/i.exec(url.pathname)?.[1]?.toLowerCase();
      if (url.origin !== location.origin || url.protocol !== 'https:' || url.username || url.password ||
          !Object.prototype.hasOwnProperty.call(types, ext)) return null;
      url.hash = '';
      return {href:url.href, ext, kind:types[ext]};
    } catch { return null; }
  }
  function choices(media) {
    if (!media || !media.isConnected || media.mediaKeys || media.srcObject || encrypted.has(media) ||
        /\bnodownload\b/i.test(media.getAttribute('controlslist') || '')) return [];
    const current = file(media.currentSrc || media.src || media.querySelector('source[src]')?.src);
    if (!current) return [];
    const sources = new Map([[current.href,media]]);
    for (const source of media.querySelectorAll('source[src]')) {
      const link = file(source.src);
      if (link) sources.set(link.href, source);
    }
    const rows = new Map();
    function add(link, node) {
      if (!link || rows.has(link.href) || rows.size >= 24) return;
      const source = sources.get(link.href);
      const label = [node.dataset.quality,source?.dataset.quality,source?.getAttribute('label'),
        node.textContent?.slice(0,100),new URL(link.href).pathname].join(' ');
      const quality = label.match(/\b(?:[1-9]\d{1,3}p|[1-9]\d{1,2}\s?kbps|4k)\b/i)?.[0] ||
        (link.href === current.href && media.videoHeight ? media.videoHeight+'p' : 'Original');
      rows.set(link.href,{...link,quality});
    }
    // Offer only explicit downloads, including publisher-linked audio alternatives.
    if (file(location.href)?.href === current.href && /^(video|audio)\//.test(document.contentType)) add(current,media);
    for (const node of [media,...media.querySelectorAll('source[data-download]')]) {
      if (node.hasAttribute('data-download')) add(file(node.dataset.download || node.src || media.currentSrc),node);
    }
    for (const anchor of document.querySelectorAll('a[download][href]')) {
      const link = file(anchor.href);
      if (link && (sources.has(link.href) || (media.id && anchor.dataset.mediaFor === media.id) ||
          (anchor.closest('figure')?.querySelector('video,audio') === media))) add(link,anchor);
    }
    return [...rows.values()];
  }
  const host = document.createElement('div');
  host.setAttribute('data-reddy-save','');
  host.style.cssText='all:initial!important;position:fixed!important;right:16px!important;bottom:max(72px,env(safe-area-inset-bottom))!important;z-index:2147483646!important';
  const root = host.attachShadow({mode:'closed'});
  const el = (tag,parent,txt) => {
    const item=document.createElement(tag); if(txt)item.textContent=txt; parent.append(item); return item;
  };
  el('style',root,`
    *{box-sizing:border-box;font:500 14px/1.4 system-ui,sans-serif;color:#f6f8fe}
    [hidden]{display:none!important}
    button,select,a{background:#303644;border:0;border-radius:12px;padding:10px;cursor:pointer}
    button:hover,a:hover{filter:brightness(1.14)}
    button:focus-visible,a:focus-visible,select:focus-visible{outline:3px solid #93ccff}
    #open{border-radius:50%;width:44px;height:44px;font-size:21px;box-shadow:0 3px 16px #0004;background:#20232eeb}
    section{width:min(315px,calc(100vw - 32px));max-height:calc(100dvh - 100px);overflow:auto;
      padding:15px;background:#191d27;border:1px solid #ffffff21;box-shadow:0 8px 32px #0005;border-radius:21px}
    header{display:flex;align-items:center;justify-content:space-between;font-size:17px}
    video,audio,select,a{display:block;width:100%;margin-top:12px}
    video{max-height:27vh;background:#0b0c10;border-radius:12px}
    small{display:block;color:#c5c8d1;overflow-wrap:anywhere}
    a{background:#b6eddb;color:#132a23;text-align:center;text-decoration:none;font-weight:650}
    #hide{background:none;color:#c5c8d1;font-size:12px;width:100%}
    @media(prefers-reduced-motion:no-preference){section{animation:enter .15s ease-out}@keyframes enter{from{opacity:0;transform:translateY(6px)}}}
  `);
  const open=el('button',root,'⤓'); open.id='open'; open.title='Save media';
  open.setAttribute('aria-label','Save media');
  const panel=el('section',root); panel.hidden=true; panel.setAttribute('role','dialog');panel.setAttribute('aria-label','Save media');
  const header=el('header',panel,'Save media');
  const close=el('button',header,'×');close.setAttribute('aria-label','Close');
  el('small',panel,location.host);
  const preview=el('div',panel);
  const select=el('select',panel);select.setAttribute('aria-label','Format and quality');
  const save=el('a',panel,'Download');save.download='';
  const hide=el('button',panel,'Hide on this page');
  let active, lastPlayed, rows=[], hidden=false, scheduled=false;
  const blocked=()=>!enabled || hidden || document.hidden || document.fullscreenElement ||
    document.webkitFullscreenElement || document.pictureInPictureElement ||
    window.matchMedia('(display-mode: fullscreen)').matches ||
    (innerHeight>=screen.height-1 && innerWidth>=screen.width-1);
  function clear() {
    const player=preview.firstChild;
    if(player){player.pause();player.removeAttribute('src');player.load();player.remove();}
    save.removeAttribute('href');
  }
  function dismiss() {
    panel.hidden=true;clear();select.replaceChildren();rows=[];open.hidden=false;
  }
  function refresh(){
    scheduled=false;
    if(blocked()){dismiss();host.remove();return;}
    const list=[...document.querySelectorAll('video,audio')].filter(m=>m.getClientRects().length);
    const playing=list.find(m=>!m.paused);
    const next=list.includes(lastPlayed)&&!lastPlayed.paused?lastPlayed:playing ||
        (list.includes(lastPlayed)?lastPlayed:list.find(m=>choices(m).length));
    const options=choices(next);
    if(next!==active || !options.length || rows.some(r=>!options.some(o=>o.href===r.href))) dismiss();
    active=next;
    if(!options.length){host.remove();return;}
    if(!host.isConnected)document.body.append(host);
  }
  function update(){
    clear();
    const row=rows[select.selectedIndex];
    if(!row)return;
    const player=el(row.kind,preview);
    player.controls=true;player.playsInline=true;player.muted=true;player.preload='metadata';
    player.setAttribute('controlslist','nodownload nofullscreen');player.disablePictureInPicture=true;
    player.src=row.href;save.href=row.href;
    save.textContent='Download '+row.ext.toUpperCase();
  }
  open.onclick=()=>{
    refresh();rows=choices(active);
    if(blocked()||!rows.length)return;
    select.replaceChildren();
    for(const [i,row] of rows.entries()){
      const name=row.kind==='audio'?'Audio':'Video';
      el('option',select,name+' · '+row.quality+' · '+row.ext.toUpperCase()).value=String(i);
    }
    panel.hidden=false;open.hidden=true;update();select.focus();
  };
  save.onclick=e=>{
    const chosen=rows[select.selectedIndex];
    if(!e.isTrusted || save.href!==chosen?.href || blocked() || !chosen || !choices(active).some(r=>r.href===chosen.href)){
      e.preventDefault();refresh();return;
    }
    setTimeout(dismiss,0);
  };
  select.onchange=update;
  close.onclick=()=>{dismiss();open.focus();};
  hide.onclick=()=>{hidden=true;refresh();};
  root.addEventListener('keydown',e=>{if(e.key==='Escape')close.click();});
  function queue(){if(!scheduled){scheduled=true;requestAnimationFrame(refresh);}}
  function event(e){
    if(e.target===host)return;
    if(e.target instanceof HTMLMediaElement){
      if(e.type==='encrypted')encrypted.add(e.target);
      if(e.type==='play')lastPlayed=e.target;
      if(e.type==='emptied' && e.target===active)dismiss();
    }
    if(e.type==='enterpictureinpicture'||e.type==='encrypted'||blocked()){dismiss();host.remove();}
    queue();
  }
  for(const name of ['play','pause','loadedmetadata','emptied','encrypted','enterpictureinpicture',
    'leavepictureinpicture','fullscreenchange','webkitfullscreenchange','visibilitychange'])
    document.addEventListener(name,event,true);
  window.addEventListener('resize',queue);
  window.addEventListener('pageshow',queue);
  window.addEventListener('pagehide',()=>{dismiss();host.remove();});
  window[key]=value=>{enabled=!!value;refresh();};
  refresh();
})
