// Desktop packaging rasterizes the same audited SVG as the native new-tab page.
// CI already installs sharp for the 4K wallpapers in .theme-build.
const fs = require('node:fs');
const path = require('node:path');
const sharp = require(require.resolve('sharp', {paths:[path.resolve('.theme-build'),process.cwd()]}));
const svg = fs.readFileSync('design/branding/kingfisher.svg');
const png = async (edge,mac=false)=>{
  const margin = mac ? Math.round(edge*0.09375) : 0;
  return sharp(svg).resize(edge-2*margin).extend({top:margin,left:margin,bottom:margin,right:margin,background:'#00000000'}).png().toBuffer();
};
function block(type,bytes) {
  const header=Buffer.alloc(8);
  header.write(type,0,'ascii');
  header.writeUInt32BE(bytes.length+8,4);
  return Buffer.concat([header,bytes]);
}
async function generate() {
  fs.mkdirSync('build/icons',{recursive:true});
  const mac=[];
  for(const [type,size] of Object.entries({icp4:16,icp5:32,icp6:64,ic07:128,ic08:256,ic09:512,ic10:1024,ic11:32,ic12:64,ic13:256,ic14:512})){
    mac.push(block(type,await png(size,true)));
  }
  fs.writeFileSync('build/icons/Reddy.icns',block('icns',Buffer.concat(mac)));
  const sizes=[16,24,32,48,64,128,256];
  const directory=Buffer.alloc(6+sizes.length*16);
  directory.writeUInt16LE(1,2);
  directory.writeUInt16LE(sizes.length,4);
  const win=[directory];
  let offset=directory.length;
  for(const [i,size] of sizes.entries()){
    const frame=await png(size);
    const pos=6+16*i;
    directory[pos]=directory[pos+1]=size%256;
    directory.writeUInt16LE(1,pos+4);
    directory.writeUInt16LE(32,pos+6);
    directory.writeUInt32LE(frame.length,pos+8);
    directory.writeUInt32LE(offset,pos+12);
    offset+=frame.length;
    win.push(frame);
  }
  fs.writeFileSync('build/icons/Reddy.ico',Buffer.concat(win));
}
generate().catch(e=>{console.error(e);process.exitCode=1});
