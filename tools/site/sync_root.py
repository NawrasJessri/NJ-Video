# Baut die Website für GitHub Pages aus tools/site/template.html + tools/site/texts.json.
# Erzeugt statische Seiten (Text direkt im HTML – lesbar für Suchmaschinen und KI-Crawler):
#   index.html (Arabisch), de/index.html, en/index.html, sitemap.xml, llms.txt
#   docs/index.html = Weiterleitung auf die Startseite (alte Adresse /docs/)
# Versionsnummern kommen automatisch aus Version.kt und tauri.conf.json.
# Aufruf: python3 tools/site/sync_root.py
import html, json, pathlib, re

root = pathlib.Path(__file__).resolve().parents[2]
site_dir = root / 'tools/site'
SITE = 'https://nawrasjessri.github.io/NJ-Video/'
LANGS = ['ar', 'de', 'en']
OUT = {'ar': '', 'de': 'de/', 'en': 'en/'}  # Unterordner relativ zur Website
FONT = {'ar': 'cairo-arabic-wght-normal.woff2', 'de': 'cairo-latin-wght-normal.woff2', 'en': 'cairo-latin-wght-normal.woff2'}
LABEL = {'ar': 'ع', 'de': 'DE', 'en': 'EN'}

texts = json.loads((site_dir / 'texts.json').read_text(encoding='utf-8'))
template = (site_dir / 'template.html').read_text(encoding='utf-8')

m = re.search(r'Version\.Stable\(versionMajor = (\d+), versionMinor = (\d+), versionPatch = (\d+)\)',
              (root / 'buildSrc/src/main/kotlin/Version.kt').read_text(encoding='utf-8'))
ver_a = '.'.join(m.groups())
ver_w = json.loads((root / 'desktop/src-tauri/tauri.conf.json').read_text(encoding='utf-8'))['version']


def rel(src, dst):
    """Relativer Link von Seite src zu Seite dst (beide Sprachcodes)."""
    up = '../' if OUT[src] else ''
    return (up + OUT[dst]) or './'


def jsonld(lang, t):
    url = SITE + OUT[lang]
    person = {'@type': 'Person', '@id': SITE + '#nawras', 'name': 'Nawras Jessri',
              'alternateName': 'نورس جسري', 'image': SITE + 'docs/assets/photo.webp',
              'sameAs': ['https://github.com/NawrasJessri']}
    app = {'@type': 'SoftwareApplication', '@id': SITE + '#app', 'name': 'NJ Video',
           'description': t['desc'], 'url': url, 'inLanguage': ['ar', 'de', 'en'],
           'applicationCategory': 'MultimediaApplication',
           'operatingSystem': 'Android 7.0+, Windows 10, Windows 11',
           'softwareVersion': ver_a, 'isAccessibleForFree': True,
           'offers': {'@type': 'Offer', 'price': '0', 'priceCurrency': 'EUR'},
           'downloadUrl': ['https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk',
                           'https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe'],
           'image': SITE + 'docs/assets/icon.png',
           'screenshot': [SITE + 'docs/assets/ar_home_light.webp', SITE + 'docs/assets/win_tools.webp'],
           'license': 'https://www.gnu.org/licenses/gpl-3.0.html',
           'author': {'@id': SITE + '#nawras'}}
    faq = {'@type': 'FAQPage', 'inLanguage': lang, 'mainEntity': [
        {'@type': 'Question', 'name': t[f'q{i}'], 'acceptedAnswer': {'@type': 'Answer', 'text': t[f'a{i}']}}
        for i in range(1, 7)]}
    data = {'@context': 'https://schema.org', '@graph': [app, person, faq]}
    return json.dumps(data, ensure_ascii=False).replace('</', '<\\/')


def page(lang):
    t = {k: v.replace('{verA}', ver_a).replace('{verW}', ver_w) for k, v in texts[lang].items()}
    up = '../' if OUT[lang] else ''
    alternates = '\n'.join(
        [f'<link rel="alternate" hreflang="{l}" href="{SITE + OUT[l]}">' for l in LANGS] +
        [f'<link rel="alternate" hreflang="x-default" href="{SITE}">'])
    langlinks = ''.join(
        f'<a href="{rel(lang, l)}" hreflang="{l}" lang="{l}" aria-label="{texts[l]["lang_name"]}"'
        + (' aria-current="page"' if l == lang else '') + f'>{LABEL[l]}</a>' for l in LANGS)
    special = {
        'lang': lang, 'url': SITE + OUT[lang], 'site': SITE, 'a': up + 'docs/assets/', 'home': './',
        'font': FONT[lang], 'alternates': alternates, 'langlinks': langlinks,
        'verA': ver_a, 'verW': ver_w, 'jsonld': jsonld(lang, t),
        'urls_js': json.dumps({l: rel(lang, l) for l in LANGS}),
        'offer_js': json.dumps({l: [texts[l]['offer'], texts[l]['offer_go']] for l in LANGS}, ensure_ascii=False),
    }

    def sub(mo):
        k = mo.group(1)
        if k in special:
            return special[k]
        if k in t:
            return html.escape(t[k], quote=True)
        raise KeyError(f'Unbekannter Platzhalter {{{{{k}}}}} ({lang})')

    out = re.sub(r'\{\{(\w+)\}\}', sub, template)
    assert '{{' not in out and '{verA}' not in out, lang
    return ('<!-- automatisch erzeugt aus tools/site/template.html + texts.json (tools/site/sync_root.py) – bitte dort bearbeiten -->\n'
            + out)


for lang in LANGS:
    target = root / OUT[lang] / 'index.html'
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(page(lang), encoding='utf-8')

# Alte Adresse /docs/ → Startseite
(root / 'docs/index.html').write_text(f'''<!doctype html>
<html lang="ar"><head><meta charset="utf-8"><title>NJ Video</title>
<meta name="robots" content="noindex"><link rel="canonical" href="{SITE}">
<meta http-equiv="refresh" content="0; url=../"></head>
<body><a href="../">NJ Video</a></body></html>
''', encoding='utf-8')

# Sitemap mit Sprachvarianten
urls = []
for lang in LANGS:
    alts = ''.join(f'\n    <xhtml:link rel="alternate" hreflang="{l}" href="{SITE + OUT[l]}"/>' for l in LANGS)
    urls.append(f'  <url>\n    <loc>{SITE + OUT[lang]}</loc>{alts}\n  </url>')
(root / 'sitemap.xml').write_text(
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">\n'
    + '\n'.join(urls) + '\n</urlset>\n', encoding='utf-8')

# llms.txt – kurze Beschreibung für KI-Assistenten (https://llmstxt.org)
en, ar = texts['en'], texts['ar']
feat = lambda t, keys: '\n'.join(f'- {t[k]}: {t[k + "d"]}' for k in keys)
(root / 'llms.txt').write_text(f'''# NJ Video

> {en['desc']}

NJ Video (Android {ver_a}, Windows {ver_w}) is a free, open-source video and audio downloader built on Seal, yt-dlp and FFmpeg (GPLv3). Idea and development: Nawras Jessri (نورس جسري). Interface in Arabic, German and English. No ads, no accounts, no tracking. For private and family use only.

## Downloads

- [Android APK]( https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk ): Android 7.0 or newer
- [Windows installer]( https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe ): Windows 10 and 11
- [Source code](https://github.com/NawrasJessri/NJ-Video)

## Features

{feat(en, ['f1', 'f2', 'f3', 'f4', 'f5', 'f6', 'f7', 'f8'])}

## New in {ver_a}

{feat(en, ['n1', 'n2', 'n3', 'n4', 'n5', 'n6'])}

## Pages

- [English]({SITE}en/)
- [Deutsch]({SITE}de/)
- [العربية]({SITE})

## بالعربية

{ar['desc']}
'''.replace('( ', '(').replace(' )', ')'), encoding='utf-8')

print(f'Website erzeugt: Android {ver_a}, Windows {ver_w} – index.html, de/, en/, sitemap.xml, llms.txt')
