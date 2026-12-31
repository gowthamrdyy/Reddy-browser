// Pre-render the app's wallpaper textures once during packaging. Source files
// and thumbnails are read-only. The browser only needs a normal WebP decoder.
const fs = require('node:fs/promises');
const path = require('node:path');
const sharp = require('sharp');
sharp.cache(false);
sharp.concurrency(2);

async function render(name, target) {
  const file = path.join('themes', name);
  const {width, height} = await sharp(file).metadata();
  if (['zenith.webp','zephyr.webp','zinnia.webp'].includes(name)) {
    if(width!==3840 || height!==2160)throw Error('Invalid original 4K theme '+name);
    return fs.copyFile(file,path.join(target,name));
  }
  const scale = Math.max(3840 / width, 2160 / height);
  const w = Math.ceil(width*scale), h = Math.ceil(height*scale);
  if (w*h > 12000000) throw Error('Unexpected aspect ratio: ' + name);
  // Restore midtone contrast in the luminance channel before interpolation.
  // Cap both light and dark halos at strong edges (text, branches, skylines).
  const source = await sharp(file)
    .sharpen({sigma:1.1, m1:0.25, m2:0.85, x1:3, y2:8, y3:10})
    .png().toBuffer();
  const dest = path.join(target, name);
  await sharp(source).resize(w,h,{fit:'fill',kernel:'lanczos3'})
    .sharpen({sigma:scale>3 ? 1.35 : 0.85, m1:0.12, m2:0.65, x1:2, y2:6, y3:7})
    .webp({quality:94,smartSubsample:true,effort:4}).toFile(dest);
  const result = await sharp(dest).metadata();
  if (result.width!==w || result.height!==h) throw Error('Texture verification failed: '+name);
  console.log(name, width+'x'+height, '→', w+'x'+h);
}
async function main() {
  const names = (await fs.readdir('themes')).filter(n=>/^[a-z0-9_]+\.webp$/.test(n));
  if(names.length!==22) throw Error('Expected all 22 theme sources');
  const target = 'build/uhd';
  await fs.mkdir(target,{recursive:true});
  for(const name of names) await render(name,target);
}
main().catch(error=>{console.error(error);process.exitCode=1;});
