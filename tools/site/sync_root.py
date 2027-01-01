# Erzeugt aus tools/site/index.src.html die veröffentlichten Seiten. GitHub Pages veröffentlicht aus docs/ (geprüft 01.01.2027):
#   docs/index.html                     – Startseite, Sprache nach Gerät/Auswahl (Text für Suchmaschinen: Arabisch)
#   docs/{ar,de,en,fr,es,uk}/index.html – feste Sprachseiten mit fertigem Text, Titel und Beschreibung für Google
#   docs/sitemap.xml
# Dieselben Seiten liegen als Kopie im Hauptordner (falls Pages einmal auf „/ (root)“ umgestellt wird).
# Aufruf: python3 tools/site/sync_root.py   (braucht node zum Lesen der Texte). docs/index.html nie von Hand ändern.
import datetime, html, json, pathlib, re, subprocess
root = pathlib.Path(__file__).resolve().parents[2]
BASE = 'https://nawrasjessri.github.io/NJ-Video/'
LANGS = ['ar', 'de', 'en', 'fr', 'es', 'uk']
LOCALE = {'ar': 'ar_AR', 'de': 'de_DE', 'en': 'en_US', 'fr': 'fr_FR', 'es': 'es_ES', 'uk': 'uk_UA'}

src = (root / 'tools/site/index.src.html').read_text(encoding='utf-8')
block = src[src.index('const T = {'):src.index('const vSuf')]
T = json.loads(subprocess.run(['node', '-e', block + ';process.stdout.write(JSON.stringify(T))'], capture_output=True, text=True, check=True).stdout)
keys = set(re.findall(r'data-t="(\w+)"', src))
for l in LANGS:
    missing = sorted((keys | set(T['en'])) - set(T[l]))
    assert not missing, f'{l}: Texte fehlen: {missing}'


def paths(s, up='', assets='assets/'):
    s = re.sub(r'(src|href|srcset)="assets/', rf'\1="{up}{assets}', s)
    s = s.replace('url(assets/', f'url({up}{assets}').replace("fetch('assets/", f"fetch('{up}{assets}")
    return s.replace('href="privacy.html"', f'href="{up}privacy.html"')


def meta(l, url):
    d, e = T[l], html.escape
    app = {
        '@context': 'https://schema.org', '@type': 'SoftwareApplication', 'name': 'NJ Video', 'description': d['m_desc'],
        'applicationCategory': 'MultimediaApplication', 'operatingSystem': 'Android 7.0+, Windows 10, Windows 11',
        'url': url, 'image': BASE + 'assets/og.jpg', 'inLanguage': LANGS, 'isAccessibleForFree': True,
        'downloadUrl': 'https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk',
        'license': 'https://www.gnu.org/licenses/gpl-3.0.html',
        'author': {'@type': 'Person', 'name': 'Nawras Jessri', 'alternateName': 'نورس جسري'},
        'offers': {'@type': 'Offer', 'price': '0', 'priceCurrency': 'EUR'},
    }
    alt = ''.join(f'<link rel="alternate" hreflang="{x}" href="{BASE}{x}/">\n' for x in LANGS)
    return (f'<title>{e(d["m_title"])}</title>\n<meta name="description" content="{e(d["m_desc"])}">\n'
            f'<link rel="canonical" href="{url}">\n{alt}<link rel="alternate" hreflang="x-default" href="{BASE}">\n'
            f'<meta property="og:type" content="website">\n<meta property="og:locale" content="{LOCALE[l]}">\n'
            f'<meta property="og:title" content="{e(d["m_title"])}">\n<meta property="og:description" content="{e(d["m_desc"])}">\n'
            f'<meta property="og:image" content="{BASE}assets/og.jpg">\n<meta property="og:url" content="{url}">\n'
            f'<script type="application/ld+json">{json.dumps(app, ensure_ascii=False)}</script>\n')


def page(l, fixed):
    s = re.sub(r'<!--META-->.*?<!--/META-->\n', lambda m: meta(l, BASE + (f'{l}/' if fixed else '')), src, flags=re.S)
    s = re.sub(r'(data-t="(\w+)"[^>]*>)(?=</)', lambda m: m[1] + html.escape(T[l][m[2]], quote=False), s)
    s = s.replace('<html lang="ar" dir="rtl">', f'<html lang="{l}" dir="{T[l]["dir"]}"' + (f' data-page="{l}"' if fixed else '') + '>', 1)
    note = '<!-- automatisch aus tools/site/index.src.html erzeugt (tools/site/sync_root.py) – bitte dort bearbeiten -->\n'
    return s.replace('<!doctype html>\n', '<!doctype html>\n' + note, 1)


day = datetime.date.today().isoformat()
urls = [BASE] + [f'{BASE}{l}/' for l in LANGS] + [BASE + 'privacy.html']
sitemap = ('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
           + ''.join(f'  <url><loc>{u}</loc><lastmod>{day}</lastmod></url>\n' for u in urls) + '</urlset>\n')
for out, assets in ((root / 'docs', 'assets/'), (root, 'docs/assets/')):
    (out / 'index.html').write_text(paths(page('ar', False), '', assets), encoding='utf-8')
    for l in LANGS:
        (out / l).mkdir(exist_ok=True)
        (out / l / 'index.html').write_text(paths(page(l, True), '../', assets), encoding='utf-8')
    (out / 'sitemap.xml').write_text(sitemap, encoding='utf-8')
(root / 'stats.html').write_text((root / 'docs/stats.html').read_text(encoding='utf-8'), encoding='utf-8')
(root / 'privacy.html').write_text(paths((root / 'docs/privacy.html').read_text(encoding='utf-8'), '', 'docs/assets/'), encoding='utf-8')
print('docs/ und Hauptordner: Startseite, 6 Sprachseiten und sitemap.xml aktualisiert')
