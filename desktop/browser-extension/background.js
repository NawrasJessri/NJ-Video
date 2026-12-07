// NJ Video – Browser-Erweiterung: schickt den Link an die Windows-App (Protokoll njvideo://)
const msg = (k) => chrome.i18n.getMessage(k);

function link(url, type) {
  return 'njvideo://download?type=' + type + '&url=' + encodeURIComponent(url);
}

// Öffnet die App, ohne die aktuelle Seite zu verlassen (Chrome/Edge reichen das Protokoll an Windows weiter)
async function send(url, type, tabId) {
  if (!url || !/^https?:/i.test(url)) return false;
  const target = link(url, type);
  if (tabId != null) await chrome.tabs.update(tabId, { url: target });
  else await chrome.tabs.create({ url: target, active: false });
  return true;
}

chrome.runtime.onInstalled.addListener(() => {
  chrome.contextMenus.removeAll(() => {
    const ctx = ['page', 'link', 'video', 'audio', 'frame'];
    chrome.contextMenus.create({ id: 'nj-video', title: msg('menu_video'), contexts: ctx });
    chrome.contextMenus.create({ id: 'nj-audio', title: msg('menu_audio'), contexts: ctx });
  });
});

chrome.contextMenus.onClicked.addListener((info, tab) => {
  const url = info.linkUrl || (info.srcUrl && /^https?:/i.test(info.srcUrl) && !/^blob:/.test(info.srcUrl) ? info.srcUrl : null) || info.frameUrl || info.pageUrl || (tab && tab.url);
  send(url, info.menuItemId === 'nj-audio' ? 'audio' : 'video', tab ? tab.id : null);
});

chrome.runtime.onMessage.addListener((m, _s, reply) => {
  send(m.url, m.type, m.tabId).then(reply);
  return true;
});
