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

  let info = { videoDir: '', audioDir: '', ytdlp: '', version: '1.3.0', portable: false };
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
  }
  matchMedia('(prefers-color-scheme: dark)').addEventListener('change', applyTheme);

  // ---------- Navigation ----------
  function show(view) {
    if (currentView === 'player' && view !== 'player') stopPlayer();
    if (currentView === 'tools' && view !== 'tools') $('#tVideo').pause();
    if (view === 'tools') renderRecent();
    if (view === 'library') renderLibrary();
    if (view === 'phone') startPhone();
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
  api.onQuick((q) => {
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
  });
  api.onHidden(() => {
    if (!store.get('bgHint', false)) { store.set('bgHint', true); api.notify('NJ Video', t('notif_bg')); }
  });

  // ---------- Downloads ----------
  function enqueue(job) {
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
        <div class="thumb ${d.audio ? 'au' : ''}"><svg><use href="#i-${d.audio ? 'audio' : 'video'}"/></svg></div>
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
  function compressDialog(h) {
    let height = 480;
    const render = () => $$('#cmpChoices button').forEach((b) => b.classList.toggle('on', +b.dataset.h === height));
    dialog(`<b>${t('compress')}</b><div class="muted" dir="auto" style="margin:4px 0 10px">${esc(h.title)}</div>
      <p class="muted" style="margin-bottom:10px">${t('compress_desc')}</p>
      <div class="choices" id="cmpChoices" style="grid-template-columns:1fr 1fr"><button data-h="480">480p<small>${t('compress_small')}</small></button><button data-h="720">720p<small>${t('compress_mid')}</small></button></div>
      <div id="cmpProg" hidden style="margin-top:12px"><div class="muted" id="cmpText"></div><div class="bar"><i id="cmpBar" style="width:0%"></i></div></div>`,
      [[t('compress_start'), async () => {
        $('#dlg').hidden = false;
        $('#dlgBtns').innerHTML = '';
        $('#cmpProg').hidden = false;
        $('#cmpText').textContent = t('compressing');
        compressJob = { id: 'c' + Date.now(), h, before: h.size || 0 };
        try { await api.compress(compressJob.id, h.path, height); } catch (e) { $('#cmpText').textContent = t('compress_fail') + ' ' + e; }
        return 'keep';
      }], [t('cancel'), null]]);
    render();
    $('#cmpChoices').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) { height = +b.dataset.h; render(); } });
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
  }
  function stopPlayer() { if (playerPath) savePos(); video.pause(); video.removeAttribute('src'); video.load(); playerPath = ''; }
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
    if (k === 'enhance') return;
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
    const opts = { start: a, end: b, noise: $('#tNoise').checked, level: $('#tLevel').checked, speech: $('#tSpeech').checked };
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
    if (['clip', 'audio', 'enhance'].includes(job.kind)) addHistory({ id: Date.now(), title: e.path.split(/[\\/]/).pop().replace(/\.[^.]+$/, ''), path: e.path, audio: job.kind === 'audio' || tool.audio, date: Date.now(), url: '' });
    if (api.real) api.notify('NJ Video', t('t_done'));
  }


  // ---------- Hörbibliothek (1.3) ----------
  const CATS = ['lesson', 'nasheed', 'quran', 'story'];
  const CAT_EMOJI = { lesson: '📚', nasheed: '🎵', quran: '📖', story: '🧸', '': '🎧' };
  const CAT_BG = { lesson: 'g-blue', nasheed: 'g-gold', quran: 'g-teal', story: 'g-rose', '': 'g-violet' };
  let libFilter = '*';
  const libCat = () => store.get('libCat', {});
  const catLabel = (c) => (c === '' ? t('cat_none') : CATS.includes(c) ? t('cat_' + c) : c);
  const allCats = () => [...CATS, ...store.get('libCustom', [])];
  function libItems() {
    const m = libCat();
    return history.filter((h) => h.path && (h.audio || h.path in m));
  }
  function renderLibrary() {
    const m = libCat();
    const items = libItems();
    const list = libFilter === '*' ? items : items.filter((h) => (m[h.path] || '') === libFilter);
    $('#libCount').textContent = t('lib_count', { n: items.length });
    const chip = (v, label) => `<button data-c="${esc(v)}" class="${libFilter === v ? 'on' : ''}">${esc(label)}</button>`;
    $('#libCats').innerHTML = chip('*', t('all')) + allCats().map((c) => chip(c, (CAT_EMOJI[c] || '🏷️') + ' ' + catLabel(c))).join('') + `<button data-add="1">+ ${t('cat_add')}</button>`;
    $$('#libCats button').forEach((b) => (b.onclick = () => {
      if (b.dataset.add) {
        dialog(`<b>${t('cat_add')}</b><input id="newCat" class="pill" style="width:100%;margin-top:10px;padding:10px" maxlength="24">`,
          [[t('save'), () => { const n = ($('#newCat').value || '').trim(); if (n && !allCats().includes(n)) { store.set('libCustom', [...store.get('libCustom', []), n]); } renderLibrary(); }], [t('cancel'), null]]);
        return;
      }
      libFilter = b.dataset.c;
      renderLibrary();
    }));
    $('#libEmpty').hidden = list.length > 0;
    const pos = store.get('pos', {});
    $('#libList').innerHTML = list.map((h, i) => {
      const c = m[h.path] || '';
      const opts = ['', ...allCats()].map((k) => `<option value="${esc(k)}" ${k === c ? 'selected' : ''}>${esc((CAT_EMOJI[k] || '🏷️') + ' ' + catLabel(k))}</option>`).join('');
      return `<div class="glass item libitem ${aud.path === h.path ? 'playing' : ''}" data-i="${i}">
        <div class="cat ${CAT_BG[c] || 'g-violet'}">${CAT_EMOJI[c] || '🏷️'}</div>
        <div class="grow"><div class="it" dir="auto">${esc(h.title)}</div><div class="st">${esc(catLabel(c))}${pos[h.path] ? ' · ' + t('lib_resume', { t: fmtTime(pos[h.path]) }) : ''}</div></div>
        <select title="${t('cat_move')}">${opts}</select>
        <button class="ib g-blue" data-a="play"><svg><use href="#i-play"/></svg></button></div>`;
    }).join('');
    $$('#libList .libitem').forEach((el) => {
      const h = list[+el.dataset.i];
      el.querySelector('select').onchange = (e) => { const mm = libCat(); mm[h.path] = e.target.value; store.set('libCat', mm); renderLibrary(); };
      el.querySelector('[data-a=play]').onclick = () => playAudio(list, +el.dataset.i);
    });
  }
  // globaler Audio-Player
  const au = $('#abAudio');
  let aud = { list: [], i: 0, path: '', sleep: 0, sleepTimer: null, endOfTrack: false };
  $('#abSleep').innerHTML = [['0', 'sleep_off'], ['15', ''], ['30', ''], ['45', ''], ['60', ''], ['-1', 'sleep_end']]
    .map(([v, k]) => `<option value="${v}">⏱ ${k ? t(k) : v + ' min'}</option>`).join('');
  function saveAudPos() {
    if (!aud.path) return;
    const pos = store.get('pos', {});
    const keep = au.currentTime > 5 && (!au.duration || au.currentTime < au.duration - 5);
    if (keep) pos[aud.path] = au.currentTime; else delete pos[aud.path];
    store.set('pos', pos);
  }
  function playAudio(list, i) {
    if (currentView === 'player') stopPlayer();
    saveAudPos();
    aud.list = list; aud.i = i;
    const h = list[i];
    aud.path = h.path;
    au.src = api.fileSrc(h.path);
    const at = store.get('pos', {})[h.path];
    if (at) au.addEventListener('loadedmetadata', () => { au.currentTime = at; }, { once: true });
    au.playbackRate = +$('#abSpeed').value;
    au.play().catch(() => {});
    $('#abar').hidden = false;
    $('#abTitle').textContent = h.title;
    $('#abSub').textContent = catLabel(libCat()[h.path] || '') + (list.length > 1 ? ' · ' + t('lib_of', { a: i + 1, b: list.length }) : '');
    renderLibrary();
  }
  au.addEventListener('play', () => ($('#abPlay').innerHTML = '<svg><use href="#i-pause"/></svg>'));
  au.addEventListener('pause', () => { $('#abPlay').innerHTML = '<svg><use href="#i-play"/></svg>'; saveAudPos(); });
  au.addEventListener('timeupdate', () => {
    if (au.duration) $('#abSeek').value = (au.currentTime / au.duration) * 1000;
    if (Math.floor(au.currentTime) % 5 === 0) saveAudPos();
  });
  au.addEventListener('ended', () => {
    const pos = store.get('pos', {}); delete pos[aud.path]; store.set('pos', pos);
    if (aud.endOfTrack) { aud.endOfTrack = false; $('#abSleep').value = '0'; return; }
    if (aud.i + 1 < aud.list.length) playAudio(aud.list, aud.i + 1);
  });
  $('#abSeek').addEventListener('input', (e) => { if (au.duration) au.currentTime = (e.target.value / 1000) * au.duration; });
  $('#abPlay').onclick = () => (au.paused ? au.play() : au.pause());
  $('#abBack').onclick = () => (au.currentTime = Math.max(0, au.currentTime - 15));
  $('#abFwd').onclick = () => (au.currentTime += 15);
  $('#abSpeed').onchange = (e) => (au.playbackRate = +e.target.value);
  $('#abClose').onclick = () => { saveAudPos(); au.pause(); au.removeAttribute('src'); aud.path = ''; $('#abar').hidden = true; renderLibrary(); };
  $('#abSleep').onchange = (e) => {
    clearTimeout(aud.sleepTimer);
    const v = +e.target.value;
    aud.endOfTrack = v === -1;
    if (v > 0) aud.sleepTimer = setTimeout(() => { au.pause(); $('#abSleep').value = '0'; }, v * 60000);
  };

  // ---------- Handy (1.3) ----------
  let phoneInfo = null;
  async function startPhone() {
    renderPhoneLists();
    if (phoneInfo) return;
    try {
      phoneInfo = await api.phoneStart();
      $('#phQr').innerHTML = phoneInfo.qr;
      $('#phCode').innerHTML = [...phoneInfo.code].map((d) => `<span>${esc(d)}</span>`).join('');
      $('#phAddr').textContent = phoneInfo.name + ' · ' + phoneInfo.ip + ':' + phoneInfo.port;
      $('#phErr').hidden = true;
      const offer = store.get('phOffer', []);
      if (offer.length) { await api.phoneOffer(offer).catch(() => {}); renderPhoneLists(); }
    } catch (e) {
      $('#phErr').hidden = false;
      $('#phErr').textContent = t('ph_error') + ' ' + e;
    }
  }
  function renderPhoneLists() {
    const recv = store.get('phRecv', []);
    $('#phRecvEmpty').hidden = recv.length > 0;
    $('#phRecv').innerHTML = recv.map((r, i) => `<div class="phrow"><span>${/\.(jpe?g|png|webp|gif)$/i.test(r.name) ? '🖼️' : /\.(mp3|m4a|ogg|opus|wav)$/i.test(r.name) ? '🎵' : '🎬'}</span><span class="grow ellip"><bdi>${esc(r.name)}</bdi></span><small dir="ltr">${fmtSize(r.size)}</small><button class="ib g-blue" data-o="${i}"><svg><use href="#i-open"/></svg></button></div>`).join('');
    $$('#phRecv [data-o]').forEach((b) => (b.onclick = () => api.openPath(recv[+b.dataset.o].path)));
    const offer = store.get('phOffer', []);
    $('#phOfferEmpty').hidden = offer.length > 0;
    $('#phOffer').innerHTML = offer.map((p, i) => `<div class="phrow"><span>📤</span><span class="grow ellip" dir="auto">${esc(p.split(/[\\/]/).pop())}</span><button class="ib g-rose" data-x="${i}"><svg><use href="#i-x"/></svg></button></div>`).join('');
    $$('#phOffer [data-x]').forEach((b) => (b.onclick = async () => {
      const l = store.get('phOffer', []); l.splice(+b.dataset.x, 1); store.set('phOffer', l);
      await api.phoneOffer(l).catch(() => {}); renderPhoneLists();
    }));
  }
  $('#phPick').addEventListener('click', async () => {
    let p = await api.pickFiles().catch(() => null);
    if (!p) return;
    if (!Array.isArray(p)) p = [p];
    const l = [...new Set([...store.get('phOffer', []), ...p])].slice(-30);
    store.set('phOffer', l);
    await api.phoneOffer(l).catch(() => {});
    renderPhoneLists();
  });
  $('#phOpenDir').addEventListener('click', () => phoneInfo && api.openPath(phoneInfo.dir));
  api.onPhone((r) => {
    const l = [r, ...store.get('phRecv', [])].slice(0, 30);
    store.set('phRecv', l);
    renderPhoneLists();
    toast(t('ph_got', { n: r.name }));
    if (api.real) api.notify('NJ Video', t('ph_got', { n: r.name }));
    if (/\.(mp4|mkv|webm|mov|mp3|m4a|ogg|opus|wav)$/i.test(r.name)) addHistory({ id: Date.now(), title: r.name.replace(/\.[^.]+$/, ''), path: r.path, audio: /\.(mp3|m4a|ogg|opus|wav)$/i.test(r.name), date: Date.now(), url: '' });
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
        <div class="greet glg"><img src="assets/photo.png"><i>${t('greeting')}</i><b>${t('name')}</b></div>`,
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
    if (api.real) checkUpdate(false);
  })();

  // Für die Vorschau
  window.NJ_DEMO = { show, enqueue, setLang: (l) => { lang = l; applyLang(); }, history: (h) => { history = h; renderHistory(); renderFavorites(); }, favs: (ids) => { favs = new Set(ids); renderHistory(); renderFavorites(); }, closeDialog: () => ($('#dlg').hidden = true), openSheet, openPlayer, openTools, consentDialog, toolEvent: onToolEvent, runTool, playAudio, libItems };
})();
