const one = selector => document.querySelector(selector);
const all = selector => [...document.querySelectorAll(selector)];
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
const narrow = matchMedia('(max-width:800px)');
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
  if(!reduced.matches)scene.animate([{opacity:.4},{opacity:1}],{duration:420});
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
        if(!reduced.matches)row.animate([{transform:'translateX(20px)',opacity:0},{transform:'none',opacity:1}],{duration:350,delay:50*j,fill:'backwards'});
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

const hero=one('.hero'), sky=one('.sky'), frame=one('.window'), floats=all('.float');
const header=one('header'),progress=one('#progress');
let scheduled=false;
function paint(){
  scheduled=false;
  const y=scrollY, total=Math.max(1,document.documentElement.scrollHeight-innerHeight);
  const t=reduced.matches?0:Math.min(1,Math.max(0,y/420));
  if(!narrow.matches && !navigating){
    const distances=chapters.map(el=>{
      const rect=el.getBoundingClientRect();
      return Math.abs(rect.top+rect.height/2-innerHeight/2);
    });
    select(distances.indexOf(Math.min(...distances)));
  }
  header.classList.toggle('scrolled',y>32);
  progress.style.transform='scaleX('+y/total+')';
  if(y>hero.offsetHeight)return;
  sky.style.transform='translate3d(0,'+t*48+'px,0)';
  frame.style.scale=String(.96+t*.04);
  floats.forEach((el,i)=>{
    el.style.setProperty('--dx',((i%2?-1:1)*t*22)+'vw');
    el.style.setProperty('--dy',(t*(i<2?160:60))+'px');
    el.style.setProperty('--fade',Math.max(0,1-t*1.55));
  });
}
function schedule(){if(!scheduled)requestAnimationFrame(paint);scheduled=true}
for(const event of ['scroll','resize','load'])addEventListener(event,schedule,{passive:true});
reduced.addEventListener('change',schedule);
schedule();
if('IntersectionObserver' in window){
  const observer=new IntersectionObserver(entries=>{
    for(const entry of entries)if(entry.isIntersecting){
      entry.target.classList.add('shown');
      observer.unobserve(entry.target);
    }
  },{threshold:.14});
  all('.reveal,.grid article,.files,#download h2').forEach(el=>observer.observe(el));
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
  if(reduced.matches || e.pointerType!=='mouse')return;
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
async function publishedDownloads(){
  const repo = 'gowthamrdyy/Reddy-browser', version = 'v1.0.0';
  const url = 'https://github.com/'+repo+'/releases/';
  const response = await fetch('https://api.github.com/repos/'+repo+'/releases/tags/'+version,
    {credentials:'omit',referrerPolicy:'no-referrer',redirect:'error'});
  if(!response.ok)return;
  const release = await response.json();
  if(release.tag_name!==version || release.draft || release.prerelease)return;
  const assets = new Set(release.assets.filter(a=>a.state==='uploaded' && a.size>0).map(a=>a.name));
  const links = [...document.querySelectorAll('[data-file]')];
  if(!links.every(a=>assets.has(a.dataset.file)))return;
  links.forEach(a=>a.href=url+'download/'+version+'/'+a.dataset.file);
  one('#notes').href=url+'tag/'+version;
  one('#notes').textContent='Release notes ↗';
  one('#status').textContent='Choose your device. Verify the checksum before installing.';
}
publishedDownloads().catch(()=>{}); // GitHub Releases stays available if the API is offline.
