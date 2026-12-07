const msg = (k) => chrome.i18n.getMessage(k);
document.documentElement.dir = msg('@@bidi_dir');
document.documentElement.lang = msg('@@ui_locale');
document.querySelectorAll('[data-i]').forEach((e) => { e.textContent = msg(e.dataset.i); });

chrome.tabs.query({ active: true, currentWindow: true }, ([tab]) => {
  const ok = tab && /^https?:/i.test(tab.url || '');
  document.getElementById('host').textContent = ok ? new URL(tab.url).hostname.replace(/^www\./, '') : '';
  if (!ok) { document.getElementById('err').hidden = false; document.querySelectorAll('.go').forEach((b) => (b.disabled = true)); return; }
  ['video', 'audio'].forEach((type) => {
    document.getElementById(type).addEventListener('click', () => {
      chrome.runtime.sendMessage({ url: tab.url, type, tabId: tab.id }, () => window.close());
    });
  });
});
