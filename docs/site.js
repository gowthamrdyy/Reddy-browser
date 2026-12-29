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
