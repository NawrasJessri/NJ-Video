// Rendert poster.html (4:5) oder poster_square.html (1:1) als PNG.
// Aufruf: node tools/promo-video/poster.js ausgabe.png [faktor] [datei.html] [sq]
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const m = fs.readFileSync(path.join(root, 'buildSrc/src/main/kotlin/Version.kt'), 'utf8')
  .match(/versionMajor = (\d+), versionMinor = (\d+), versionPatch = (\d+)/);
const version = m ? `${m[1]}.${m[2]}.${m[3]}` : '';
const out = path.resolve(process.argv[2] || 'NJ-Video-Plakat.png');
const scale = parseFloat(process.argv[3] || '4');
const html = process.argv[4] || 'poster.html';
const sq = html.includes('square') || process.argv[5] === 'sq';
const h = sq ? 960 : 1200;
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 960, height: h }, deviceScaleFactor: scale });
  await p.goto('file://' + path.join(__dirname, html) + '?v=' + version + (sq ? '&sq=1' : ''));
  await p.evaluate(() => document.fonts.ready);
  await p.screenshot({ path: out });
  await b.close();
  console.log('Plakat:', out);
})();
