# Baut die Website für GitHub Pages (statische Seiten, Text direkt im HTML – lesbar für Suchmaschinen und KI).
# Quellen in tools/site/: layout.html, home.html, style.css, texts.json, guides.json, changelog.json, stats.json
# Ergebnis (je Sprache: ar = Hauptordner, de/, en/):
#   index.html · changelog/ · guides/ · guides/<thema>/ · sitemap.xml · llms.txt
#   docs/index.html = Weiterleitung auf die Startseite (alte Adresse /docs/)
# Versionen kommen aus Version.kt und tauri.conf.json, die Downloadzahl (falls erreichbar) von der GitHub-API.
# Aufruf: python3 tools/site/sync_root.py      (Versionsverlauf neu erzeugen: python3 tools/site/make_changelog.py)
import datetime, html, json, os, pathlib, re, subprocess, urllib.request

root = pathlib.Path(__file__).resolve().parents[2]
SRC = root / 'tools/site'
SITE = 'https://nawrasjessri.github.io/NJ-Video/'
REPO = 'NawrasJessri/NJ-Video'
LANGS = ['ar', 'de', 'en']
PREFIX = {'ar': '', 'de': 'de/', 'en': 'en/'}
FONT = {'ar': 'cairo-arabic-wght-normal.woff2', 'de': 'cairo-latin-wght-normal.woff2', 'en': 'cairo-latin-wght-normal.woff2'}
LABEL = {'ar': 'ع', 'de': 'DE', 'en': 'EN'}
NUM_LOCALE = {'ar': '٬', 'de': '.', 'en': ','}

read = lambda name: (SRC / name).read_text(encoding='utf-8')
texts = json.loads(read('texts.json'))
guides = json.loads(read('guides.json'))
changelog = json.loads(read('changelog.json'))
layout, home_tpl, css = read('layout.html'), read('home.html'), read('style.css')

m = re.search(r'Version\.Stable\(versionMajor = (\d+), versionMinor = (\d+), versionPatch = (\d+)\)',
              (root / 'buildSrc/src/main/kotlin/Version.kt').read_text(encoding='utf-8'))
ver_a = '.'.join(m.groups())
ver_w = json.loads((root / 'desktop/src-tauri/tauri.conf.json').read_text(encoding='utf-8'))['version']


# ------------------------------------------------------------------ Downloadzahl (E)
def fetch_downloads():
    """Summe aller Downloads aller Releases (auch Entwürfe – dafür ist ein Token nötig)."""
    token = os.environ.get('GITHUB_TOKEN') or os.environ.get('GH_TOKEN')
    total, page = 0, 1
    while True:
        url = f'https://api.github.com/repos/{REPO}/releases?per_page=100&page={page}'
        if token:
            req = urllib.request.Request(url, headers={'Authorization': f'Bearer {token}', 'Accept': 'application/vnd.github+json'})
            data = json.load(urllib.request.urlopen(req, timeout=20))
        else:
            out = subprocess.run(['gh', 'api', url.replace('https://api.github.com/', '')], capture_output=True, text=True, timeout=60)
            if out.returncode != 0:
                raise RuntimeError(out.stderr)
            data = json.loads(out.stdout)
        if not data:
            break
        total += sum(a.get('download_count', 0) for r in data for a in r.get('assets', []))
        page += 1
    return total


stats_file = SRC / 'stats.json'
stats = json.loads(stats_file.read_text(encoding='utf-8')) if stats_file.exists() else {}
try:
    n = fetch_downloads()
    if n >= stats.get('downloads', 0):
        stats = {'downloads': n, 'date': datetime.date.today().isoformat()}
        stats_file.write_text(json.dumps(stats) + '\n', encoding='utf-8')
except Exception as e:  # offline – letzte bekannte Zahl verwenden
    print('Downloadzahl nicht abrufbar, nutze', stats.get('downloads'), '–', str(e)[:80])


def rounded(n, lang):
    """„Mehr als …“: auf 10 (unter 1000) bzw. 100 abrunden, mit Tausendertrennzeichen."""
    step = 10 if n < 1000 else 100
    r = n // step * step
    return f'{r:,}'.replace(',', NUM_LOCALE[lang])


# ------------------------------------------------------------------ Hilfen
def rel(src_path, dst_path):
    """Relativer Link zwischen zwei Seiten (Pfade relativ zur Website, '' = Startseite, Ordner enden mit /)."""
    up = '../' * src_path.count('/')
    return (up + dst_path) or './'


def T(lang):
    return {k: v.replace('{verA}', ver_a).replace('{verW}', ver_w) for k, v in texts[lang].items()}


def fill(tpl, values, lang):
    def sub(mo):
        k = mo.group(1)
        if k not in values:
            raise KeyError(f'Platzhalter {{{{{k}}}}} fehlt ({lang})')
        return values[k]
    return re.sub(r'\{\{(\w+)\}\}', sub, tpl)


esc = lambda s: html.escape(s, quote=True)
ICONS = {
    'link': '<path d="M10 14a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1"/><path d="M14 10a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1"/>',
    'music': '<path d="M9 18V6l11-2v12"/><circle cx="6.5" cy="18" r="2.5"/><circle cx="17.5" cy="16" r="2.5"/>',
    'chat': '<path d="M4 20l1.3-4A8 8 0 1 1 8 18.7z"/>',
    'split': '<rect x="3" y="6" width="5" height="12" rx="1.5"/><rect x="9.5" y="6" width="5" height="12" rx="1.5"/><rect x="16" y="6" width="5" height="12" rx="1.5"/>',
    'box': '<path d="M21 8l-9-5-9 5 9 5 9-5z"/><path d="M3 8v8l9 5 9-5V8"/><path d="M12 13v8"/>',
    'smile': '<circle cx="12" cy="12" r="9"/><path d="M8.5 14.5a4 4 0 0 0 7 0"/><path d="M9 9.5h.01M15 9.5h.01"/>',
}
DL_BUTTONS = '''<div class="dl cta">
  <a class="btn and" href="https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk"><span class="ic"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="6" y="2" width="12" height="20" rx="3"/><path d="M11 18h2"/></svg></span><span><b>{d_and}</b><small>{d_and_s}</small></span></a>
  <a class="btn win" href="https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe"><span class="ic"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="4" width="18" height="13" rx="2"/><path d="M8 21h8M12 17v4"/></svg></span><span><b>{d_win}</b><small>{d_win_s}</small></span></a>
</div>'''


def guide_card(g, lang, from_path, t):
    gl = g[lang]
    badge = f'<span class="badge">{esc(t["new_badge"])}</span>' if g.get('new') else ''
    return (f'<a class="glass gcard rv" href="{rel(from_path, PREFIX[lang] + "guides/" + g["slug"] + "/")}">'
            f'<div class="gi {g["tint"]}" style="width:46px;height:46px;border-radius:14px;display:grid;place-items:center;color:#fff">'
            f'<svg viewBox="0 0 24 24" aria-hidden="true">{ICONS[g["icon"]]}</svg></div>'
            f'<h3>{esc(gl["title"])}{badge}</h3><p>{esc(gl["desc"])}</p><span class="more">{esc(t["g_more"])}</span></a>')


def app_ld(t):
    return {'@type': 'SoftwareApplication', '@id': SITE + '#app', 'name': 'NJ Video', 'description': t['desc'], 'url': SITE,
            'inLanguage': LANGS, 'applicationCategory': 'MultimediaApplication',
            'operatingSystem': 'Android 7.0+, Windows 10, Windows 11', 'softwareVersion': ver_a, 'isAccessibleForFree': True,
            'offers': {'@type': 'Offer', 'price': '0', 'priceCurrency': 'EUR'},
            'downloadUrl': ['https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk',
                            'https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe'],
            'image': SITE + 'docs/assets/icon.png',
            'screenshot': [SITE + 'docs/assets/ar_home_light.webp', SITE + 'docs/assets/win_tools.webp'],
            'license': 'https://www.gnu.org/licenses/gpl-3.0.html', 'author': {'@id': SITE + '#nawras'}}


PERSON = {'@type': 'Person', '@id': SITE + '#nawras', 'name': 'Nawras Jessri', 'alternateName': 'نورس جسري',
          'image': SITE + 'docs/assets/photo.webp', 'sameAs': ['https://github.com/NawrasJessri']}


def crumbs_ld(items):
    return {'@type': 'BreadcrumbList', 'itemListElement': [
        {'@type': 'ListItem', 'position': i + 1, 'name': n, 'item': SITE + p} for i, (n, p) in enumerate(items)]}


def ld(*nodes):
    return json.dumps({'@context': 'https://schema.org', '@graph': list(nodes)}, ensure_ascii=False).replace('</', '<\\/')


# ------------------------------------------------------------------ Seiten
def page_home(lang, path, t):
    video = root / 'docs/assets/video/nj-video.mp4'
    video_html = ''
    if video.exists():
        a = rel(path, 'docs/assets/')
        video_html = (f'  <section id="video">\n    <h2 class="rv">{esc(t["vid_title"])}</h2>\n    <p class="sub rv">{esc(t["vid_sub"])}</p>\n'
                      f'    <div class="vid rv"><video controls preload="none" playsinline poster="{a}video/poster.webp" width="540" height="960">'
                      f'<source src="{a}video/nj-video.mp4" type="video/mp4"></video></div>\n  </section>\n')
    count = stats.get('downloads', 0)
    values = {k: esc(v) for k, v in t.items()}
    values.update({
        'a': rel(path, 'docs/assets/'), 'verA': ver_a, 'verW': ver_w, 'video_html': video_html,
        'changelog_url': rel(path, PREFIX[lang] + 'changelog/'),
        'count_html': f'<p class="count">{t["count"].replace("{n}", rounded(count, lang))}</p>' if count >= 50 else '',
        'guide_cards': ''.join(guide_card(g, lang, path, t) for g in guides),
    })
    faq = {'@type': 'FAQPage', 'inLanguage': lang, 'mainEntity': [
        {'@type': 'Question', 'name': t[f'q{i}'], 'acceptedAnswer': {'@type': 'Answer', 'text': t[f'a{i}']}} for i in range(1, 7)]}
    return dict(title=t['title'], desc=t['desc'], og_title=t['og_title'], og_desc=t['og_desc'],
                content=fill(home_tpl, values, lang), jsonld=ld(app_ld(t), PERSON, faq), cur='home')


def page_guide(lang, path, t, g):
    gl = g[lang]
    others = ''.join(f'<li><a href="{rel(path, PREFIX[lang] + "guides/" + o["slug"] + "/")}">{esc(o[lang]["title"])}</a></li>'
                     for o in guides if o is not g)
    steps = ''.join(f'<li>{esc(s)}</li>' for s in gl['steps'])
    content = f'''<main class="wrap" id="main"><article class="page">
  <p class="crumbs"><a href="{rel(path, PREFIX[lang])}">{esc(t["home"])}</a> › <a href="{rel(path, PREFIX[lang] + "guides/")}">{esc(t["n_guides"])}</a></p>
  <h1>{esc(gl["title"])}</h1>
  <p class="lead">{esc(gl["desc"])}</p>
  <h2 class="cl-head">{esc(t["g_steps"])}</h2>
  <ol class="glass howto">{steps}</ol>
  <p class="tip">💡 {esc(t["g_tip"])}: {esc(gl["tip"])}</p>
  {DL_BUTTONS.format(**{k: esc(t[k]) for k in ("d_and", "d_and_s", "d_win", "d_win_s")})}
  <nav class="others" aria-label="{esc(t["g_other"])}"><h2>{esc(t["g_other"])}</h2><ul>{others}</ul></nav>
</article></main>'''
    howto = {'@type': 'HowTo', 'name': gl['title'], 'description': gl['desc'], 'inLanguage': lang,
             'tool': {'@type': 'HowToTool', 'name': 'NJ Video'},
             'step': [{'@type': 'HowToStep', 'position': i + 1, 'text': s} for i, s in enumerate(gl['steps'])]}
    bc = crumbs_ld([(t['home'], PREFIX[lang]), (t['n_guides'], PREFIX[lang] + 'guides/'), (gl['title'], path)])
    return dict(title=f'{gl["title"]} | NJ Video', desc=gl['desc'], og_title=gl['title'], og_desc=gl['desc'],
                content=content, jsonld=ld(howto, bc), cur='guides')


def page_guides_index(lang, path, t):
    content = f'''<main class="wrap" id="main"><section class="page" style="max-width:1120px">
  <p class="crumbs"><a href="{rel(path, PREFIX[lang])}">{esc(t["home"])}</a></p>
  <h1>{esc(t["g_index_title"])}</h1>
  <p class="lead">{esc(t["g_index_desc"])}</p>
  <div class="gcards">{''.join(guide_card(g, lang, path, t) for g in guides)}</div>
</section></main>'''
    bc = crumbs_ld([(t['home'], PREFIX[lang]), (t['n_guides'], path)])
    return dict(title=f'{t["g_index_title"]} | NJ Video', desc=t['g_index_desc'], og_title=t['g_index_title'],
                og_desc=t['g_index_desc'], content=content, jsonld=ld(bc), cur='guides')


def fmt_date(d, lang):
    y, mo, da = d.split('-')
    return f'{int(da)}.{int(mo)}.{y}' if lang == 'de' else d


def page_changelog(lang, path, t):
    def block(kind, title, anchor):
        items = changelog.get(kind, [])
        # aktuelle Version immer zuerst, auch wenn make_changelog.py noch nicht gelaufen ist
        cards = []
        for i, e in enumerate(items):
            lines = ''.join(f'<li>{esc(l.lstrip("•· ").strip())}</li>' for l in e[lang].split('\n') if l.strip())
            latest = f'<span class="badge">{esc(t["cl_latest"])}</span>' if i == 0 else ''
            cards.append(f'<article class="glass cl{" latest" if i == 0 else ""}" id="{anchor}-{e["v"]}"><h3>{title} {e["v"]}{latest}'
                         f'<time datetime="{e["date"]}">{fmt_date(e["date"], lang)}</time></h3><ul>{lines}</ul></article>')
        return f'<h2 class="cl-head" id="{anchor}">{title}</h2><div class="cl-list">{"".join(cards)}</div>'
    content = f'''<main class="wrap" id="main"><section class="page">
  <p class="crumbs"><a href="{rel(path, PREFIX[lang])}">{esc(t["home"])}</a></p>
  <h1>{esc(t["cl_title"])}</h1>
  <p class="lead">{esc(t["cl_desc"])}</p>
  <div class="cl-tabs"><a href="#android">{esc(t["cl_android"])} {ver_a}</a><a href="#windows">{esc(t["cl_windows"])} {ver_w}</a></div>
  {block("android", esc(t["cl_android"]), "android")}
  {block("windows", esc(t["cl_windows"]), "windows")}
  {DL_BUTTONS.format(**{k: esc(t[k]) for k in ("d_and", "d_and_s", "d_win", "d_win_s")})}
</section></main>'''
    bc = crumbs_ld([(t['home'], PREFIX[lang]), (t['cl_title'], path)])
    return dict(title=f'{t["cl_title"]} | NJ Video', desc=t['cl_desc'], og_title=t['cl_title'], og_desc=t['cl_desc'],
                content=content, jsonld=ld(bc), cur='changelog')


PAGES = [('', page_home), ('changelog/', page_changelog), ('guides/', page_guides_index)] + \
        [(f'guides/{g["slug"]}/', (lambda g: lambda lang, path, t: page_guide(lang, path, t, g))(g)) for g in guides]


def render(lang, sub, builder):
    path = PREFIX[lang] + sub
    t = T(lang)
    p = builder(lang, path, t)
    url = SITE + path
    alternates = '\n'.join([f'<link rel="alternate" hreflang="{l}" href="{SITE + PREFIX[l] + sub}">' for l in LANGS] +
                           [f'<link rel="alternate" hreflang="x-default" href="{SITE + PREFIX["ar"] + sub}">'])
    langlinks = ''.join(f'<a href="{rel(path, PREFIX[l] + sub)}" hreflang="{l}" lang="{l}" aria-label="{texts[l]["lang_name"]}"'
                        + (' aria-current="page"' if l == lang else '') + f'>{LABEL[l]}</a>' for l in LANGS)
    a = rel(path, 'docs/assets/')
    values = {k: esc(v) for k, v in t.items()}
    values.update({
        'lang': lang, 'title': esc(p['title']), 'desc': esc(p['desc']), 'og_title': esc(p['og_title']), 'og_desc': esc(p['og_desc']),
        'url': url, 'site': SITE, 'a': a, 'font': FONT[lang], 'alternates': alternates, 'langlinks': langlinks,
        'jsonld': p['jsonld'], 'css': css.replace('{{a}}', a), 'content': p['content'],
        'home': rel(path, PREFIX[lang]), 'guides_url': rel(path, PREFIX[lang] + 'guides/'),
        'changelog_url': rel(path, PREFIX[lang] + 'changelog/'),
        'cur_guides': ' aria-current="page"' if p['cur'] == 'guides' else '',
        'cur_changelog': ' aria-current="page"' if p['cur'] == 'changelog' else '',
        'urls_js': json.dumps({l: rel(path, PREFIX[l] + sub) for l in LANGS}),
    })
    out = fill(layout, values, lang)
    assert '{{' not in out and '{verA}' not in out, (lang, sub)
    target = root / path / 'index.html'
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text('<!-- automatisch erzeugt aus tools/site/ (sync_root.py) – bitte dort bearbeiten -->\n' + out, encoding='utf-8')
    return path


written = [render(lang, sub, b) for sub, b in PAGES for lang in LANGS]

# Alte Adresse /docs/ → Startseite
(root / 'docs/index.html').write_text(f'''<!doctype html>
<html lang="ar"><head><meta charset="utf-8"><title>NJ Video</title>
<meta name="robots" content="noindex"><link rel="canonical" href="{SITE}">
<meta http-equiv="refresh" content="0; url=../"></head>
<body><a href="../">NJ Video</a></body></html>
''', encoding='utf-8')

# Sitemap mit Sprachvarianten
# Datum der neuesten Version (nicht „heute“, damit die Sitemap nur bei echten Änderungen wechselt)
today = max([e['date'] for k in changelog for e in changelog[k][:1]] or [datetime.date.today().isoformat()])
urls = []
for sub, _ in PAGES:
    alts = ''.join(f'\n    <xhtml:link rel="alternate" hreflang="{l}" href="{SITE + PREFIX[l] + sub}"/>' for l in LANGS)
    for lang in LANGS:
        urls.append(f'  <url>\n    <loc>{SITE + PREFIX[lang] + sub}</loc>\n    <lastmod>{today}</lastmod>{alts}\n  </url>')
(root / 'sitemap.xml').write_text(
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">\n'
    + '\n'.join(urls) + '\n</urlset>\n', encoding='utf-8')

# llms.txt – kurze Beschreibung für KI-Assistenten (https://llmstxt.org)
en, ar = T('en'), T('ar')
feat = lambda t, keys: '\n'.join(f'- {t[k]}: {t[k + "d"]}' for k in keys)
guide_list = '\n'.join(f'- [{g["en"]["title"]}]({SITE}en/guides/{g["slug"]}/): {g["en"]["desc"]}' for g in guides)
(root / 'llms.txt').write_text(f'''# NJ Video

> {en['desc']}

NJ Video (Android {ver_a}, Windows {ver_w}) is a free, open-source video and audio downloader built on Seal, yt-dlp and FFmpeg (GPLv3). Idea and development: Nawras Jessri (نورس جسري). Interface in Arabic, German and English. No ads, no accounts, no tracking. For private and family use only.

## Downloads

- [Android APK](https://github.com/{REPO}/releases/latest/download/NJ-Video.apk): Android 7.0 or newer
- [Windows installer](https://github.com/{REPO}/releases/download/windows/NJ-Video-Setup.exe): Windows 10 and 11
- [Source code](https://github.com/{REPO})
- [Version history]({SITE}en/changelog/)

## Features

{feat(en, ['f1', 'f2', 'f3', 'f4', 'f5', 'f6', 'f7', 'f8'])}

## New in {ver_a}

{feat(en, ['n1', 'n2', 'n3'])}

## Guides

{guide_list}

## Pages

- [English]({SITE}en/)
- [Deutsch]({SITE}de/)
- [العربية]({SITE})

## بالعربية

{ar['desc']}
''', encoding='utf-8')

print(f'Website erzeugt: Android {ver_a}, Windows {ver_w}, Downloads {stats.get("downloads")} – {len(written)} Seiten')
