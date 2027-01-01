// Run at the repository root with Node, Inkscape 1.x and ImageMagick 6.
// Regenerate the checked-in binary icons from a single, editable vector.
import {execFileSync} from 'node:child_process';
import {mkdtempSync,readFileSync,writeFileSync,rmSync,mkdirSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
const tmp=mkdtempSync(join(tmpdir(),'reddy-icons-'));
const source='design/branding/orbit.svg';
const vector=readFileSync(source,'utf8');
const mark=vector.replace(/<rect[^>]+\/>/,'');
const paths=[...mark.matchAll(/<path .*?d="([^"]+)"/g)].map(m=>m[1]);
if(paths.length!==3)throw Error('Expected three orbit paths');
const png=(svg,w,name)=>execFileSync('inkscape',[svg,'-w',String(w),'-o',name],{stdio:'ignore'});
const four=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n);return b};
const chunk=(type,data)=>Buffer.concat([Buffer.from(type),four(8+data.length),data]);
try{
  mkdirSync('design/icons',{recursive:true});
  writeFileSync('docs/mark.svg',mark);
  const monochrome=mark.replace(/<defs>[\s\S]+<\/defs>/,'').replace(/url\(#[^)]*\)/g,'#ffffff');
  writeFileSync('design/branding/reverse.svg',monochrome);
  writeFileSync('design/branding/16px.svg',vector);
  const icon=join(tmp,'icon.png');
  png(source,1024,icon);
  execFileSync('convert',[icon,'-define','icon:auto-resize=256,128,64,48,32,24,16','design/icons/Reddy.ico']);
  const chunks=[];
  for(const [type,edge] of Object.entries({icp4:16,icp5:32,icp6:64,ic07:128,ic08:256,ic09:512,ic10:1024,ic11:32,ic12:64,ic13:256,ic14:512})){
    const side=Math.round(edge*.8125);
    const bytes=execFileSync('convert',[icon,'-resize',String(side),'-gravity','center','-background','none','-extent',edge+'x'+edge,'-strip','png32:-']);
    chunks.push(chunk(type,bytes));
  }
  writeFileSync('design/icons/Reddy.icns',chunk('icns',Buffer.concat(chunks)));
  const res='android/res/';
  mkdirSync(res+'drawable-nodpi',{recursive:true});
  const foreground=join(tmp,'foreground.svg');
  writeFileSync(foreground,mark.replace('viewBox="0 0 128 128"','viewBox="-34 -34 196 196"'));
  png(foreground,432,res+'drawable-nodpi/orbit_foreground.png');
  png(source,240,res+'drawable-nodpi/orbit_tile.png');
  const shape=(pad)=>`<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="${128+2*pad}" android:viewportHeight="${128+2*pad}">
    <group android:translateX="${pad}" android:translateY="${pad}">
${paths.map(d=>'        <path android:fillColor="#ffffff" android:pathData="'+d+'"/>').join('\n')}
    </group>
</vector>\n`;
  writeFileSync(res+'drawable/orbit_mono.xml',shape(34));
  writeFileSync(res+'drawable/orbit_glyph.xml',shape(0));
}finally{rmSync(tmp,{recursive:true,force:true})}
