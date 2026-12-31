const one = selector => document.querySelector(selector);
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
const menu = one('#menu');
function showMenu(open) {
  one('nav').classList.toggle('open', open);
  menu.setAttribute('aria-expanded', String(open));
}
menu.onclick = () => showMenu(menu.getAttribute('aria-expanded') !== 'true');
document.addEventListener('click', e => {
  if (!menu.contains(e.target)) showMenu(false);
});
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && one('nav').classList.contains('open')) {
    showMenu(false);
    menu.focus();
  }
});

const tiger = one('.tiger'), frame = one('.window'), progress = one('#progress');
let scheduled = false;
function paint() {
  scheduled = false;
  const top = scrollY, total = Math.max(1, document.documentElement.scrollHeight - innerHeight);
  const distance = Math.max(0, Math.min(1, (frame.getBoundingClientRect().top - 80) / innerHeight));
  progress.style.transform = 'scaleX(' + top / total + ')';
  tiger.style.transform = reduced.matches ? '' : 'translateY(' + Math.min(75,top*.12) + 'px)';
  frame.style.transform = reduced.matches ? '' : 'scale(' + (1-distance*.07) + ')';
}
function schedule(){
  if (!scheduled) requestAnimationFrame(paint);
  scheduled = true;
}
for(const event of ['scroll','resize','load']) addEventListener(event,schedule,{passive:true});
reduced.addEventListener('change',schedule);
schedule();
if ('IntersectionObserver' in window) {
  const observer = new IntersectionObserver(entries => {
    for (const entry of entries) if (entry.isIntersecting) {
      entry.target.classList.add('arrive');
      observer.unobserve(entry.target);
    }
  },{threshold:.08});
  document.querySelectorAll('.story > *, #compare h2, table, .files').forEach(el=>observer.observe(el));
}

function replacePhoto(selector, src, alt) {
  const previous = one(selector);
  const img = previous.cloneNode();
  img.alt = alt;
  img.src = src;
  previous.replaceWith(img);
  if (!reduced.matches) img.animate([{opacity:.45},{opacity:1}],{duration:370,easing:'ease-out'});
}
const themes = document.querySelectorAll('#themes button');
themes.forEach(button => button.onclick = () => {
  if(button.getAttribute('aria-pressed') === 'true') return;
  replacePhoto('.scene',button.textContent.toLowerCase()+'.webp','');
  themes.forEach(b=>b.setAttribute('aria-pressed',String(b === button)));
});
let photo = 0;
const descriptions = ['Gowtham Sree Charan Reddy', 'Gowtham with a notebook at his desk', 'Gowtham looking out of a train window'];
document.querySelectorAll('figcaption button').forEach((button,index)=>button.onclick=()=>{
  photo = (photo + (index ? 1 : 2)) % 3;
  replacePhoto('figure img','gowtham-'+(3-photo)+'.jpg',descriptions[photo]);
  one('figcaption span').textContent = '0'+(photo+1)+' / 03';
});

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
