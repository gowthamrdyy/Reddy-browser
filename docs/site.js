const one = selector => document.querySelector(selector);
const all = selector => [...document.querySelectorAll(selector)];
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
const narrow = matchMedia('(max-width:800px)');
const still=()=>document.documentElement.classList.contains('still');
const menu = one('#menu');
function showMenu(open) {
  one('nav').classList.toggle('open',open);
  menu.setAttribute('aria-expanded',String(open));
}
menu.onclick=()=>showMenu(menu.getAttribute('aria-expanded')!=='true');
document.addEventListener('click',e=>{if(!menu.contains(e.target))showMenu(false)});
document.addEventListener('keydown',e=>{
  if(e.key==='Escape' && one('nav').classList.contains('open')){showMenu(false);menu.focus()}
});

const themes = all('#themes button');
themes.forEach(button => button.onclick = () => {
  if(button.getAttribute('aria-pressed')==='true') return;
  const scene = one('.scene');
  scene.src = button.textContent.toLowerCase()+'.webp';
  if(!still())scene.animate([{opacity:.4},{opacity:1}],{duration:420});
  themes.forEach(b=>b.setAttribute('aria-pressed',String(b===button)));
});

const stage=one('.stage'), chapters=all('.chapters article'), modes=all('.modes button'), panels=all('.panel');
let mode=-1;
function select(index){
  if(mode===index)return;
  mode=index;
  stage.dataset.mode=index;
  chapters.forEach((chapter,i)=>{
    chapter.classList.toggle('current',i===index);
    modes[i].setAttribute('aria-pressed',String(i===index));
    panels[i].hidden=i!==index;
  });
}
select(0);
let navigating=false;
modes.forEach((button,i)=>button.onclick=()=>{
  select(i);
  if(!narrow.matches){
    navigating=true;
    chapters[i].scrollIntoView({block:'center'});
    clearTimeout(navigationTimeout);
    navigationTimeout=setTimeout(()=>{navigating=false},1100);
  }
});
let navigationTimeout;
for(const event of ['wheel','touchstart','keydown'])addEventListener(event,()=>{navigating=false},{passive:true});
const inboxes=[['Weekend plans','Your concert tickets','Photos from Sunday'],['Lab schedule','Assignment feedback','Library reminder']];
const labels=[['Group by website','Ungroup tabs'],['Switch to College','Switch to Personal'],['Float over notes','Return to video']];
panels.forEach((panel,i)=>{
  const button=panel.querySelector('.play');
  button.onclick=()=>{
    const active=panel.classList.toggle('active');
    button.textContent=labels[i][Number(active)];
    if(i===1){
      one('.inbox b').textContent=active?'College':'Personal';
      all('.row').forEach((row,j)=>{
        row.textContent=inboxes[Number(active)][j];
        if(!still())row.animate([{transform:'translateX(20px)',opacity:0},{transform:'none',opacity:1}],{duration:350,delay:50*j,fill:'backwards'});
      });
    }
  }
});
for(let i=0;i<26;i++){
  const bar=document.createElement('i');
  bar.style.animationDelay=(-.16*i)+'s';
  bar.style.transform='scaleY('+(0.25+Math.abs(Math.sin(i*.42))*.7)+')';
  one('.wave').append(bar);
}

const hero=one('.hero'), sky=one('.sky'), frame=one('.window');
const header=one('header'),progress=one('#progress'),end=one('#endmark img');
const motion=one('.motion');
let scheduled=false;
function setMotion(still){
  document.documentElement.classList.toggle('still',still);
  document.documentElement.classList.toggle('motion-enabled',!still);
  motion.setAttribute('aria-pressed',String(still));
  motion.querySelector('span').textContent=still?'Motion off':'Motion on';
  window.dispatchEvent(new Event('motionchange'));
  schedule();
}
motion.onclick=()=>{
  setMotion(!still());
  try {localStorage.setItem('reddy:reduce',String(still()))}catch{}
};
reduced.addEventListener('change',()=>setMotion(reduced.matches));
let savedStill=false;
try {savedStill=localStorage.getItem('reddy:reduce')==='true'} catch {}
setMotion(reduced.matches||savedStill);
for(let i=0;i<68;i++){
  const star=document.createElement('i');
  star.style.cssText='left:'+Math.random()*100+'%;top:'+Math.random()*59+'%;--delay:-'+Math.random()*8+'s;--s:'+(Math.random()*1.65+.6)+'px';
  one('.stars').append(star);
}
function paint(){
  scheduled=false;
  const y=scrollY, total=Math.max(1,document.documentElement.scrollHeight-innerHeight);
  const height=hero.offsetHeight;
  const t=still()?0:Math.min(1,Math.max(0,y/height));
  const frameTop=one('.showcase').getBoundingClientRect().top;
  if(!narrow.matches && !navigating && !one('#tour').open){
    const distances=chapters.map(el=>{
      const rect=el.getBoundingClientRect();
      return Math.abs(rect.top+rect.height/2-innerHeight/2);
    });
    select(distances.indexOf(Math.min(...distances)));
  }
  header.classList.toggle('scrolled',y>32);
  progress.style.transform='scaleX('+y/total+')';
  if(total-y<innerHeight)end.style.setProperty('--turn',(still()?0:(total-y)/innerHeight*90)+'deg');
  if(frameTop<innerHeight+100 && frameTop>-innerHeight){
    const r=still()?0:Math.min(1,Math.max(0,(frameTop/innerHeight-.15)*1.2));
    frame.style.setProperty('--rx',r*24+'deg');
    frame.style.setProperty('--scale',1-r*.16);
  }
  if(y>height)return;
  sky.style.transform='translate3d(0,'+t*height*.18+'px,0)';
  hero.style.setProperty('--lift',(-t*height*.22)+'px');
  hero.style.setProperty('--depth',(t*height*.14)+'px');
  hero.style.setProperty('--zoom',1+t*.38);
  hero.style.setProperty('--visibility',Math.max(0,1-t*1.65));
  window.dispatchEvent(new CustomEvent('flightprogress',{detail:t}));
}
function schedule(){if(!scheduled)requestAnimationFrame(paint);scheduled=true}
for(const event of ['scroll','resize','load'])addEventListener(event,schedule,{passive:true});
const clock=one('time');
function timeNow(){clock.textContent=new Date().toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'})}
timeNow();setInterval(timeNow,30000);
if('IntersectionObserver' in window){
  const observer=new IntersectionObserver(entries=>{
    for(const entry of entries)if(entry.isIntersecting){
      entry.target.classList.add('shown');
      observer.unobserve(entry.target);
    }
  },{threshold:.14});
  all('.reveal,.grid article,.files,#download h2,.chapters article').forEach(el=>observer.observe(el));
}
const cursor=one('#cursor');
let x=0,y=0,tx=0,ty=0,moving=false;
function follow(){
  x+=(tx-x)*.35;
  y+=(ty-y)*.35;
  cursor.style.transform='translate3d('+x+'px,'+y+'px,0)';
  moving=Math.abs(tx-x)+Math.abs(ty-y)>.35;
  if(moving)requestAnimationFrame(follow);
}
document.addEventListener('pointermove',e=>{
  if(still() || e.pointerType!=='mouse')return;
  tx=e.clientX;ty=e.clientY;
  if(!moving) {moving=true;requestAnimationFrame(follow)}
});
document.addEventListener('pointerover',e=>{
  if(e.pointerType!=='mouse')return;
  const target=e.target.closest('a[href],button,summary');
  cursor.style.opacity=e.target.closest('input')?'0':'1';
  cursor.classList.toggle('over',Boolean(target));
  cursor.classList.toggle('try',Boolean(target?.dataset.hint));
  cursor.textContent=target?.dataset.hint||'';
});
document.documentElement.addEventListener('pointerleave',()=>cursor.style.opacity='0');
// Site shortcuts are local. No captured keystrokes or demo account data leave this page.
const palette=one('#palette'),filter=one('#palette input'),links=all('.results a');
const tour=one('#tour'),cinema=one('.cinema'),pause=one('#pause');
function openPalette(){
  if(tour.open||one('#flight').open)return;
  filter.value='';
  filter.oninput();
  palette.showModal();
  filter.focus();
}
one('.keys').onclick=one('#find').onclick=openPalette;
document.addEventListener('keydown',e=>{
  if((e.metaKey||e.ctrlKey)&&e.key.toLowerCase()==='k'&&!tour.open&&!one('#flight').open){
    e.preventDefault();
    if(palette.open)palette.close();else openPalette();
  }
});
all('[data-dismiss]').forEach(button=>button.onclick=()=>button.closest('dialog').close());
filter.oninput=()=>{
  links.forEach(a=>a.hidden=!a.textContent.toLowerCase().includes(filter.value.toLowerCase().trim()));
  one('.results p').hidden=links.some(a=>!a.hidden);
};
filter.onkeydown=e=>{
  if(e.key==="Escape"){e.preventDefault();palette.close();return}
  const first=links.find(a=>!a.hidden);
  if(e.key==='Enter')first?.click();
  if(e.key==='ArrowDown'){e.preventDefault();first?.focus()}
  if(e.key==='ArrowUp'){e.preventDefault();links.filter(a=>!a.hidden).at(-1)?.focus()}
};
one('.results').onkeydown=e=>{
  if(!['ArrowDown','ArrowUp'].includes(e.key))return;
  e.preventDefault();
  const items=links.filter(a=>!a.hidden);
  const target=items.indexOf(document.activeElement)+(e.key==='ArrowDown'?1:-1);
  (items[target]||filter).focus();
};
links.forEach(a=>a.onclick=e=>{
  palette.close();
  if(a.dataset.index!==undefined){
    e.preventDefault();
    modes[Number(a.dataset.index)].click();
    if(narrow.matches)stage.scrollIntoView({block:'center'});
  }
});
let elapsed=0,position=-1,playing=false,raf=0,stamp=0,didAct=false;
const duration=6000;
function scene(index){
  const card=panels[index].cloneNode(true);
  card.hidden=false;
  card.classList.remove('active');
  card.querySelector('.play').remove();
  if(index===1){
    card.querySelector('.inbox b').textContent='Personal';
    card.querySelectorAll('.row').forEach((row,i)=>row.textContent=inboxes[0][i]);
  }
  const surface=document.createElement('div');
  surface.className='stage';
  surface.dataset.mode=index;
  surface.append(card);
  cinema.replaceChildren(surface,chapters[index].cloneNode(true));
  one('#sceneCount').textContent='0'+(index+1)+' / 03';
  position=index;
  didAct=false;
}
function show(){
  const index=Math.max(0,Math.min(2,Math.floor(elapsed/duration)));
  if(index!==position)scene(index);
  if(!didAct && (elapsed-index*duration>=1450||still())){
    didAct=true;
    const card=one('.cinema .panel');
    card.classList.add('active');
    if(index===1){
      card.querySelector('.inbox b').textContent='College';
      card.querySelectorAll('.row').forEach((row,i)=>row.textContent=inboxes[1][i]);
    }
  }
  one('.sequence div').style.transform='scaleX('+elapsed/(duration*3)+')';
}
function run(now){
  if(!playing||!tour.open)return;
  elapsed=Math.min(3*duration,elapsed+Math.max(0,Math.min(now-stamp,100)));
  stamp=now;show();
  if(elapsed===duration*3){setPlaying(false);return}
  raf=requestAnimationFrame(run);
}
function setPlaying(value){
  cancelAnimationFrame(raf);
  playing=value;
  tour.classList.toggle('paused',!value);
  pause.textContent=value?'Pause':elapsed>=duration*3?'Replay':'Play';
  if(value){stamp=performance.now();raf=requestAnimationFrame(run)}
}
function seek(index){
  elapsed=((index%3+3)%3)*duration;
  position=-1;
  show();
  setPlaying(playing);
}
one('#watch').onclick=()=>{
  tour.showModal();
  seek(0);
  setPlaying(!still());
};
one('.transport button:first-child').onclick=()=>seek(position-1);
one('.transport button:last-of-type').onclick=()=>seek(position+1);
pause.onclick=()=>{if(elapsed>=duration*3)seek(0);setPlaying(!playing)};
tour.onclose=()=>{setPlaying(false);cinema.replaceChildren()};
window.addEventListener('motionchange',()=>{
  if(tour.open && still()){setPlaying(false);show()}
});
tour.onkeydown=e=>{
  if(e.key==='ArrowRight')seek(position+1);
  if(e.key==='ArrowLeft')seek(position-1);
};

function releaseFallback(){
  const notes=one('#notes');
  all('[data-file]').forEach(link=>link.href=notes.href);
  one('#status').textContent='Open the Build 63 release page to choose a package and check its SHA-256 checksum.';
}
async function publishedDownloads(){
  const repo = 'gowthamrdyy/Reddy-browser', version = 'v1.0.0-build.63';
  const url = 'https://github.com/'+repo+'/releases/';
  const controller=new AbortController();
  const timeout=setTimeout(()=>controller.abort(),4500);
  let release;
  try {
    const response=await fetch('https://api.github.com/repos/'+repo+'/releases/tags/'+version,
      {credentials:'omit',referrerPolicy:'no-referrer',redirect:'error',signal:controller.signal});
    if(!response.ok)return releaseFallback();
    release=await response.json();
  } finally {
    clearTimeout(timeout);
  }
  if(release.tag_name!==version || release.draft || release.prerelease)return;
  const assets = new Set(release.assets.filter(a=>a.state==='uploaded' && a.size>0).map(a=>a.name));
  const links = [...document.querySelectorAll('[data-file]')];
  if(!links.every(a=>assets.has(a.dataset.file)))return;
  links.forEach(a=>a.href=url+'download/'+version+'/'+a.dataset.file);
  one('#notes').href=url+'tag/'+version;
  one('#notes').textContent='Release notes ↗';
  one('#status').textContent='Choose your device. Verify the checksum before installing.';
}
publishedDownloads().catch(releaseFallback);
