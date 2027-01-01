// A self-contained, four-second landscape. The travel path and the soundtrack
// use the same clock. No scroll capture, remote libraries or autoplay audio.
(() => {
  const root=document.documentElement.classList;
  const dialog=document.querySelector('#flight');
  const canvas=document.querySelector('#valley');
  const sound=document.querySelector('.sound');
  const replay=document.querySelector('#replay');
  const reduce=matchMedia('(prefers-reduced-motion: reduce)');
  const ctx=canvas.getContext('2d',{alpha:false});
  const audio=new Audio();
  audio.preload='none';
  audio.src='flight.mp3';
  audio.volume=.55;
  const clamp=x=>Math.min(1,Math.max(0,x));
  const smooth=x=>clamp(x)**2*(3-2*clamp(x));
  const TAU=Math.PI*2;
  let w,h,unit,seed,started,frame,limit,landed=false,enabled=false;
  let layers=[],stars=[],sparks=[];
  const random=()=>((seed=Math.imul(1664525,seed)+1013904223>>>0)/4294967296);
  const cover=on=>dispatchEvent(new CustomEvent('coverchange',{detail:on}));
  function haze(x,y,r,colors){
    const g=ctx.createRadialGradient(x,y,0,x,y,r);
    colors.forEach(([k,c])=>g.addColorStop(k,c));
    ctx.fillStyle=g;
    ctx.fillRect(x-r,y-r,r*2,r*2);
  }
  function dot(x,y,r,color){
    ctx.beginPath();ctx.arc(x,y,r,0,TAU);ctx.fillStyle=color;ctx.fill();
  }
  // The ridges are generated once per viewport. Interpolate midpoints at
  // decreasing wavelengths and light slopes facing the middle of the valley.
  function range(i,top,bottom,light){
    const ridge=document.createElement('canvas');
    ridge.width=w;ridge.height=Math.ceil(h*.77);
    const c=ridge.getContext('2d');
    const edge=new Float32Array(w+1);
    function detail(a,b,left,right,amount){
      if(b-a<2){edge[a]=left;edge[b]=right;return}
      const x=(a+b)>>1, y=(left+right)/2+amount*(random()-.5);
      detail(a,x,left,y,amount*.57);detail(x,b,y,right,amount*.57);
    }
    const profile=[
      [.12,.07,.21,.13,.22,.26,.29,.25,.21,.12,.18,.08,.06],
      [.04,.17,.13,.26,.28,.325,.36,.31,.26,.19,.09,.15,.02],
      [.08,.18,.25,.28,.34,.391,.41,.37,.34,.31,.19,.12,.12],
      [.16,.21,.3,.39,.44,.46,.49,.48,.42,.36,.29,.21,.15],
      [.27,.34,.39,.44,.5,.56,.59,.55,.48,.42,.37,.32,.26]
    ][i];
    for(let j=1;j<profile.length;j++){
      detail(Math.round(w*(j-1)/12),Math.round(w*j/12),profile[j-1]*h,profile[j]*h,
        Math.min(w*.068,h*.1));
    }
    const fill=c.createLinearGradient(0,0,0,h*.59);
    fill.addColorStop(0,top);fill.addColorStop(1,bottom);
    c.fillStyle=fill;c.beginPath();c.moveTo(0,h);
    for(let x=0;x<=w;x++)c.lineTo(x,edge[x]);
    c.lineTo(w,h);c.fill();
    c.save();c.clip();c.fillStyle=light;
    for(let x=0;x<w;x++){
      const slope=(edge[Math.min(w,x+6)]-edge[Math.max(0,x-6)])*(x<w/2?1:-1);
      if(slope>0){
        c.globalAlpha=Math.min(.26,slope*.02);
        const length=unit*(.022+.032*random());
        c.beginPath();c.moveTo(x,edge[x]);c.lineTo(x+1,edge[x+1]);
        c.lineTo(x+length*(x<w/2?.56:-.56),edge[x]+length);c.fill();
      }
    }
    c.restore();
    for(let x=0;x<w;x++){
      if(i>2&&random()<.36){
        const tree=(.007+random()*.032)*(i-2)*unit*(.2+Math.abs(x/w-.5)*1.7);
        c.globalAlpha=1;c.fillStyle=top;
        c.beginPath();c.moveTo(x,edge[x]-tree);c.lineTo(x+tree*.13,edge[x]+tree*.2);
        c.lineTo(x-tree*.13,edge[x]+tree*.2);c.fill();
        c.fillStyle=light;
      }
    }
    return ridge;
  }
  function prepare(){
    const width=dialog.clientWidth, height=dialog.clientHeight;
    const ratio=Math.min(1.65,devicePixelRatio||1,Math.sqrt(1700000/(width*height)));
    w=canvas.width=Math.round(width*ratio);
    h=canvas.height=Math.round(height*ratio);unit=Math.min(w,h);seed=314;
    stars=Array.from({length:175},()=>[random()*w,random()*h*.57,random()*1.45+.25,random()*TAU]);
    sparks=Array.from({length:115},()=>[random()*.28,random()-.5,random()]);
    layers=[['#514774','#f6a276','#ffdab9'],['#363763','#ca7f89','#ffb48a'],
      ['#192948','#60517d','#e7a7ae'],['#10213c','#1c2e52','#90a6cd'],['#050f21','#020819','#36618e']]
      .map((colors,i)=>range(i,...colors));
  }
  function comet(t){
    const phase=clamp((t-1.78)/1.44);
    const position=u=>{
      u=clamp(u);
      const r=Math.pow(u,2.9);
      return [w*(.5+Math.sin(u*TAU)*.29*Math.sin(u*3.14)),h*(.457-.25*Math.sin(u*3.14)+.093*Math.sin(u*TAU)+.035*r)];
    };
    const [x,y]=position(phase);
    const rush=phase**10;
    const radius=unit*(.003+.014*phase+.053*rush);
    ctx.save();ctx.globalCompositeOperation='lighter';
    for(let k=0;k<3;k++){
      ctx.strokeStyle=['#1075e238','#52eeff65','#fff4d9'][k];
      ctx.lineCap='round';
      for(let i=46;i>0;i--){
        const a=phase-i*.008;
        if(a<0)continue;
        const f=1-i/47;
        ctx.globalAlpha=f*f;ctx.lineWidth=Math.max(.2,radius*[3.2,1.1,.38][k]*f);
        ctx.beginPath();ctx.moveTo(...position(a));ctx.lineTo(...position(a+.009));ctx.stroke();
      }
    }
    for(const [age,spread,size] of sparks){
      if(age>phase)continue;
      const [px,py]=position(phase-age);
      ctx.globalAlpha=(1-age/.28)*.8;
      dot(px+Math.sin(age*80)*age*spread*unit*.4,py+age*spread*unit*.54,
          unit*(.0006+.003*size*phase),size>.6?'#ffce82':'#83f9ff');
    }
    ctx.globalAlpha=1;
    haze(x,y,radius*10,[[0,'#fffbe6'],[.12,'#6ff9ffbb'],[.4,'#1395ed42'],[1,'#0b91ff00']]);
    dot(x,y,radius*.77,'white');
    ctx.restore();
    if(t>3.02){
      const pop=smooth((t-3.02)/.32);
      haze(x,y,Math.hypot(w,h)*(.04+pop*.95),[[0,'#fffdf6'],[.24,'#e5ffff'],[.61,'#8cd9ffb3'],[1,'#55aaff00']]);
    }
  }
  function draw(now){
    if(!dialog.open)return;
    const t=(now-started)/1000;
    if(t>=4.18){finish();return}
    const rise=smooth((t-.48)/1.29),dawn=smooth(t/1.8), rush=clamp((t-2.34)/1.05)**4;
    const sky=ctx.createLinearGradient(0,0,0,h*.75);
    sky.addColorStop(0,'#02091b');sky.addColorStop(.43,'#103061');
    sky.addColorStop(.66,'#916687');sky.addColorStop(.84,'#ff9a6d');sky.addColorStop(1,'#ffe291');
    ctx.fillStyle=sky;ctx.fillRect(0,0,w,h);
    for(const [x,y,r,az] of stars){
      ctx.globalAlpha=.58+.3*Math.sin(t*1.7+az);
      dot(x,y,r,'#effdff');
    }
    ctx.globalAlpha=1;
    const sy=h*(.626-.169*rise),sr=Math.min(w*.105,h*.078);
    const flare=[[0,'#fffec6'],[.18,'#ffdb77ed'],[.43,'#ff94599f'],[1,'#ff544400']];
    haze(w/2,sy,sr*5.6,flare);
    dot(w/2,sy,sr,'#fff8d1');
    layers.forEach((layer,i)=>{
      const up=1-(1-clamp((t-i*.1)/1.08))**3;
      const scale=1+.017*t+i*(.009*t+.17*rush);
      const y=h*(.21+.62*(1-up)+(.375-scale*.375));
      ctx.drawImage(layer,w*(1-scale)/2,y,w*scale,layer.height*scale+3);
      if(i===1||i===2){
        ctx.globalAlpha=.6*dawn;
        haze(w/2,sy,sr*4,[[0,'#fffacc'],[.24,'#ffb763aa'],[1,'#ffa74d00']]);
        ctx.globalAlpha=1;
      }
    });
    ctx.fillStyle='rgba(1,7,22,'+(.81*(1-dawn))+')';ctx.fillRect(0,0,w,h);
    if(t>=1.78)comet(t);
    if(t>=3.23&&!landed){
      landed=true;
      root.add('landing','landed');cover(false);
    }
    if(landed)dialog.style.opacity=String(1-smooth((t-3.24)/.94));
    frame=requestAnimationFrame(draw);
  }
  function mute(){
    enabled=false;
    audio.pause();
    sound.textContent='Sound off';
    sound.setAttribute('aria-pressed','false');
  }
  async function listen(){
    // User gesture only. Start with the crest of the sound at the camera pass.
    const elapsed=(performance.now()-started)/1000;
    if(elapsed>3.6)return;
    enabled=true;
    sound.textContent='Sound on';
    sound.setAttribute('aria-pressed','true');
    try{
      audio.currentTime=elapsed;
      await audio.play();
    }catch{mute()}
  }
  function finish(){
    cancelAnimationFrame(frame);clearTimeout(limit);mute();
    root.remove('opening','landing');
    if(dialog.open)dialog.close();
    cover(false);
    layers=[];sparks=[];stars=[];canvas.width=canvas.height=1;
  }
  function play(){
    if(!ctx||!dialog.showModal){finish();return}
    try{
      landed=false;root.remove('landed');cover(true);
      dialog.style.opacity='1';
      dialog.showModal();
      limit=setTimeout(finish,5500);
      prepare();started=performance.now();
      draw(started);
      try{sessionStorage.setItem('reddy:flight:1','seen')}catch{}
    }catch{finish()}
  }
  if(!ctx||!dialog.showModal){replay.hidden=true;finish();return}
  sound.onclick=()=>enabled?mute():listen();
  replay.onclick=()=>{play();if(dialog.open)listen()};
  dialog.querySelector('#skip').onclick=finish;
  dialog.oncancel=e=>{e.preventDefault();finish()};
  dialog.addEventListener('wheel',e=>{if(Math.abs(e.deltaY)>6)finish()},{passive:true});
  dialog.addEventListener('touchmove',finish,{passive:true});
  addEventListener('resize',()=>{if(dialog.open)prepare()});
  addEventListener('pagehide',finish);
  document.addEventListener('visibilitychange',()=>{if(document.hidden&&dialog.open)finish()});
  reduce.addEventListener('change',()=>{if(reduce.matches&&dialog.open)finish()});
  if(root.contains('opening')&&scrollY<4)play();else finish();
})();
