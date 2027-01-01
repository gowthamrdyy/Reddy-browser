// The logo is built from four lofts along the brand's Bézier curves plus a small sun.
// No model download, tracking or animation framework is required.
(() => {
  const canvas=document.querySelector('#orbit');
  const area=canvas.parentElement;
  const reduced=window.matchMedia('(prefers-reduced-motion: reduce)');
  const root=document.documentElement.classList;
  const still=()=>root.contains('still')||(reduced.matches&&!root.contains('motion-enabled'));
  const gl=canvas.getContext('webgl',{alpha:true,antialias:true,powerPreference:'low-power'});
  if(!gl||!window.IntersectionObserver||!window.ResizeObserver)return;
  function shader(type,source){
    const s=gl.createShader(type);
    gl.shaderSource(s,source);
    gl.compileShader(s);
    if(!gl.getShaderParameter(s,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(s));
    return s;
  }
  const program=gl.createProgram();
  const vertex=`
  attribute vec3 position, normal;
  attribute vec2 uv;
  uniform mat3 rotation;
  varying vec3 n, pos;
  varying vec2 coord;
  void main(){
    coord=uv;
    n=rotation*normal;
    pos=rotation*position;
    float d=1.0-0.19*pos.z;
    gl_Position=vec4(pos.xy*0.95,-pos.z*.55,d);
  }`;
  const fragment=`
  precision mediump float;
  varying vec3 n, pos;
  varying vec2 coord;
  uniform float time;
  uniform float variant;
  float softbox(vec3 v,vec3 axis,float width){
    float f=dot(v,normalize(axis));
    return smoothstep(width,1.,f);
  }
  void main(){
    vec3 N=normalize(n);
    vec3 V=normalize(vec3(0.,0.,5.)-pos);
    if(dot(V,N)<0.)N=-N;
    vec3 r=reflect(-V,N);
    float angle=max(dot(V,N),0.);
    float rim=pow(1.-angle,3.);
    float k=clamp(coord.x,0.,1.);
    vec3 plum=vec3(.35,.12,.96);
    vec3 blue=vec3(.12,.31,.98);
    vec3 ice=vec3(.57,.85,1.);
    vec3 peach=vec3(1.,.35,.18);
    vec3 gold=vec3(1.,.84,.49);
    vec3 base=mix(mix(vec3(.96,.94,1.),ice,smoothstep(.0,.3,k)),blue,smoothstep(.19,.54,k));
    base=mix(base,mix(ice,vec3(1.,.93,.91),smoothstep(.71,1.,k)),smoothstep(.5,.87,k));
    if(coord.y>.5){
      base=mix(mix(plum,vec3(.91,.26,.65),smoothstep(.05,.43,k)),gold,smoothstep(.34,.53,k));
      base=mix(base,mix(peach,plum,smoothstep(.65,.95,k)),smoothstep(.53,.78,k));
    }
    if(coord.y>1.5){
      base=mix(peach,vec3(1.,.93,.65),smoothstep(-.05,.48,pos.y));
      base+=vec3(.12,.04,.01);
    }
    vec3 key=normalize(vec3(-.45,.8,.9));
    float lambert=.38+.58*max(0.,dot(N,key));
    float stripe=smoothstep(.29,.75,sin(6.*r.x+1.2*r.y+time*.5))*.18;
    vec3 color=base*(lambert+.08+stripe);
    color+=vec3(.16,.18,.28)*smoothstep(.0,.8,r.y);
    color+=vec3(.94,.79,.66)*softbox(r,vec3(-.36,.85,.43),.92)*.72;
    color+=vec3(.92,.71,.54)*softbox(r,vec3(.3,-.87,.24),.7)*.74;
    color+=vec3(.44,.48,.91)*softbox(r,vec3(.96,.15,.23),.88);
    color+=vec3(1.,.97,.93)*(.72*rim+.14*smoothstep(.995,1.,sin(8.*r.x-3.*r.y+time*.65)));
    color+=vec3(.37,.17,.06)*max(0.,-pos.y);
    color=mix(color,color.bgr,variant*.6);
    gl_FragColor=vec4(color,1.);
  }`;
  try{
    gl.attachShader(program,shader(gl.VERTEX_SHADER,vertex));
    gl.attachShader(program,shader(gl.FRAGMENT_SHADER,fragment));
    gl.linkProgram(program);
    if(!gl.getProgramParameter(program,gl.LINK_STATUS))return;
  }catch{return}
  gl.useProgram(program);
  const TAU=Math.PI*2;
  const vertices=[],indices=[];
  const bez=(p,t)=>{
    const a=1-t;
    return [0,1].map(i=>a*a*a*p[i]+3*t*a*a*p[i+2]+3*t*t*a*p[i+4]+t*t*t*p[i+6]);
  };
  function loft(rows,cols,point,id){
    const first=vertices.length/8;
    for(let i=0;i<=rows;i++)for(let j=0;j<=cols;j++){
      const u=i/rows,v=j/cols;
      const [x,y,z,k]=point(u,v);
      const a=point(u+.0001,v),b=point(u,v+.0001);
      const dx=a[0]-x,dy=a[1]-y,dz=a[2]-z;
      const ex=b[0]-x,ey=b[1]-y,ez=b[2]-z;
      const normal=[dy*ez-dz*ey,dz*ex-dx*ez,dx*ey-dy*ex];
      const length=Math.hypot(...normal)||1;
      vertices.push(x,y,z,...normal.map(n=>n/length),k,id);
      if(i<rows&&j<cols){
        const p=first+i*(cols+1)+j,q=p+cols+1;
        indices.push(p,p+1,q,q,p+1,q+1);
      }
    }
  }
  const sections=[
    [[97,27,52,-1,3,44,16,87],[97,27,70,20,39,39,33,65]],
    [[16,87,49,86,99,50,109,20],[33,65,51,63,97,35,109,20]]
  ];
  for(const id of [0,1])sections.forEach(([outer,inner],section)=>{
    loft(96,40,(u,v)=>{
      const a=bez(outer,u),b=bez(inner,u),t=v*TAU;
      const k=(section+u)*.5, side=id?-1:1;
      const fraction=.5+.5*Math.cos(t);
      const taper=Math.pow(Math.max(0,Math.sin(Math.PI*k)),.6);
      const x=a[0]+fraction*(b[0]-a[0]),y=a[1]+fraction*(b[1]-a[1]);
      const z=-.23+.48*k+.078*Math.sin(t)*taper+.032*Math.cos(t)*taper;
      return [side*(x-64)/58,side*(64-y)/58,z+(id?.125:-.125),k];
    },id);
  });
  loft(60,84,(u,v)=>{
    const t=u*Math.PI,s=Math.sin(t);
    return [.315*s*Math.cos(v*TAU),.216+.315*Math.cos(t),- .285+.25*s*Math.sin(v*TAU),u];
  },2);
  gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(vertices),gl.STATIC_DRAW);
  gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,gl.createBuffer());
  gl.bufferData(gl.ELEMENT_ARRAY_BUFFER,new Uint16Array(indices),gl.STATIC_DRAW);
  for(const [name,n,offset] of [['position',3,0],['normal',3,12],['uv',2,24]]){
    const loc=gl.getAttribLocation(program,name);
    if(loc<0)continue;
    gl.vertexAttribPointer(loc,n,gl.FLOAT,false,32,offset);
    gl.enableVertexAttribArray(loc);
  }
  gl.enable(gl.DEPTH_TEST);
  const uniform=name=>gl.getUniformLocation(program,name);
  const rotation=uniform('rotation'),time=uniform('time'),variant=uniform('variant');
  let yaw=0,pitch=0,aim=0,tilt=0,roll=0,start=0,down=false,travel=0,previous=0;
  let visible=true,raf=0,clock=0,last=0,progress=0;
  function draw(now){
    raf=0;
    if(!visible||document.hidden)return;
    const dt=Math.max(0,Math.min(50,now-last));
    last=now;
    if(!still())clock+=dt*.001;
    const easing=still()?1:1-Math.exp(-dt*.011);
    yaw+=(aim-yaw)*easing;
    pitch+=(tilt-pitch)*easing;
    const y=yaw+.12*Math.sin(clock*.9)+progress*.96;
    const x=pitch-.095*Math.cos(clock*.7)-progress*.48;
    const z=roll+.04*Math.sin(clock*.47);
    const cy=Math.cos(y),sy=Math.sin(y),cx=Math.cos(x),sx=Math.sin(x),cz=Math.cos(z),sz=Math.sin(z);
    gl.uniformMatrix3fv(rotation,false,[
      cy*cz+sy*sx*sz,cx*sz,-sy*cz+cy*sx*sz,
      -cy*sz+sy*sx*cz,cx*cz,sy*sz+cy*sx*cz,
      sy*cx,-sx,cy*cx]);
    gl.uniform1f(time,clock);
    gl.uniform1f(variant,document.body.classList.contains('ice')?1:0);
    gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
    gl.drawElements(gl.TRIANGLES,indices.length,gl.UNSIGNED_SHORT,0);
    if(!still())request();
  }
  function request(){if(!raf&&visible&&!document.hidden)raf=requestAnimationFrame(draw)}
  function resize(){
    const dpr=Math.min(1.7,devicePixelRatio||1);
    canvas.width=canvas.height=Math.min(920,Math.round(canvas.clientWidth*dpr));
    gl.viewport(0,0,canvas.width,canvas.height);request();
  }
  new ResizeObserver(resize).observe(canvas);
  new IntersectionObserver(([entry])=>{visible=entry.isIntersecting;request()}).observe(canvas);
  document.addEventListener('visibilitychange',request);
  window.addEventListener('motionchange',request);
  canvas.addEventListener('webglcontextlost',()=>{visible=false;area.classList.remove('ready')});
  canvas.onpointerdown=e=>{
    down=true;start=aim;previous=e.clientX;travel=0;
    canvas.setPointerCapture(e.pointerId);
  };
  canvas.onpointermove=e=>{
    if(down){travel=e.clientX-previous;aim=start+travel*TAU/canvas.clientWidth;request()}
    else if(e.pointerType==='mouse'&&!still()){
      aim=(e.offsetX/canvas.clientWidth-.5)*.81;
      tilt=(e.offsetY/canvas.clientHeight-.5)*.64;
    }
  };
  function release(){down=false;aim=tilt=0;request()}
  canvas.onlostpointercapture=release;
  canvas.onpointerleave=()=>{if(!down)release()};
  canvas.onclick=()=>{if(Math.abs(travel)<5&&!still()){yaw-=TAU;aim=0;request()}};
  canvas.onkeydown=e=>{
    if(['ArrowLeft','ArrowRight','Home','Enter',' '].includes(e.key)){
      e.preventDefault();
      if(e.key==='Home')aim=tilt=0;
      else if(e.key==='Enter'||e.key===' ')canvas.click();
      else aim+=e.key==='ArrowLeft'?-.45:.45;
      request();
    }
  };
  window.addEventListener('orbitupdate',e=>{progress=e.detail;request()});
  resize();
  area.classList.add('ready');
})();
