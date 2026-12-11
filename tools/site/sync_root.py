# Kopiert docs/index.html als index.html in den Hauptordner (für GitHub Pages mit Quelle „/ (root)“).
# Aufruf: python3 tools/site/sync_root.py
import re, pathlib
root = pathlib.Path(__file__).resolve().parents[2]
s = (root / 'docs/index.html').read_text(encoding='utf-8')
s = re.sub(r'(src|href|srcset)="assets/', r'\1="docs/assets/', s)
s = s.replace('github.io/NJ-Video/assets/', 'github.io/NJ-Video/docs/assets/')
(root / 'index.html').write_text('<!-- automatisch aus docs/index.html erzeugt (tools/site/sync_root.py) – bitte dort bearbeiten -->\n' + s, encoding='utf-8')
print('index.html aktualisiert')

# Statistik-Seite (3.1.0) ebenfalls in den Hauptordner
(root / 'stats.html').write_text((root / 'docs/stats.html').read_text(encoding='utf-8'), encoding='utf-8')
print('stats.html aktualisiert')

# Datenschutz-Seite (4.0) – Bilder liegen im Hauptordner unter docs/assets
p = (root / 'docs/privacy.html').read_text(encoding='utf-8')
p = re.sub(r'(src|href|srcset)="assets/', r'\1="docs/assets/', p)
(root / 'privacy.html').write_text(p, encoding='utf-8')
print('privacy.html aktualisiert')
