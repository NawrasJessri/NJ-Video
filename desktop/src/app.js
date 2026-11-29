// NJ Video für Windows – Oberfläche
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

  let info = { videoDir: '', audioDir: '', ytdlp: '', version: '1.0.0' };
  let lang = store.get('lang', null) || detectLang();
  let downloads = []; // {id,url,audio,quality,subs,playlist,state,percent,speed,eta,title,files:[],error}
  let history = store.get('history', []);
  let histFilter = 'all';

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
    renderDownloads();
    renderHistory();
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
    $$('.nav').forEach((n) => n.classList.toggle('on', n.dataset.view === view));
    $$('.view').forEach((v) => v.classList.toggle('on', v.id === 'v-' + view));
    if (view === 'history') renderHistory();
  }
  $$('.nav').forEach((n) => n.addEventListener('click', () => show(n.dataset.view)));

  // ---------- Hilfen ----------
  function toast(msg) {
    const el = $('#toast');
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(toast.t);
    toast.t = setTimeout(() => (el.hidden = true), 2600);
  }
  const urlRe = /https?:\/\/[^\s"'<>]+/g;
  const findUrls = (s) => [...new Set((s || '').match(urlRe) || [])];
  const isPlaylist = (u) => /[?&]list=|\/playlist/i.test(u);
  const esc = (s) => String(s ?? '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const fmtSize = (b) => (b >= 1 << 30 ? (b / (1 << 30)).toFixed(1) + ' GB' : b >= 1 << 20 ? Math.round(b / (1 << 20)) + ' MB' : b > 0 ? Math.round(b / 1024) + ' KB' : '');
  const newer = (a, b) => {
    const pa = a.split('.').map(Number), pb = b.split('.').map(Number);
    for (let i = 0; i < 3; i++) if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) > (pb[i] || 0);
    return false;
  };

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
  async function checkClipboard() {
    const text = await api.readClipboard();
    const u = findUrls(text)[0];
    const chip = $('#clipChip');
    if (u && u !== dismissedClip && !linkEl.value.includes(u)) {
      $('#clipUrl').textContent = u;
      chip.hidden = false;
      chip.onclick = () => { linkEl.value = u; dismissedClip = u; chip.hidden = true; updateLinkInfo(); };
    } else chip.hidden = true;
  }
  window.addEventListener('focus', checkClipboard);

  function requireUrls() {
    const u = findUrls(linkEl.value);
    if (!u.length) { toast(t('no_link')); linkEl.focus(); }
    return u.length ? u : null;
  }

  // Qualitätsauswahl
  let sheetAudio = false;
  let sheetUrls = [];
  function openSheet(audio) {
    const urls = requireUrls();
    if (!urls) return;
    sheetAudio = audio;
    sheetUrls = urls;
    $('#qTitle').textContent = audio ? t('audio') + ' · MP3' : t('quality');
    $('#qIcon').className = 'gi ' + (audio ? 'g-gold' : 'g-blue');
    $('#qIcon').innerHTML = `<svg><use href="#i-${audio ? 'audio' : 'video'}"/></svg>`;
    $('#qUrl').textContent = urls[0] + (urls.length > 1 ? `  (+${urls.length - 1})` : '');
    $('#qChoices').hidden = audio;
    $('#optSubs').hidden = audio;
    $('#subs').checked = store.get('subDefault', false);
    const q = store.get('quality', '720');
    $$('#qChoices button').forEach((b) => b.classList.toggle('on', b.dataset.q === q));
    $('#optPlaylist').hidden = !urls.some(isPlaylist);
    $('#qModal').hidden = false;
  }
  $$('#qChoices button').forEach((b) => b.addEventListener('click', () => {
    $$('#qChoices button').forEach((x) => x.classList.toggle('on', x === b));
  }));
  $('#qCancel').addEventListener('click', () => ($('#qModal').hidden = true));
  $('#qModal').addEventListener('click', (e) => { if (e.target.id === 'qModal') $('#qModal').hidden = true; });
  $('#qStart').addEventListener('click', () => {
    const quality = $('#qChoices button.on')?.dataset.q || '720';
    store.set('quality', quality);
    const subs = !sheetAudio && $('#subs').checked;
    const playlist = !$('#optPlaylist').hidden && $('#pl').checked;
    sheetUrls.forEach((url) => enqueue({ url, audio: sheetAudio, quality, subs, playlist: playlist && isPlaylist(url) }));
    $('#qModal').hidden = true;
    linkEl.value = '';
    updateLinkInfo();
    toast(t('added'));
    show('downloads');
  });
  $('#btnVideo').addEventListener('click', () => openSheet(false));
  $('#btnAudio').addEventListener('click', () => {
    const urls = requireUrls();
    if (!urls) return;
    if (urls.some(isPlaylist)) return openSheet(true);
    urls.forEach((url) => enqueue({ url, audio: true, quality: '0', subs: false, playlist: false }));
    linkEl.value = '';
    updateLinkInfo();
    toast(t('added'));
    show('downloads');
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
    api.start({ id: d.id, url: d.url, audio: d.audio, quality: d.quality, subs: d.subs, playlist: d.playlist, dir: d.audio ? info.audioDir : info.videoDir })
      .catch((e) => onEvent({ id: d.id, kind: 'done', ok: false, error: String(e) }));
  }
  function onEvent(e) {
    const d = downloads.find((x) => x.id === e.id);
    if (!d) return;
    if (e.kind === 'title') d.title = e.title;
    if (e.kind === 'progress') { d.percent = e.percent; d.speed = e.speed; d.eta = e.eta; }
    if (e.kind === 'file') {
      d.files.push(e.path);
      const entry = { id: d.id + d.files.length, title: d.title, url: d.url, path: e.path, audio: d.audio, date: Date.now() };
      history.unshift(entry);
      history = history.slice(0, 2000);
      store.set('history', history);
      // Größe nachtragen, sobald die Datei fertig ist
      setTimeout(() => api.fileInfo(e.path).then((f) => { if (f && f.size) { entry.size = f.size; store.set('history', history); } }).catch(() => {}), 1500);
    }
    if (e.kind === 'done') {
      if (d.pausing) { d.state = 'paused'; d.pausing = false; }
      else if (e.ok) { d.state = 'done'; d.percent = 100; }
      else if (e.canceled) d.state = 'paused';
      else { d.state = 'error'; d.error = e.error || ''; }
      pump();
    }
    renderDownloads();
  }
  api.onEvent(onEvent);

  function statusText(d) {
    const kind = d.audio ? 'MP3' : (d.quality + 'p');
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
          <div class="st ${d.state === 'error' ? 'err' : d.state === 'done' ? 'ok' : ''}">${esc(statusText(d))}</div>
          ${d.state === 'running' || d.state === 'paused' || d.state === 'waiting' ? `<div class="bar ${d.state !== 'paused' && d.percent < 0 ? 'ind' : ''}"><i style="width:${Math.max(0, d.percent)}%"></i></div>` : ''}
        </div>
        <div class="ibtns">
          ${d.state === 'running' || d.state === 'waiting' ? `<button class="ib g-gold" data-a="pause" title="${t('pause')}"><svg><use href="#i-pause"/></svg></button>` : ''}
          ${d.state === 'paused' || d.state === 'error' ? `<button class="ib g-teal" data-a="resume" title="${t('resume')}"><svg><use href="#i-play"/></svg></button>` : ''}
          ${d.state === 'done' && d.files.length ? `<button class="ib g-blue" data-a="open" title="${t('open')}"><svg><use href="#i-play"/></svg></button><button class="ib g-violet" data-a="reveal" title="${t('show_folder')}"><svg><use href="#i-folder"/></svg></button>` : ''}
          <button class="ib g-rose" data-a="remove" title="${t('remove')}"><svg><use href="#i-x"/></svg></button>
        </div>
      </div>`).join('');
  }
  $('#dlList').addEventListener('click', (e) => {
    const b = e.target.closest('button[data-a]');
    if (!b) return;
    const d = downloads.find((x) => x.id === b.closest('.item').dataset.id);
    if (!d) return;
    const a = b.dataset.a;
    if (a === 'pause') {
      if (d.state === 'waiting') d.state = 'paused';
      else { d.pausing = true; api.cancel(d.id); }
    }
    if (a === 'resume') { d.state = 'waiting'; pump(); }
    if (a === 'open') api.openPath(d.files[d.files.length - 1]);
    if (a === 'reveal') api.reveal(d.files[d.files.length - 1]);
    if (a === 'remove') {
      if (d.state === 'running') api.cancel(d.id);
      downloads = downloads.filter((x) => x !== d);
      pump();
    }
    renderDownloads();
  });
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

  // ---------- Verlauf ----------
  function renderHistory() {
    const q = ($('#q').value || '').toLowerCase();
    const list = history.filter((h) => (!q || (h.title || '').toLowerCase().includes(q)) &&
      (histFilter === 'all' || (histFilter === 'audio') === !!h.audio));
    $('#histEmpty').hidden = list.length > 0;
    $('#histEmptyText').textContent = history.length ? t('no_results') : t('hist_empty');
    $('#histList').innerHTML = list.slice(0, 300).map((h) => `
      <div class="glass item" data-id="${esc(h.id)}">
        <div class="thumb ${h.audio ? 'au' : ''}"><svg><use href="#i-${h.audio ? 'audio' : 'video'}"/></svg></div>
        <div class="grow"><div class="it" dir="auto">${esc(h.title)}</div>
          <div class="st">${h.audio ? t('audio') : t('video')} · ${new Date(h.date).toLocaleDateString(lang === 'ar' ? 'ar' : lang)}${h.size ? ' · ' + fmtSize(h.size) : ''}</div></div>
        <div class="ibtns">
          <button class="ib g-blue" data-a="open" title="${t('open')}"><svg><use href="#i-play"/></svg></button>
          <button class="ib g-violet" data-a="reveal" title="${t('show_folder')}"><svg><use href="#i-folder"/></svg></button>
          <button class="ib g-rose" data-a="del" title="${t('delete_entry')}"><svg><use href="#i-trash"/></svg></button>
        </div>
      </div>`).join('');
  }
  $('#q').addEventListener('input', renderHistory);
  $$('#histTabs button').forEach((b) => b.addEventListener('click', () => {
    histFilter = b.dataset.f;
    $$('#histTabs button').forEach((x) => x.classList.toggle('on', x === b));
    renderHistory();
  }));
  $('#histList').addEventListener('click', (e) => {
    const b = e.target.closest('button[data-a]');
    if (!b) return;
    const h = history.find((x) => String(x.id) === b.closest('.item').dataset.id);
    if (!h) return;
    if (b.dataset.a === 'open') api.openPath(h.path);
    if (b.dataset.a === 'reveal') api.reveal(h.path);
    if (b.dataset.a === 'del') {
      dialog(`<b>${t('delete_entry')}</b><p class="muted" dir="auto" style="margin:8px 0">${esc(h.title)}</p>
        <label class="row opt"><span class="grow">${t('delete_file')}</span><span class="sw"><input type="checkbox" id="delFile" checked><i></i></span></label>`,
        [[t('confirm'), async () => {
          if ($('#delFile').checked) await api.deleteFile(h.path).catch(() => {});
          history = history.filter((x) => x !== h);
          store.set('history', history);
          renderHistory();
        }], [t('cancel'), null]]);
    }
  });

  // ---------- Einstellungen ----------
  $$('#langSeg button').forEach((b) => b.addEventListener('click', () => { lang = b.dataset.v; store.set('lang', lang); applyLang(); }));
  $$('#themeSeg button').forEach((b) => b.addEventListener('click', () => { store.set('theme', b.dataset.v); applyTheme(); }));
  $('#subDefault').addEventListener('change', (e) => store.set('subDefault', e.target.checked));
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
    $('#appVersion').textContent = 'v' + info.version;
    $('#ytdlpVersion').textContent = info.ytdlp || '';
    $$('.appv').forEach((e) => (e.textContent = info.version));
  }
  $('#ytdlpUpdate').addEventListener('click', async () => {
    toast('…');
    try { info.ytdlp = await api.updateYtdlp(); renderSettings(); toast(t('ytdlp_ok')); } catch { toast(t('ytdlp_fail')); }
  });
  $('#checkUpdate').addEventListener('click', () => checkUpdate(true));

  // ---------- Updates (GitHub-Release „windows“) ----------
  async function checkUpdate(manual) {
    try {
      const r = await fetch(`https://api.github.com/repos/${REPO}/releases/tags/windows`);
      const j = await r.json();
      const v = ((j.name || '').match(/(\d+\.\d+\.\d+)/) || [])[1];
      if (v && newer(v, info.version)) {
        $('#updateText').textContent = t('update_available', { v });
        $('#updateBanner').hidden = false;
        $('#updateBanner').onclick = () => api.openUrl(SETUP_URL);
        if (manual) api.openUrl(SETUP_URL);
      } else if (manual) toast(t('up_to_date'));
    } catch { if (manual) toast(t('ytdlp_fail')); }
  }

  // ---------- Dialoge ----------
  function dialog(html, buttons, locked) {
    $('#dlgBody').innerHTML = html;
    const box = $('#dlgBtns');
    box.innerHTML = '';
    buttons.forEach(([label, fn], i) => {
      const b = document.createElement('button');
      b.className = i === 0 ? 'primary' : 'ghost';
      b.textContent = label;
      b.onclick = async () => { $('#dlg').hidden = true; if (fn) await fn(); };
      box.appendChild(b);
    });
    $('#dlg').hidden = false;
    $('#dlg').onclick = (e) => { if (!locked && e.target.id === 'dlg') $('#dlg').hidden = true; };
  }
  function startupDialogs() {
    if (!store.get('disclaimer', false)) {
      dialog(`<h2 style="margin-bottom:8px">${t('disclaimer_title')}</h2><p class="muted" style="line-height:1.8">${t('disclaimer')}</p>`,
        [[t('accept'), () => { store.set('disclaimer', true); store.set('seenVersion', info.version); }]], true);
    } else if (store.get('seenVersion', '') !== info.version) {
      dialog(`<h2 style="margin-bottom:8px">${t('whats_new_title', { v: info.version })}</h2>
        <p class="pre">${esc(t('whats_new_body'))}</p>
        <div class="greet" style="margin-top:14px"><img src="assets/photo.png"><div><i>${t('greeting')}</i><div><b>${t('name')}</b></div></div></div>`,
        [[t('lets_go'), () => store.set('seenVersion', info.version)]], true);
    }
  }

  // ---------- Start ----------
  (async () => {
    applyTheme();
    try { info = { ...info, ...(await api.init()) }; } catch (e) { console.error(e); }
    info.videoDir = store.get('videoDir', info.videoDir);
    info.audioDir = store.get('audioDir', info.audioDir);
    applyLang();
    renderSettings();
    startupDialogs();
    checkClipboard();
    if (api.real) checkUpdate(false);
  })();

  // Für die Vorschau
  window.NJ_DEMO = { show, enqueue, setLang: (l) => { lang = l; applyLang(); }, history: (h) => { history = h; renderHistory(); }, closeDialog: () => ($('#dlg').hidden = true), openSheet };
})();
