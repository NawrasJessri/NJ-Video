# Täglicher Link-Check: liest je Plattform öffentliche Testlinks aus yt-dlp und prüft nur die Infos (lädt keine Videos).
# ok      = mindestens ein Testlink liefert ein Format
# blocked = die Plattform sperrt den Server (Anmeldung/Bot-Prüfung/Rate-Limit) – sagt nichts über Handys aus
# fail    = alle Links scheitern aus anderem Grund
# Gemeldet wird erst, wenn eine vorher funktionierende Plattform zwei Tage nacheinander „fail“ ist.
import json, os, re, sys
import yt_dlp
import yt_dlp.extractor.extractors as ex

PLATFORMS = {'YouTube': 'YoutubeIE', 'Facebook': 'FacebookIE', 'Instagram': 'InstagramIE', 'TikTok': 'TikTokIE', 'X': 'TwitterIE',
             'Vimeo': 'VimeoIE', 'Dailymotion': 'DailymotionIE', 'SoundCloud': 'SoundcloudIE', 'Pinterest': 'PinterestIE', 'Telegram': 'TelegramEmbedIE'}
BLOCKED = re.compile(r'sign in|log ?in|cookies|not a bot|rate.?limit|429|403|captcha|geo.?restrict|IP address is blocked|empty media response', re.I)
TRIES = 5


class Quiet:
    def debug(self, m): pass
    warning = error = debug


def check(ie):
    urls = [t['url'] for t in getattr(ex, ie).get_testcases(False) if not t.get('skip')][:TRIES]
    last, blocked = '', False
    for u in urls:
        try:
            with yt_dlp.YoutubeDL({'quiet': True, 'logger': Quiet(), 'socket_timeout': 20, 'noplaylist': True, 'playlist_items': '1'}) as y:
                info = y.extract_info(u, download=False)
            first = next(iter(info['entries']), None) if info and info.get('entries') is not None else info
            if first and (first.get('url') or first.get('formats')):
                return 'ok', u
        except Exception as e:  # noqa: BLE001 – jede Ursache zählt als Fehlversuch
            last = re.sub(r'\x1b\[[\d;]*m', '', str(e)).split('\n')[0][:200]
            blocked |= bool(BLOCKED.search(last))
    return ('blocked' if blocked else 'fail'), last


def evaluate(old, now):
    """Zustand fortschreiben: {'Plattform': {'streak': Tage mit fail, 'ok': hat schon funktioniert}} + neue Meldungen."""
    state, alarms = {}, []
    for name, (res, _) in now.items():
        o = old.get(name, {'streak': 0, 'ok': False})
        streak = o['streak'] + 1 if res == 'fail' else (o['streak'] if res == 'blocked' else 0)
        state[name] = {'streak': streak, 'ok': o['ok'] or res == 'ok'}
        if state[name]['ok'] and res == 'fail' and streak == 2:
            alarms.append(name)
    return state, alarms


if __name__ == '__main__':
    path = sys.argv[1] if len(sys.argv) > 1 else 'linkcheck-state.json'
    old = json.load(open(path)) if os.path.exists(path) else {}
    now = {n: check(i) for n, i in PLATFORMS.items()}
    state, alarms = evaluate(old, now)
    json.dump(state, open(path, 'w'))
    icon = {'ok': '✅', 'blocked': '⚪', 'fail': '❌'}
    table = '| المنصة | النتيجة | التفاصيل |\n|---|---|---|\n' + '\n'.join(
        f'| {n} | {icon[r]} {r} | {d.replace("|", "/").replace("@", "@​")} |' for n, (r, d) in now.items())
    text = f'yt-dlp {yt_dlp.version.__version__}\n\n{table}\n\n⚪ = المنصة تحجب خادم الفحص، ولا يعني ذلك عطلاً على الهواتف.'
    print(text)
    if os.getenv('GITHUB_STEP_SUMMARY'):
        open(os.environ['GITHUB_STEP_SUMMARY'], 'a', encoding='utf-8').write(text)
    if os.getenv('GITHUB_OUTPUT'):
        open(os.environ['GITHUB_OUTPUT'], 'a').write(f'alarms={", ".join(alarms)}\n')
    open('linkcheck-report.md', 'w', encoding='utf-8').write(text)
