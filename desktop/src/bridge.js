// Verbindung zur Windows-Seite (Tauri). Ohne Tauri (z. B. Vorschau im Browser) läuft ein Simulationsmodus.
(function () {
  const T = window.__TAURI__;
  if (T) {
    const invoke = T.core.invoke;
    const notif = T.notification;
    window.NJ_API = {
      real: true,
      init: () => invoke('nj_init'),
      start: (job) => invoke('nj_start', { job }),
      cancel: (id) => invoke('nj_cancel', { id }),
      probe: (url) => invoke('nj_probe', { url }),
      onEvent: (cb) => T.event.listen('nj-event', (e) => cb(e.payload)),
      onQuick: (cb) => T.event.listen('nj-quick', (e) => cb(e.payload)),
      onClip: (cb) => T.event.listen('nj-clip', (e) => cb(e.payload)),
      onHidden: (cb) => T.event.listen('nj-hidden', () => cb()),
      readClipboard: () => T.clipboardManager.readText().catch(() => ''),
      openPath: (path) => invoke('nj_open', { path }),
      reveal: (path) => invoke('nj_reveal', { path }),
      openUrl: (u) => T.opener.openUrl(u),
      openLog: () => invoke('nj_open_log'),
      pickDir: () => T.dialog.open({ directory: true }),
      updateYtdlp: () => invoke('nj_update_ytdlp'),
      fileInfo: (path) => invoke('nj_file_info', { path }),
      deleteFile: (path) => invoke('nj_delete_file', { path }),
      settings: (watch, tray) => invoke('nj_settings', { watch, tray }),
      trayLabels: (l) => invoke('nj_tray_labels', l),
      compress: (id, input, height, targetMb) => invoke('nj_compress', { id, input, height, targetMb: targetMb || null }),
      mediaProbe: (input) => invoke('nj_media_probe', { input }),
      pinterest: (url) => invoke('nj_pinterest', { url }),
      pinSave: (id, board, pins) => invoke('nj_pin_save', { id, board, pins }),
      tool: (id, input, kind, opts) => invoke('nj_tool', { id, input, kind, opts }),
      pickFile: (filters) => T.dialog.open({ multiple: false, directory: false, filters }),
      images: (url) => invoke('nj_images', { url }),
      vaultState: () => invoke('nj_vault_state'),
      vaultSetPw: (pw) => invoke('nj_vault_setpw', { pw }),
      vaultList: (pw) => invoke('nj_vault_list', { pw }),
      vaultAdd: (pw, path) => invoke('nj_vault_add', { pw, path }),
      vaultRestore: (pw, id) => invoke('nj_vault_restore', { pw, id }),
      vaultDelete: (pw, id) => invoke('nj_vault_delete', { pw, id }),
      cleanScan: (dirs, history) => invoke('nj_clean_scan', { dirs, history }),
      cleanDelete: (paths, recycle) => invoke('nj_clean_delete', { paths, recycle }),
      installUpdate: (url) => invoke('nj_install_update', { url }),
      subs: (path, url, lang) => invoke('nj_subs', { path, url, lang }),
      match: (url) => invoke('nj_match', { url }),
      lyrics: (path, title, artist, duration) => invoke('nj_lyrics', { path, title, artist, duration: Math.round(duration || 0) }),
      fileSrc: (p) => T.core.convertFileSrc(p),
      notify: async (title, body) => {
        try {
          let ok = await notif.isPermissionGranted();
          if (!ok) ok = (await notif.requestPermission()) === 'granted';
          if (ok) notif.sendNotification({ title, body });
        } catch {}
      },
    };
    return;
  }
  // ---- Simulation ----
  let handler = () => {};
  const timers = {};
  const noop = async () => {};
  window.NJ_API = {
    real: false,
    init: async () => ({ videoDir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Video', audioDir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Audio', ytdlp: '2026.11.20', version: '1.6.0', portable: false, deno: true }),
    start: async (job) => {
      let p = 0;
      setTimeout(() => handler({ id: job.id, kind: 'title', title: 'Deutsch A2 – Trennbare Verben' }), 600);
      timers[job.id] = setInterval(() => {
        p += 4 + Math.random() * 6;
        if (p >= 100) {
          clearInterval(timers[job.id]);
          handler({ id: job.id, kind: 'file', path: job.dir + '\\Deutsch A2.' + (job.format || (job.audio ? 'mp3' : 'mp4')) });
          handler({ id: job.id, kind: 'done', ok: true });
        } else handler({ id: job.id, kind: 'progress', percent: p, speed: '4.2MiB/s', eta: '00:09' });
      }, 500);
    },
    cancel: async (id) => { clearInterval(timers[id]); handler({ id, kind: 'done', ok: false, canceled: true }); },
    probe: async () => { await new Promise((r) => setTimeout(r, 700)); return { title: 'Deutsch A2 – Trennbare Verben', thumbnail: '', duration: 768, uploader: 'NJ Deutsch', sizes: { 360: 31e6, 480: 52e6, 720: 117e6, 1080: 236e6, audio: 11e6 }, entries: 0 }; },
    onEvent: async (cb) => { handler = cb; },
    onQuick: noop, onClip: noop, onHidden: noop,
    readClipboard: async () => 'https://www.youtube.com/watch?v=Kd8xYz',
    openPath: noop, reveal: noop, openUrl: async (u) => window.open(u), openLog: noop,
    pickDir: async () => null,
    updateYtdlp: async () => '2026.11.28',
    fileInfo: async () => ({ exists: true, size: 117440512 }),
    deleteFile: async () => true,
    settings: noop, trayLabels: noop,
    compress: async (id) => { let p = 0; const iv = setInterval(() => { p += 12; if (p >= 100) { clearInterval(iv); handler({ id, kind: 'cdone', ok: true, path: 'C:\\x (480p).mp4' }); } else handler({ id, kind: 'cprogress', percent: p }); }, 300); return 'C:\\x (480p).mp4'; },
    mediaProbe: async () => ({ duration: 240, height: 1080, size: 148 * 1048576 }),
    pinterest: async () => { await new Promise((r) => setTimeout(r, 800)); return { name: 'أفكار لغرفة الجلوس', pins: Array.from({ length: 18 }, (_, i) => ({ id: String(i + 1), thumb: '', image: 'x.jpg', video: i % 5 === 4 ? 'v.mp4' : null, ytdlp: false })) }; },
    pinSave: async (id, board, pins) => { let i = 0; const iv = setInterval(() => { i++; if (i >= pins.length) { clearInterval(iv); handler({ id, kind: 'pdone', ok: true, title: String(pins.length), path: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Bilder\\' + board }); } else handler({ id, kind: 'pprogress', percent: i * 100 / pins.length }); }, 120); return ''; },
    tool: async (id, input, kind) => { let p = 0; const iv = setInterval(() => { p += 14; if (p >= 100) { clearInterval(iv); handler({ id, kind: 'tdone', ok: true, path: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Video\\Deutsch A2 (' + kind + ').mp4' }); } else handler({ id, kind: 'tprogress', percent: p }); }, 300); return ''; },
    pickFile: async () => null,
    images: async () => { await new Promise((r) => setTimeout(r, 900)); return ['C:\\Users\\Nawras\\Downloads\\NJ Video\\Bilder\\NJ 1.jpg']; },
    vaultState: async () => !!localStorage.getItem('sim_vault'),
    vaultSetPw: async (pw) => localStorage.setItem('sim_vault', pw),
    vaultList: async (pw) => { if (pw !== localStorage.getItem('sim_vault')) throw 'wrong'; return [{ id: '1', name: 'فيديو العائلة.mp4', size: 128e6, path: 'C:\\v\\1' }, { id: '2', name: 'صورة خاصة.jpg', size: 2.4e6, path: 'C:\\v\\2' }, { id: '3', name: 'رسالة صوتية.mp3', size: 1.1e6, path: 'C:\\v\\3' }]; },
    vaultAdd: noop, vaultRestore: async () => 'C:\\x', vaultDelete: noop,
    cleanScan: async () => { await new Promise((r) => setTimeout(r, 700)); return { duplicates: [{ path: 'C:\\v\\درس A2.mp4', size: 86e6, keep: true }, { path: 'C:\\v\\درس A2 (2).mp4', size: 86e6, keep: false }, { path: 'C:\\v\\أنشودة (HD).mp3', size: 4e6, keep: false }], temp: [{ path: 'C:\\v\\x.mp4.part', size: 380e6, keep: false }], large: [{ path: 'C:\\v\\Film.mkv', size: 1.4e9, keep: false }], old: [{ path: 'C:\\v\\alt.mp4', size: 220e6, keep: false }], missing: ['C:\\gone.mp4', 'C:\\gone2.mp3'] }; },
    cleanDelete: async (p) => ({ freed: 470e6, count: p.length }),
    installUpdate: noop,
    subs: async () => 'WEBVTT\n\n00:00:00.500 --> 00:00:03.000\nمرحبًا بكم في درس اليوم.\n\n00:00:03.500 --> 00:00:07.000\nسنتعلم الأفعال المنفصلة.\n',
    match: async () => { await new Promise((r) => setTimeout(r, 600)); return { service: 'Spotify', title: 'Kifak Inta', artist: 'Fairuz', duration: 0 }; },
    lyrics: async () => '[00:00.50]هذا سطر تجريبي أول\n[00:04.00]والسطر الثاني يتلوّن مع الأغنية\n[00:08.00]ثم يأتي السطر الثالث\n[00:12.00]وهكذا حتى النهاية\n',
    fileSrc: (p) => p,
    notify: noop,
  };
})();
