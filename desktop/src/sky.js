// 1.11.0: Himmelskarte auf der Startseite (wie Android 4.6–4.8): Begrüßung nach Tageszeit, feine Zeile nach Wetter,
// Himmel in Farben der Tageszeit, Wetter von Open-Meteo (ohne Schlüssel). Ort: Stadt einmal eintippen (Open-Meteo-Geocoding) –
// es wird nur der Stadtname bzw. die auf 0,1° gerundeten Koordinaten gesendet. Zwischenspeicher 30 Min., offline letzter Stand mit Alter.
(function () {
  const I = window.NJ_I18N;
  const $ = (s) => document.querySelector(s);
  const store = {
    get(k, d) { try { const v = localStorage.getItem('nj_' + k); return v == null ? d : JSON.parse(v); } catch { return d; } },
    set(k, v) { try { localStorage.setItem('nj_' + k, JSON.stringify(v)); } catch {} },
    del(k) { try { localStorage.removeItem('nj_' + k); } catch {} },
  };
  const lang = () => (I[document.documentElement.lang] ? document.documentElement.lang : 'en');
  const t = (k, vars) => {
    let s = (I[lang()] && I[lang()][k]) ?? I.en[k] ?? k;
    if (vars) for (const [a, b] of Object.entries(vars)) s = s.replace('{' + a + '}', b);
    return s;
  };
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);

  // ---------- Wetter ----------
  const KINDS = {
    clear: [0], partly: [1, 2], cloudy: [3], fog: [45, 48], drizzle: [51, 53, 55, 56, 57],
    rain: [61, 63, 65, 66, 67, 80, 81, 82], snow: [71, 73, 75, 77, 85, 86], storm: [95, 96, 99],
  };
  const kindOf = (code) => Object.keys(KINDS).find((k) => KINDS[k].includes(code)) || 'cloudy';
  const EMOJI = { clear: ['☀️', '🌙'], partly: ['🌤️', '☁️'], cloudy: ['☁️', '☁️'], fog: ['🌫️', '🌫️'], drizzle: ['🌦️', '🌧️'], rain: ['🌧️', '🌧️'], snow: ['🌨️', '🌨️'], storm: ['⛈️', '⛈️'] };
  const emoji = (code, day) => EMOJI[kindOf(code)][day ? 0 : 1];
  const wet = (k) => k === 'rain' || k === 'drizzle';

  const city = () => store.get('wx_city', null); // {name, lat, lon}
  const wxOn = () => store.get('wx', '') === 'on' && !!city();

  async function geocode(q) {
    const u = `https://geocoding-api.open-meteo.com/v1/search?count=6&format=json&language=${lang()}&name=${encodeURIComponent(q)}`;
    const r = await fetch(u, { credentials: 'omit' });
    if (!r.ok) throw new Error('geo ' + r.status);
    const j = await r.json();
    return (j.results || []).map((x) => ({
      name: x.name, lat: Math.round(x.latitude * 10) / 10, lon: Math.round(x.longitude * 10) / 10,
      sub: [x.admin1, x.country].filter(Boolean).join(' · '),
    }));
  }

  function parse(j, now = new Date()) {
    const c = j.current;
    const h = j.hourly;
    const today = now.toISOString().slice(0, 10);
    const hours = [];
    const todayLeft = [];
    for (let i = 0; i < h.time.length; i++) {
      const d = new Date(h.time[i]);
      const hr = { hour: d.getHours(), temp: Math.round(h.temperature_2m[i]), code: h.weather_code[i], day: h.is_day[i] === 1 };
      if (d.getTime() + 3600e3 <= now.getTime()) continue;
      if (hours.length < 6) hours.push(hr);
      if (h.time[i].slice(0, 10) === (j.current.time || today).slice(0, 10)) todayLeft.push(hr);
    }
    return {
      temp: Math.round(c.temperature_2m), code: c.weather_code, day: c.is_day === 1,
      max: Math.round(j.daily.temperature_2m_max[0]), min: Math.round(j.daily.temperature_2m_min[0]),
      hours, today: todayLeft, time: Date.now(),
    };
  }

  async function load(force) {
    const cty = city();
    if (!cty) return null;
    const cache = store.get('wx_cache', null);
    if (!force && cache && cache.lat === cty.lat && cache.lon === cty.lon && Date.now() - cache.time < 30 * 60e3) return cache;
    try {
      const u = `https://api.open-meteo.com/v1/forecast?latitude=${cty.lat}&longitude=${cty.lon}` +
        '&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code,is_day' +
        '&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=2';
      const r = await fetch(u, { credentials: 'omit' });
      if (!r.ok) throw new Error('wx ' + r.status);
      const w = Object.assign(parse(await r.json()), { lat: cty.lat, lon: cty.lon });
      store.set('wx_cache', w);
      return w;
    } catch {
      return cache && cache.lat === cty.lat ? cache : null; // offline: letzter Stand
    }
  }

  function age(w) {
    const m = Math.round((Date.now() - w.time) / 60e3);
    if (m < 60) return '';
    const rtf = new Intl.RelativeTimeFormat(lang(), { numeric: 'auto' });
    return m < 24 * 60 ? rtf.format(-Math.round(m / 60), 'hour') : rtf.format(-Math.round(m / 1440), 'day');
  }

  // ---------- Begrüßung & feine Zeile (gleiche Regeln wie NjWeather.mood auf Android) ----------
  function greet(hour) {
    if (hour >= 5 && hour <= 10) return ['sky_g_morning', '☀️'];
    if (hour >= 11 && hour <= 16) return ['sky_g_day', '🌤️'];
    if (hour >= 17 && hour <= 21) return ['sky_g_evening', '🌆'];
    return ['sky_g_night', '🌙'];
  }
  function mood(w, hour) {
    const night = hour >= 21 || hour < 5;
    if (!w) return hour >= 5 && hour <= 10 ? 'mood_morning' : hour <= 16 && hour >= 11 ? 'mood_day' : hour >= 17 && hour <= 20 ? 'mood_evening' : 'mood_night';
    const k = kindOf(w.code);
    if (k === 'storm') return 'mood_storm';
    if (k === 'snow') return 'mood_snow';
    if (wet(k)) return night ? 'mood_rain_night' : 'mood_rain';
    if (k === 'fog') return 'mood_fog';
    if (w.temp <= 2) return 'mood_cold';
    if (w.temp >= 30 && !night) return 'mood_hot';
    if (k === 'clear' && (night || !w.day)) return 'mood_clear_night';
    if (k === 'clear' && hour >= 5 && hour <= 10) return 'mood_clear_morning';
    if (k === 'clear') return 'mood_clear_day';
    return night || !w.day ? 'mood_cloudy_night' : 'mood_cloudy';
  }
  function phase(hour) {
    if (hour >= 5 && hour < 8) return 'dawn';
    if (hour >= 8 && hour < 17) return 'day';
    if (hour >= 17 && hour < 20) return 'dusk';
    return 'night';
  }

  // ---------- Bild des Wetters (nur im eigenen Feld, nie über dem Text) ----------
  function art(w) {
    const k = kindOf(w.code);
    const sun = w.day
      ? '<circle class="sun" cx="58" cy="30" r="15"/><circle class="glow" cx="58" cy="30" r="24"/>'
      : '<path class="moon" d="M64 16a16 16 0 1 0 10 28a13 13 0 1 1 -10 -28z"/>';
    const cloud = (x, y, s, cls = '') => `<g class="cloud ${cls}" transform="translate(${x} ${y}) scale(${s})"><path d="M10 30h46a12 12 0 0 0 0-24a17 17 0 0 0-32-4a13 13 0 0 0-14 28z"/></g>`;
    const drops = (n, cls) => Array.from({ length: n }, (_, i) => `<line class="${cls}" x1="${26 + i * 11}" y1="50" x2="${22 + i * 11}" y2="60" style="animation-delay:${(i * 0.23).toFixed(2)}s"/>`).join('');
    const flakes = (n) => Array.from({ length: n }, (_, i) => `<circle class="flake" cx="${26 + i * 11}" cy="52" r="2.2" style="animation-delay:${(i * 0.4).toFixed(1)}s"/>`).join('');
    let g = '';
    if (k === 'clear') g = sun;
    else if (k === 'partly') g = sun + cloud(14, 18, 0.9, 'drift');
    else if (k === 'fog') g = cloud(16, 6, 0.9) + '<line class="fogl" x1="14" y1="50" x2="86" y2="50"/><line class="fogl" x1="22" y1="58" x2="78" y2="58"/>';
    else if (k === 'snow') g = cloud(16, 4, 0.95) + flakes(5);
    else if (k === 'storm') g = cloud(16, 4, 0.95, 'dark') + '<path class="bolt" d="M52 42l-8 12h7l-5 12l13-16h-7l5-8z"/>' + drops(3, 'drop');
    else if (wet(k)) g = cloud(16, 4, 0.95) + drops(k === 'rain' ? 5 : 3, 'drop');
    else g = cloud(8, 12, 0.75, 'back') + cloud(22, 6, 0.95, 'drift');
    return `<svg class="wxart" viewBox="0 0 100 70" aria-hidden="true">${g}</svg>`;
  }

  // ---------- Darstellung ----------
  let wx = store.get('wx_cache', null);
  function render() {
    const el = $('#sky');
    if (!el) return;
    const now = new Date();
    const hour = now.getHours();
    const shown = wxOn() && wx && city() && wx.lat === city().lat ? wx : null;
    const [g, ge] = greet(hour);
    const k = shown ? kindOf(shown.code) : '';
    const night = phase(hour) === 'night' || (shown && !shown.day);
    el.className = `sky glass ph-${night ? 'night' : phase(hour)} ${k ? 'wx-' + k : ''}`;
    const date = now.toLocaleDateString(lang() === 'ar' ? 'ar-EG' : lang(), { weekday: 'long', day: 'numeric', month: 'long' });
    const a = shown ? age(shown) : '';
    el.innerHTML = `
      ${night ? '<i class="stars"></i>' : ''}
      <img class="skyph" src="assets/photo_small.jpg" alt="">
      <div class="skytx">
        <b class="hello">${esc(t(g))} ${ge}</b>
        <span class="mood">${esc(t(mood(shown, hour)))}</span>
        <small class="date">${esc(date)}</small>
        ${wxOn() ? '' : `<button class="skychip" id="wxOn">${esc(t('wx_enable'))}</button>`}
      </div>
      ${shown ? `<button class="wxbox" id="wxOpen" title="${esc(t('wx_hours'))}">${art(shown)}
        <b class="temp">${shown.temp}°</b>
        <small>${esc(t('wx_' + k))} · ${esc(city().name)}${a ? ' · ' + esc(a) : ''}</small></button>` : ''}`;
    const on = $('#wxOn');
    if (on) on.onclick = () => cityDialog();
    const op = $('#wxOpen');
    if (op) op.onclick = () => hoursDialog();
  }

  function modal(html) {
    const m = document.createElement('div');
    m.className = 'skymodal';
    m.innerHTML = `<div class="glass skydlg" role="dialog">${html}</div>`;
    m.addEventListener('click', (e) => { if (e.target === m) m.remove(); });
    document.addEventListener('keydown', function esc(e) { if (e.key === 'Escape') { m.remove(); document.removeEventListener('keydown', esc); } });
    document.body.appendChild(m);
    return m;
  }

  function cityDialog() {
    const m = modal(`<h3>${esc(t('wx_city_title'))}</h3><p class="muted">${esc(t('wx_city_desc'))}</p>
      <div class="cityrow"><input id="cityQ" placeholder="${esc(t('wx_city_ph'))}" value="${esc(city()?.name || '')}"><button class="pill gold" id="cityGo">${esc(t('wx_city_find'))}</button></div>
      <div id="cityRes" class="cityres"></div>
      <div class="row end"><button class="ghost" id="cityX">${esc(t('close'))}</button></div>`);
    const q = m.querySelector('#cityQ');
    const res = m.querySelector('#cityRes');
    q.focus();
    const go = async () => {
      if (!q.value.trim()) return;
      res.innerHTML = `<p class="muted">${esc(t('wx_city_searching'))}</p>`;
      try {
        const list = await geocode(q.value.trim());
        if (!list.length) { res.innerHTML = `<p class="muted">${esc(t('wx_city_none'))}</p>`; return; }
        res.innerHTML = list.map((c, i) => `<button data-i="${i}"><b>${esc(c.name)}</b><small>${esc(c.sub)}</small></button>`).join('');
        res.querySelectorAll('button').forEach((b) => (b.onclick = async () => {
          const c = list[+b.dataset.i];
          store.set('wx_city', { name: c.name, lat: c.lat, lon: c.lon });
          store.set('wx', 'on');
          m.remove();
          wx = await load(true);
          render();
        }));
      } catch {
        res.innerHTML = `<p class="muted">${esc(t('wx_offline'))}</p>`;
      }
    };
    m.querySelector('#cityGo').onclick = go;
    q.addEventListener('keydown', (e) => { if (e.key === 'Enter') go(); });
    m.querySelector('#cityX').onclick = () => m.remove();
  }

  function hoursDialog() {
    const w = wx;
    if (!w) return;
    const list = (w.today && w.today.length > 1 ? w.today : w.hours).slice(0, 10);
    const a = age(w);
    const m = modal(`<h3>${emoji(w.code, w.day)} ${w.temp}° · ${esc(city().name)}</h3>
      <p class="muted">${esc(t('wx_' + kindOf(w.code)))} · ↑ ${w.max}° ↓ ${w.min}°${a ? ' · ' + esc(a) : ''}</p>
      <div class="hours">${list.map((h) => `<div><small>${String(h.hour).padStart(2, '0')}:00</small><span>${emoji(h.code, h.day)}</span><b>${h.temp}°</b></div>`).join('')}</div>
      <p class="muted tiny">${esc(t('wx_source'))}</p>
      <div class="row end"><button class="ghost" id="wxCity">${esc(t('wx_city_change'))}</button><button class="ghost" id="wxHide">${esc(t('wx_hide'))}</button><button class="pill gold" id="wxClose">${esc(t('close'))}</button></div>`);
    m.querySelector('#wxClose').onclick = () => m.remove();
    m.querySelector('#wxCity').onclick = () => { m.remove(); cityDialog(); };
    m.querySelector('#wxHide').onclick = () => { store.set('wx', 'off'); m.remove(); render(); };
  }

  async function refresh() {
    if (wxOn()) { const w = await load(false); if (w) wx = w; }
    render();
  }

  window.NJ_SKY = { render, parse, kindOf, mood, greet };
  new MutationObserver(render).observe(document.documentElement, { attributes: true, attributeFilter: ['lang'] });
  render();
  refresh();
  setInterval(refresh, 10 * 60e3);
})();
