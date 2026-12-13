// Store-Bilder für Uptodown/APKPure/IzzyOnDroid (fastlane): 8 Bildschirmfotos je Sprache (1080×1920)
// mit Überschrift im Signature-Design, Banner 1024×500 und Symbol 512×512.
// Aufruf: node tools/stores/store_shots.js   → fastlane/metadata/android/<lang>/images/…
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const shots = path.join(root, 'tools/promo-video/shots');
const nj = path.join(root, 'app/build/nj-shots');
const os = require('os');
const tmp = path.join(os.tmpdir(), 'nj_store.html');
const show = async (p, html) => { fs.writeFileSync(tmp, html); await p.goto('file://' + tmp); };
const font = 'file://' + path.join(root, 'app/src/main/res/font/cairo.ttf');

const L = {
  'ar-SA': { dir: 'rtl', folder: 'full', home: path.join(shots, 'full/home.jpg'), tools: path.join(shots, 'full/tools.jpg'),
    name: 'نورس جسري', pre: 'فكرة وتطوير', slogan: 'نزّل أي فيديو بضغطة زر واحدة', free: 'مجاني · بلا إعلانات · بلا تتبّع · بلا حساب',
    s: [
      ['نزّل أي فيديو بضغطة زر واحدة', 'الصق الرابط… والباقي علينا'],
      ['فيديو أو صوت MP3', 'بالجودة التي تريدها'],
      ['حالات واتساب وقصص فيسبوك وإنستغرام', 'احفظها كاملة بضغطة زر'],
      ['كل تنزيلاتك في مكان واحد', 'أوقف وأكمل وأعد الفاشلة بضغطة زر'],
      ['مشغّل موسيقى مع الكلمات', 'كاريوكي ووضع القيادة ومؤقّت النوم'],
      ['ابحث بالاسم ونزّل', 'بلا رابط أصلاً'],
      ['أدواتك الذكية', 'استوديو · نغمات · خزنة · تنظيف'],
      ['مجاني بالكامل', 'بلا إعلانات · بلا تتبّع · بلا حساب'],
    ] },
  'de-DE': { dir: 'ltr', folder: 'full_de', home: path.join(nj, 'de_home45_light.png'), tools: path.join(nj, 'de_tools45_light.png'),
    name: 'Nawras Jessri', pre: 'Idee & Entwicklung', slogan: 'Jedes Video mit einem Klick laden', free: 'Kostenlos · ohne Werbung · ohne Tracking · ohne Konto',
    s: [
      ['Jedes Video mit einem Klick laden', 'Link einfügen – fertig'],
      ['Video oder MP3', 'In der Qualität, die du willst'],
      ['WhatsApp-Status, Facebook- & Instagram-Storys', 'Vollständig speichern mit einem Klick'],
      ['Alle Downloads an einem Ort', 'Pausieren, fortsetzen, Fehlgeschlagene neu starten'],
      ['Musik-Player mit Liedtext', 'Karaoke, Fahrmodus und Schlaf-Timer'],
      ['Nach Namen suchen & laden', 'Ganz ohne Link'],
      ['Deine smarten Werkzeuge', 'Studio · Klingeltöne · Tresor · Aufräumen'],
      ['Komplett kostenlos', 'Ohne Werbung · ohne Tracking · ohne Konto'],
    ] },
  'en-US': { dir: 'ltr', folder: 'full_en', home: path.join(nj, 'en_home45_light.png'), tools: path.join(nj, 'en_tools45_light.png'),
    name: 'Nawras Jessri', pre: 'Idea & development', slogan: 'Download any video with one click', free: 'Free · no ads · no tracking · no account',
    s: [
      ['Download any video with one click', 'Paste the link – done'],
      ['Video or MP3', 'In the quality you want'],
      ['WhatsApp status, Facebook & Instagram stories', 'Save them complete with one click'],
      ['All your downloads in one place', 'Pause, resume and retry failed ones'],
      ['Music player with lyrics', 'Karaoke, driving mode and sleep timer'],
      ['Search by name & download', 'No link needed'],
      ['Your smart tools', 'Studio · ringtones · vault · cleanup'],
      ['Completely free', 'No ads · no tracking · no account'],
    ] },
};
const IMGS = (c) => [c.home, c.home, 'fb', 'downloads', 'player', 'search', c.tools, 'settings']
  .map((n) => (n.includes('/') ? n : path.join(shots, c.folder, n + '.jpg')));

// Bild 2: dieselbe Startseite, ab der Download-Karte (Rand in % der Breite)
const OFF = [0, 92, 0, 0, 0, 0, 0, 0];

const css = (dir) => `@font-face{font-family:Cairo;src:url(${font});font-weight:100 900}
*{margin:0;box-sizing:border-box}html,body{width:1080px;height:1920px;overflow:hidden;font-family:Cairo,sans-serif;direction:${dir}}
body{background:radial-gradient(ellipse at 50% 18%,#1d3a66 0%,#0b1526 62%);color:#fff;position:relative}
.glow{position:absolute;width:900px;height:900px;border-radius:50%;left:90px;top:-380px;background:radial-gradient(circle,rgba(242,198,109,.30),transparent 65%)}
.grid{position:absolute;inset:0;background-image:linear-gradient(rgba(255,255,255,.035) 1px,transparent 1px),linear-gradient(90deg,rgba(255,255,255,.035) 1px,transparent 1px);background-size:54px 54px}
.cap{position:absolute;left:70px;right:70px;top:120px;text-align:center}
h1{font-size:74px;line-height:1.22;font-weight:900;background:linear-gradient(180deg,#fff,#f6dfa8);-webkit-background-clip:text;color:transparent}
p{font-size:40px;font-weight:600;color:#c9d6ea;margin-top:18px}
.line{width:150px;height:6px;border-radius:6px;margin:30px auto 0;background:linear-gradient(90deg,#F2C66D,#48d6c5)}
.phone{position:absolute;left:170px;top:610px;width:740px;height:1560px;border-radius:84px;padding:22px;background:linear-gradient(160deg,#2a3a55,#0e1626);box-shadow:0 0 0 3px rgba(242,198,109,.55),0 60px 140px rgba(0,0,0,.65)}
.scr{width:100%;height:100%;border-radius:64px;overflow:hidden;background:#000}
.scr img{width:100%;display:block}`;

(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1080, height: 1920 } });
  for (const [lang, c] of Object.entries(L)) {
    const dir = path.join(root, 'fastlane/metadata/android', lang, 'images');
    fs.mkdirSync(path.join(dir, 'phoneScreenshots'), { recursive: true });
    const imgs = IMGS(c);
    for (let i = 0; i < 8; i++) {
      const [t, s] = c.s[i];
      await show(p, `<html><head><style>${css(c.dir)}</style></head><body><div class="glow"></div><div class="grid"></div>
        <div class="cap"><h1>${t}</h1><div class="line"></div><p>${s}</p></div>
        <div class="phone"><div class="scr"><img style="margin-top:-${OFF[i]}%" src="file://${imgs[i]}"></div></div></body></html>`);
      await p.evaluate(() => Promise.all([document.fonts.ready, ...[...document.images].map((im) => im.decode().catch(() => {}))]));
      await p.screenshot({ path: path.join(dir, 'phoneScreenshots', `${i + 1}.jpg`), type: 'jpeg', quality: 90 });
    }
    // Banner 1024×500
    await p.setViewportSize({ width: 1024, height: 500 });
    const medal = 'file://' + path.join(root, 'docs/assets/medal.webp');
    await show(p, `<html><head><style>@font-face{font-family:Cairo;src:url(${font});font-weight:100 900}
      *{margin:0}body{width:1024px;height:500px;overflow:hidden;font-family:Cairo,sans-serif;direction:${c.dir};color:#fff;
      background:radial-gradient(ellipse at ${c.dir === 'rtl' ? '20%' : '80%'} 50%,#1d3a66,#0b1526 70%);display:flex;align-items:center;justify-content:center;gap:44px;padding:0 50px}
      img{width:300px;height:300px;flex:0 0 300px;border-radius:50%;box-shadow:0 0 0 6px rgba(242,198,109,.35),0 30px 80px rgba(0,0,0,.6)}
      .logo{font-size:92px;font-weight:900;line-height:1;direction:ltr;background:linear-gradient(90deg,#F2C66D,#fff 60%,#48d6c5);-webkit-background-clip:text;color:transparent}
      .sl{font-size:36px;font-weight:800;margin-top:14px;line-height:1.3}.fr{font-size:20px;color:#c9d6ea;font-weight:600;margin-top:12px}
      .by{font-size:22px;color:#f3dca6;margin-top:22px;font-weight:700}</style></head><body><img src="${medal}"><div>
      <div class="logo">NJ Video</div><div class="sl">${c.slogan}</div><div class="fr">${c.free}</div><div class="by">${c.pre} · ${c.name}</div></div></body></html>`);
    await p.evaluate(() => Promise.all([document.fonts.ready, ...[...document.images].map((im) => im.decode().catch(() => {}))]));
    await p.screenshot({ path: path.join(dir, 'featureGraphic.jpg'), type: 'jpeg', quality: 92 });
    await p.setViewportSize({ width: 1080, height: 1920 });
    console.log(lang, 'ok');
  }
  await b.close();
})();
