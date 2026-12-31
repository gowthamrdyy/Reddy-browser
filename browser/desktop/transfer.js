// Android ProfileArchive v1. The start page handles only explicit HTTPS shortcuts.
async function portableLinks(password, input) {
  const utf = new TextEncoder(), decode = new TextDecoder("utf-8",{fatal:true});
  const writing = Array.isArray(input);
  const header = utf.encode(writing || decode.decode(input.slice(0,12))==="ReddyLinks01" ? "ReddyLinks01" : "ReddyBackup1");
  if(password.length<12 || (writing ? input.length>6 :
    input.length<56 || input.length>6291456 || !header.every((v,i)=>input[i]===v)))throw Error();
  const salt=writing?crypto.getRandomValues(new Uint8Array(16)):input.slice(12,28);
  const iv=writing?crypto.getRandomValues(new Uint8Array(12)):input.slice(28,40);
  const secret=await crypto.subtle.importKey("raw",utf.encode(password),"PBKDF2",false,["deriveKey"]);
  const key=await crypto.subtle.deriveKey({name:"PBKDF2",hash:"SHA-256",salt,iterations:600000},secret,
    {name:"AES-GCM",length:256},false,["encrypt","decrypt"]);
  const config={name:"AES-GCM",iv,additionalData:header};
  const allowed=s=>{
    try {const u=new URL(s);return s.length<=2048 && u.protocol==="https:" && !u.username && !u.password;}
    catch{return false;}
  };
  if(writing){
    const bytes=[], integer=n=>bytes.push(n>>>24,n>>>16&255,n>>>8&255,n&255);
    const put=s=>{const data=utf.encode(s);integer(data.length);bytes.push(...data);};
    integer(input.length);
    for(const url of input){if(!allowed(url))throw Error();put(url);put("");}
    for(const s of ["","","","DUCK"])put(s);
    bytes.push(1,0);integer(100);integer(0);
    const body=await crypto.subtle.encrypt(config,key,new Uint8Array(bytes));
    return new Uint8Array([...header,...salt,...iv,...new Uint8Array(body)]);
  }
  const data=new DataView(await crypto.subtle.decrypt(config,key,input.subarray(40)));
  let pos=0;
  const integer=()=>{const n=data.getUint32(pos);pos+=4;return n;};
  const get=()=>{const n=integer();const bytes=new Uint8Array(data.buffer,pos,n);pos+=n;return decode.decode(bytes);};
  const count=integer(), result=new Set();
  if(count>5000)throw Error();
  for(let i=0;i<count;i++){const url=get();get();if(allowed(url))result.add(url);}
  for(let i=0;i<4;i++)get();
  if(pos+10!==data.byteLength)throw Error();
  return [...result];
}
