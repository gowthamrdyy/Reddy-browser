// Original resolution-independent landscapes. Render from paths, never a bitmap source.
const sharp=require('sharp'), fs=require('node:fs/promises');
const palettes={
  zenith:['09142c','345688','e69b99','ffd3a1','505886','383f6b','212944','10152b','090d1e'],
  zephyr:['031d28','0d626e','79c6b2','fff5bf','357e7b','1f565d','103746','06242f','021723'],
  zinnia:['270f34','973c5e','ff9466','ffedb4','bd554c','82304a','501b39','2b132b','170d20']
};
function landscape(name,c) {
  let seed=name.charCodeAt(2)*67;
  function rnd(){seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296}
  const x=name==='zephyr'?900:2930, y=name==='zenith'?630:864;
  const path=(d,fill)=>'<path d="'+d+'" fill="'+fill+'"/>';
  let sky='', land='',light='';
  for(let i=0;i<460;i++)sky+='<circle cx="'+rnd()*3840+'" cy="'+rnd()*820+'" r="'+(rnd()**3*2+.5)+'" opacity="'+rnd()*.77+'" fill="white"/>';
  for(let i=0;i<5;i++){
    let d='M0 2160';
    const phase=rnd()*5;
    for(let j=0;j<=3840;j+=4){
      const u=j/3840;
      const amplitude=1-.5*Math.sin(Math.PI*u);
      let h=1180+i*230-560*Math.abs(2*u-1)**2;
      h+=Math.sin(phase+u*8)*160+Math.cos(u*17+phase)*70;
      for(let k=1;k<8;k++)h+=amplitude*95*Math.sin(phase*k+u*17*2**k)/(2**(k*.85));
      if(name==='zenith')h+=Math.sin(phase*4+u*45)*60;
      if(name==='zinnia')h=1180+235*i+220*Math.sin(phase+u*5)+85*Math.cos(phase+u*11)-380*Math.abs(2*u-1)**2;
      d+='L'+j+' '+h.toFixed(1);
    }
    land+=path(d+'V2160Z','#'+c[i+4]);
    if(i===1){
      land+='<rect y="1480" width="3840" height="680" fill="url(#water)"/>';
      for(let j=0;j<440;j++){
        const dy=rnd()*410;
        const w=4+rnd()*85;
        light+='<rect x="'+(x-w/2+(rnd()-.5)*(160+dy*2))+'" y="'+(1480+dy)+'" width="'+w+'" height="'+(1+dy/120)+'" fill="#'+c[3]+'" opacity="'+(rnd()*.48)+'"/>';
      }
      land+=light;
    }
  }
  return Buffer.from(`<svg width="3840" height="2160" xmlns="http://www.w3.org/2000/svg">
   <defs><linearGradient id="sky" x2="0" y2="1"><stop stop-color="#${c[0]}"/><stop offset=".42" stop-color="#${c[1]}"/><stop offset=".68" stop-color="#${c[2]}"/></linearGradient>
   <linearGradient id="water" x2="0" y2="1"><stop stop-color="#${c[2]}"/><stop offset=".7" stop-color="#${c[5]}"/></linearGradient>
   <radialGradient id="glow"><stop stop-color="#${c[3]}" stop-opacity=".68"/><stop offset="1" stop-color="#${c[3]}" stop-opacity="0"/></radialGradient></defs>
   <rect width="3840" height="2160" fill="url(#sky)"/>${sky}
   <circle cx="${x}" cy="${y}" r="970" fill="url(#glow)"/><circle cx="${x}" cy="${y}" r="160" fill="#${c[3]}"/>${land}</svg>`);
}
(async()=>{
  for(const [name,c] of Object.entries(palettes)){
    const image=sharp(landscape(name,c));
    const full=await image.clone().webp({quality:96,effort:5}).toBuffer();
    const dest='themes/'+name+'.webp';
    await fs.writeFile(dest,full);
    await image.resize(320,180).webp({quality:88}).toFile('themes/thumbs/'+name+'.webp');
    console.log(name,full.length);
  }
})().catch(e=>{console.error(e);process.exitCode=1});
