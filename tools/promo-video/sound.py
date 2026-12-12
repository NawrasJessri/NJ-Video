"""Interaktiver Ton für die Erklärvideos: lebendige Musik + Klänge passend zu jeder Bewegung (eigene Synthese, lizenzfrei).

Aufruf: python3 sound.py ereignisse.json ausgabe.wav dauer_sekunden
Die Ereignisse erzeugt motion.js (window.SFX) – render.js schreibt sie automatisch in eine JSON-Datei.

Musik (120 BPM, C-Dur, C–G–Am–F): jeder Szenenwechsel beginnt auf einem Taktschlag; davor Riser + Snare-Wirbel,
auf dem Wechsel Impact + Becken, danach steigt die Energie (Hi-Hats, Arpeggio, Lead). Die Musik weicht den Klängen
kurz aus (Ducking), damit Antippen, Wischen und Pop deutlich hörbar sind.
Klänge: whoosh, transition, tap, pop, swipe, sheet, ding, focus, rise, success, soft – räumlich nach Bildposition.
"""
import json
import sys
import wave

import numpy as np
from scipy.signal import butter, sosfilt

SR = 44100
events_file, out, dur = sys.argv[1], sys.argv[2], float(sys.argv[3])
# --music=datei.wav: edle Musik aus score.py statt der eingebauten Synthese (Bedien-Klänge sind dort schon musikalisch)
MUSIC = next((a.split("=", 1)[1] for a in sys.argv[4:] if a.startswith("--music=")), "")
data = json.load(open(events_file))
events = data.get("events", [])
cuts = [c for c in data.get("cuts", []) if 0.5 < c < dur - 1]
N = int(SR * dur) + SR
rng = np.random.default_rng(11)
BPM = 120
BEAT = 60 / BPM
BAR = 4 * BEAT
T = np.arange(N) / SR


def midi(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def filt(x, f, kind="low", order=2):
    if kind == "band":
        lo, hi = f
        return sosfilt(butter(order, [lo / (SR / 2), min(hi, SR / 2 - 200) / (SR / 2)], "band", output="sos"), x)
    return sosfilt(butter(order, min(f, SR / 2 - 200) / (SR / 2), kind, output="sos"), x)


def add(buf, sig, start, gain=1.0):
    i = int(round(start * SR))
    if i < 0:
        sig = sig[-i:]
        i = 0
    if i >= buf.shape[-1]:
        return
    j = min(buf.shape[-1], i + sig.shape[-1])
    buf[..., i:j] += gain * sig[..., : j - i]


def pan2(sig, p):
    a = (p + 1) * np.pi / 4
    return np.stack([sig * np.cos(a), sig * np.sin(a)])


def env(L, a=0.005, r=0.1):
    e = np.ones(L)
    ai, ri = max(1, int(a * SR)), max(1, int(r * SR))
    e[: min(ai, L)] = np.linspace(0, 1, min(ai, L))
    if ri < L:
        e[-ri:] *= np.linspace(1, 0, ri)
    return e


def saw(f, L, ph=0.0):
    t = np.arange(L) / SR
    return 2 * ((t * f + ph) % 1.0) - 1


def noise(L):
    return rng.standard_normal(L)


# ---------------- Abschnitte ----------------
bounds = [0.0] + cuts + [dur]
sections = list(zip(bounds[:-1], bounds[1:]))
n_sec = len(sections)


def section_of(t):
    for i, (a, b) in enumerate(sections):
        if a <= t < b:
            return i, a, b
    return n_sec - 1, sections[-1][0], sections[-1][1]


def energy(i):
    if i == 0:
        return 0  # Intro
    if i == n_sec - 1:
        return 3  # Finale
    return 1 + (i % 2)  # abwechselnd 1/2 – lebendig, nicht eintönig


# ---------------- Instrumente ----------------
def kick():
    L = int(0.38 * SR)
    t = np.arange(L) / SR
    f = 48 + 120 * np.exp(-t * 30)
    ph = 2 * np.pi * np.cumsum(f) / SR
    click = filt(noise(L), 3000, "high") * np.exp(-t * 300) * 0.3
    return np.tanh(1.4 * np.sin(ph) * np.exp(-t * 6.5)) + click


def clap():
    L = int(0.3 * SR)
    t = np.arange(L) / SR
    n = filt(noise(L), (1000, 6000), "band")
    bursts = sum(np.exp(-((t - d) ** 2) / 0.000004) for d in (0.0, 0.011, 0.022))
    return n * (np.exp(-t * 16) + 0.8 * bursts) * 0.5


def hat(open_=False):
    L = int((0.22 if open_ else 0.045) * SR)
    t = np.arange(L) / SR
    return filt(noise(L), 8000, "high") * np.exp(-t * (12 if open_ else 80)) * 0.2


def crash():
    L = int(2.2 * SR)
    t = np.arange(L) / SR
    return filt(noise(L), 5000, "high") * np.exp(-t * 1.8) * 0.35


def impact():
    L = int(1.6 * SR)
    t = np.arange(L) / SR
    f = 32 + 90 * np.exp(-t * 9)
    sub = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 2.4)
    body = filt(noise(L), 400) * np.exp(-t * 7) * 0.6
    return np.tanh(1.6 * (sub + body))


def riser(length):
    L = int(length * SR)
    t = np.arange(L) / SR
    x = t / length
    n = noise(L)
    out = np.zeros(L)
    for k in range(10):  # wandernder Bandpass
        a, b = k * L // 10, (k + 1) * L // 10
        fc = 400 * (12 ** (k / 9))
        out[a:b] = filt(n, (fc * 0.7, fc * 1.4), "band")[a:b]
    tone = np.sin(2 * np.pi * np.cumsum(220 + 880 * x ** 2) / SR) * 0.25
    return (out * 0.8 + tone) * x ** 2


def pluck(f, L):
    t = np.arange(L) / SR
    s = saw(f, L) * 0.6 + saw(f * 1.006, L) * 0.4
    s = filt(s, 2600) * np.exp(-t * 7)
    return s * env(L, 0.002, 0.05)


def pad(notes, L, bright):
    s = np.zeros(L)
    for m in notes:
        for d in (-0.08, 0.0, 0.08):
            s += saw(midi(m + d * 0.1) * (1 + d * 0.01), L, rng.random())
    s = filt(s / (3 * len(notes)), bright)
    return s * env(L, 0.25, 0.4)


def bassnote(f, L):
    t = np.arange(L) / SR
    s = np.sin(2 * np.pi * f * t) + 0.35 * filt(saw(f, L), 600)
    return s * env(L, 0.005, 0.06)


def lead(f, L):
    t = np.arange(L) / SR
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t) * np.clip(t * 4, 0, 1)
    ph = np.cumsum(f * vib) / SR
    s = (2 * (ph % 1) - 1) * 0.5 + np.sign(np.sin(2 * np.pi * ph)) * 0.25
    return filt(s, 3800) * env(L, 0.01, 0.12)


CHORDS = [(36, [60, 64, 67]), (43, [59, 62, 67]), (45, [60, 64, 69]), (41, [60, 65, 69])]  # C G Am F
MELODY = [76, 74, 72, 74, 76, 79, 76, 74, 72, 69, 72, 74, 72, 71, 67, 72]

drums = np.zeros(N)
music = np.zeros((2, N))
K, C, H, HO = kick(), clap(), hat(), hat(True)

beats = int(dur / BEAT) + 1
for b in range(beats):
    t0 = b * BEAT
    i, sa, sb = section_of(t0)
    e = energy(i)
    local = int(round((t0 - sa) / BEAT))  # Schlag innerhalb der Szene → jede Szene beginnt auf „Eins“
    if t0 >= dur - 1.6:
        continue
    if e >= 1:
        add(drums, K, t0)
        if local % 2 == 1:
            add(drums, C, t0)
        add(drums, HO * (0.5 if e == 1 else 0.8), t0 + BEAT / 2)
        if e >= 2:
            for s in (0.25, 0.75):
                add(drums, H, t0 + s * BEAT)
    elif t0 >= 1.0:
        add(drums, H * 0.6, t0 + BEAT / 2)
        if local % 4 == 0:
            add(drums, K * 0.45, t0)

# Sidechain
phase = (T % BEAT) / BEAT
duck = 1 - 0.6 * np.exp(-phase * 8)

bars = int(dur / BAR) + 2
for bi in range(bars):
    t0 = bi * BAR
    if t0 >= dur:
        break
    i, sa, _ = section_of(t0)
    e = energy(i)
    root, notes = CHORDS[bi % 4]
    L = int(BAR * SR)
    bright = [900, 2400, 3200, 4200][e]
    p = pad(notes, L + int(0.4 * SR), bright) * (0.55 if e == 0 else 0.4)
    add(music, np.stack([p, np.roll(p, 220)]), t0)
    # Bass: Achtel mit Oktavsprung (treibend)
    if e >= 1:
        for k in range(8):
            f = midi(root + (12 if k % 2 else 0))
            add(music, pan2(bassnote(f, int(BEAT / 2 * SR * 0.9)), 0) * 0.42, t0 + k * BEAT / 2)
    # Arpeggio-Pluck (16tel) – im Stereo verteilt
    arp = notes + [notes[0] + 12, notes[1] + 12]
    step = BEAT / (4 if e >= 2 else 2)
    for k in range(int(BAR / step)):
        if e == 0 and t0 < 1.0:
            continue
        m = arp[(k * 3 + bi) % len(arp)] + 12
        add(music, pan2(pluck(midi(m), int(0.32 * SR)), 0.6 * np.sin(k * 0.9)) * (0.16 if e < 2 else 0.2), t0 + k * step)
    # Melodie im Finale und in Szenen mit Energie 2
    if e >= 2:
        for k in range(4):
            m = MELODY[(bi * 4 + k) % len(MELODY)]
            add(music, pan2(lead(midi(m), int(BEAT * SR * 0.95)), 0.1) * (0.2 if e == 3 else 0.12), t0 + k * BEAT)

# Übergänge: Riser + Snare-Wirbel davor, Impact + Becken auf dem Wechsel
fx = np.zeros((2, N))
for c in cuts:
    rl = min(2.0, max(0.8, c - section_of(c - 0.01)[1] - 0.2))
    r = riser(rl)
    add(fx, np.stack([r, np.roll(r, 330)]) * 0.35, c - rl)
    pos, stp = c - BEAT, BEAT / 4
    while pos < c - 0.03:
        g = 0.25 + 0.75 * (1 - (c - pos) / BEAT)
        add(drums, C * g * 0.7, pos)
        stp = max(BEAT / 12, stp * 0.8)
        pos += stp
    add(fx, pan2(impact(), 0) * 0.75, c)
    cr = crash()
    add(fx, np.stack([cr, np.roll(cr, 500)]), c)
# Schluss: großer Akkord klingt aus
end = dur - 1.6
add(fx, pan2(impact(), 0) * 0.6, end)
fin = pad([48, 55, 60, 64, 67, 72], int(2.4 * SR), 3000)
add(music, np.stack([fin, np.roll(fin, 300)]) * 0.9, end)

# ---------------- Klänge für Bewegungen ----------------
def s_whoosh(L=0.38, up=True):
    n = int(L * SR)
    x = np.linspace(0, 1, n)
    src = noise(n)
    out = np.zeros(n)
    for k in range(8):
        a, b = k * n // 8, (k + 1) * n // 8
        fc = 500 * (8 ** ((k / 7) if up else (1 - k / 7)))
        out[a:b] = filt(src, (fc * 0.6, fc * 1.6), "band")[a:b]
    return out * np.sin(np.pi * x) ** 1.5 * 0.9


def s_tap():
    n = int(0.09 * SR)
    t = np.arange(n) / SR
    click = filt(noise(n), 2500, "high") * np.exp(-t * 400) * 0.5
    blip = np.sin(2 * np.pi * 1400 * t * (1 - t * 3)) * np.exp(-t * 55) * 0.6
    return click + blip


def s_pop():
    n = int(0.14 * SR)
    t = np.arange(n) / SR
    f = 280 + 1100 * (1 - np.exp(-t * 40))
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 30) * 0.7


def s_ding():
    n = int(0.9 * SR)
    t = np.arange(n) / SR
    s = 0
    for f, g in ((1568, 1), (2093, 0.6), (3136, 0.25)):
        s = s + g * np.sin(2 * np.pi * f * t + 1.5 * np.sin(2 * np.pi * f * 1.41 * t) * np.exp(-t * 8))
    return s * np.exp(-t * 5) * 0.32


def s_success():
    n = int(1.1 * SR)
    out = np.zeros(n)
    for k, m in enumerate((72, 76, 79, 84)):
        L = n - int(k * 0.08 * SR)
        t = np.arange(L) / SR
        tone = (np.sin(2 * np.pi * midi(m) * t) + 0.3 * np.sin(4 * np.pi * midi(m) * t)) * np.exp(-t * 4)
        out[n - L:] += tone * 0.22
    return out


def s_rise(L):
    n = int(min(L, 2.5) * SR)
    t = np.arange(n) / SR
    x = t / (n / SR)
    s = np.sin(2 * np.pi * np.cumsum(500 + 900 * x) / SR)
    return s * x * (1 - x ** 8) * 0.12


def s_soft():
    n = int(0.25 * SR)
    t = np.arange(n) / SR
    return (np.sin(2 * np.pi * 2637 * t) * 0.5 + np.sin(2 * np.pi * 3951 * t) * 0.3) * np.exp(-t * 22) * 0.35


def s_focus():
    n = int(0.6 * SR)
    t = np.arange(n) / SR
    sh = filt(noise(n), (4000, 9000), "band") * np.exp(-t * 6) * 0.4
    return sh + np.sin(2 * np.pi * 1760 * t) * np.exp(-t * 9) * 0.2


sfx = np.zeros((2, N))
dk = np.zeros(N)  # Ausweich-Hüllkurve für die Musik
for e in events:
    t, kind, p = float(e["t"]), e["kind"], float(e.get("x", 0)) * 0.7
    if t >= dur - 0.2:
        continue
    g, s = 1.0, None
    if kind == "whoosh":
        s, g = s_whoosh(0.4), 0.5
    elif kind == "transition":
        s, g = s_whoosh(0.7, True), 0.6
    elif kind == "swipe":
        s, g = s_whoosh(0.25, False), 0.4
    elif kind == "sheet":
        s, g = s_whoosh(0.32, True), 0.45
    elif kind == "tap":
        s, g = s_tap(), 0.85
    elif kind == "pop":
        s, g = s_pop(), 0.55
    elif kind == "ding":
        s, g = s_ding(), 0.75
    elif kind == "success":
        s, g = s_success(), 0.8
    elif kind == "focus":
        s, g = s_focus(), 0.5
    elif kind == "soft":
        s, g = s_soft(), 0.45
    elif kind == "rise":
        nxt = [x["t"] for x in events if x["kind"] == "success" and x["t"] > t]
        s, g = s_rise((nxt[0] - t) if nxt else 1.5), 1.0
    if MUSIC and kind in ("pop", "ding", "success", "focus", "soft", "rise"):
        continue  # spielt die Musik selbst (Marimba, Glockenspiel, Harfe …)
    if MUSIC and kind == "tap":
        s, g = s_tap()[: int(0.02 * SR)] * env(int(0.02 * SR), 0.001, 0.015), 0.6  # nur ein feiner Klick
    if s is None:
        continue
    add(sfx, pan2(s, p) * g, t)
    if kind in ("tap", "ding", "success", "pop"):
        i0, i1 = int(t * SR), int((t + 0.35) * SR)
        dk[i0:min(N, i1)] = np.maximum(dk[i0:min(N, i1)], 0.35)

# einfacher Hall für die Klänge
rev = np.zeros_like(sfx)
for d, g in ((0.029, 0.35), (0.037, 0.3), (0.043, 0.27), (0.053, 0.22), (0.071, 0.15)):
    k = int(d * SR)
    rev[:, k:] += sfx[:, :-k] * g
rev[1] = np.roll(rev[1], 180)
dk = sosfilt(butter(1, 12 / (SR / 2), output="sos"), dk)

if MUSIC:
    import subprocess
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", MUSIC, "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    ext = np.frombuffer(raw, np.float32).reshape(-1, 2).T.astype(float)
    bed = np.zeros((2, N))
    bed[:, : min(N, ext.shape[1])] = ext[:, :N]
    mix = bed * 1.0 + fx * 0.35 + sfx * 0.8 + filt(rev, 6000) * 0.4
else:
    mix = (music * duck + np.stack([drums, drums]) * 0.8) * (1 - dk) + fx * 0.9 + sfx + filt(rev, 6000) * 0.5
mix = filt(mix, 28, "high")
fade = int(0.6 * SR)
endi = int(dur * SR)
mix = mix[:, :endi]
mix[:, -fade:] *= np.linspace(1, 0, fade)
mix[:, : int(0.05 * SR)] *= np.linspace(0, 1, int(0.05 * SR))
mix = np.tanh(mix / np.max(np.abs(mix)) * 1.6) / np.tanh(1.6) * 0.89

with wave.open(out, "wb") as w:
    w.setnchannels(2)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes((mix.T * 32767).astype(np.int16).tobytes())
print("Ton:", out, f"{len(events)} Klänge, {len(cuts)} Szenenwechsel")
