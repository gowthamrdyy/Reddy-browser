// Shared by Android WebView and CEF. No native bridge or stream inspection.
(function mediaSave(enabled,manual,android) {
  'use strict';
  const key = Symbol.for('reddy.save.media.1');
  if (typeof window[key] === 'function') { window[key](enabled,manual); return; }
  if (!enabled || location.protocol !== 'https:' || window !== window.top || !document.body) return;

  const youtube=/(^|\.)youtube\.com$/i.test(location.hostname);
  const encrypted = new WeakSet();
  const types = {mp4:'video',webm:'video',m4v:'video',mov:'video',mp3:'audio',m4a:'audio',ogg:'audio',oga:'audio',wav:'audio',aac:'audio'};
  function file(value,playerSource=false) {
    if (!value || value.length > 8192) return null;
    try {
      const url = new URL(value, document.baseURI);
      const ext = /[.]([a-z0-9]+)$/i.exec(url.pathname)?.[1]?.toLowerCase();
      if ((!playerSource && url.origin !== location.origin) || url.protocol !== 'https:' || url.username || url.password ||
          !Object.prototype.hasOwnProperty.call(types, ext)) return null;
      url.hash = '';
      return {href:url.href, ext, kind:types[ext],remote:url.origin!==location.origin};
    } catch { return null; }
  }
  function choices(media,links) {
    if (!media || !media.isConnected || media.mediaKeys || media.srcObject || encrypted.has(media) ||
        /\bnodownload\b/i.test(media.getAttribute('controlslist') || '')) return [];
    const current = file(media.currentSrc || media.src || media.querySelector?.('source[src]')?.src,true);
    if (!current) return [];
    const sources = new Map([[current.href,media]]);
    for (const source of media.querySelectorAll('source[src]')) {
      const link = file(source.src,true);
      if (link) sources.set(link.href, source);
    }
    const rows = new Map();
    function add(link, node) {
      if (!link || rows.has(link.href) || rows.size >= 24) return;
      const source = sources.get(link.href);
      const label = [node.dataset.quality,source?.dataset.quality,source?.getAttribute('label'),
        node.textContent?.slice(0,100),new URL(link.href).pathname].join(' ').replace(/[_-]/g,' ');
      const quality = label.match(/\b(?:[1-9]\d{1,3}p|[1-9]\d{1,2}\s?kbps|4k)\b/i)?.[0] ||
        (link.href === current.href && media.videoHeight ? media.videoHeight+'p' : 'Original');
      const size=Number(node.dataset.bytes || source?.dataset.bytes);
      const bytes=Number.isSafeInteger(size) && size>0 ? size : 0;
      rows.set(link.href,{...link,quality,bytes});
    }
    // Publisher labels win over the fallback derived from the visible player.
    if (file(location.href)?.href === current.href && /^(video|audio)\//.test(document.contentType)) add(current,media);
    for (const node of [media,...media.querySelectorAll('source[data-download]')]) {
      if (node.hasAttribute('data-download')) add(file(node.dataset.download || node.src || media.currentSrc),node);
    }
    const direct = links ? links() : document.querySelectorAll('a[download][href]');
    for (const anchor of direct) {
      const link = file(anchor.href);
      if (!link) continue;
      const figure = anchor.closest('figure');
      const linked = media.id && (anchor.dataset.mediaFor === media.id ||
          (anchor.getAttribute?.('aria-controls') || '').split(/\s+/).includes(media.id));
      if (sources.has(link.href) || linked || (figure && figure.querySelectorAll('video,audio').length===1 &&
            figure.querySelector('video,audio')===media)) add(link,anchor);
    }
    add(current,media);
    for (const source of media.querySelectorAll('source[src]')) add(file(source.src,true),source);
    const rank = row=>/^4k$/i.test(row.quality)?2160:parseInt(row.quality,10)||0;
    return [...rows.values()].sort((a,b)=>a.kind===b.kind ? rank(b)-rank(a) : a.kind==='video' ? -1 : 1);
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
    #open{border-radius:50%;width:44px;height:44px;box-shadow:0 3px 16px #0004}
    #open::before{content:"";display:block;width:18px;height:18px;margin:auto;background:currentColor;
      clip-path:polygon(44% 0,56% 0,56% 52%,78% 30%,86% 39%,50% 76%,14% 39%,22% 30%,44% 52%)}
    #open::after{content:"";display:block;width:19px;height:4px;margin:-3px auto 0;border:solid currentColor;border-width:0 2px 2px;border-radius:0 0 4px 4px}
    section{width:min(315px,calc(100vw - 32px));max-height:calc(100dvh - 100px);overflow:auto;
      padding:15px;background:#191d27;border:1px solid #ffffff21;box-shadow:0 8px 32px #0005;border-radius:21px}
    header{display:flex;align-items:center;justify-content:space-between;font-size:17px}
    video,audio,select,a{display:block;width:100%;margin-top:12px}
    video{max-height:27vh;background:#0b0c10;border-radius:12px}
    small{display:block;color:#c5c8d1;overflow-wrap:anywhere}
    a{background:#b6eddb;color:#132a23;text-align:center;text-decoration:none;font-weight:650}
    #hide{background:none;color:#c5c8d1;font-size:12px;width:100%}
    #open{background:#162820;border:1px solid #ffffff42;color:#acf5d0;font:600 25px system-ui;padding:0}
    section{width:min(346px,calc(100vw - 32px));background:linear-gradient(165deg,#212b32,#14181f 56%);color-scheme:dark;padding:18px}
    header{font-weight:650;letter-spacing:-.35px}
    header button{border-radius:50%;font-size:21px;padding:0;width:36px;height:36px;background:#ffffff12}
    #modes{display:flex;gap:4px;background:#0d1119;border-radius:14px;padding:4px;margin:14px 0 0}
    #modes button{flex:1;background:none;color:#b7c2ca;font-weight:600}
    #modes [aria-pressed=true]{background:#33433f;color:#baffdb}
    #facts{margin-top:10px;font-size:12px;color:#afc1c9;line-height:1.55}
    #title{white-space:nowrap;overflow:hidden;text-overflow:ellipsis;color:white;font-weight:600;margin:10px 0 2px}
    small:not([hidden]){display:block;margin:10px 0;overflow-wrap:anywhere}
    section>button,section>a{width:100%;margin-top:8px}
    a{font-weight:700;min-height:44px;display:grid;place-items:center;background:#a6f5ce}
    select{background:#ffffff0c;border:1px solid #ffffff2a;min-height:44px}
    option{background:#222b34}
    button,select,a{touch-action:manipulation}
    @media(max-height:460px){video{max-height:105px}section{max-height:calc(100dvh - 88px)}}
    @media(prefers-reduced-motion:no-preference){section{animation:enter .15s ease-out}@keyframes enter{from{opacity:0;transform:translateY(6px)}}}
  `);
  const open=el('button',root); open.id='open'; open.title='Save media';
  open.setAttribute('aria-label','Save media');
  const panel=el('section',root); panel.hidden=true; panel.setAttribute('role','dialog');panel.setAttribute('aria-label','Save media');
  const header=el('header',panel,'Save media');
  const close=el('button',header,'×');close.setAttribute('aria-label','Close');
  const title=el('div',panel);title.id='title';
  el('small',panel,location.host);
  const modes=el('div',panel);modes.id='modes';
  const videoMode=el('button',modes,'Video'),audioMode=el('button',modes,'Audio');
  videoMode.onclick=()=>choose('video');audioMode.onclick=()=>choose('audio');
  const preview=el('div',panel);
  const select=el('select',panel);select.setAttribute('aria-label','Format and quality');
  const facts=el('small',panel);facts.id='facts';facts.setAttribute('role','status');
  const save=el('a',panel,'Download');save.download='';
  const hide=el('button',panel,'Hide on this page');

  const site=el('button',panel,'Show YouTube Download');
  site.hidden=true;
  const original=el('a',panel,'Open original file');
  original.hidden=true;original.target='_blank';original.rel='noopener noreferrer';
  const guidance=el('small',panel);guidance.hidden=true;
  function youtubeButton(){
    return [...(document.querySelectorAll('ytd-download-button-renderer button,ytm-download-button-renderer button,button[aria-label="Download"]') || [])]
      .find(b=>b.getClientRects?.().length && !b.disabled);
  }
  site.onclick=()=>{
    const button=youtubeButton();
    if(!button){facts.textContent='YouTube has no Download control available for this video. Check the video menu or your account.';return;}
    dismiss();
    button.scrollIntoView({block:'center',behavior:'smooth'});
    button.focus({preventScroll:true});
    button.animate?.([{outline:'4px solid #16b67b'},{outline:'4px solid transparent'}],{duration:1500,iterations:2});
  };
  let active, lastPlayed, rows=[], hidden=false, scheduled=false, mode='';
  function choose(kind,previous){
    mode=kind;
    select.replaceChildren();
    const hasVideo=rows.some(r=>r.kind==='video'),hasAudio=rows.some(r=>r.kind==='audio');
    modes.hidden=!(hasVideo && hasAudio);
    videoMode.setAttribute('aria-pressed',String(mode==='video'));
    audioMode.setAttribute('aria-pressed',String(mode==='audio'));
    for(const [i,row] of rows.entries()){
      if(row.kind!==mode)continue;
      const prefix=row.kind==='video'?'Video':'Audio';
      el('option',select,prefix+' · '+row.quality+' · '+row.ext.toUpperCase()).value=String(i);
    }
    const keep=rows.filter(r=>r.kind===mode).findIndex(r=>r.href===previous);
    select.selectedIndex=Math.max(0,keep);
    if(keep<0)update();
  }
  function selected(){return rows.filter(r=>r.kind===mode)[select.selectedIndex];}
  function summary(row,player){
    const info=[row.ext.toUpperCase()];
    if(player.videoWidth && player.videoHeight)info.push(player.videoWidth+' × '+player.videoHeight);
    const secs=Math.floor(player.duration);
    if(Number.isFinite(secs)&&secs>=0)info.push(Math.floor(secs/60)+':'+String(secs%60).padStart(2,'0'));
    if(row.bytes)info.push((row.bytes/1048576).toFixed(1)+' MiB (site estimate)');
    return info.join(' · ');
  }
  const blocked=()=>!enabled || hidden || document.hidden || document.fullscreenElement ||
    document.webkitFullscreenElement || document.pictureInPictureElement || active?.webkitDisplayingFullscreen;
  function clear() {
    original.hidden=true;original.removeAttribute('href');
    const player=preview.firstChild;
    if(player){player.pause();player.removeAttribute('src');player.load();player.remove();}
    save.removeAttribute('href');
  }
  function dismiss() {
    panel.hidden=true;open.setAttribute('aria-expanded','false');clear();select.replaceChildren();rows=[];open.hidden=false;
  }
  function refresh(){
    scheduled=false;
    if(blocked()){dismiss();host.remove();return;}
    const list=[...document.querySelectorAll('video,audio')].filter(m=>m.getClientRects().length);
    const playing=list.find(m=>!m.paused);
    let next=list.includes(lastPlayed)&&!lastPlayed.paused?lastPlayed:playing ||
        (list.includes(lastPlayed)?lastPlayed:null);
    let options=next ? choices(next) : [];
    if(!next && list.length){
      let cached;
      const links=()=>cached || (cached=document.querySelectorAll('a[download][href]'));
      for(const candidate of list){
        options=choices(candidate,links);
        if(options.length){next=candidate;break;}
      }
    }
    if(!next && list.length)next=list[0];
    const stream=next && !next.srcObject && !next.mediaKeys && !encrypted.has(next) &&
      (youtube || (!/\bnodownload\b/i.test(next.getAttribute('controlslist')||'') &&
       /^(blob:|https:.*\.(m3u8|mpd)([?#]|$))/i.test(next.currentSrc||next.src||'')));
    if(!next && !active && !host.isConnected)return;
    if(next!==active || (next && (next.mediaKeys || encrypted.has(next))) || rows.some(r=>!options.some(o=>o.href===r.href))) dismiss();
    if(!panel.hidden && rows.length && options.some(r=>!rows.some(o=>o.href===r.href && o.quality===r.quality && o.bytes===r.bytes))){
      const previous=selected()?.href;
      rows=options;
      choose(mode,previous);
    }
    active=next;
    if(!options.length && !stream && panel.hidden){dismiss();host.remove();return;}
    if(!panel.hidden && !rows.length && options.length)dismiss();
    open.title=options.length?'Save media':youtube?'YouTube download options':'Stream download options';
    if(!host.isConnected)document.body.append(host);
  }
  function update(){
    clear();
    const row=selected();
    if(!row)return;
    const player=el(row.kind,preview);
    player.controls=true;player.playsInline=true;player.muted=false;player.preload='metadata';
    player.setAttribute('controlslist','nodownload nofullscreen');player.disablePictureInPicture=true;
    player.onloadedmetadata=()=>{if(preview.firstChild===player)facts.textContent=summary(row,player);};
    player.onerror=()=>{
      if(preview.firstChild===player)facts.textContent=player.error?.code===4 ?
        'Unsupported preview format. Download the original file or try another quality.' :
        'Preview unavailable. You can still try saving the original file.';
    };
    player.onplay=()=>{if(preview.firstChild===player && active && !active.paused)active.pause();};

    facts.textContent=summary(row,player);
    player.src=row.href;
    save.href=row.href;
    if(row.remote){
      original.href=row.href;
      original.hidden=android;
      facts.textContent+=' · '+new URL(row.href).hostname;
    }
    const filename=new URL(row.href).pathname.split('/').pop();
    save.download=filename.replace(/[^a-zA-Z0-9_.-]/g,'_').slice(-120);
    save.textContent='Download '+row.ext.toUpperCase();
    if(android){
      save.removeAttribute('download');
      save.href='reddy-media:save?url='+encodeURIComponent(row.href);
    }else if(row.remote)save.removeAttribute('download');
  }
  open.onclick=()=>{
    refresh();rows=choices(active);
    if(blocked())return;
    if(!host.isConnected)document.body.append(host);
    const unavailable=!rows.length;
    select.hidden=save.hidden=modes.hidden=unavailable;
    site.hidden=!(unavailable && youtube && active);
    guidance.hidden=!unavailable;
    title.textContent=(active?.title || active?.getAttribute('aria-label') || document.title || 'Media file').slice(0,120);
    panel.hidden=false;open.hidden=true;open.setAttribute('aria-expanded','true');
    if(unavailable){
      clear();
      facts.textContent=!active?'No visible media. Start playback and try again.':
        active.mediaKeys || encrypted.has(active) ? 'Protected video. Use the site’s download options.' :
        youtube?'YouTube controls offline access. No direct media file is available.':
        'This player does not expose a downloadable audio or video file.';
      guidance.textContent=youtube?'Look below the video or in its menu. Offline copies stay in YouTube.':
        'Try the publisher’s Download link. Streams and protected players cannot be saved here.';
      close.focus();return;
    }
    choose(rows[0].kind);select.focus();
  };
  save.onclick=e=>{
    const chosen=selected();
    if(panel.hidden || !e.isTrusted || (android ? save.href!=='reddy-media:save?url='+encodeURIComponent(chosen?.href) : save.href!==chosen?.href) || blocked() || !chosen || !choices(active).some(r=>r.href===chosen.href)){
      e.preventDefault();refresh();return;
    }
    if(chosen.remote && !android && typeof window.showSaveFilePicker==='function'){
      e.preventDefault();
      saveRemote(chosen,save.download || new URL(chosen.href).pathname.split('/').pop());
      return;
    }
    if(chosen.remote && !android){
      e.preventDefault();
      facts.textContent='Open the original file, then use Save As in the player menu.';
      return;
    }
    // Keep the target intact while Chromium hands the request to the platform.
    preview.firstChild?.pause();
    panel.hidden=true;open.hidden=false;open.setAttribute('aria-expanded','false');
    open.title='Download requested · check Downloads';
    setTimeout(()=>{open.title='Save media';},2400);
    setTimeout(()=>{if(panel.hidden)dismiss();},400);
  };
  async function saveRemote(row,name){
    if(save.getAttribute('aria-busy')==='true')return;
    save.setAttribute('aria-busy','true');
    try{
      const handle=await window.showSaveFilePicker({suggestedName:name.replace(/[^a-zA-Z0-9_.-]/g,'_').slice(-120)});
      if(blocked() || panel.hidden || selected()?.href!==row.href)return;
      facts.textContent='Saving original file…';
      const response=await fetch(row.href,{credentials:'omit',referrerPolicy:'no-referrer',redirect:'error'});
      if(!response.ok || !response.body || !/^(audio|video)\//i.test(response.headers.get('content-type')||''))throw Error();
      await response.body.pipeTo(await handle.createWritable());
      if(selected()?.href===row.href)facts.textContent='File saved';
    }catch(error){
      if(selected()?.href===row.href)facts.textContent=error.name==='AbortError'?'Save cancelled':'Direct save unavailable. Open the original file and use Save As.';
    }finally{save.removeAttribute('aria-busy');}
  }
  select.onchange=update;
  close.onclick=()=>{dismiss();open.focus();};
  hide.onclick=()=>{hidden=true;refresh();};
  root.addEventListener('keydown',e=>{
    if(e.key==='Escape'){e.stopPropagation();close.click();}
    else if(!panel.hidden && e.key==='Tab'){
      if(e.shiftKey && root.activeElement===close){e.preventDefault();hide.focus();}
      else if(!e.shiftKey && root.activeElement===hide){e.preventDefault();close.focus();}
    }
  });
  document.addEventListener('pointerdown',e=>{if(!panel.hidden && e.target!==host)dismiss();},true);
  function queue(){if(!scheduled){scheduled=true;requestAnimationFrame(refresh);}}
  function event(e){
    if(e.target===host)return;
    if(e.target instanceof HTMLMediaElement && e.type==='play' && !panel.hidden)dismiss();
    if(e.target instanceof HTMLMediaElement){
      if(e.type==='encrypted')encrypted.add(e.target);
      if(e.type==='play')lastPlayed=e.target;
      if(e.type==='emptied' && e.target===active)dismiss();
    }
    if(e.type==='enterpictureinpicture'||e.type==='encrypted'||blocked()){dismiss();host.remove();}
    queue();
  }
  for(const name of ['play','pause','loadedmetadata','loadeddata','canplay','emptied','encrypted','enterpictureinpicture',
    'leavepictureinpicture','fullscreenchange','webkitfullscreenchange','visibilitychange'])
    document.addEventListener(name,event,true);
  // Watch only media/link metadata. Avoid a page-wide subtree scan on every mutation.
  if(typeof MutationObserver==='function'){
    const watcher=new MutationObserver(records=>{
      if(!enabled||hidden||document.hidden||scheduled)return;
      for(const r of records){
        if(r.type==='attributes' && ((r.target.tagName==='A' && r.attributeName==='download') ||
           r.target.matches('video,audio,source,a[download]'))){queue();return;}
        for(const n of [...r.addedNodes,...r.removedNodes]){
          if(n!==host && (n.matches?.('video,audio,source,a[download]') || n.querySelector?.('video,audio,source,a[download]'))){queue();return;}
        }
      }
    });
    watcher.observe(document.body,{subtree:true,childList:true,attributes:true,
      attributeFilter:['src','download','data-download','controlslist','data-media-for','href','data-quality','data-bytes','aria-controls']});
  }
  window.addEventListener('resize',queue);
  window.addEventListener('pageshow',queue);
  window.addEventListener('pagehide',()=>{dismiss();host.remove();});
  window[key]=(value,show=false)=>{
    enabled=!!value;
    if(show)hidden=false;
    refresh();
    if(show && !blocked())open.onclick();
  };
  window[key](enabled,manual);
})
