const one = s => document.querySelector(s);
const menu = one('#menu');
function toggle(open) {
  one('nav').classList.toggle('show',open);
  menu.setAttribute('aria-expanded',String(open));
}
menu.onclick=()=>toggle(menu.getAttribute('aria-expanded')!=='true');
one('header').addEventListener('click',e=>{if(e.target.closest('a')) toggle(false)});
document.addEventListener('keydown',e=>{if(e.key==='Escape')toggle(false)});
const panels = [
 ['#abe1a8','Tabs','New Tab','Example Domain','Close current'],
 ['#ffdbbf','Find in page','example','1 of 2','Previous　 Next'],
 ['#b6baff','Share page','https://example.org/','Messages','Mail'],
 ['#ffccda','Bookmarks','https://example.org/','https://wikipedia.org/']
];
const features=[...document.querySelectorAll('.stack details')];
function draw(i){
 const [color,title,...items]=panels[i];
 one('.illustration').style.setProperty('--tone',color);
 one('#sheet').innerHTML='<b>'+title+'</b>'+items.map(t=>'<span>'+t+'</span>').join('');
}
features.forEach((f,i)=>f.ontoggle=()=>{if(f.open){features.forEach(a=>{if(a!==f)a.open=false});draw(i)}});
function openFeature(){let active=features.find(f=>'#'+f.id===location.hash);if(active)active.open=true}
window.addEventListener('hashchange',openFeature);
document.querySelectorAll('a[href^="#"]').forEach(a=>a.addEventListener('click',()=>{const dest=one(a.hash);if(dest?.tagName==='DETAILS')dest.open=true;if(a.hash==='#search')one('input[type=search]').focus({preventScroll:true})}));
draw(0);openFeature();
const range=one('.slider input');
function slide(v){
 range.value=v;one('.slider').style.setProperty('--pct',v+'%');
 one('#morning').setAttribute('aria-pressed',String(v>=50));
 one('#twilight').setAttribute('aria-pressed',String(v<50));
}
range.oninput=()=>slide(range.value);
one('#morning').onclick=()=>slide(100);
one('#twilight').onclick=()=>slide(0);
slide(52);

// Never advertise builds that only exist as short-lived Actions artifacts.
async function publishedDownloads(){
 const repo='gowthamrdyy/Reddy-browser';
 const res=await fetch('https://api.github.com/repos/'+repo+'/releases?per_page=20',
   {credentials:'omit',referrerPolicy:'no-referrer',redirect:'error'});
 if(!res.ok)return;
 const links=[...document.querySelectorAll('[data-files]')];
 for(const r of await res.json()){
   if(r.draft || !/^v\d+\.\d+\.\d+(-(?:alpha|beta|rc)\.\d+)?$/.test(r.tag_name))continue;
   const assets=new Set(r.assets.filter(a=>a.state==='uploaded' && a.size>0).map(a=>a.name));
   const files=links.map(link=>link.dataset.files.split(' ').find(name=>assets.has(name)));
   if(!assets.has('SHA256SUMS.txt') || files.some(name=>!name))continue;
   const base='https://github.com/'+repo+'/releases/';
   one('#buildTag').textContent=r.tag_name;
   one('#notes').href=base+'tag/'+r.tag_name;
   links.forEach((link,i)=>link.href=base+'download/'+r.tag_name+'/'+files[i]);
   break;
 }
}
publishedDownloads().catch(()=>{}); // Offline and rate-limited visitors retain the releases link.
