/** 把 build/icon.png 转成多尺寸 build/icon.ico，供 electron-builder 使用。 */
const fs = require('fs');
const path = require('path');
const pngToIcoMod = require('png-to-ico');
const pngToIco = pngToIcoMod.default || pngToIcoMod;

const src = path.join(__dirname, '..', 'build', 'icon.png');
const out = path.join(__dirname, '..', 'build', 'icon.ico');

pngToIco(src)
  .then((ico) => {
    fs.writeFileSync(out, ico);
    console.log('ico written:', out, ico.length, 'bytes');
  })
  .catch((e) => {
    console.error('ico failed:', e.message);
    process.exit(1);
  });
