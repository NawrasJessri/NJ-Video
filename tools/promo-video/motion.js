// NJ Motion – moderne Bewegungsebene für alle Erklärvideos (video/widget/status/fbstory.html).
// Wird vor dem Pausieren der Animationen aufgerufen: NJMotion.init().
// - Szenenwechsel mit Licht-Wischer, Zoom und Unschärfe (Kamera-Gefühl)
// - Wort-für-Wort-Typografie mit weichem Unschärfe-Einblenden
// - Wellen beim Antippen, Glanzlicht auf Glasflächen, schwebende Lichtpunkte, Filmkorn und Vignette
// - sanftes Schweben des Handys (3D)
// - window.SFX: Liste der Ereignisse (Zeit + Art) für render.js → passende Klänge und Musik (sound.py)
(function () {
  const css = `
  @keyframes show{0%{opacity:0;transform:scale(.9);filter:blur(16px)}5%{opacity:1;transform:none;filter:none}95%{opacity:1;transform:none;filter:none}100%{opacity:0;transform:scale(1.14);filter:blur(20px)}}
  @keyframes layer{0%{opacity:0;transform:translateX(-6%) scale(1.03);filter:blur(6px)}4%{opacity:1;transform:none;filter:none}96%{opacity:1;filter:none}100%{opacity:0;filter:blur(6px)}}
  @keyframes up{0%{transform:translateY(46px) scale(.96);opacity:0;filter:blur(12px)}60%{filter:blur(0)}100%{transform:none;opacity:1;filter:none}}
  @keyframes pop{0%{transform:scale(.3) rotate(-8deg);opacity:0;filter:blur(8px)}55%{transform:scale(1.08) rotate(1.5deg);opacity:1;filter:none}75%{transform:scale(.97)}100%{transform:scale(1);opacity:1}}
  @keyframes njWord{0%{opacity:0;transform:translateY(.7em) rotate(3deg);filter:blur(10px);clip-path:inset(-30% -10% 100% -10%)}100%{opacity:1;transform:none;filter:none;clip-path:inset(-30% -10% -30% -10%)}}
  @keyframes njRipple{0%{opacity:.9;transform:scale(.4)}100%{opacity:0;transform:scale(2.6)}}
  @keyframes njWipe{0%{transform:translateX(-130%) skewX(-18deg);opacity:0}15%{opacity:1}100%{transform:translateX(130%) skewX(-18deg);opacity:0}}
  @keyframes njFlash{0%{opacity:0}35%{opacity:.55}100%{opacity:0}}
  @keyframes njSheen{0%,62%{transform:translateX(-160%) skewX(-20deg)}100%{transform:translateX(260%) skewX(-20deg)}}
  @keyframes njFloat{0%{transform:perspective(1400px) rotateY(-4deg) rotateX(2deg) translateY(0)}100%{transform:perspective(1400px) rotateY(4deg) rotateX(-1deg) translateY(-10px)}}
  @keyframes njBokeh{0%{transform:translate(0,0)}100%{transform:translate(var(--dx),var(--dy))}}
  @keyframes njTwinkle{0%,100%{opacity:var(--o)}50%{opacity:calc(var(--o)*.25)}}
  @keyframes njGrain{0%{transform:translate(0,0)}25%{transform:translate(-3%,2%)}50%{transform:translate(2%,-3%)}75%{transform:translate(-2%,-1%)}100%{transform:translate(1%,3%)}}
  .njw{display:inline-block;white-space:pre}
  .njripple{position:absolute;width:84px;height:84px;margin:-42px 0 0 -42px;border-radius:50%;border:4px solid #f3cf7a;opacity:0;z-index:21;pointer-events:none}
  .njwipe{position:absolute;top:-10%;bottom:-10%;width:60%;left:20%;z-index:900;pointer-events:none;opacity:0;
    background:linear-gradient(90deg,transparent,rgba(243,207,122,.0) 10%,rgba(243,207,122,.55) 42%,rgba(255,255,255,.9) 50%,rgba(72,214,197,.55) 58%,transparent 90%);filter:blur(6px)}
  .njflash{position:absolute;inset:0;z-index:899;pointer-events:none;opacity:0;background:radial-gradient(circle at 50% 45%,rgba(255,240,200,.55),rgba(255,255,255,0) 60%)}
  .glass{position:relative;overflow:hidden}
  .glass::before{content:"";position:absolute;top:-20%;bottom:-20%;left:0;width:35%;pointer-events:none;z-index:3;
    background:linear-gradient(90deg,transparent,rgba(255,255,255,.22),transparent);animation:njSheen 4.2s ease-in-out infinite}
  .phone{animation:njFloat 5s ease-in-out infinite alternate;transform-origin:50% 60%}
  .njbokeh{position:absolute;border-radius:50%;pointer-events:none;filter:blur(2px);
    animation:njBokeh 60s linear both,njTwinkle var(--tw) ease-in-out infinite}
  .njvig{position:absolute;inset:0;pointer-events:none;z-index:950;background:radial-gradient(ellipse at 50% 45%,transparent 55%,rgba(0,0,0,.38))}
  .njgrain{position:absolute;inset:-10%;pointer-events:none;z-index:951;opacity:.07;mix-blend-mode:overlay;animation:njGrain .5s steps(4) infinite;
    background-image:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.9' numOctaves='2' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E")}
  `;

  function timing(a) {
    const t = a.effect.getTiming();
    return { delay: (t.delay || 0) / 1000, dur: (typeof t.duration === 'number' ? t.duration : 0) / 1000 };
  }

  // Startzeit eines Elements = größte Verzögerung seiner einblendenden Vorfahren
  function revealStart(el) {
    let start = 0;
    for (let e = el; e && e !== document.body; e = e.parentElement) {
      for (const a of e.getAnimations()) {
        if (['show', 'layer', 'up', 'pop', 'fadein', 'blink', 'toast'].includes(a.animationName)) start = Math.max(start, timing(a).delay);
      }
    }
    return start;
  }

  function splitWords(stage) {
    stage.querySelectorAll('.t, .name, .thanks').forEach((el) => {
      if (el.querySelector('*')) return; // nur reiner Text
      const text = el.textContent.trim();
      const words = text.split(/\s+/);
      if (words.length < 2 && el.classList.contains('name')) return;
      const start = revealStart(el) + 0.12;
      // Arabischer Text behält seine Wortreihenfolge auch in LTR-Fassungen (de/en/uk) – sonst „جسري نورس“
      if (/[\u0600-\u06FF]/.test(text)) el.dir = 'rtl'; else if (/[A-Za-z\u0400-\u04FF]/.test(text)) el.dir = 'ltr';
      el.textContent = '';
      words.forEach((w, i) => {
        const s = document.createElement('span');
        s.className = 'njw';
        s.textContent = w + (i < words.length - 1 ? ' ' : '');
        s.style.animation = `njWord .55s ${(start + i * 0.075).toFixed(3)}s both cubic-bezier(.2,.9,.25,1)`;
        el.appendChild(s);
      });
    });
  }

  function init() {
    const stage = document.getElementById('stage') || document.body;
    const st = document.createElement('style');
    st.textContent = css;
    document.head.appendChild(st);
    splitWords(stage);

    // Ereignisse aus allen Animationen ableiten
    const ev = [];
    const push = (t, kind, x) => ev.push({ t: +t.toFixed(3), kind, x: x == null ? 0 : x });
    const cuts = new Set();
    const W = stage.clientWidth || 720;
    for (const a of document.getAnimations()) {
      const el = a.effect.target;
      if (!el || !el.getBoundingClientRect) continue;
      const { delay, dur } = timing(a);
      const r = el.getBoundingClientRect();
      const pan = Math.max(-1, Math.min(1, (r.left + r.width / 2) / W * 2 - 1));
      switch (a.animationName) {
        case 'show':
          if (el.classList.contains('scene')) {
            if (delay > 0.05) cuts.add(delay.toFixed(2));
          } else push(delay, 'whoosh', pan);
          break;
        case 'layer': if (delay > 0.05) push(delay, 'swipe', pan); break;
        case 'tap': push(delay + dur * 0.38, 'tap', pan); break;
        case 'pop': push(delay + 0.05, 'pop', pan); break;
        case 'njFlip': case 'njSlide': push(delay + 0.08, 'pop', pan); break;
        case 'njZoom': push(delay, 'focus', pan); break;
        case 'sheet': push(delay, 'sheet', pan); break;
        case 'toast': case 'blink': push(delay + 0.05, 'ding', pan); break;
        case 'ringin': push(delay, 'focus', pan); break;
        case 'fill': push(delay, 'rise', pan); push(delay + dur, 'success', pan); break;
        case 'up': if (el.classList.contains('glass') || el.classList.contains('box') || el.classList.contains('qr')) push(delay, 'soft', pan); break;
      }
    }

    // Wellen beim Antippen
    document.querySelectorAll('.finger').forEach((f) => {
      const a = f.getAnimations().find((x) => x.animationName === 'tap');
      if (!a) return;
      const { delay, dur } = timing(a);
      const rp = document.createElement('div');
      rp.className = 'njripple';
      rp.style.left = f.style.left;
      rp.style.top = f.style.top;
      rp.style.animation = `njRipple .7s ${(delay + dur * 0.38).toFixed(3)}s both ease-out`;
      f.parentElement.appendChild(rp);
    });

    // Szenenwechsel: Licht-Wischer + Aufblitzen
    const cutList = [...cuts].map(Number).sort((a, b) => a - b);
    cutList.forEach((c) => {
      const w = document.createElement('div');
      w.className = 'njwipe';
      w.style.animation = `njWipe .75s ${(c - 0.3).toFixed(3)}s both cubic-bezier(.6,0,.3,1)`;
      const fl = document.createElement('div');
      fl.className = 'njflash';
      fl.style.animation = `njFlash .5s ${c.toFixed(3)}s both`;
      stage.appendChild(w);
      stage.appendChild(fl);
      push(c - 0.35, 'transition', 0);
    });

    // schwebende Lichtpunkte (fest verteilt, damit jede Aufnahme gleich aussieht)
    let seed = 7;
    const rnd = () => ((seed = (seed * 9301 + 49297) % 233280) / 233280);
    for (let i = 0; i < 18; i++) {
      const b = document.createElement('div');
      b.className = 'njbokeh';
      const s = 6 + rnd() * 18;
      const gold = rnd() > 0.5;
      b.style.cssText = `width:${s}px;height:${s}px;left:${rnd() * 100}%;top:${rnd() * 100}%;` +
        `background:${gold ? 'rgba(243,207,122,.9)' : 'rgba(72,214,197,.9)'};box-shadow:0 0 ${s * 1.5}px ${gold ? '#f3cf7a' : '#48d6c5'};` +
        `--dx:${(rnd() - 0.5) * 240}px;--dy:${-80 - rnd() * 260}px;--o:${0.25 + rnd() * 0.45};--tw:${2 + rnd() * 3}s;opacity:var(--o)`;
      stage.insertBefore(b, stage.children[2] || null);
    }
    const vig = document.createElement('div');
    vig.className = 'njvig';
    const grain = document.createElement('div');
    grain.className = 'njgrain';
    stage.appendChild(vig);
    stage.appendChild(grain);

    ev.sort((a, b) => a.t - b.t);
    // dicht beieinanderliegende gleiche Klänge zusammenfassen
    const out = [];
    for (const e of ev) {
      const last = out.filter((o) => o.kind === e.kind).pop();
      if (last && e.t - last.t < 0.18) continue;
      out.push(e);
    }
    window.SFX = { events: out, cuts: cutList };
  }

  window.NJMotion = { init };
})();
