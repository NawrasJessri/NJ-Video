// Verbindung zur Windows-Seite (Tauri). Ohne Tauri (z. B. Vorschau im Browser) läuft ein Simulationsmodus.
(function () {
  const T = window.__TAURI__;
  if (T) {
    const invoke = T.core.invoke;
    window.NJ_API = {
      real: true,
      init: () => invoke('nj_init'),
      start: (job) => invoke('nj_start', { job }),
      cancel: (id) => invoke('nj_cancel', { id }),
      onEvent: (cb) => T.event.listen('nj-event', (e) => cb(e.payload)),
      readClipboard: () => T.clipboardManager.readText().catch(() => ''),
      openPath: (p) => T.opener.openPath(p),
      reveal: (p) => T.opener.revealItemInDir(p),
      openUrl: (u) => T.opener.openUrl(u),
      pickDir: () => T.dialog.open({ directory: true }),
      updateYtdlp: () => invoke('nj_update_ytdlp'),
      fileInfo: (path) => invoke('nj_file_info', { path }),
      deleteFile: (path) => invoke('nj_delete_file', { path }),
    };
    return;
  }
  // ---- Simulation ----
  let handler = () => {};
  const timers = {};
  window.NJ_API = {
    real: false,
    init: async () => ({ videoDir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Video', audioDir: 'C:\\Users\\Nawras\\Downloads\\NJ Video\\Audio', ytdlp: '2026.11.20', version: '1.0.0' }),
    start: async (job) => {
      let p = 0;
      setTimeout(() => handler({ id: job.id, kind: 'title', title: 'Deutsch A2 – Trennbare Verben' }), 600);
      timers[job.id] = setInterval(() => {
        p += 4 + Math.random() * 6;
        if (p >= 100) {
          clearInterval(timers[job.id]);
          handler({ id: job.id, kind: 'file', path: job.dir + '\\Deutsch A2.' + (job.audio ? 'mp3' : 'mp4') });
          handler({ id: job.id, kind: 'done', ok: true });
        } else handler({ id: job.id, kind: 'progress', percent: p, speed: '4.2MiB/s', eta: '00:09' });
      }, 500);
    },
    cancel: async (id) => { clearInterval(timers[id]); handler({ id, kind: 'done', ok: false, canceled: true }); },
    onEvent: async (cb) => { handler = cb; },
    readClipboard: async () => 'https://www.youtube.com/watch?v=Kd8xYz',
    openPath: async () => {}, reveal: async () => {}, openUrl: async (u) => window.open(u),
    pickDir: async () => null,
    updateYtdlp: async () => '2026.11.28',
    fileInfo: async () => ({ exists: true, size: 117440512 }),
    deleteFile: async () => true,
  };
})();
