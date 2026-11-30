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
      compress: (id, input, height) => invoke('nj_compress', { id, input, height }),
      tool: (id, input, kind, opts) => invoke('nj_tool', { id, input, kind, opts }),
      pickFile: (filters) => T.dialog.open({ multiple: false, directory: false, filters }),
      pickFiles: () => T.dialog.open({ multiple: true, directory: false }),
      phoneStart: () => invoke('nj_phone_start'),
      phoneOffer: (paths) => invoke('nj_phone_offer', { paths }),
      onPhone: (cb) => T.event.listen('nj-phone', (e) => cb(e.payload)),
      installUpdate: (url) => invoke('nj_install_update', { url }),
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
    init: async () => ({ videoDir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Video', audioDir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Audio', ytdlp: '2026.11.20', version: '1.3.0', portable: false, deno: true }),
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
    tool: async (id, input, kind) => { let p = 0; const iv = setInterval(() => { p += 14; if (p >= 100) { clearInterval(iv); handler({ id, kind: 'tdone', ok: true, path: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Video\\Deutsch A2 (' + kind + ').mp4' }); } else handler({ id, kind: 'tprogress', percent: p }); }, 300); return ''; },
    pickFile: async () => null,
    pickFiles: async () => ['C:\\Users\\Nawras\\Videos\\Urlaub.mp4', 'C:\\Users\\Nawras\\Music\\Hörbuch.mp3'],
    phoneStart: async () => ({ ip: '192.168.178.24', port: 47800, code: '4729', name: 'NAWRAS-PC', url: 'http://192.168.178.24:47800/?k=x', qr: '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 21 21"><rect width="21" height="21" fill="#fff"/><path d="M0 0h7v7H0zM14 0h7v7h-7zM0 14h7v7H0z" fill="#0F2A4A"/><path d="M2 2h3v3H2zM16 2h3v3h-3zM2 16h3v3H2z" fill="#fff"/><path d="M9 1h2v2H9zM9 9h3v3H9zM14 14h2v2h-2zM17 17h3v3h-3zM9 15h2v4H9z" fill="#0F2A4A"/></svg>', dir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Vom Handy' }),
    phoneOffer: async (paths) => paths.map((p, i) => ({ id: String(i), name: p.split('\\').pop(), size: 48e6 })),
    onPhone: async (cb) => { setTimeout(() => cb({ name: 'رحلة العائلة إلى البحر.mp4', path: 'C:\\x\\a.mp4', size: 48e6 }), 1500); },
    installUpdate: noop,
    fileSrc: (p) => p,
    notify: noop,
  };
})();
