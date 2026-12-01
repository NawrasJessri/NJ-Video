# Erzeugt tools/site/changelog.json aus der Git-Historie: für jede Android- und Windows-Version
# den Text „Was ist neu“ (nj_whats_new_body bzw. whats_new_body) in ar/de/en.
# Aufruf (bei jedem Release, braucht die volle Git-Historie): python3 tools/site/make_changelog.py
import html, json, pathlib, re, subprocess

root = pathlib.Path(__file__).resolve().parents[2]
OUT = root / 'tools/site/changelog.json'
LANG_DIRS = {'en': 'values', 'de': 'values-de', 'ar': 'values-ar'}


def git(*args):
    return subprocess.run(['git', *args], cwd=root, capture_output=True, text=True).stdout


def show(commit, path):
    r = subprocess.run(['git', 'show', f'{commit}:{path}'], cwd=root, capture_output=True, text=True)
    return r.stdout if r.returncode == 0 else None


def android_body(xml):
    m = re.search(r'<string name="nj_whats_new_body">(.*?)</string>', xml or '', re.S)
    if not m:
        return None
    s = m.group(1).replace('\\n', '\n').replace("\\'", "'").replace('\\"', '"')
    return html.unescape(s).strip()


def desktop_bodies(js):
    """Letzter whats_new_body je Sprache (spätere Object.assign überschreiben frühere)."""
    if not js:
        return None
    script = ("global.window={NJ_I18N:{}};" + js +
              ";const w=window.NJ_I18N;process.stdout.write(JSON.stringify({ar:w.ar&&w.ar.whats_new_body,de:w.de&&w.de.whats_new_body,en:w.en&&w.en.whats_new_body}))")
    r = subprocess.run(['node', '-e', script], capture_output=True, text=True)
    try:
        return json.loads(r.stdout)
    except Exception:
        return None


def versions(path, pattern):
    """(Version, Datum, Commit) – je Version der neueste Commit, der diese Version enthält."""
    seen = {}
    for line in git('log', '--format=%H %cs', '--', path).splitlines():
        commit, date = line.split()
        src = show(commit, path)
        m = re.search(pattern, src or '')
        if not m:
            continue
        v = '.'.join(m.groups()) if len(m.groups()) > 1 else m.group(1)
        if v not in seen:
            seen[v] = (date, commit)
    return seen


data = {'android': [], 'windows': []}

for v, (date, commit) in versions('buildSrc/src/main/kotlin/Version.kt',
                                  r'Version\.Stable\(versionMajor = (\d+), versionMinor = (\d+), versionPatch = (\d+)\)').items():
    bodies = {l: android_body(show(commit, f'app/src/main/res/{d}/strings.xml')) for l, d in LANG_DIRS.items()}
    if all(bodies.values()):
        data['android'].append({'v': v, 'date': date, **bodies})

for v, (date, commit) in versions('desktop/src-tauri/tauri.conf.json', r'"version": "([\d.]+)"').items():
    b = desktop_bodies(show(commit, 'desktop/src/i18n.js'))
    if b and all(b.values()):
        data['windows'].append({'v': v, 'date': date, **b})

key = lambda e: tuple(int(x) for x in e['v'].split('.'))
for k in data:
    data[k].sort(key=key, reverse=True)
    # gleiche Texte bei Folgeversionen (nur Fehlerbehebung ohne neuen Text) zusammenfassen
    out = []
    for e in data[k]:
        if out and all(out[-1][l] == e[l] for l in ('ar', 'de', 'en')):
            continue
        out.append(e)
    data[k] = out

OUT.write_text(json.dumps(data, ensure_ascii=False, indent=1) + '\n', encoding='utf-8')
print({k: [e['v'] for e in v] for k, v in data.items()})
