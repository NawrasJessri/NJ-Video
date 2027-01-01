// NJ Video für Windows – Oberfläche (Version 1.2)
(function () {
  const api = window.NJ_API;
  const I = window.NJ_I18N;
  const $ = (s) => document.querySelector(s);
  const $$ = (s) => [...document.querySelectorAll(s)];
  const store = {
    get(k, d) { try { const v = localStorage.getItem('nj_' + k); return v == null ? d : JSON.parse(v); } catch { return d; } },
    set(k, v) { try { localStorage.setItem('nj_' + k, JSON.stringify(v)); } catch {} },
  };
  const REPO = 'NawrasJessri/NJ-Video';
  const SETUP_URL = `https://github.com/${REPO}/releases/download/windows/NJ-Video-Setup.exe`;
  const MAX_PARALLEL = 3;
  const VIDEO_FORMATS = ['mp4', 'mkv', 'webm'];
  const AUDIO_FORMATS = ['mp3', 'm4a', 'opus', 'wav', 'flac'];
  const SPEEDS = [0.5, 0.75, 1, 1.25, 1.5, 2];

  let info = { videoDir: '', audioDir: '', ytdlp: '', version: '1.4.0', portable: false };
  let lang = store.get('lang', null) || detectLang();
  let downloads = []; // {id,url,audio,quality,format,subs,playlist,state,percent,speed,eta,title,files:[],error}
  let history = store.get('history', []);
  let favs = new Set(store.get('favs', []));
  let histFilter = 'all';
  let currentView = 'home';

  function detectLang() {
    const l = (navigator.language || 'en').slice(0, 2).toLowerCase();
    return ['ar', 'de', 'en'].includes(l) ? l : 'en';
  }
  const t = (k, vars) => {
    let s = (I[lang] && I[lang][k]) ?? I.en[k] ?? k;
    if (vars) for (const [a, b] of Object.entries(vars)) s = s.replace('{' + a + '}', b);
    return s;
  };

  // ---------- Sprache & Modus ----------
  function applyLang() {
    document.documentElement.lang = lang;
    document.documentElement.dir = I[lang].dir;
    $$('[data-t]').forEach((el) => (el.textContent = t(el.dataset.t)));
    $$('[data-tp]').forEach((el) => (el.placeholder = t(el.dataset.tp)));
    $$('#langSeg button').forEach((b) => b.classList.toggle('on', b.dataset.v === lang));
    api.trayLabels({ open: t('tray_open'), video: t('tray_video'), audio: t('tray_audio'), quit: t('tray_quit') }).catch(() => {});
    renderDownloads();
    renderHistory();
    renderFavorites();
    updateLinkInfo();
  }
  function applyTheme() {
    const th = store.get('theme', 'system');
    const dark = th === 'dark' || (th === 'system' && matchMedia('(prefers-color-scheme: dark)').matches);
    document.documentElement.classList.toggle('dark', dark);
    $$('#themeSeg button').forEach((b) => b.classList.toggle('on', b.dataset.v === th));
    dayTone();
  }
  // 1.14: Hintergrund atmet mit der Tageszeit (wie Android 4.26) – nur die Verlaufsfarben
  function dayTone() {
    const dark = document.documentElement.classList.contains('dark');
    const T = { n: ['#CCD6F2', '#D3CCEB', '#0B1526', '#101C3A'], f: ['#FFE6BC', '#F8D2C2', '#2A2236', '#2E2440'],
      d: ['#D8EAFF', '#D3F1EA', '#0E2140', '#12305A'], a: ['#FFD0A0', '#DDC4F0', '#2C1E34', '#2A1F46'] };
    const A = [[0, 'n'], [4.5, 'n'], [6.5, 'f'], [9.5, 'd'], [16, 'd'], [18.5, 'a'], [20.5, 'n'], [24, 'n']];
    const now = new Date(), h = window.NJ_HOUR ?? now.getHours() + now.getMinutes() / 60;
    let i = 0; while (i < A.length - 2 && A[i + 1][0] <= h) i++;
    const t0 = Math.min(1, Math.max(0, (h - A[i][0]) / (A[i + 1][0] - A[i][0] || 1))), e = t0 * t0 * (3 - 2 * t0);
    const hex = (c) => [1, 3, 5].map((k) => parseInt(c.substr(k, 2), 16));
    const mix = (a, b, t) => { const x = hex(a), y = hex(b); return 'rgb(' + x.map((v, k) => Math.round(v + (y[k] - v) * t)).join(',') + ')'; };
    const mixRgb = (a, b, t) => { const x = a.match(/\d+/g).map(Number), y = hex(b); return 'rgb(' + x.map((v, k) => Math.round(v + (y[k] - v) * t)).join(',') + ')'; };
    const k0 = dark ? 2 : 0, base = dark ? ['#0B1526', '#13284A'] : ['#dbe9ff', '#f7e7d2'], w = dark ? 0.42 : 0.5;
    const t1 = mix(T[A[i][1]][k0], T[A[i + 1][1]][k0], e), t2 = mix(T[A[i][1]][k0 + 1], T[A[i + 1][1]][k0 + 1], e);
    const st = document.documentElement.style;
    st.setProperty('--bg1', mixRgb(t1, base[0], 1 - w));
    st.setProperty('--bg2', mixRgb(t2, base[1], 1 - w * 0.8));
  }
  setInterval(dayTone, 10 * 60 * 1000);
  matchMedia('(prefers-color-scheme: dark)').addEventListener('change', applyTheme);

  // ---------- Navigation ----------
  function show(view) {
    if (currentView === 'player' && view !== 'player') stopPlayer();
    if (currentView === 'tools' && view !== 'tools') $('#tVideo').pause();
    if (view === 'tools') renderRecent();
    if (view === 'vault') renderVault();
    if (view === 'clean' && !cleanRes) runCleanScan();
    if (currentView !== 'vault') { vaultPw = ''; }
    currentView = view;
    $$('.nav').forEach((n) => n.classList.toggle('on', n.dataset.view === view));
    $$('.view').forEach((v) => v.classList.toggle('on', v.id === 'v-' + view));
    if (view === 'history') renderHistory();
    if (view === 'favorites') renderFavorites();
  }
  $$('.nav').forEach((n) => n.addEventListener('click', () => show(n.dataset.view)));

  // ---------- Hilfen ----------
  function toast(msg, ms = 2600) {
    const el = $('#toast');
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(toast.t);
    toast.t = setTimeout(() => (el.hidden = true), ms);
  }
  const urlRe = /https?:\/\/[^\s"'<>]+/g;
  const findUrls = (s) => [...new Set((s || '').match(urlRe) || [])];
  const isPlaylist = (u) => /[?&]list=|\/playlist/i.test(u);
  const esc = (s) => String(s ?? '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const fmtSize = (b) => (b >= 1 << 30 ? (b / (1 << 30)).toFixed(1) + ' GB' : b >= 1 << 20 ? Math.round(b / (1 << 20)) + ' MB' : b > 0 ? Math.round(b / 1024) + ' KB' : '');
  const fmtTime = (s) => { s = Math.max(0, Math.floor(s || 0)); const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60; return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + String(x).padStart(2, '0'); };
  const newer = (a, b) => {
    const pa = a.split('.').map(Number), pb = b.split('.').map(Number);
    for (let i = 0; i < 3; i++) if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) > (pb[i] || 0);
    return false;
  };
  const garbled = (s) => !s || /^[\s.#_?-]*$/.test(s);
  const extOf = (p) => (p || '').split('.').pop().toLowerCase();

  // ---------- Start ----------
  const linkEl = $('#link');
  function updateLinkInfo() {
    const n = findUrls(linkEl.value).length;
    $('#linksCount').hidden = n < 2;
    $('#linksCount').textContent = t('links_count', { n });
    linkEl.style.height = 'auto';
    linkEl.style.height = Math.min(110, linkEl.scrollHeight) + 'px';
  }
  linkEl.addEventListener('input', updateLinkInfo);
  $('#pasteBtn').addEventListener('click', async () => {
    linkEl.value = (await api.readClipboard()) || '';
    $('#clipChip').hidden = true;
    updateLinkInfo();
  });
  let dismissedClip = '';
  function offerClip(u) {
    const chip = $('#clipChip');
    if (u && u !== dismissedClip && !linkEl.value.includes(u)) {
      $('#clipUrl').textContent = u;
      chip.hidden = false;
      chip.onclick = () => { linkEl.value = u; dismissedClip = u; chip.hidden = true; updateLinkInfo(); show('home'); };
    } else chip.hidden = true;
  }
  async function checkClipboard() { offerClip(findUrls(await api.readClipboard())[0]); }
  window.addEventListener('focus', checkClipboard);
  api.onClip((u) => offerClip(u));

  // Ziehen & Ablegen eines Links
  let dragDepth = 0;
  window.addEventListener('dragenter', (e) => { e.preventDefault(); dragDepth++; $('#drop').hidden = false; });
  window.addEventListener('dragleave', () => { if (--dragDepth <= 0) { dragDepth = 0; $('#drop').hidden = true; } });
  window.addEventListener('dragover', (e) => e.preventDefault());
  window.addEventListener('drop', (e) => {
    e.preventDefault();
    dragDepth = 0;
    $('#drop').hidden = true;
    const txt = e.dataTransfer.getData('text/uri-list') || e.dataTransfer.getData('text/plain') || '';
    const urls = findUrls(txt);
    if (!urls.length) return toast(t('no_link'));
    linkEl.value = urls.join('\n');
    updateLinkInfo();
    show('home');
    openSheet(false);
  });

  function requireUrls() {
    const u = findUrls(linkEl.value);
    if (!u.length) { toast(t('no_link')); linkEl.focus(); }
    return u.length ? u : null;
  }

  // ---------- Auswahlfenster (Qualität, Format, Vorschau) ----------
  let sheetAudio = false;
  let sheetUrls = [];
  let sheetFormat = 'mp4';
  function renderFormats() {
    const list = sheetAudio ? AUDIO_FORMATS : VIDEO_FORMATS;
    $('#fmtSeg').innerHTML = list.map((f, i) => `<button data-f="${f}" class="${f === sheetFormat ? 'on' : ''}">${f.toUpperCase()}${i === 0 ? `<i>${esc(t('recommended'))}</i>` : ''}</button>`).join('');
  }
  $('#fmtSeg').addEventListener('click', (e) => {
    const b = e.target.closest('button[data-f]');
    if (!b) return;
    sheetFormat = b.dataset.f;
    renderFormats();
  });
  let probeSeq = 0;
  async function loadPreview(url) {
    const seq = ++probeSeq;
    const pv = $('#pv');
    pv.classList.add('loading');
    $('#pvThumb').style.backgroundImage = '';
    $('#pvTitle').textContent = t('preview_loading');
    $('#pvMeta').textContent = url;
    $$('#qChoices small').forEach((s) => (s.textContent = ''));
    try {
      const r = await api.probe(url);
      if (seq !== probeSeq) return;
      pv.classList.remove('loading');
      if (r.thumbnail) $('#pvThumb').style.backgroundImage = `url("${r.thumbnail}")`;
      $('#pvTitle').textContent = r.title || url;
      const meta = [r.uploader, r.duration ? fmtTime(r.duration) : '', r.entries ? t('playlist_items', { n: r.entries }) : ''].filter(Boolean);
      $('#pvMeta').textContent = meta.join(' · ');
      const sizes = r.sizes || {};
      $$('#qChoices button').forEach((b) => {
        const q = b.dataset.q;
        const v = q === 'best' ? Math.max(0, ...Object.entries(sizes).filter(([k]) => k !== 'audio').map(([, v]) => v)) : sizes[q];
        b.querySelector('small').textContent = sheetAudio ? '' : v ? '≈ ' + fmtSize(v) : '';
      });
      if (sheetAudio && sizes.audio) $('#pvMeta').textContent += ' · ≈ ' + fmtSize(sizes.audio);
    } catch {
      if (seq !== probeSeq) return;
      pv.classList.remove('loading');
      $('#pvTitle').textContent = t('preview_fail');
    }
  }
  function openSheet(audio) {
    const urls = requireUrls();
    if (!urls) return;
    sheetAudio = audio;
    sheetUrls = urls;
    sheetFormat = store.get(audio ? 'aformat' : 'vformat', audio ? 'mp3' : 'mp4');
    $('#qTitle').textContent = audio ? t('audio') : t('quality');
    $('#qIcon').className = 'gi ' + (audio ? 'g-gold' : 'g-blue');
    $('#qIcon').innerHTML = `<svg><use href="#i-${audio ? 'audio' : 'video'}"/></svg>`;
    $('#qUrl').textContent = urls[0] + (urls.length > 1 ? `  (+${urls.length - 1})` : '');
    $('#qChoices').hidden = audio;
    $('#optSubs').hidden = audio;
    $('#subs').checked = store.get('subDefault', false);
    const q = store.get('quality', '720');
    $$('#qChoices button').forEach((b) => b.classList.toggle('on', b.dataset.q === q));
    $('#optPlaylist').hidden = !urls.some(isPlaylist);
    renderFormats();
    $('#qModal').hidden = false;
    loadPreview(urls[0]);
  }
  $$('#qChoices button').forEach((b) => b.addEventListener('click', () => {
    $$('#qChoices button').forEach((x) => x.classList.toggle('on', x === b));
  }));
  const closeSheet = () => { $('#qModal').hidden = true; probeSeq++; };
  $('#qCancel').addEventListener('click', closeSheet);
  $('#qModal').addEventListener('click', (e) => { if (e.target.id === 'qModal') closeSheet(); });
  $('#qStart').addEventListener('click', () => {
    const quality = sheetAudio ? '0' : ($('#qChoices button.on')?.dataset.q || '720');
    if (!sheetAudio) store.set('quality', quality);
    store.set(sheetAudio ? 'aformat' : 'vformat', sheetFormat);
    const subs = !sheetAudio && $('#subs').checked;
    const playlist = !$('#optPlaylist').hidden && $('#pl').checked;
    sheetUrls.forEach((url) => enqueue({ url, audio: sheetAudio, quality, format: sheetFormat, subs, playlist: playlist && isPlaylist(url) }));
    closeSheet();
    linkEl.value = '';
    updateLinkInfo();
    toast(t('added'));
    show('downloads');
  });
  $('#btnVideo').addEventListener('click', () => openSheet(false));
  $('#btnAudio').addEventListener('click', () => openSheet(true));

  // Schnell-Download aus Tray oder Hinweisfenster (Standardeinstellungen)
  function quick(q) {
    const urls = findUrls(q.url);
    if (!urls.length) { api.notify('NJ Video', t('no_clip_link')); return; }
    urls.forEach((url) => enqueue({
      url, audio: !!q.audio,
      quality: q.audio ? '0' : store.get('quality', '720'),
      format: q.audio ? store.get('aformat', 'mp3') : store.get('vformat', 'mp4'),
      subs: !q.audio && store.get('subDefault', false), playlist: false,
    }));
    if (!document.hasFocus()) api.notify('NJ Video', t('notif_added'));
    else { toast(t('added')); show('downloads'); }
  }
  api.onQuick(quick);
  api.onHidden(() => {
    if (!store.get('bgHint', false)) { store.set('bgHint', true); api.notify('NJ Video', t('notif_bg')); }
  });

  // ---------- Downloads ----------
  // 1.12.0: Tracking-Anhänge entfernen (si, fbclid, igsh, utm_* …) – wie in der Android-App
  const TRACK = new Set(['si', 'fbclid', 'gclid', 'dclid', 'msclkid', 'igsh', 'igshid', 'mibextid', 'ref_src', 'ref_url', 'feature', 'pp', '_rdc', '_rdr', 'rdid', 'share_app_id', 'sender_device', 'sender_web_id', 'is_from_webapp', 'is_copy_url', 'share_link_id', '_t', '_r', 'xmt', 'wtsrc', 'app']);
  function cleanLink(u) {
    try {
      const x = new URL(u);
      const host = x.hostname.replace(/^www\./, '');
      [...x.searchParams.keys()].forEach((k) => {
        const l = k.toLowerCase();
        if (TRACK.has(l) || l.startsWith('utm_') || (/^(mobile\.)?(x|twitter)\.com$/.test(host) && (l === 's' || l === 't'))) x.searchParams.delete(k);
      });
      return x.toString().replace(/\?$/, '').replace(/\?#/, '#');
    } catch { return u; }
  }
  function enqueue(job) {
    job = { ...job, url: cleanLink(job.url) };
    // 1.12.0: derselbe Link lädt schon → nicht doppelt
    if (downloads.some((d) => d.url === job.url && (d.state === 'running' || d.state === 'waiting'))) { toast(t('dup_running')); return; }
    downloads.unshift({ id: 'd' + Date.now() + Math.random().toString(36).slice(2, 6), ...job, state: 'waiting', percent: 0, title: job.url, files: [] });
    pump();
    renderDownloads();
  }
  function pump() {
    const running = downloads.filter((d) => d.state === 'running').length;
    downloads.filter((d) => d.state === 'waiting').reverse().slice(0, Math.max(0, MAX_PARALLEL - running)).forEach(startJob);
  }
  function startJob(d) {
    d.state = 'running';
    d.percent = -1;
    d.error = '';
    api.start({ id: d.id, url: d.url, audio: d.audio, quality: String(d.quality), format: d.format || '', subs: d.subs, playlist: d.playlist, dir: d.audio ? info.audioDir : info.videoDir, thumb: store.get('saveThumb', false) })
      .catch((e) => onEvent({ id: d.id, kind: 'done', ok: false, error: String(e) }));
  }
  function addHistory(entry) {
    history.unshift(entry);
    history = history.slice(0, 3000);
    store.set('history', history);
    setTimeout(() => api.fileInfo(entry.path).then((f) => { if (f && f.size) { entry.size = f.size; store.set('history', history); renderHistory(); } }).catch(() => {}), 1200);
  }
  function onEvent(e) {
    if (e.kind === 'uprogress') { $('#updateText').textContent = t('updating', { p: Math.round(e.percent) + ' %' }); return; }
    if (e.kind === 'cprogress' || e.kind === 'cdone') return onCompressEvent(e);
    if (e.kind === 'pprogress' || e.kind === 'pdone') return onPinEvent(e);
    if (e.kind === 'tprogress' || e.kind === 'tdone') return onToolEvent(e);
    const d = downloads.find((x) => x.id === e.id);
    if (!d) return;
    if (e.kind === 'title') d.title = e.title;
    if (e.kind === 'progress') { d.percent = e.percent; d.speed = e.speed; d.eta = e.eta; }
    if (e.kind === 'file') {
      d.files.push(e.path);
      if (garbled(d.title) || d.title === d.url) d.title = e.title || d.title;
      addHistory({ id: d.id + '_' + d.files.length, title: d.files.length > 1 || garbled(d.title) ? (e.title || d.title) : d.title, url: d.url, path: e.path, audio: d.audio, date: Date.now() });
    }
    if (e.kind === 'done') {
      if (d.pausing) { d.state = 'paused'; d.pausing = false; }
      else if (e.ok) {
        d.state = 'done';
        d.percent = 100;
        if (!document.hasFocus()) api.notify('NJ Video', t('notif_done', { title: d.title }));
      } else if (e.canceled) d.state = 'paused';
      else {
        d.state = 'error';
        d.error = e.error || '';
        if (!document.hasFocus()) api.notify('NJ Video', t('notif_error', { title: d.title }));
      }
      pump();
    }
    renderDownloads();
  }
  api.onEvent(onEvent);

  function statusText(d) {
    const kind = (d.format || (d.audio ? 'mp3' : 'mp4')).toUpperCase() + (d.audio ? '' : ' · ' + (d.quality === 'best' ? t('best') : d.quality + 'p'));
    switch (d.state) {
      case 'waiting': return kind + ' · ' + t('st_waiting');
      case 'running': return kind + ' · ' + (d.percent >= 0 ? `${d.percent.toFixed(0)} %  ${d.speed || ''}  ${d.eta ? '· ' + d.eta : ''}` : t('st_fetching'));
      case 'paused': return kind + ' · ' + t('st_paused');
      case 'error': return kind + ' · ' + t('st_error');
      case 'done': return kind + ' · ' + t('st_done') + (d.files.length > 1 ? ` (${d.files.length})` : '');
    }
  }
  function renderDownloads() {
    const list = $('#dlList');
    $('#dlEmpty').hidden = downloads.length > 0;
    const active = downloads.filter((d) => d.state === 'running' || d.state === 'waiting').length;
    $('#dlCount').hidden = !active;
    $('#dlCount').textContent = active;
    const anyRunning = downloads.some((d) => d.state === 'running' || d.state === 'waiting');
    $('#pauseAll').querySelector('span').textContent = t(anyRunning ? 'pause_all' : 'resume_all');
    $('#pauseAll').querySelector('use').setAttribute('href', anyRunning ? '#i-pause' : '#i-play');
    $('#pauseAll').hidden = !downloads.some((d) => d.state !== 'done');
    $('#clearDone').hidden = !downloads.some((d) => d.state === 'done');
    list.innerHTML = downloads.map((d) => `
      <div class="glass item" data-id="${d.id}">
        <div class="thumb ${d.audio ? 'au' : ''}"><svg><use href="#i-${d.audio ? 'audio' : 'video'}"/></svg>${!d.audio && /tiktok\./i.test(d.url || '') ? `<span class="ttb">✓ ${t('tt_badge')}</span>` : ''}</div>
        <div class="grow">
          <div class="it" dir="auto">${esc(d.title)}</div>
          <div class="st ${d.state === 'error' ? 'err' : d.state === 'done' ? 'ok' : ''}">${esc(statusText(d))}${d.state === 'error' ? `<span class="link" data-a="details">${t('details')}</span>` : ''}</div>
          ${d.state === 'running' || d.state === 'paused' || d.state === 'waiting' ? `<div class="bar ${d.state !== 'paused' && d.percent < 0 ? 'ind' : ''}"><i style="width:${Math.max(0, d.percent)}%"></i></div>` : ''}
        </div>
        <div class="ibtns">
          ${d.state === 'running' || d.state === 'waiting' ? `<button class="ib g-gold" data-a="pause" title="${t('pause')}"><svg><use href="#i-pause"/></svg></button>` : ''}
          ${d.state === 'paused' || d.state === 'error' ? `<button class="ib g-teal" data-a="resume" title="${t('resume')}"><svg><use href="#i-play"/></svg></button>` : ''}
          ${d.state === 'done' && d.files.length ? `<button class="ib g-blue" data-a="play" title="${t('play')}"><svg><use href="#i-play"/></svg></button><button class="ib g-violet" data-a="reveal" title="${t('show_folder')}"><svg><use href="#i-folder"/></svg></button>` : ''}
          <button class="ib g-rose" data-a="remove" title="${t('remove')}"><svg><use href="#i-x"/></svg></button>
        </div>
      </div>`).join('');
  }
  $('#dlList').addEventListener('click', (e) => {
    const b = e.target.closest('[data-a]');
    if (!b) return;
    const d = downloads.find((x) => x.id === b.closest('.item').dataset.id);
    if (!d) return;
    const a = b.dataset.a;
    if (a === 'pause') {
      if (d.state === 'waiting') d.state = 'paused';
      else { d.pausing = true; api.cancel(d.id); }
    }
    if (a === 'resume') { d.state = 'waiting'; pump(); }
    if (a === 'play') openPlayer(d.files[d.files.length - 1], d.title);
    if (a === 'reveal') reveal(d.files[d.files.length - 1]);
    if (a === 'details') showError(d);
    if (a === 'remove') {
      if (d.state === 'running') api.cancel(d.id);
      downloads = downloads.filter((x) => x !== d);
      pump();
    }
    renderDownloads();
  });
  function showError(d) {
    dialog(`<b>${t('st_error')}</b><div class="muted" dir="auto" style="margin-top:4px">${esc(d.title)}</div><div class="errbox" id="errText">${esc(d.error || '—')}</div>`,
      [[t('copy'), async () => { try { await navigator.clipboard.writeText(d.error || ''); toast(t('copied')); } catch {} }],
       [t('open_log'), () => api.openLog()], [t('close'), null]]);
  }
  async function reveal(path) {
    const f = await api.fileInfo(path).catch(() => ({ exists: true }));
    if (!f.exists) return toast(t('file_missing'));
    api.reveal(path).catch((e) => toast(String(e)));
  }
  $('#pauseAll').addEventListener('click', () => {
    const anyRunning = downloads.some((d) => d.state === 'running' || d.state === 'waiting');
    downloads.forEach((d) => {
      if (anyRunning) {
        if (d.state === 'waiting') d.state = 'paused';
        if (d.state === 'running') { d.pausing = true; api.cancel(d.id); }
      } else if (d.state === 'paused' || d.state === 'error') d.state = 'waiting';
    });
    pump();
    renderDownloads();
  });
  $('#clearDone').addEventListener('click', () => { downloads = downloads.filter((d) => d.state !== 'done'); renderDownloads(); });

  // ---------- Verlauf & Favoriten ----------
  function itemHtml(h) {
    const fav = favs.has(String(h.id));
    const isVideo = !h.audio;
    return `
      <div class="glass item" data-id="${esc(h.id)}">
        <div class="thumb ${h.audio ? 'au' : ''}"><svg><use href="#i-${h.audio ? 'audio' : 'video'}"/></svg></div>
        <div class="grow"><div class="it" dir="auto">${esc(h.title)}</div>
          <div class="st">${extOf(h.path).toUpperCase()} · ${new Date(h.date).toLocaleDateString(lang === 'ar' ? 'ar' : lang)}${h.size ? ' · ' + fmtSize(h.size) : ''}</div></div>
        <div class="ibtns">
          <button class="ib g-blue" data-a="play" title="${t('play')}"><svg><use href="#i-play"/></svg></button>
          <button class="ib g-violet" data-a="reveal" title="${t('show_folder')}"><svg><use href="#i-folder"/></svg></button>
          <button class="ib ${fav ? 'star-on' : 'star-off'}" data-a="fav" title="${fav ? t('remove_fav') : t('add_fav')}"><svg><use href="#i-star"/></svg></button>
          <button class="ib g-gold" data-a="tools" title="${t('nav_tools')}"><svg><use href="#i-wand"/></svg></button>
          <button class="ib g-navy" data-a="vault" title="${t('vault_move')}"><svg><use href="#i-lock"/></svg></button>
          <button class="ib g-rose" data-a="del" title="${t('delete_entry')}"><svg><use href="#i-trash"/></svg></button>
        </div>
      </div>`;
  }
  function renderHistory() {
    const q = ($('#q').value || '').toLowerCase();
    const list = history.filter((h) => (!q || (h.title || '').toLowerCase().includes(q)) &&
      (histFilter === 'all' || (histFilter === 'audio') === !!h.audio));
    $('#histEmpty').hidden = list.length > 0;
    $('#histEmptyText').textContent = history.length ? t('no_results') : t('hist_empty');
    $('#histList').innerHTML = list.slice(0, 300).map(itemHtml).join('');
  }
  function renderFavorites() {
    const list = history.filter((h) => favs.has(String(h.id)));
    $('#favEmpty').hidden = list.length > 0;
    $('#favList').innerHTML = list.map(itemHtml).join('');
  }
  $('#q').addEventListener('input', renderHistory);
  $$('#histTabs button').forEach((b) => b.addEventListener('click', () => {
    histFilter = b.dataset.f;
    $$('#histTabs button').forEach((x) => x.classList.toggle('on', x === b));
    renderHistory();
  }));
  function onItemClick(e) {
    const b = e.target.closest('button[data-a]');
    if (!b) return;
    const h = history.find((x) => String(x.id) === b.closest('.item').dataset.id);
    if (!h) return;
    const a = b.dataset.a;
    if (a === 'play') openPlayer(h.path, h.title);
    if (a === 'reveal') reveal(h.path);
    if (a === 'fav') {
      const k = String(h.id);
      favs.has(k) ? favs.delete(k) : favs.add(k);
      store.set('favs', [...favs]);
      renderHistory();
      renderFavorites();
    }
    if (a === 'compress') compressDialog(h);
    if (a === 'tools') openTools(h.path, h.title, !!h.audio);
    if (a === 'vault') {
      if (!vaultPw) { toast(t('vault_unlock_first'), 4000); show('vault'); return; }
      vaultAddPath(h.path);
    }
    if (a === 'del') {
      dialog(`<b>${t('delete_entry')}</b><p class="muted" dir="auto" style="margin:8px 0">${esc(h.title)}</p>
        <label class="row opt"><span class="grow">${t('delete_file')}</span><span class="sw"><input type="checkbox" id="delFile" checked><i></i></span></label>`,
        [[t('confirm'), async () => {
          if ($('#delFile').checked) await api.deleteFile(h.path).catch(() => {});
          history = history.filter((x) => x !== h);
          favs.delete(String(h.id));
          store.set('history', history);
          store.set('favs', [...favs]);
          renderHistory();
          renderFavorites();
        }], [t('cancel'), null]]);
    }
  }
  $('#histList').addEventListener('click', onItemClick);
  $('#favList').addEventListener('click', onItemClick);

  // ---------- Verkleinern ----------
  let compressJob = null;
  // 1.13 (Entwurf „ج“): „أين سترسله؟“ – Ziel wählen, wir rechnen die passende Größe aus
  const MB = 1048576;
  function sizePlan(dur, src, srcH, target) {
    const already = src > 0 && src <= target;
    const video = target * 8 * 0.94 / Math.max(1, dur) - 128000;
    let h = video >= 2.6e6 ? 1080 : video >= 1.3e6 ? 720 : video >= 650000 ? 480 : video >= 320000 ? 360 : 240;
    if (srcH > 0 && srcH < h) h = srcH;
    const q = h >= 720 ? 'good' : h >= 480 ? 'medium' : h >= 360 ? 'fair' : 'low';
    return { h, q, possible: video >= 120000, already };
  }
  async function compressDialog(h) {
    const meta = await api.mediaProbe(h.path).catch(() => ({ duration: 0, height: 0, size: h.size || 0 }));
    const src = meta.size || h.size || 0;
    let goal = 'mail', custom = '';
    const goals = [['mail', '📧', 25], ['msg', '💬', 16], ['space', '🗂', 0], ['custom', '✏️', 0]];
    const target = (g) => g === 'space' ? Math.max(2 * MB, src / 2) : g === 'custom' ? (parseFloat(custom.replace(',', '.')) || 0) * MB : goals.find((x) => x[0] === g)[2] * MB;
    const sub = (g) => {
      const tb = target(g);
      if (g === 'custom' && tb <= 0) return t('cs_custom_sub');
      if (!meta.duration) return '…';
      const p = sizePlan(meta.duration, src, meta.height, tb);
      if (p.already) return t('cs_already');
      if (!p.possible) return t('cs_too_small');
      return t('cs_row_sub', { s: fmtSize(tb), q: t('cs_q_' + p.q) });
    };
    const rows = () => goals.map(([g, ic]) => `<button class="csrow ${goal === g ? 'on' : ''}" data-g="${g}"><span class="ci">${ic}</span><span class="grow"><b>${t('cs_' + g)}</b><small>${esc(sub(g))}</small></span>${goal === g ? '<span class="ck">✓</span>' : ''}</button>${g === 'custom' && goal === 'custom' ? `<input id="csMb" type="number" min="1" step="0.5" placeholder="${t('cs_custom_hint')}" value="${esc(custom)}">` : ''}`).join('');
    dialog(`<b>🎯 ${t('cs_title')}</b><div class="muted" dir="auto" style="margin:4px 0 2px">${esc(h.title)}</div>
      <p class="muted" style="margin-bottom:10px">${t('cs_sub', { s: fmtSize(src) || '?' })}</p>
      <div class="csrows" id="csRows">${rows()}</div>
      <p class="muted" style="margin-top:8px;text-align:center">${t('cs_keep')}</p>
      <div id="cmpProg" hidden style="margin-top:12px"><div class="muted" id="cmpText"></div><div class="bar"><i id="cmpBar" style="width:0%"></i></div></div>`,
      [[t('cs_go', { s: fmtSize(target(goal)) }), async () => {
        const tb = target(goal);
        const p = meta.duration ? sizePlan(meta.duration, src, meta.height, tb) : null;
        if (!tb || (p && (!p.possible || p.already))) return 'keep';
        $('#dlgBtns').innerHTML = '';
        $('#csRows').hidden = true;
        $('#cmpProg').hidden = false;
        $('#cmpText').textContent = t('compressing');
        compressJob = { id: 'c' + Date.now(), h, before: src };
        try { await api.compress(compressJob.id, h.path, 480, tb / MB); } catch (e) { $('#cmpText').textContent = t('compress_fail') + ' ' + e; addCloseBtn(); }
        return 'keep';
      }], [t('cancel'), null]]);
    const goBtn = $('#dlgBtns button');
    const refresh = () => {
      $('#csRows').innerHTML = rows();
      goBtn.textContent = target(goal) > 0 ? t('cs_go', { s: fmtSize(target(goal)) }) : t('compress_start');
      const inp = $('#csMb');
      if (inp) { inp.oninput = () => { custom = inp.value; goBtn.textContent = target(goal) > 0 ? t('cs_go', { s: fmtSize(target(goal)) }) : t('compress_start'); $$('#csRows .csrow small')[3].textContent = sub('custom'); }; }
    };
    $('#csRows').addEventListener('click', (e) => { const b = e.target.closest('.csrow'); if (b && b.dataset.g !== goal) { goal = b.dataset.g; refresh(); if (goal === 'custom') $('#csMb')?.focus(); } });
    refresh();
  }
  function onCompressEvent(e) {
    if (!compressJob || e.id !== compressJob.id) return;
    if (e.kind === 'cprogress') { $('#cmpBar').style.width = e.percent + '%'; $('#cmpText').textContent = t('compressing') + ' ' + Math.round(e.percent) + ' %'; return; }
    const job = compressJob;
    compressJob = null;
    if (!e.ok) { $('#cmpText').textContent = t('compress_fail'); addCloseBtn(); return; }
    api.fileInfo(e.path).then((f) => {
      $('#cmpBar').style.width = '100%';
      $('#cmpText').textContent = t('compress_done', { a: fmtSize(job.before) || '?', b: fmtSize(f.size) });
      addHistory({ id: 'c' + Date.now(), title: job.h.title + ' (klein)', url: job.h.url, path: e.path, audio: false, date: Date.now(), size: f.size });
      renderHistory();
      const box = $('#dlgBtns');
      box.innerHTML = '';
      [[t('show_folder'), () => reveal(e.path)], [t('close'), null]].forEach(([l, fn], i) => {
        const b = document.createElement('button');
        b.className = i ? 'ghost' : 'primary';
        b.textContent = l;
        b.onclick = () => { $('#dlg').hidden = true; if (fn) fn(); };
        box.appendChild(b);
      });
    });
  }
  function addCloseBtn() {
    const box = $('#dlgBtns');
    box.innerHTML = '';
    const b = document.createElement('button');
    b.className = 'ghost';
    b.textContent = t('close');
    b.onclick = () => ($('#dlg').hidden = true);
    box.appendChild(b);
  }

  // ---------- Player (Tempo, A–B, Fortsetzen) ----------
  const video = $('#video');
  let playerPath = '';
  let ab = { a: null, b: null };
  $('#speeds').innerHTML = SPEEDS.map((s) => `<button data-s="${s}" class="${s === 1 ? 'on' : ''}">${s}×</button>`).join('');
  $('#speeds').addEventListener('click', (e) => {
    const b = e.target.closest('button');
    if (!b) return;
    video.playbackRate = +b.dataset.s;
    $$('#speeds button').forEach((x) => x.classList.toggle('on', x === b));
  });
  function renderAb() {
    $('#abText').textContent = ab.a != null && ab.b != null ? t('ab_active', { a: fmtTime(ab.a), b: fmtTime(ab.b) }) : t('ab_desc');
    $('#abA').classList.toggle('on', ab.a != null);
    $('#abB').classList.toggle('on', ab.b != null);
  }
  $('#abA').addEventListener('click', () => { ab = { a: video.currentTime, b: null }; renderAb(); });
  $('#abB').addEventListener('click', () => { if (ab.a != null && video.currentTime > ab.a + 0.3) { ab.b = video.currentTime; video.currentTime = ab.a; video.play(); } renderAb(); });
  $('#abX').addEventListener('click', () => { ab = { a: null, b: null }; renderAb(); });
  video.addEventListener('timeupdate', () => {
    if (ab.a != null && ab.b != null && video.currentTime >= ab.b) video.currentTime = ab.a;
    if (playerPath && Math.floor(video.currentTime) % 5 === 0) savePos();
  });
  function savePos() {
    const pos = store.get('pos', {});
    const keep = video.currentTime > 5 && (!video.duration || video.currentTime < video.duration - 5);
    if (keep) pos[playerPath] = video.currentTime; else delete pos[playerPath];
    store.set('pos', pos);
  }
  async function openPlayer(path, title) {
    const f = await api.fileInfo(path).catch(() => ({ exists: true }));
    if (!f.exists) return toast(t('file_missing'));
    playerPath = path;
    ab = { a: null, b: null };
    renderAb();
    $('#playerTitle').textContent = title || '';
    video.src = api.fileSrc(path);
    pvid.src = isAudioPath(path) ? '' : api.fileSrc(path);
    playIco(false);
    cineOn();
    showCover(path);
    video.playbackRate = 1;
    $$('#speeds button').forEach((x) => x.classList.toggle('on', x.dataset.s === '1'));
    const at = store.get('pos', {})[path];
    $('#resumeHint').hidden = !at;
    if (at) {
      $('#resumeHint').textContent = t('resumed', { t: fmtTime(at) });
      video.addEventListener('loadedmetadata', () => { video.currentTime = at; }, { once: true });
    }
    show('player');
    video.play().catch(() => {});
    loadLyrics(path, title);
  }
  function stopPlayer() { if (playerPath) savePos(); video.pause(); video.removeAttribute('src'); video.load(); playerPath = ''; cineOff(); }

  // ---------- 1.14: Kinomodus, eigene Steuerleiste, Vorschaubild auf der Zeitleiste ----------
  const pvid = $('#pvid');
  const playIco = (p) => $('#pPlayIco').setAttribute('d', p ? 'M7 5h4v14H7zM13 5h4v14h-4z' : 'M7 5v14l12-7z');
  const fmtP = (x) => (isFinite(x) ? fmtTime(x) : '0:00');
  let idleT = 0, cineT = 0;
  const cineCanvas = document.createElement('canvas'); cineCanvas.width = 18; cineCanvas.height = 10;
  function vivid([r, g, b]) {
    const mx = Math.max(r, g, b) / 255, mn = Math.min(r, g, b) / 255, d = mx - mn;
    let hh = 0;
    if (d) hh = mx === r / 255 ? ((g - b) / 255 / d) % 6 : mx === g / 255 ? (b - r) / 255 / d + 2 : (r - g) / 255 / d + 4;
    hh = (hh * 60 + 360) % 360;
    const sat = mx ? d / mx : 0;
    if (sat < 0.12) return '#B08A4A';
    const s2 = Math.min(0.95, Math.max(0.45, sat * 1.25)), v = Math.min(0.95, Math.max(0.55, mx));
    return `hsl(${hh.toFixed(0)} ${(s2 * 100).toFixed(0)}% ${(v * (1 - s2 / 2) * 100).toFixed(0)}%)`;
  }
  function sampleCine(src) {
    if (!(src instanceof HTMLImageElement)) { if (!video.videoWidth || isAudioPath(playerPath)) return; src = video; }
    try {
      const c = cineCanvas.getContext('2d', { willReadFrequently: true });
      c.drawImage(src, 0, 0, 18, 10);
      const px = c.getImageData(0, 0, 18, 10).data;
      const cols = [0, 1, 2].map((part) => {
        let r = 0, g = 0, b = 0, n = 0;
        for (let x = part * 6; x < part * 6 + 6; x++) for (let y = 0; y < 10; y++) { const i = (y * 18 + x) * 4; r += px[i]; g += px[i + 1]; b += px[i + 2]; n++; }
        return vivid([r / n, g / n, b / n]);
      });
      cols.forEach((c2, k) => document.body.style.setProperty('--c' + k, c2));
    } catch { /* Bild nicht lesbar → goldene Standardfarben */ }
  }
  // 1.14: Titelbild eingebetteter MP3-Dateien (ID3 APIC) – für Audio statt schwarzer Fläche
  let coverUrl = '';
  async function readCover(src) {
    try {
      const r = await fetch(src, { headers: { Range: 'bytes=0-2097151' } });
      const b = new Uint8Array(await r.arrayBuffer());
      if (b[0] !== 0x49 || b[1] !== 0x44 || b[2] !== 0x33) return null;
      const ver = b[3], ss = (i) => ((b[i] & 127) << 21) | ((b[i + 1] & 127) << 14) | ((b[i + 2] & 127) << 7) | (b[i + 3] & 127);
      const end = Math.min(b.length, 10 + ss(6));
      let i = 10;
      if (b[5] & 0x40) i += ver === 4 ? ss(10) : ((b[10] << 24) | (b[11] << 16) | (b[12] << 8) | b[13]) + 4;
      while (i + 10 < end) {
        const id = String.fromCharCode(b[i], b[i + 1], b[i + 2], b[i + 3]);
        const size = ver === 4 ? ss(i + 4) : (b[i + 4] << 24) | (b[i + 5] << 16) | (b[i + 6] << 8) | b[i + 7];
        if (!/^[A-Z0-9]{4}$/.test(id) || size <= 0) break;
        if (id === 'APIC') {
          const f = b.subarray(i + 10, Math.min(end, i + 10 + size));
          const enc = f[0]; let k = 1;
          while (k < f.length && f[k]) k++;
          const mime = new TextDecoder().decode(f.subarray(1, k)) || 'image/jpeg';
          k += 2;
          if (enc === 1 || enc === 2) { while (k + 1 < f.length && (f[k] || f[k + 1])) k += 2; k += 2; } else { while (k < f.length && f[k]) k++; k++; }
          return URL.createObjectURL(new Blob([f.subarray(k)], { type: mime.includes('/') ? mime : 'image/' + mime.toLowerCase() }));
        }
        i += 10 + size;
      }
    } catch { /* kein Titelbild */ }
    return null;
  }
  async function showCover(path) {
    const au = isAudioPath(path);
    $('#pbox').classList.toggle('au', au);
    $('#pcover').hidden = !au;
    if (coverUrl) { URL.revokeObjectURL(coverUrl); coverUrl = ''; }
    const img = $('#pcoverImg');
    img.hidden = true; $('#pcoverNote').hidden = false; img.removeAttribute('src');
    if (!au) return;
    const url = /\.mp3$/i.test(path) ? await readCover(api.fileSrc(path)) : null;
    if (path !== playerPath || !url) return;
    coverUrl = url;
    img.onload = () => { img.hidden = false; $('#pcoverNote').hidden = true; sampleCine(img); };
    img.src = url;
  }
  function cineOn() {
    document.body.classList.add('cine');
    clearInterval(cineT); cineT = setInterval(() => { if (!video.paused) sampleCine(); }, 2600);
    wake();
  }
  function cineOff() { document.body.classList.remove('cine', 'idle', 'playing'); clearInterval(cineT); clearTimeout(idleT); }
  function wake() {
    document.body.classList.remove('idle');
    clearTimeout(idleT);
    if (playerPath && !video.paused) idleT = setTimeout(() => document.body.classList.add('idle'), 3000);
  }
  ['mousemove', 'mousedown', 'keydown', 'wheel'].forEach((ev) => document.addEventListener(ev, () => { if (document.body.classList.contains('cine')) wake(); }, { passive: true }));
  video.addEventListener('play', () => { document.body.classList.add('playing'); playIco(true); document.body.style.setProperty('--glow', '1'); sampleCine(); wake(); });
  video.addEventListener('pause', () => { document.body.classList.remove('playing'); playIco(false); document.body.style.setProperty('--glow', '.35'); wake(); });
  video.addEventListener('loadeddata', () => sampleCine());
  video.addEventListener('timeupdate', () => {
    const p = video.duration ? video.currentTime / video.duration : 0;
    $('#pfill').style.width = p * 100 + '%'; $('#pknob').style.left = p * 100 + '%';
    $('#pTime').textContent = fmtP(video.currentTime);
  });
  video.addEventListener('loadedmetadata', () => { $('#pDur').textContent = fmtP(video.duration); });
  const togglePlay = () => (video.paused ? video.play().catch(() => {}) : video.pause());
  $('#pPlay').onclick = togglePlay;
  video.addEventListener('click', togglePlay);
  video.addEventListener('dblclick', () => $('#pFull').click());
  $('#pBack').onclick = () => (video.currentTime = Math.max(0, video.currentTime - 10));
  $('#pFwd').onclick = () => (video.currentTime = Math.min(video.duration || 0, video.currentTime + 10));
  $('#pVol').oninput = (e) => (video.volume = +e.target.value);
  $('#pFull').onclick = () => (document.fullscreenElement ? document.exitFullscreen() : $('#pbox').requestFullscreen().catch(() => {}));
  document.addEventListener('keydown', (e) => {
    if (currentView !== 'player' || /INPUT|TEXTAREA/.test(document.activeElement?.tagName)) return;
    if (e.code === 'Space') { e.preventDefault(); togglePlay(); }
    if (e.code === 'ArrowLeft') video.currentTime = Math.max(0, video.currentTime - 5);
    if (e.code === 'ArrowRight') video.currentTime = Math.min(video.duration || 0, video.currentTime + 5);
  });
  const track = $('#ptrack');
  const fracAt = (e) => { const r = track.getBoundingClientRect(); return Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)); };
  let pvT = 0;
  track.addEventListener('mousemove', (e) => {
    if (!video.duration) return;
    const f = fracAt(e), tt = f * video.duration, w = track.clientWidth;
    const pv = $('#pprev');
    pv.hidden = isAudioPath(playerPath);
    pv.style.left = Math.min(w - 84, Math.max(84, f * w)) + 'px';
    $('#ptip').textContent = fmtP(tt);
    clearTimeout(pvT); pvT = setTimeout(() => { if (pvid.src) pvid.currentTime = tt; }, 40);
  });
  track.addEventListener('mouseleave', () => ($('#pprev').hidden = true));
  track.addEventListener('mousedown', (e) => {
    const seek = (ev) => { if (video.duration) video.currentTime = fracAt(ev) * video.duration; };
    seek(e);
    const up = () => { document.removeEventListener('mousemove', seek); document.removeEventListener('mouseup', up); };
    document.addEventListener('mousemove', seek); document.addEventListener('mouseup', up);
  });

  // ---------- 1.9: Liedtext (synchron) für Audio-Dateien ----------
  let lyr = [];
  let lyrIdx = -1;
  const isAudioPath = (p) => /\.(mp3|m4a|opus|ogg|wav|flac|aac)$/i.test(p || '');
  function parseLrc(txt) {
    const out = [];
    (txt || '').split(/\r?\n/).forEach((line) => {
      const tags = [...line.matchAll(/\[(\d+):(\d+(?:\.\d+)?)\]/g)];
      const text = line.replace(/\[[^\]]*\]/g, '').trim();
      tags.forEach((m) => out.push({ t: +m[1] * 60 + +m[2], text }));
    });
    return out.filter((x) => x.text).sort((a, b) => a.t - b.t);
  }
  function splitSong(title) {
    const m = (title || '').split(/\s+[-–]\s+/);
    const clean = (x) => x.replace(/\s*[([](official|lyrics?|audio|video|clip)[^)\]]*[)\]]/gi, '').trim();
    return m.length >= 2 ? { artist: m[0].trim(), title: clean(m.slice(1).join(' - ')) } : { artist: '', title: clean(title || '') };
  }
  async function loadLyrics(path, title) {
    lyr = []; lyrIdx = -1;
    const card = $('#lyrCard'), box = $('#lyrBox');
    card.hidden = !isAudioPath(path);
    if (card.hidden) return;
    box.innerHTML = ''; box.classList.remove('plain');
    $('#lyrState').textContent = t('lyr_loading');
    const cache = store.get('lyrics', {});
    let txt = cache[path];
    if (txt == null) {
      const s = splitSong(title);
      await new Promise((r) => { if (video.readyState >= 1) return r(); video.addEventListener('loadedmetadata', r, { once: true }); setTimeout(r, 2500); });
      try { txt = await api.lyrics(path, s.title, s.artist, video.duration || 0); } catch { txt = null; }
      if (txt != null) { cache[path] = txt; const keys = Object.keys(cache); if (keys.length > 300) delete cache[keys[0]]; store.set('lyrics', cache); }
    }
    if (path !== playerPath) return;
    if (!txt) { $('#lyrState').textContent = t('lyr_none'); return; }
    lyr = parseLrc(txt);
    if (lyr.length) {
      box.innerHTML = lyr.map((l, i) => `<p data-i="${i}">${esc(l.text)}</p>`).join('');
      $('#lyrState').textContent = t('lyr_synced');
    } else {
      box.classList.add('plain');
      box.innerHTML = txt.split(/\r?\n/).map((l) => `<p>${esc(l)}</p>`).join('');
      $('#lyrState').textContent = t('lyr_plain');
    }
  }
  $('#lyrBox').addEventListener('click', (e) => { const p = e.target.closest('p[data-i]'); if (p) { video.currentTime = lyr[+p.dataset.i].t; video.play(); } });
  video.addEventListener('timeupdate', () => {
    if (!lyr.length) return;
    let i = -1;
    for (let k = 0; k < lyr.length && lyr[k].t <= video.currentTime + 0.25; k++) i = k;
    if (i === lyrIdx) return;
    lyrIdx = i;
    $$('#lyrBox p').forEach((p) => p.classList.toggle('on', +p.dataset.i === i));
    const cur = $('#lyrBox p.on');
    if (cur) { const box = $('#lyrBox'); box.scrollTop = cur.offsetTop - box.offsetTop - box.clientHeight / 2 + cur.clientHeight / 2; }
  });
  $('#playerBack').addEventListener('click', () => show('history'));

  // ---------- Einstellungen ----------
  $$('#langSeg button').forEach((b) => b.addEventListener('click', () => { lang = b.dataset.v; store.set('lang', lang); applyLang(); }));
  $$('#themeSeg button').forEach((b) => b.addEventListener('click', () => { store.set('theme', b.dataset.v); applyTheme(); }));
  $('#subDefault').addEventListener('change', (e) => store.set('subDefault', e.target.checked));
  $('#saveThumb').addEventListener('change', (e) => store.set('saveThumb', e.target.checked));
  const syncBehavior = () => api.settings(store.get('watchClip', true), store.get('closeTray', true)).catch(() => {});
  $('#watchClip').addEventListener('change', (e) => { store.set('watchClip', e.target.checked); syncBehavior(); });
  $('#closeTray').addEventListener('change', (e) => { store.set('closeTray', e.target.checked); syncBehavior(); });
  $('#openLog').addEventListener('click', () => api.openLog());
  $$('button[data-dir]').forEach((b) => b.addEventListener('click', async () => {
    const dir = await api.pickDir();
    if (!dir) return;
    if (b.dataset.dir === 'video') { info.videoDir = dir; store.set('videoDir', dir); }
    else { info.audioDir = dir; store.set('audioDir', dir); }
    renderSettings();
  }));
  function renderSettings() {
    $('#dirVideo').textContent = info.videoDir;
    $('#dirAudio').textContent = info.audioDir;
    $('#subDefault').checked = store.get('subDefault', false);
    $('#saveThumb').checked = store.get('saveThumb', false);
    $('#consentDate').textContent = store.get('consentDate', '') ? t('consent_date', { d: new Date(store.get('consentDate', '')).toLocaleString(lang) }) : '';
    $('#watchClip').checked = store.get('watchClip', true);
    $('#closeTray').checked = store.get('closeTray', true);
    $('#appVersion').textContent = 'v' + info.version;
    $('#ytdlpVersion').textContent = info.ytdlp || '';
    $('#portableTag').hidden = !info.portable;
    $$('.appv').forEach((e) => (e.textContent = info.version));
  }
  $('#ytdlpUpdate').addEventListener('click', async () => {
    toast('…', 30000);
    try { info.ytdlp = await api.updateYtdlp(); renderSettings(); toast(t('ytdlp_ok')); } catch { toast(t('ytdlp_fail')); }
  });
  $('#checkUpdate').addEventListener('click', () => checkUpdate(true));

  // ---------- Updates (Release „windows“) ----------
  let updateVersion = null;
  async function installUpdate() {
    $('#updateText').textContent = t('updating', { p: '' });
    // 1.12.0: NJ Video installiert sich still und startet danach selbst neu
    try { await api.installUpdate(SETUP_URL); } catch { toast(t('update_fail'), 5000); api.openUrl(SETUP_URL); }
  }
  async function checkUpdate(manual) {
    try {
      const r = await fetch(`https://api.github.com/repos/${REPO}/releases/tags/windows`);
      const j = await r.json();
      const v = ((j.name || '').match(/(\d+\.\d+\.\d+)/) || [])[1];
      if (v && newer(v, info.version)) {
        updateVersion = v;
        $('#updateText').textContent = t('update_available', { v });
        const notes = (j.body || '').replace(/^#+\s*/gm, '').replace(/\*\*/g, '').trim();
        $('#updateNotes').hidden = !notes;
        $('#updateNotes').onclick = (ev) => { ev.stopPropagation(); alert(notes); };
        $('#updateBanner').hidden = false;
        $('#updateBanner').onclick = installUpdate;
        if (manual) { show('home'); installUpdate(); }
      } else if (manual) toast(t('up_to_date'));
    } catch { if (manual) toast(t('ytdlp_fail')); }
  }


  // ---------- Werkzeuge (1.2) ----------
  const MEDIA_EXT = ['mp4', 'mkv', 'webm', 'mov', 'avi', 'mp3', 'm4a', 'opus', 'ogg', 'wav', 'flac', 'aac'];
  const AUDIO_EXT = ['mp3', 'm4a', 'opus', 'ogg', 'wav', 'flac', 'aac'];
  const tv = $('#tVideo');
  let tool = { path: '', title: '', audio: false, dur: 0, a: 0, b: 0 };
  let toolJob = null;
  const fmtT = (sec) => { sec = Math.max(0, Math.round(sec)); const h = Math.floor(sec / 3600), m = Math.floor(sec / 60) % 60, x = sec % 60; return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + String(x).padStart(2, '0'); };
  function renderRecent() {
    const list = history.filter((h) => h.path).slice(0, 6);
    $('#tRecent').innerHTML = list.map((h, i) => `<button data-i="${i}"><svg><use href="#i-${h.audio ? 'audio' : 'video'}"/></svg><span dir="auto">${esc(h.title)}</span></button>`).join('');
    $$('#tRecent button').forEach((b) => (b.onclick = () => { const h = list[+b.dataset.i]; openTools(h.path, h.title, !!h.audio); }));
  }
  function openTools(path, title, audio) {
    const ext = extOf(path).toLowerCase();
    tool = { path, title: title || path.split(/[\\/]/).pop(), audio: audio || AUDIO_EXT.includes(ext), dur: 0, a: 0, b: 0 };
    show('tools');
    $('#tWork').hidden = false;
    $('#tRes').hidden = true;
    $('#tEnh').hidden = true;
    $('#tName').textContent = tool.title;
    $('#tMeta').textContent = ext.toUpperCase();
    $('#tAudio').hidden = !tool.audio;
    tv.src = api.fileSrc(path);
    tv.style.visibility = tool.audio ? 'hidden' : 'visible';
    $$('#tGrid button').forEach((b) => (b.disabled = tool.audio && b.dataset.v === '1'));
    $$('#tGrid button').forEach((b) => b.classList.remove('on'));
    api.fileInfo(path).then((f) => { if (f && f.size) $('#tMeta').textContent = ext.toUpperCase() + ' · ' + fmtSize(f.size); }).catch(() => {});
  }
  tv.addEventListener('loadedmetadata', () => {
    tool.dur = tv.duration || 0;
    tool.a = 0;
    tool.b = tool.dur;
    $('#tA').max = $('#tB').max = tool.dur;
    $('#tA').value = 0;
    $('#tB').value = tool.dur;
    renderRange();
  });
  function renderRange() {
    $('#tFrom').textContent = fmtT(tool.a);
    $('#tTo').textContent = fmtT(tool.b);
    $('#tLen').textContent = t('t_len', { d: fmtT(tool.b - tool.a) });
  }
  $('#tA').addEventListener('input', (e) => { tool.a = Math.min(+e.target.value, tool.b - 0.5); e.target.value = tool.a; tv.currentTime = tool.a; renderRange(); });
  $('#tB').addEventListener('input', (e) => { tool.b = Math.max(+e.target.value, tool.a + 0.5); e.target.value = tool.b; tv.currentTime = tool.b; renderRange(); });
  $('#tSetA').addEventListener('click', () => { tool.a = Math.min(tv.currentTime, tool.b - 0.5); $('#tA').value = tool.a; renderRange(); });
  $('#tSetB').addEventListener('click', () => { tool.b = Math.max(tv.currentTime, tool.a + 0.5); $('#tB').value = tool.b; renderRange(); });
  tv.addEventListener('timeupdate', () => { if (!tv.paused && tool.b > tool.a && tool.b < tool.dur && tv.currentTime >= tool.b) { tv.currentTime = tool.a; } });
  $('#tPick').addEventListener('click', async () => {
    const p = await api.pickFile([{ name: 'Video/Audio', extensions: MEDIA_EXT }]).catch(() => null);
    if (p) openTools(p, '', false);
  });
  $$('#tGrid button').forEach((b) => b.addEventListener('click', () => {
    const k = b.dataset.k;
    $$('#tGrid button').forEach((x) => x.classList.toggle('on', x === b));
    $('#tEnh').hidden = k !== 'enhance';
    $('#tSplit').hidden = k !== 'split';
    $('#tSpeedBox').hidden = k !== 'speed';
    if (k === 'enhance' || k === 'split' || k === 'speed') return;
    if (k === 'compress') return compressDialog({ path: tool.path, title: tool.title, size: 0 });
    runTool(k);
  }));
  $('#tEnhGo').addEventListener('click', () => {
    if (!$('#tNoise').checked && !$('#tLevel').checked && !$('#tSpeech').checked) return toast(t('t_pick_one'));
    runTool('enhance');
  });
  async function runTool(kind) {
    if (toolJob) return toast(t('t_busy'));
    let a = tool.a, b = tool.b;
    const max = kind === 'sticker' ? 6 : kind === 'gif' ? 10 : 0;
    if (max && b - a > max) { b = a + max; toast(t('t_limited', { s: max })); }
    if (kind === 'cover') a = tv.currentTime || 0;
    const opts = { start: a, end: b, noise: $('#tNoise').checked, level: $('#tLevel').checked, speech: $('#tSpeech').checked,
      seg: +($('#tSeg .on') || {}).dataset?.v || 60, speed: +($('#tSpd .on') || {}).dataset?.v || 1.5 };
    toolJob = { id: 't' + Date.now(), kind };
    $('#tRes').hidden = false;
    $('#tBarBox').hidden = false;
    $('#tBar').style.width = '0';
    $('#tResText').textContent = t('t_working');
    $('#tResPath').textContent = '';
    $('#tResBtns').innerHTML = `<button class="ib g-rose" id="tCancel"><svg><use href="#i-x"/></svg>${t('cancel')}</button>`;
    $('#tCancel').onclick = () => toolJob && api.cancel(toolJob.id);
    try { await api.tool(toolJob.id, tool.path, kind, opts); }
    catch (e) { toolJob = null; $('#tResText').textContent = t('t_fail'); $('#tResBtns').innerHTML = ''; }
  }
  function onToolEvent(e) {
    if (!toolJob || e.id !== toolJob.id) return;
    if (e.kind === 'tprogress') { $('#tBar').style.width = e.percent + '%'; $('#tResText').textContent = t('t_working') + ' ' + Math.round(e.percent) + ' %'; return; }
    const job = toolJob;
    toolJob = null;
    $('#tBarBox').hidden = true;
    if (!e.ok) { $('#tResText').textContent = e.canceled ? t('t_canceled') : t('t_fail'); $('#tResBtns').innerHTML = ''; return; }
    $('#tResText').textContent = t('t_done_' + job.kind) || t('t_done');
    $('#tResPath').textContent = e.path.split(/[\\/]/).pop();
    $('#tResBtns').innerHTML = `<button class="ib g-blue" id="tOpen"><svg><use href="#i-open"/></svg>${t('open')}</button><button class="ib g-violet" id="tShow"><svg><use href="#i-folder"/></svg>${t('show_folder')}</button>`;
    $('#tOpen').onclick = () => api.openPath(e.path);
    $('#tShow').onclick = () => reveal(e.path);
    if (['clip', 'audio', 'enhance', 'speed'].includes(job.kind)) addHistory({ id: Date.now(), title: e.path.split(/[\\/]/).pop().replace(/\.[^.]+$/, ''), path: e.path, audio: job.kind === 'audio' || tool.audio, date: Date.now(), url: '' });
    if (api.real) api.notify('NJ Video', t('t_done'));
  }



  // ---------- Bilder aus Beiträgen (1.4) ----------
  const POST_HOSTS = ['instagram.com', 'facebook.com', 'fb.watch', 'fb.com', 'threads.net', 'x.com', 'twitter.com', 'pinterest.', 'pin.it'];
  const isPost = (u) => POST_HOSTS.some((h) => u.includes(h));
  function updateImgBtn() { $('#btnImages').hidden = !findUrls(linkEl.value).some(isPost); }
  linkEl.addEventListener('input', updateImgBtn);
  setInterval(updateImgBtn, 1500);
  $('#btnImages').addEventListener('click', async () => {
    const urls = findUrls(linkEl.value).filter(isPost);
    if (!urls.length) return;
    toast(t('img_loading'), 30000);
    let saved = [];
    for (const u of urls) { try { saved = saved.concat(await api.images(u)); } catch {} }
    if (!saved.length) return toast(t('img_none'), 5000);
    toast(t('img_saved', { n: saved.length }), 5000);
    reveal(saved[0]);
  });

  // ---------- 1.13: Pinterest-Pinnwand (Entwurf „ب“) ----------
  const isPinBoard = (u) => { try { const x = new URL(u); if (!/(^|\.)pinterest\./i.test(x.hostname) && !/pin\.it$/i.test(x.hostname)) return false; if (/pin\.it$/i.test(x.hostname)) return true; const seg = x.pathname.split('/').filter(Boolean); return seg.length >= 2 && seg.length <= 3 && !['pin', 'search', 'ideas', 'today', '_', 'explore', 'business', 'settings', 'categories', 'topics', 'pin-builder', 'resource', 'news_hub', 'login', 'signup', 'videos'].includes(seg[0].toLowerCase()) && !['_saved', '_created', 'pins', 'boards'].includes(seg[1].toLowerCase()); } catch { return false; } };
  let pinJob = null;
  async function pinBoardDialog(url) {
    dialog(`<b>📌 Pinterest</b><div class="muted" id="pinMsg" style="margin-top:10px">${t('pin_reading')}</div><div class="bar ind" style="margin-top:8px"><i></i></div>`, [[t('cancel'), null]]);
    let board;
    try { board = await api.pinterest(url); } catch { board = null; }
    if ($('#dlg').hidden) return;
    if (!board || !board.pins || !board.pins.length) { $('#dlgBody').innerHTML = `<b>📌 Pinterest</b><p style="margin-top:10px">${t('pin_failed')}</p>`; addCloseBtn(); return; }
    const pins = board.pins;
    const picked = new Set(pins.map((p) => p.id));
    const grid = () => pins.map((p) => `<button class="pin ${picked.has(p.id) ? 'on' : ''}" data-id="${esc(p.id)}">${p.thumb ? `<img src="${esc(p.thumb)}" loading="lazy" alt="">` : ''}${p.video || p.ytdlp ? '<span class="pv">▶</span>' : ''}<span class="pc">${picked.has(p.id) ? '✓' : ''}</span></button>`).join('');
    const head = () => `<div class="pinhead"><span class="muted">${t('pin_picked', { a: picked.size, b: pins.length })}</span><button class="pill" id="pinAll">${t(picked.size === pins.length ? 'pin_none' : 'pin_all')}</button></div>`;
    dialog(`<b dir="auto">📌 ${esc(board.name)}</b><div id="pinHead">${head()}</div><div class="pingrid" id="pinGrid">${grid()}</div>
      <p class="muted" style="text-align:center;margin-top:6px">${t('pin_hint')}</p>
      <div id="pinProg" hidden style="margin-top:10px"><div class="muted" id="pinText"></div><div class="bar"><i id="pinBar" style="width:0%"></i></div></div>`,
      [['📥 ' + t('pin_save_n', { n: picked.size }), async () => {
        const sel = pins.filter((p) => picked.has(p.id));
        if (!sel.length) return 'keep';
        $('#dlgBtns').innerHTML = '';
        $('#pinProg').hidden = false;
        $('#pinText').textContent = t('pin_saving', { a: 0, b: sel.length });
        pinJob = { id: 'p' + Date.now(), n: sel.length };
        // Videos nur als HLS → normaler Download über yt-dlp
        sel.filter((p) => p.ytdlp).forEach((p) => enqueue({ url: 'https://www.pinterest.com/pin/' + p.id + '/', audio: false, quality: String(store.get('quality', '720')), format: '', subs: false, playlist: false }));
        try { await api.pinSave(pinJob.id, board.name, sel); } catch (e) { $('#pinText').textContent = t('pin_failed'); addCloseBtn(); }
        return 'keep';
      }], [t('cancel'), null]], true);
    const saveBtn = $('#dlgBtns button');
    const refresh = () => { $('#pinHead').innerHTML = head(); $('#pinGrid').innerHTML = grid(); saveBtn.textContent = '📥 ' + t('pin_save_n', { n: picked.size }); saveBtn.disabled = !picked.size; };
    $('#pinGrid').addEventListener('click', (e) => { const b = e.target.closest('.pin'); if (!b) return; picked.has(b.dataset.id) ? picked.delete(b.dataset.id) : picked.add(b.dataset.id); refresh(); });
    $('#pinHead').addEventListener('click', (e) => { if (!e.target.closest('#pinAll')) return; if (picked.size === pins.length) picked.clear(); else pins.forEach((p) => picked.add(p.id)); refresh(); });
  }
  function onPinEvent(e) {
    if (!pinJob || e.id !== pinJob.id) return;
    if (e.kind === 'pprogress') { $('#pinBar').style.width = e.percent + '%'; $('#pinText').textContent = t('pin_saving', { a: Math.round(e.percent * pinJob.n / 100), b: pinJob.n }); return; }
    pinJob = null;
    $('#pinBar').style.width = '100%';
    $('#pinText').textContent = t('pin_done', { n: e.title || 0 });
    const box = $('#dlgBtns');
    box.innerHTML = '';
    [[t('show_folder'), () => api.openPath(e.path)], [t('close'), null]].forEach(([l, fn], i) => {
      const b = document.createElement('button');
      b.className = i ? 'ghost' : 'primary';
      b.textContent = l;
      b.onclick = () => { $('#dlg').hidden = true; if (fn) fn(); };
      box.appendChild(b);
    });
  }

  // ---------- Tresor (1.4) ----------
  let vaultPw = '';
  async function renderVault() {
    const has = await api.vaultState().catch(() => false);
    const gate = $('#vaultGate');
    $('#vaultList').hidden = !vaultPw;
    $('#vaultActions').hidden = !vaultPw;
    gate.hidden = !!vaultPw;
    if (!vaultPw) {
      $('#vaultPw').value = ''; $('#vaultPw2').value = '';
      $('#vaultPw2').hidden = has;
      $('#vaultGateTitle').textContent = has ? t('vault_locked') : t('vault_create');
      $('#vaultGateHint').textContent = has ? t('vault_enter') : t('vault_create_d');
      $('#vaultPw').placeholder = t('vault_pw');
      $('#vaultPw2').placeholder = t('vault_pw2');
      $('#vaultGo').textContent = has ? t('vault_open') : t('vault_create_btn');
      $('#vaultInfo').textContent = '';
      setTimeout(() => $('#vaultPw').focus(), 50);
      return;
    }
    const list = await api.vaultList(vaultPw).catch(() => []);
    $('#vaultInfo').textContent = t('vault_count', { n: list.length, s: fmtSize(list.reduce((a, e) => a + e.size, 0)) || '0 KB' });
    $('#vaultList').innerHTML = list.length ? list.map((e, i) => {
      const k = /\.(jpe?g|png|webp|gif)$/i.test(e.name) ? '🖼️' : /\.(mp3|m4a|ogg|opus|wav|flac)$/i.test(e.name) ? '🎵' : '🎬';
      return `<div class="glass item vitem"><div class="vt">${k}</div><div class="grow"><div class="it" dir="auto">${esc(e.name)}</div><div class="st">${fmtSize(e.size)}</div></div>
        <div class="ibtns"><button class="ib g-blue" data-o="${i}" title="${t('open')}"><svg><use href="#i-play"/></svg></button>
        <button class="ib g-teal" data-r="${i}" title="${t('vault_restore')}"><svg><use href="#i-open"/></svg></button>
        <button class="ib g-rose" data-d="${i}" title="${t('delete_entry')}"><svg><use href="#i-trash"/></svg></button></div></div>`;
    }).join('') : `<div class="empty glass"><span class="gi g-navy lg"><svg><use href="#i-lock"/></svg></span><b>${t('vault_empty')}</b></div>`;
    $$('#vaultList [data-o]').forEach((b) => (b.onclick = () => { const e = list[+b.dataset.o]; /\.(mp4|mkv|webm|mov|mp3|m4a)$/i.test(e.name) ? openPlayer(e.path, e.name) : api.openPath(e.path); }));
    $$('#vaultList [data-r]').forEach((b) => (b.onclick = async () => { const p = await api.vaultRestore(vaultPw, list[+b.dataset.r].id).catch(() => null); toast(p ? t('vault_restored') : t('t_fail')); renderVault(); }));
    $$('#vaultList [data-d]').forEach((b) => (b.onclick = () => {
      const e = list[+b.dataset.d];
      dialog(`<b>${t('vault_del_q')}</b><p class="muted" dir="auto" style="margin-top:8px">${esc(e.name)}</p>`, [[t('confirm'), async () => { await api.vaultDelete(vaultPw, e.id).catch(() => {}); renderVault(); }], [t('cancel'), null]]);
    }));
  }
  async function vaultGo() {
    const pw = $('#vaultPw').value;
    const has = await api.vaultState().catch(() => false);
    if (!has) {
      if (pw.length < 4) return toast(t('vault_short'));
      if (pw !== $('#vaultPw2').value) return toast(t('vault_mismatch'));
      try { await api.vaultSetPw(pw); } catch (e) { return toast(t('t_fail')); }
    }
    try { await api.vaultList(pw); vaultPw = pw; renderVault(); } catch { toast(t('vault_wrong')); $('#vaultPw').value = ''; }
  }
  $('#vaultGo').addEventListener('click', vaultGo);
  ['#vaultPw', '#vaultPw2'].forEach((s) => $(s).addEventListener('keydown', (e) => { if (e.key === 'Enter') vaultGo(); }));
  $('#vaultLock').addEventListener('click', () => { vaultPw = ''; renderVault(); });
  $('#vaultAdd').addEventListener('click', async () => {
    const p = await api.pickFile([{ name: 'Media', extensions: ['mp4', 'mkv', 'webm', 'mov', 'mp3', 'm4a', 'ogg', 'opus', 'wav', 'jpg', 'jpeg', 'png', 'webp', 'gif'] }]).catch(() => null);
    if (!p) return;
    await vaultAddPath(p);
  });
  async function vaultAddPath(p) {
    try {
      await api.vaultAdd(vaultPw, p);
      const h = history.find((x) => x.path === p);
      if (h) { history = history.filter((x) => x !== h); store.set('history', history); renderHistory(); }
      toast(t('vault_moved'));
    } catch { toast(t('t_fail')); }
    renderVault();
  }

  // ---------- Aufräumen (1.4) ----------
  let cleanRes = null;
  const CLEAN_CATS = [['duplicates', true], ['temp', true], ['large', false], ['old', false], ['missing', true]];
  const cleanSel = Object.fromEntries(CLEAN_CATS);
  async function runCleanScan() {
    cleanRes = null;
    $('#cleanSize').textContent = '…'; $('#cleanSub').textContent = t('clean_scanning'); $('#cleanCats').innerHTML = '';
    const dirs = [...new Set([info.videoDir, info.audioDir, info.videoDir.replace(/[\\/][^\\/]+$/, '')].filter(Boolean))];
    try { cleanRes = await api.cleanScan(dirs, history.map((h) => h.path).filter(Boolean)); } catch { cleanRes = { duplicates: [], temp: [], large: [], old: [], missing: [] }; }
    renderClean();
  }
  const catSize = (k) => k === 'missing' ? 0 : (cleanRes[k] || []).filter((i) => !i.keep).reduce((a, i) => a + i.size, 0);
  function renderClean() {
    if (!cleanRes) return;
    const total = CLEAN_CATS.reduce((a, [k]) => a + catSize(k), 0);
    const sel = CLEAN_CATS.filter(([k]) => cleanSel[k]).reduce((a, [k]) => a + catSize(k), 0);
    $('#cleanSize').textContent = fmtSize(sel) || '0 KB';
    $('#cleanSub').textContent = t('clean_possible');
    $('#cleanRing').style.setProperty('--p', (total ? Math.max(3, (sel / total) * 100) : 0) + '%');
    $('#cleanCats').innerHTML = CLEAN_CATS.map(([k]) => {
      const items = k === 'missing' ? cleanRes.missing.map((p) => ({ path: p, size: 0 })) : cleanRes[k];
      const n = items.filter((i) => !i.keep).length;
      const files = items.slice(0, 60).map((i) => `<div><span class="tagk ${i.keep ? 'k' : ''}">${i.keep ? t('clean_keep') : t('clean_rm')}</span><span class="grow ellip" dir="auto">${esc(i.path.split(/[\\/]/).pop())}</span>${i.size ? `<small dir="ltr">${fmtSize(i.size)}</small>` : ''}</div>`).join('');
      return `<div class="ccat"><label class="row"><span class="sw"><input type="checkbox" data-k="${k}" ${cleanSel[k] && n ? 'checked' : ''} ${n ? '' : 'disabled'}><i></i></span>
        <div class="grow"><b>${t('clean_' + k)}</b><small>${t('clean_' + k + '_d', { n })}</small></div><b dir="ltr">${k === 'missing' ? n : fmtSize(catSize(k)) || '0 KB'}</b></label>
        ${n ? `<details><summary class="muted small" style="padding:0 12px 8px;cursor:pointer">${t('clean_show')}</summary><div class="files">${files}</div></details>` : ''}</div>`;
    }).join('');
    $$('#cleanCats input[data-k]').forEach((c) => (c.onchange = () => { cleanSel[c.dataset.k] = c.checked; renderClean(); }));
    $('#cleanGo').textContent = t('clean_go', { s: fmtSize(sel) || '0 KB' });
  }
  $('#cleanRescan').addEventListener('click', runCleanScan);
  $('#cleanGo').addEventListener('click', async () => {
    if (!cleanRes) return;
    const paths = CLEAN_CATS.filter(([k]) => cleanSel[k] && k !== 'missing').flatMap(([k]) => cleanRes[k].filter((i) => !i.keep).map((i) => i.path));
    if (cleanSel.missing && cleanRes.missing.length) {
      const miss = new Set(cleanRes.missing);
      history = history.filter((h) => !miss.has(h.path)); store.set('history', history); renderHistory();
    }
    let freed = 0;
    if (paths.length) { try { const r = await api.cleanDelete(paths, $('#cleanRecycle').checked); freed = r.freed; } catch {} }
    toast(t('clean_done', { s: fmtSize(freed) || '0 KB' }), 5000);
    runCleanScan();
  });

  // ---------- Dialoge ----------
  function dialog(html, buttons, locked) {
    $('#dlgBody').innerHTML = html;
    const box = $('#dlgBtns');
    box.innerHTML = '';
    buttons.forEach(([label, fn], i) => {
      const b = document.createElement('button');
      b.className = i === 0 ? 'primary' : 'ghost';
      b.textContent = label;
      b.onclick = async () => {
        const r = fn ? await fn() : null;
        if (r !== 'keep') $('#dlg').hidden = true;
      };
      box.appendChild(b);
    });
    $('#dlg').hidden = false;
    $('#dlg').onclick = (e) => { if (!locked && e.target.id === 'dlg') $('#dlg').hidden = true; };
  }
  function consentDialog() {
    const items = ['consent_1', 'consent_2', 'consent_3', 'consent_4'].map((k) => `<li>${t(k)}</li>`).join('');
    dialog(`<div class="consent"><div class="shield"><span class="gi g-teal lg"><svg><use href="#i-shield"/></svg></span></div>
      <h2 style="text-align:center">${t('consent_title')}</h2><ul>${items}</ul>
      <label class="row opt"><span class="sw"><input type="checkbox" id="consentOk"><i></i></span><b class="grow">${t('consent_check')}</b></label>
      <div class="links"><button id="cTerms">${t('disclaimer_title')}</button><button id="cPriv">${t('privacy_title')}</button></div></div>`,
      [[t('consent_start'), () => {
        if (!$('#consentOk').checked) { toast(t('consent_tick')); return 'keep'; }
        if (!store.get('disclaimer', false)) store.set('seenVersion', info.version);
        store.set('disclaimer', true);
        store.set('consent2', true);
        store.set('consentDate', new Date().toISOString());
        renderSettings();
        setTimeout(startupDialogs, 50);
      }]], true);
    $('#cTerms').onclick = () => toast(t('disclaimer'), 12000);
    $('#cPriv').onclick = () => toast(t('privacy'), 12000);
  }
  function startupDialogs() {
    if (!store.get('consent2', false)) return consentDialog();
    if (store.get('seenVersion', '') !== info.version) {
      const hl = t('whats_new_hl').split('\n').map((l) => l.split('|')).filter((x) => x.length === 3)
        .map(([e, a, b]) => `<div class="hl"><span>${esc(e)}</span><div><b>${esc(a)}</b><small>${esc(b)}</small></div></div>`).join('');
      dialog(`<h2 style="margin-bottom:2px">${t('whats_new_title', { v: info.version })}</h2><p class="muted" style="margin-bottom:10px">${t('wn_sub')}</p>
        <div class="hls">${hl}</div>
        <p class="pre" style="margin-top:12px">${esc(t('whats_new_body'))}</p>
        <div class="greet glg"><img src="assets/photo_small.jpg"><i>${t('greeting')}</i><b>${t('name')}</b></div>`,
        [[t('lets_go'), () => store.set('seenVersion', info.version)]], true);
    }
  }

  // ---------- Start ----------
  (async () => {
    applyTheme();
    try { info = { ...info, ...(await api.init()) }; } catch (e) { console.error(e); }
    // Gespeicherte Ordner nur verwenden, wenn sie gültig (absolut) sind
    const okDir = (d) => typeof d === 'string' && /^([a-zA-Z]:\\|\\\\|\/)/.test(d);
    const sv = store.get('videoDir', ''), sa = store.get('audioDir', '');
    if (okDir(sv)) info.videoDir = sv;
    if (okDir(sa)) info.audioDir = sa;
    applyLang();
    renderSettings();
    syncBehavior();
    startupDialogs();
    checkClipboard();
    // 1.7.0: Link aus der Browser-Erweiterung, mit dem die App gestartet wurde
    if (info.pendingLink) quick(info.pendingLink);
    if (api.real) checkUpdate(false);
  })();

  // ---------- 1.6: Fehler erklären ----------
  const ERR_RULES = [
    ['network', /unable to download webpage|timed out|getaddrinfo|connection (reset|refused|aborted)|network is unreachable|temporary failure|ssl|errno 1100[14]/i, false],
    ['bot', /not a bot|429|too many requests|rate.?limit/i, true],
    ['private', /private video|this video is private|login required|log in|sign in to|cookies/i, false],
    ['age', /age[- ]restrict|confirm your age|inappropriate for some users/i, false],
    ['removed', /video unavailable|has been removed|no longer available|does not exist|404/i, false],
    ['geo', /not available in your country|geo.?restrict|blocked it in your country/i, false],
    ['unsupported', /unsupported url|no video formats found|no suitable formats/i, true],
    ['storage', /no space left|disk full|errno 28/i, false],
    ['permission', /permission denied|access is denied|errno 13/i, false],
    ['outdated', /please update|signature extraction|nsig|unable to extract|player response|requested format is not available/i, true],
  ];
  function errInfo(text) {
    const r = ERR_RULES.find(([, re]) => re.test(text || ''));
    const k = r ? r[0] : 'unknown';
    return { reason: t('err_' + k), fix: t('err_' + k + '_fix'), upd: r ? r[2] : true };
  }
  const _renderDownloads = renderDownloads;
  renderDownloads = function () {
    _renderDownloads();
    downloads.filter((d) => d.state === 'error').forEach((d) => {
      const el = document.querySelector(`#dlList .item[data-id="${d.id}"] .grow`);
      if (!el) return;
      const e = errInfo(d.error);
      el.insertAdjacentHTML('beforeend', `<div class="errhint"><b>💡 ${esc(e.reason)}</b><small>${esc(e.fix)}</small>${e.upd ? `<span class="link" data-a="updretry">${t('err_update_retry')}</span>` : ''}</div>`);
    });
  };
  $('#dlList').addEventListener('click', async (e) => {
    const b = e.target.closest('[data-a="updretry"]');
    if (!b) return;
    const d = downloads.find((x) => x.id === b.closest('.item').dataset.id);
    toast(t('err_updating'), 30000);
    try { info.ytdlp = await api.updateYtdlp(); renderSettings(); toast(t('ytdlp_ok')); } catch { toast(t('ytdlp_fail')); }
    if (d) { d.state = 'waiting'; pump(); renderDownloads(); }
  });

  // ---------- 1.6: Schon geladen? ----------
  function normUrl(u) {
    try {
      const x = new URL(u.trim());
      const host = x.hostname.replace(/^(www|m|mobile)\./, '');
      if (host === 'youtu.be') return 'yt:' + x.pathname.slice(1);
      if (host.endsWith('youtube.com')) {
        const v = x.searchParams.get('v') || (x.pathname.match(/\/(shorts|live|embed)\/([^/?#]+)/) || [])[2];
        if (v) return 'yt:' + v;
      }
      return host + x.pathname.replace(/\/+$/, '') + (x.search && !/facebook|instagram|tiktok/.test(host) ? x.search : '');
    } catch { return (u || '').trim(); }
  }
  async function findDuplicate(url) {
    const n = normUrl(url);
    for (const h of history) {
      if (!h.path || !h.url || normUrl(h.url) !== n) continue;
      const f = await api.fileInfo(h.path).catch(() => null);
      if (f && f.exists) return h;
    }
    return null;
  }
  // Startknopf im Qualitätsblatt: zuerst prüfen, ob der Link schon geladen wurde
  const qStartBtn = $('#qStart');
  qStartBtn.addEventListener('click', async (e) => {
    if (qStartBtn.dataset.force) { delete qStartBtn.dataset.force; return; }
    if (sheetUrls.length !== 1) return;
    e.stopImmediatePropagation();
    const h = await findDuplicate(sheetUrls[0]);
    if (!h) { qStartBtn.dataset.force = '1'; qStartBtn.click(); return; }
    dialog(`<h2>🧠 ${t('dup_title')}</h2><p class="muted" dir="auto" style="margin-top:6px">${esc(h.title || '')}</p><p style="margin-top:6px">${t('dup_desc')}</p>`,
      [[t('dup_open'), () => { closeSheet(); openPlayer(h.path, h.title); }],
       [t('dup_again'), () => { qStartBtn.dataset.force = '1'; qStartBtn.click(); }],
       [t('cancel'), null]]);
  }, true);

  // ---------- 1.6: In deiner Sprache hören (Untertitel vorlesen) ----------
  const dub = { on: false, lang: store.get('dubLang', lang), cues: [], idx: -1, state: 'off' };
  function parseSubs(text) {
    const clean = (s) => s.replace(/<[^>]+>/g, '').replace(/&nbsp;/g, ' ').replace(/&amp;/g, '&').replace(/\{[^}]*\}/g, '').trim();
    const ts = (s) => { const m = s.trim().replace(',', '.').match(/(?:(\d+):)?(\d+):(\d+)\.(\d+)/); return m ? ((+m[1] || 0) * 3600 + +m[2] * 60 + +m[3] + +('0.' + m[4])) : 0; };
    const raw = [];
    (text || '').replace(/\r/g, '').split(/\n\n+/).forEach((blk) => {
      const lines = blk.split('\n');
      const i = lines.findIndex((l) => l.includes('-->'));
      if (i < 0) return;
      const [a, b] = lines[i].split('-->');
      const body = lines.slice(i + 1).map(clean).filter(Boolean);
      if (body.length) raw.push({ start: ts(a), end: ts(b), lines: body });
    });
    // rollende Auto-Untertitel: bereits gesprochene Zeilen entfernen
    const cues = [];
    let last = '';
    raw.forEach((c) => {
      const fresh = c.lines.filter((l) => l !== last && !last.endsWith(l));
      if (!fresh.length) return;
      last = c.lines[c.lines.length - 1];
      cues.push({ start: c.start, end: c.end, text: fresh.join(' ') });
    });
    // zu Sätzen zusammenfassen
    const out = [];
    let cur = null;
    cues.forEach((c) => {
      if (cur && c.start - cur.end < 1.2 && cur.end - cur.start < 6.5 && !/[.!?؟。]$/.test(cur.text)) { cur.text += ' ' + c.text; cur.end = c.end; }
      else { if (cur) out.push(cur); cur = { ...c }; }
    });
    if (cur) out.push(cur);
    return out;
  }
  const voiceFor = (l) => speechSynthesis.getVoices().find((v) => v.lang.toLowerCase().startsWith(l));
  function dubRender() {
    $('#dubSw').checked = dub.on;
    $$('#dubLangs button').forEach((b) => b.classList.toggle('on', b.dataset.l === dub.lang));
    $('#dubState').textContent = t('dub_' + dub.state);
    $('#dubVoice').hidden = dub.state !== 'novoice';
  }
  function dubStop(keepOn) {
    try { speechSynthesis.cancel(); } catch {}
    video.volume = 1;
    dub.cues = []; dub.idx = -1;
    if (!keepOn) { dub.on = false; dub.state = 'off'; }
    dubRender();
  }
  async function dubStart() {
    dubStop(true);
    dub.on = true;
    if (!('speechSynthesis' in window)) { dub.state = 'novoice'; return dubRender(); }
    if (!voiceFor(dub.lang)) { await new Promise((r) => setTimeout(r, 400)); }
    if (!voiceFor(dub.lang)) { dub.state = 'novoice'; return dubRender(); }
    dub.state = 'loading'; dubRender();
    const path = playerPath;
    const h = history.find((x) => x.path === path);
    try {
      const txt = await api.subs(path, (h && h.url) || '', dub.lang);
      if (path !== playerPath || !dub.on) return;
      dub.cues = parseSubs(txt);
      dub.state = dub.cues.length ? 'ready' : 'nosubs';
    } catch { dub.state = 'nosubs'; }
    if (dub.state === 'ready') video.volume = 0.22;
    dubRender();
  }
  video.addEventListener('timeupdate', () => {
    if (!dub.on || dub.state !== 'ready' || video.paused) return;
    const now = video.currentTime;
    const i = dub.cues.findIndex((c) => now >= c.start && now < c.end);
    if (i < 0 || i === dub.idx) return;
    dub.idx = i;
    const c = dub.cues[i];
    const u = new SpeechSynthesisUtterance(c.text);
    u.voice = voiceFor(dub.lang);
    u.lang = u.voice ? u.voice.lang : dub.lang;
    const dur = Math.max(0.5, c.end - c.start);
    u.rate = Math.min(1.75, Math.max(0.95, (c.text.length * 1000 / dur / 1000) / 14)) * (video.playbackRate || 1);
    speechSynthesis.cancel();
    speechSynthesis.speak(u);
  });
  video.addEventListener('pause', () => { if (dub.on) speechSynthesis.cancel(); });
  video.addEventListener('seeked', () => { dub.idx = -1; if (dub.on) speechSynthesis.cancel(); });
  $('#dubSw').addEventListener('change', (e) => (e.target.checked ? dubStart() : dubStop()));
  $$('#dubLangs button').forEach((b) => b.addEventListener('click', () => {
    dub.lang = b.dataset.l; store.set('dubLang', dub.lang);
    if (dub.on) dubStart(); else dubRender();
  }));
  $('#dubVoice').addEventListener('click', () => api.openUrl('ms-settings:speech').catch(() => toast(t('dub_voice_hint'), 9000)));
  const _stopPlayer = stopPlayer;
  stopPlayer = function () { dubStop(); _stopPlayer(); };
  try { speechSynthesis.getVoices(); speechSynthesis.onvoiceschanged = () => {}; } catch {}

  // ---------- 1.6: Akku-Schutz ----------
  let batteryPaused = [];
  if (navigator.getBattery) navigator.getBattery().then((bat) => {
    const check = () => {
      if (!store.get('batteryGuard', true)) return;
      if (!bat.charging && bat.level <= 0.15) {
        const run = downloads.filter((d) => d.state === 'running' || d.state === 'waiting');
        if (!run.length) return;
        run.forEach((d) => { if (d.state === 'waiting') d.state = 'paused'; else { d.pausing = true; api.cancel(d.id); } });
        batteryPaused = run.map((d) => d.id);
        api.notify('NJ Video', t('battery_paused'));
        renderDownloads();
      } else if ((bat.charging || bat.level >= 0.2) && batteryPaused.length) {
        downloads.filter((d) => batteryPaused.includes(d.id) && d.state === 'paused').forEach((d) => (d.state = 'waiting'));
        batteryPaused = [];
        api.notify('NJ Video', t('battery_resumed'));
        pump(); renderDownloads();
      }
    };
    bat.addEventListener('levelchange', check);
    bat.addEventListener('chargingchange', check);
  }).catch(() => {});
  $('#batteryGuard').checked = store.get('batteryGuard', true);
  $('#batteryGuard').addEventListener('change', (e) => store.set('batteryGuard', e.target.checked));

  // ---------- 1.6: NJ Video teilen + anonyme Zählung (nur mit Zustimmung) ----------
  const SITE = 'https://nawrasjessri.github.io/NJ-Video/';
  function shareApp() {
    dialog(`<div style="text-align:center"><h2>${t('share_app')}</h2><p class="muted" style="margin:4px 0 12px">${t('share_app_desc')}</p>
      <img src="assets/qr.png" alt="QR" style="width:220px;height:220px;border-radius:16px;background:#fff;padding:8px">
      <div dir="ltr" style="margin-top:10px;font-weight:700">${SITE.replace('https://', '')}</div></div>`,
      [[t('copy_link'), async () => { try { await navigator.clipboard.writeText(t('share_msg') + '\n' + SITE); toast(t('copied')); } catch {} return 'keep'; }],
       [t('open_site'), () => api.openUrl(SITE)], [t('close'), null]]);
  }
  $('#shareApp').addEventListener('click', shareApp);

  // ---------- 1.7: Browser-Erweiterung für Chrome/Edge ----------
  const EXT_URL = 'https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Browser-Extension.zip';
  function browserExt() {
    const steps = [1, 2, 3, 4].map((i) => `<li style="margin:6px 0">${t('ext_step' + i)}</li>`).join('');
    dialog(`<h2>🧩 ${t('ext_title')}</h2><p class="muted" style="margin:4px 0 10px">${t('ext_desc')}</p><ol style="padding-inline-start:20px;margin:0">${steps}</ol>`,
      [[t('ext_download'), () => api.openUrl(EXT_URL)],
       [t('ext_copy'), async () => { try { await navigator.clipboard.writeText('chrome://extensions'); toast(t('copied')); } catch {} return 'keep'; }],
       [t('close'), null]]);
  }
  $('#browserExt').addEventListener('click', browserExt);
  const STATS_NS = 'https://abacus.jasoncameron.dev/hit/njvideo-nawras/';
  async function statsPing() {
    if (store.get('stats', null) !== true) return;
    const pad = (n) => String(n).padStart(2, '0');
    const d = new Date();
    const ym = d.getUTCFullYear() + pad(d.getUTCMonth() + 1);
    const keys = ['w-install', 'w-d-' + ym + pad(d.getUTCDate()), 'w-m-' + ym, 'w-v-' + info.version, 'w-l-' + lang + '-' + ym];
    const sent = store.get('statsSent', []);
    for (const k of keys.filter((k) => !sent.includes(k))) {
      try { const r = await fetch(STATS_NS + k, { cache: 'no-store', credentials: 'omit' }); if (r.ok) sent.push(k); } catch {}
    }
    store.set('statsSent', [...new Set(['w-install', ...sent.slice(-40)])].filter((k) => k !== 'w-install' || sent.includes('w-install')));
  }
  function statsAsk() {
    dialog(`<h2>📊 ${t('stats_title')}</h2><p style="margin-top:8px">${t('stats_desc')}</p>`,
      [[t('stats_yes'), () => { store.set('stats', true); renderSettings(); statsPing(); }],
       [t('stats_no'), () => { store.set('stats', false); renderSettings(); }]], true);
  }
  $('#statsSw').addEventListener('change', (e) => { store.set('stats', e.target.checked); if (e.target.checked) statsPing(); });
  const _renderSettings = renderSettings;
  renderSettings = function () { _renderSettings(); $('#statsSw').checked = store.get('stats', null) === true; };
  const _startupDialogs = startupDialogs;
  startupDialogs = function () {
    const hadDialog = !store.get('consent2', false) || store.get('seenVersion', '') !== info.version;
    _startupDialogs();
    if (!hadDialog && store.get('stats', null) === null) statsAsk();
  };
  setTimeout(statsPing, 4000);
  setInterval(statsPing, 6 * 3600 * 1000);

  // Für die Vorschau
  // ---------- 1.5: Für Status teilen, Tempo, Bild für Bild ----------
  $$('#tSeg button, #tSpd button').forEach((b) => b.addEventListener('click', () => { b.parentElement.querySelectorAll('button').forEach((x) => x.classList.toggle('on', x === b)); }));
  $('#tSplitGo').addEventListener('click', () => runTool('split'));
  $('#tSpeedGo').addEventListener('click', () => runTool('speed'));
  const stepFrame = (d) => { tv.pause(); tv.currentTime = Math.max(0, Math.min((tv.duration || 0), tv.currentTime + d)); };
  $('#tFm').addEventListener('click', () => stepFrame(-1 / 30));
  $('#tFp').addEventListener('click', () => stepFrame(1 / 30));

  // ---------- 1.5: Smarter Link ----------
  const AUDIO_HOSTS = ['soundcloud.com', 'anghami.com', 'mixcloud.com', 'audiomack.com', 'bandcamp.com', 'music.youtube.com', 'podcasts.'];
  const SHORT_HINTS = ['/shorts/', 'tiktok.com', '/reel/', '/reels/', 'fb.watch', '/stories/', 'likee', 'snapchat.com/spotlight'];
  function smartKind(urls) {
    const u = urls[0];
    if (!u) return null;
    if (isPinBoard(u)) return ['📌', 'pin'];
    if (urls.some((x) => x.includes('list=') || /\/playlist/i.test(x))) return ['📃', 'playlist'];
    if (AUDIO_HOSTS.some((h) => u.toLowerCase().includes(h))) return ['🎵', 'audio'];
    if (SHORT_HINTS.some((h) => u.toLowerCase().includes(h))) return ['📱', 'short'];
    if (isPost(u)) return ['🖼️', 'post'];
    return ['🎬', 'video'];
  }
  const MUSIC_HOSTS = ['open.spotify.com', 'spotify.link', 'deezer.com', 'deezer.page.link', 'dzr.page.link', 'anghami.com', 'music.apple.com'];
  const isMusicService = (u) => MUSIC_HOSTS.some((h) => (u || '').toLowerCase().includes(h));
  let matchFor = '', matchRes = null;
  const matchLabel = (r) => (r.artist ? r.artist + ' – ' : '') + r.title;
  async function updateMatch(u) {
    matchFor = u; matchRes = null;
    $('#smartT').textContent = t('match_loading');
    $('#smartS').textContent = u;
    try {
      const r = await api.match(u);
      if (matchFor !== u) return;
      matchRes = r;
      $('#smartT').textContent = matchLabel(r);
      $('#smartS').textContent = t('match_d', { s: r.service });
    } catch {
      if (matchFor !== u) return;
      $('#smartT').textContent = t('match_fail');
      $('#smartS').textContent = t('match_fail_d');
    }
  }
  function startMatch() {
    if (!matchRes) return;
    const q = ((matchRes.artist || '') + ' ' + matchRes.title + ' audio').trim();
    enqueue({ url: 'ytsearch1:' + q, audio: true, quality: '0', format: store.get('aformat', 'mp3'), subs: false, playlist: false });
    linkEl.value = ''; matchFor = ''; matchRes = null;
    updateLinkInfo(); updateSmart();
    toast(t('added')); show('downloads');
  }
  let smartNow = null;
  function updateSmart() {
    const k = smartKind(findUrls(linkEl.value));
    smartNow = k && k[1];
    $('#smart').hidden = !k;
    if (!k) return;
    const u0 = findUrls(linkEl.value)[0];
    const goLabel = $('#smartGo span');
    if (isMusicService(u0)) {
      smartNow = 'match';
      $('#smartE').textContent = '🎯';
      goLabel.textContent = t('match_go');
      if (u0 !== matchFor) updateMatch(u0);
      else if (matchRes) { $('#smartT').textContent = matchLabel(matchRes); $('#smartS').textContent = t('match_d', { s: matchRes.service }); }
      return;
    }
    matchFor = '';
    goLabel.textContent = t(smartNow === 'pin' ? 'pin_open' : 'smart_go');
    $('#smartE').textContent = k[0];
    $('#smartT').textContent = t('smart_' + k[1]);
    $('#smartS').textContent = t('smart_' + k[1] + '_d');
  }
  linkEl.addEventListener('input', updateSmart);
  setInterval(updateSmart, 1500);
  $('#smartGo').addEventListener('click', () => smartNow === 'pin' ? pinBoardDialog(findUrls(linkEl.value)[0]) : (smartNow === 'match' ? startMatch() : (smartNow === 'audio' ? $('#btnAudio') : $('#btnVideo')).click()));

  const _applyLang = applyLang;
  applyLang = function () { _applyLang(); updateSmart(); dubRender(); };

  window.NJ_DEMO = { show, enqueue, fail: (msg) => { const d = downloads[0]; if (d) { if (d.state === 'running') api.cancel(d.id); setTimeout(() => onEvent({ id: d.id, kind: 'done', ok: false, error: msg }), 50); } }, parseSubs, errInfo, normUrl, shareApp, statsAsk, setLang: (l) => { lang = l; applyLang(); }, history: (h) => { history = h; renderHistory(); renderFavorites(); }, favs: (ids) => { favs = new Set(ids); renderHistory(); renderFavorites(); }, closeDialog: () => ($('#dlg').hidden = true), openSheet, openPlayer, openTools, consentDialog, toolEvent: onToolEvent, runTool, compressDialog, pinBoardDialog };
})();
