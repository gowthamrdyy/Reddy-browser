// In-memory counters only. Never read video URLs, page labels or credentials.
(() => {
  const key=Symbol.for('reddy.video.timing.v1');
  if(window[key])return;
  let current, start, play, first, waits;
  function event(e){
    const v=e.target;
    if(v.tagName!=='VIDEO')return;
    const now=performance.now();
    if(e.type==='loadstart'||v!==current){
      current=v; start=now; play=first=null; waits=0;
    }
    if(e.type==='play' && play===null)play=now;
    if(e.type==='playing' && first===null)first=now;
    if(e.type==='waiting')waits++;
  }
  for(const name of ['loadstart','play','waiting','playing'])
    document.addEventListener(name,event,true);
  window[key]=()=>{
    if(!current||!current.isConnected)return null;
    const end=first===null?performance.now():first;
    return [Math.round(end-start),play===null||play>end?-1:Math.round(end-play),waits,first===null?0:1];
  };
})()
