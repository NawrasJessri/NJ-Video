// Erzeugt das Erklärvideo als MP4 (720x1280, 25 fps) aus video.html.
// Aufruf:  node tools/promo-video/render.js [ausgabe.mp4] [--preview] [--audio=musik.wav] [--lang=de]
// Ohne --audio: interaktiver Ton (Standard --music=score: echte Instrumente via score.py; --music=synth: sound.py-Synthese) aus motion.js-Ereignissen (sound.py: lebendige Musik + Klänge für jede Bewegung).
// Benötigt: Playwright (Chromium) und ffmpeg. Die Versionsnummer wird aus buildSrc gelesen.
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');

const root = path.resolve(__dirname, '../..');
const versionKt = fs.readFileSync(path.join(root, 'buildSrc/src/main/kotlin/Version.kt'), 'utf8');
const m = versionKt.match(/Version\.Stable\(versionMajor = (\d+), versionMinor = (\d+), versionPatch = (\d+)\)/);
const version = m ? `${m[1]}.${m[2]}.${m[3]}` : '';
const args = process.argv.slice(2);
const preview = args.includes('--preview');
const opt = (k, d) => (args.find((a) => a.startsWith(`--${k}=`)) || `=${d}`).split('=').slice(1).join('=');
const htmlFile = opt('html', 'video.html');
const scale = parseFloat(opt('scale', '1.5'));
const audio = opt('audio', '');
const lang = opt('lang', ''); // z. B. --lang=de für die deutsche Fassung
const vw = parseInt(opt('w', '720'), 10);
const vh = parseInt(opt('h', '1280'), 10);
const fps = parseInt(opt('fps', '25'), 10);
const out = path.resolve(args.find((a) => !a.startsWith('--')) || `NJ-Video-${version}-Erklaervideo.mp4`);

(async () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'njvid-'));
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: vw, height: vh }, deviceScaleFactor: scale });
  await page.goto('file://' + path.join(__dirname, htmlFile) + '?v=' + version + (lang ? '&lang=' + lang : '') + (opt('q', '') ? '&' + opt('q', '') : ''));
  await page.evaluate(() => document.fonts.ready);
  const total = Math.min(await page.evaluate(() => window.TOTAL_MS), parseInt(opt('until', '99999999'), 10));
  const sfx = await page.evaluate(() => window.SFX || { events: [], cuts: [] });
  if (preview) {
    const times = opt('times', '3000,8500,12500,19000,23000,30500,36000,46500,55000').split(',').map(Number);
    for (const t of times) {
      await page.evaluate((t) => seek(t), t);
      await page.screenshot({ path: out.replace(/\.mp4$/, '') + `_${t}.jpg`, type: 'jpeg', quality: 80 });
    }
  } else {
    for (let i = 0; (i * 1000) / fps <= total; i++) {
      await page.evaluate((t) => seek(t), (i * 1000) / fps);
      await page.screenshot({ path: path.join(dir, `f_${String(i).padStart(5, '0')}.jpg`), type: 'jpeg', quality: 96 });
    }
  }
  await browser.close();
  if (!preview) {
    let audioPath = audio ? path.resolve(audio) : '';
    if (!audioPath) {
      // Interaktiver Ton: Musik + Klänge passend zu Tippen, Wischen, Pop und Szenenwechseln
      const ev = path.join(dir, 'sfx.json');
      fs.writeFileSync(ev, JSON.stringify(sfx));
      audioPath = path.join(dir, 'sound.wav');
      const extra = [];
      if (opt('music', 'score') === 'score') {
        // edle Filmmusik mit echten Instrumenten (score.py) – Rückfall auf die Synthese, falls FluidSynth fehlt
        const bed = path.join(dir, 'score.wav');
        try {
          execFileSync('python3', [path.join(__dirname, 'score.py'), ev, bed, String(total / 1000)], { stdio: 'inherit' });
          extra.push('--music=' + bed);
        } catch (e) { console.log('score.py nicht möglich – eingebaute Synthese'); }
      }
      execFileSync('python3', [path.join(__dirname, 'sound.py'), ev, audioPath, String(total / 1000), ...extra], { stdio: 'inherit' });
    }
    const audioIn = ['-i', audioPath];
    execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-framerate', String(fps), '-i', path.join(dir, 'f_%05d.jpg'),
      ...audioIn, '-shortest', '-c:v', 'libx264', '-pix_fmt', 'yuv420p',
      '-crf', '17', '-preset', 'slow', '-movflags', '+faststart', '-c:a', 'aac', '-b:a', '192k', out]);
    console.log('Video:', out, 'Version', version);
  }
  fs.rmSync(dir, { recursive: true, force: true });
})();
