// Regenerate web, prototype and Android vectors with Node, from the repository root.
import {readFileSync,writeFileSync} from 'node:fs';
const vector=readFileSync('design/branding/kingfisher.svg','utf8');
const mark=vector.replace(/<rect[^>]+\/>/,'');
const paths=[...mark.matchAll(/<path fill="([^"]+)" d="([^"]+)"/g)].map(([,fill,d])=>({fill,d}));
if(paths.length!==7) throw Error('Check the Kingfisher curves');
writeFileSync('docs/mark.svg',mark);
const mono=mark.replace(/<defs>[\s\S]+<\/defs>/,'').replace(/fill="[^"]+"/g,'fill="#ffffff"');
writeFileSync('design/branding/reverse.svg',mono);
writeFileSync('design/branding/mono.svg',mono.replaceAll('#ffffff','#11182c'));
writeFileSync('design/branding/16px.svg',vector);

const swatches = new Map([...vector.matchAll(/<linearGradient id="(.*?)"[^>]*>(.*?)<\/linearGradient>/g)]
  .map(([,id,body])=>[id,[...body.matchAll(/offset="([\d.]+)" stop-color="(#[\da-f]{6})"/g)]
    .map(([,offset,color])=>'                <item android:offset="'+offset+'" android:color="'+color+'"/>').join('\n')]));
const angles={ice:[64,1,64,127],crest:[35,24,95,38],chest:[51,63,94,39],tail:[62,68,103,110],mantle:[16,89,87,46],bill:[93,35,111,39]};
function paint({fill,d}){
  if(fill[0]==='#')return '        <path android:fillColor="'+fill+'" android:pathData="'+d+'"/>';
  const id=fill.slice(5,-1),[x,y,u,v]=angles[id];
  return `        <path android:pathData="${d}">
            <aapt:attr name="android:fillColor">
              <gradient android:startX="${x}" android:startY="${y}" android:endX="${u}" android:endY="${v}">
${swatches.get(id)}
              </gradient>
            </aapt:attr>
        </path>`;
}
function exportIcon(name,pad,items){
  const w=128+2*pad;
  writeFileSync('android/res/drawable/'+name+'.xml',`<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="${w}" android:viewportHeight="${w}">
    <group android:translateX="${pad}" android:translateY="${pad}">
${items.map(paint).join('\n')}
    </group>
</vector>\n`);
}
const glyph=paths.slice(0,5).map(({d})=>({fill:'#ffffff',d}));
exportIcon('orbit_mono',34,glyph);
exportIcon('orbit_glyph',0,glyph);
exportIcon('kingfisher_foreground',34,paths);
exportIcon('kingfisher_tile',0,[{fill:'url(#ice)',d:'M30 1H98Q127 1 127 30V98Q127 127 98 127H30Q1 127 1 98V30Q1 1 30 1Z'},...paths]);
