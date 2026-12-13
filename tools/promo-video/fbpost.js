// Facebook-Beitrag „التطبيق جاهز“ als PNG (1080×1350 × Faktor). Aufruf: node fbpost.js ausgabe.png [faktor]
const { chromium } = require('playwright');
const path = require('path');
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1080, height: 1350 }, deviceScaleFactor: parseFloat(process.argv[3] || '2') });
  await p.goto('file://' + path.join(__dirname, 'fbpost.html'));
  await p.evaluate(() => document.fonts.ready);
  await p.waitForTimeout(500);
  await p.screenshot({ path: path.resolve(process.argv[2] || 'NJ-Video-Facebook-Post.png') });
  await b.close();
})();
