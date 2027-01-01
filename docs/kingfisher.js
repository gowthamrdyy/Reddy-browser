// The five curved surfaces follow the two edges of each Kingfisher feather.
// Roll the cross-sections round their spines to give each edge a specular bevel.
(() => {
  const canvas=document.querySelector('#bird');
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

    float part=coord.y;
    vec3 night=vec3(.006,.047,.39);
    vec3 ocean=vec3(.01,.24,.96);
    vec3 day=vec3(.01,.67,1.);
    vec3 spray=vec3(.01,.96,.86);
    vec3 base=mix(mix(night,ocean,smoothstep(.06,.55,k)),day,smoothstep(.52,1.,k));
    if(part>.5)base=mix(vec3(.14,.055,.62),vec3(.046,.26,1.),k);
    if(part>1.5)base=mix(vec3(.04,.28,.95),vec3(0.,.76,1.),k);
    if(part>2.5)base=mix(spray,vec3(.01,.71,.99),k*k);
    if(part>3.5)base=mix(vec3(.05,.18,.6),night,k);
    vec3 key=normalize(vec3(-.34,.66,1.));
    float lambert=max(0.,dot(N,key));
    vec3 col=base*(.58+.54*lambert)+day*.08*lambert;
    col+=vec3(.34,.9,1.)*softbox(r,vec3(-.28,.71,.8),.85)*.84;
    col+=vec3(.34,.75,1.)*softbox(r,vec3(.12,-.6,.61),.94)*.54;
    col+=vec3(.96,.74,.46)*softbox(r,vec3(.5,-.8,-.12),.78)*.92;
    col+=vec3(.63,.85,1.)*softbox(r,vec3(-.72,.4,-.3),.80)*.98;
    float sheen=1.-smoothstep(.01,.19,abs(r.x+.21*r.y-.32*sin(time*.68)));
    col+=vec3(.37,.67,.94)*sheen*.26;
    col+=vec3(.42,.85,1.)*rim*.91;
    if(part>4.5)col=vec3(.012,.065,.18)+vec3(.15,.31,.45)*rim;
    if(part>5.5)col=vec3(.94,1.,1.);
    gl_FragColor=vec4(col,1.);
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

  function feather(id,z,width,a,b){
    loft(84,32,(u,v)=>{
      const left=bez(a,u),right=bez(b,u),t=v*TAU;
      const f=.5+.5*Math.cos(t);
      const x=left[0]*(1-f)+right[0]*f, y=left[1]*(1-f)+right[1]*f;
      const breadth=Math.hypot(right[0]-left[0],right[1]-left[1]);
      const depth=Math.sin(t)*width*Math.sin(Math.min(1,breadth/18)*Math.PI*.5);
      return [(x-64)/55,(64-y)/55,z+depth+.04*(u-.5),u];
    },id);
  }
  // Back to front. Keep the counter of the R open at the resting angle.
  feather(1,-.074,.108,[41.3,76.8,69,49,84,107,111,107.6],[41.3,76.8,62,82,68,121,111,107.6]);
  feather(2,-.01,.125,[41.6,76.3,53,58,70,71,97,33],[41.6,76.3,81,69,89,79,98,34]);
  feather(3,-.04,.099,[26.72,20.91,54,32,66,-3,97,35],[26.72,20.91,40,40,77,34,97,35]);
  feather(0,.047,.145,[15.09,108.97,26,85,7,-7,97,35],[15.09,108.97,52,98,31,40,95,39]);
  feather(4,.064,.055,[92,34,99,32,107,36,113,37.5],[92,34,94,51,95,37,113,37.5]);
  function eye(x,y,z,r,id){
    loft(18,20,(u,v)=>{
      const t=u*Math.PI,w=r*Math.sin(t);
      return [(x-64+w*Math.cos(v*TAU))/55,(64-y+r*Math.cos(t))/55,z+.012*w*Math.sin(v*TAU),u];
    },id);
  }
  eye(85,33,.196,3.2,5);
  eye(85.9,33.9,.232,.9,6);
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
  const rotation=uniform('rotation'),time=uniform('time');
  let yaw=0,pitch=0,aim=0,tilt=0,roll=0,start=0,down=false,travel=0,previous=0;
  let visible=true,covered=document.documentElement.classList.contains("opening"),raf=0,clock=0,last=0,progress=0;
  function draw(now){
    raf=0;
    if(!visible||document.hidden)return;
    const dt=Math.max(0,Math.min(50,now-last));
    last=now;
    if(!still()&&!covered)clock+=dt*.001;
    const easing=still()?1:1-Math.exp(-dt*.011);
    yaw+=(aim-yaw)*easing;
    pitch+=(tilt-pitch)*easing;
    const y=yaw+.12*Math.sin(clock*.9)+progress*.75;
    const x=pitch-.095*Math.cos(clock*.7)-progress*.48;
    const z=roll+.04*Math.sin(clock*.47);
    const cy=Math.cos(y),sy=Math.sin(y),cx=Math.cos(x),sx=Math.sin(x),cz=Math.cos(z),sz=Math.sin(z);
    gl.uniformMatrix3fv(rotation,false,[
      cy*cz+sy*sx*sz,cx*sz,-sy*cz+cy*sx*sz,
      -cy*sz+sy*sx*cz,cx*cz,sy*sz+cy*sx*cz,
      sy*cx,-sx,cy*cx]);
    gl.uniform1f(time,clock);

    gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
    gl.drawElements(gl.TRIANGLES,indices.length,gl.UNSIGNED_SHORT,0);
    if(!still()&&!covered)request();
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
  function release(){
    down=false;
    // Continue to the nearest front face, even after a long swipe.
    const full=Math.round(yaw/TAU)*TAU;
    yaw-=full;aim=tilt=0;request();
  }
  canvas.onlostpointercapture=release;
  canvas.onpointerleave=()=>{if(!down)release()};
  canvas.onclick=()=>{if(Math.abs(travel)<5&&!still()){yaw-=TAU;aim=0;request()}};
  canvas.onkeydown=e=>{
    if(['ArrowLeft','ArrowRight','Home','Enter',' '].includes(e.key)){
      e.preventDefault();
      if(e.key==='Home')aim=tilt=0;
      else if(e.key==='Enter'||e.key===' '){travel=0;canvas.click()}
      else aim+=e.key==='ArrowLeft'?-.45:.45;
      request();
    }
  };
  window.addEventListener('coverchange',e=>{covered=e.detail;last=0;request()});
  window.addEventListener('flightprogress',e=>{progress=e.detail;request()});
  area.classList.add('ready');
  resize();
})();
