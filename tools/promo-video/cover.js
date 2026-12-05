// Rendert cover.html als Titelbild (Thumbnail).
// Aufruf: node tools/promo-video/cover.js ausgabe.png [wide|tall] [ar|de]
//   wide = 1920×1080 (YouTube/Facebook), tall = 1080×1920 (Reels/Shorts/Status)
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const m = fs.readFileSync(path.join(root, 'buildSrc/src/main/kotlin/Version.kt'), 'utf8')
  .match(/versionMajor = (\d+), versionMinor = (\d+), versionPatch = (\d+)/);
const version = m ? `${m[1]}.${m[2]}.${m[3]}` : '';
const out = path.resolve(process.argv[2] || 'NJ-Video-Titelbild.png');
const fmt = process.argv[3] === 'tall' ? 'tall' : 'wide';
const lang = process.argv[4] || 'ar';
(async () => {
  const b = await chromium.launch();
  const vp = fmt === 'tall' ? { width: 720, height: 1280 } : { width: 1280, height: 720 };
  const p = await b.newPage({ viewport: vp, deviceScaleFactor: 1.5 });
  await p.goto('file://' + path.join(__dirname, 'cover.html') + `?v=${version}&fmt=${fmt}&lang=${lang}`);
  await p.evaluate(() => document.fonts.ready);
  await p.waitForTimeout(300);
  await p.screenshot({ path: out });
  await b.close();
  console.log('Titelbild:', out);
})();
