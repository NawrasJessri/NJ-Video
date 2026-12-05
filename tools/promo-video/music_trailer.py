"""Spannende Trailer-Musik (eigene Synthese, lizenzfrei) – passend zu den Szenenwechseln des Erklärvideos.

Aufruf: python3 music_trailer.py ausgabe.wav [dauer=60] [--cuts=4.5,20.5,...] [--minor=8.5,12.5,...]
Benötigt: numpy, scipy.
120 BPM (Takt = 2 s), a-Moll (Am–F–C–E). Vor jedem Szenenwechsel ein Whoosh/Riser, auf dem Wechsel ein Impact
(bei großen Wechseln zusätzlich ein tiefer „Braam“). Aufbau: Ticken + Herzschlag → treibendes Ostinato mit Trommeln
→ volle Energie mit Melodie → großes Finale mit Ausklang.
"""
import sys
import wave

import numpy as np
from scipy.signal import butter, sosfilt

SR = 44100
args = [a for a in sys.argv[1:] if not a.startswith("--")]
opts = dict(a[2:].split("=", 1) for a in sys.argv[1:] if a.startswith("--") and "=" in a)
out = args[0] if args else "music_trailer.wav"
dur = float(args[1]) if len(args) > 1 else 60.0
CUTS = [float(x) for x in opts.get("cuts", "4.5,20.5,27.5,34.5,41,46,52.5").split(",")]
MINOR = [float(x) for x in opts.get("minor", "8.5,12.5,16.5").split(",") if x]
N = int(SR * dur)
BEAT = 0.5
BAR = 2.0
rng = np.random.default_rng(11)
START = CUTS[0]      # Ende der Einleitung
PEAK = CUTS[1]       # ab hier volle Trommeln
FULL = CUTS[2]       # ab hier Hi-Hats + Melodie
FINAL = CUTS[-1]     # Abschluss


def midi(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def filt(x, f, kind="low", order=2):
    if kind == "band":
        return sosfilt(butter(order, [f[0] / (SR / 2), f[1] / (SR / 2)], "band", output="sos"), x)
    return sosfilt(butter(order, min(f, SR / 2 - 100) / (SR / 2), kind, output="sos"), x)


def saw(freq, length, phase=0.0):
    t = np.arange(length) / SR
    return 2 * ((t * freq + phase) % 1.0) - 1


def add(buf, sig, start, gain=1.0):
    i = int(start * SR)
    if i >= len(buf) or i + len(sig) <= 0:
        return
    if i < 0:
        sig, i = sig[-i:], 0
    j = min(len(buf), i + len(sig))
    buf[i:j] += sig[: j - i] * gain


def env(length, a=0.01, r=0.1):
    e = np.ones(length)
    ai, ri = max(1, int(a * SR)), max(1, int(r * SR))
    e[: min(ai, length)] = np.linspace(0, 1, min(ai, length))
    e[-min(ri, length):] *= np.linspace(1, 0, min(ri, length))
    return e


t = np.arange(N) / SR
chords = [(45, [57, 60, 64]), (41, [57, 60, 65]), (48, [55, 60, 64]), (40, [56, 59, 64])]  # Am F C E


def chord_at(sec):
    return chords[int(sec // BAR) % 4]


drums, low, pad, mel, fx = (np.zeros(N) for _ in range(5))

# ---------- Klänge ----------
def kick(f0=50, decay=6.0):
    L = int(0.5 * SR)
    tt = np.arange(L) / SR
    f = f0 + 120 * np.exp(-tt * 30)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-tt * decay)


def tom(f0=90):
    L = int(0.6 * SR)
    tt = np.arange(L) / SR
    f = f0 * (1 + 0.6 * np.exp(-tt * 18))
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-tt * 5)
    skin = filt(rng.standard_normal(L), 1200) * np.exp(-tt * 25) * 0.3
    return body + skin


def snare():
    L = int(0.3 * SR)
    tt = np.arange(L) / SR
    return filt(rng.standard_normal(L), (1500, 7000), "band") * np.exp(-tt * 14) * 0.6 + \
        np.sin(2 * np.pi * 200 * tt) * np.exp(-tt * 25) * 0.3


def tick():
    L = int(0.03 * SR)
    tt = np.arange(L) / SR
    return filt(rng.standard_normal(L), 4000, "high") * np.exp(-tt * 200) * 0.5


def hat():
    L = int(0.06 * SR)
    tt = np.arange(L) / SR
    return filt(rng.standard_normal(L), 7500, "high") * np.exp(-tt * 60) * 0.25


def impact(big=True):
    L = int((2.5 if big else 1.2) * SR)
    tt = np.arange(L) / SR
    sub = np.sin(2 * np.pi * np.cumsum(38 + 60 * np.exp(-tt * 8)) / SR) * np.exp(-tt * (1.6 if big else 3.5))
    crack = filt(rng.standard_normal(L), 3000) * np.exp(-tt * 9) * 0.6
    tail = filt(rng.standard_normal(L), 800) * np.exp(-tt * 1.8) * 0.25 if big else 0
    return sub + crack + tail


def braam(root):
    L = int(2.6 * SR)
    tt = np.arange(L) / SR
    sig = np.zeros(L)
    for m in (root - 12, root - 5, root, root + 3):
        for d in (-0.15, 0.0, 0.14):
            sig += saw(midi(m) * 2 ** (d / 12), L, rng.random())
    out_ = np.zeros(L)
    seg = int(0.05 * SR)
    for i in range(0, L, seg):   # Filter öffnet und schließt wieder (das typische „Braam“)
        f = 250 + 2200 * np.exp(-((i / SR - 0.25) ** 2) / 0.25)
        out_[i:i + seg] = filt(sig[max(0, i - 2048):i + seg], f)[-len(sig[i:i + seg]):]
    return out_ * env(L, 0.04, 1.4) / 10


def whoosh(length):
    L = int(length * SR)
    noise = rng.standard_normal(L)
    sweep = np.zeros(L)
    for k, cf in enumerate(np.linspace(300, 8000, 24)):
        a, b = k * L // 24, (k + 1) * L // 24
        sweep[a:b] = filt(noise, (max(150, cf * 0.5), min(SR / 2 - 300, cf * 1.5)), "band")[a:b]
    return sweep * np.linspace(0, 1, L) ** 2.5


# ---------- Einleitung: Uhr-Ticken + Herzschlag ----------
b = 0.0
while b < START:
    add(drums, tick(), b, 0.7)
    if int(round(b / BEAT)) % 2 == 0:
        add(drums, kick(45, 9), b, 0.55)
        add(drums, kick(45, 9), b + 0.18, 0.35)
    b += BEAT

# Drone in der Einleitung (dunkel, langsam heller)
Ld = int(START * SR) + int(0.5 * SR)
dr = sum(saw(midi(m) * 2 ** (d / 12), Ld, rng.random()) for m in (33, 45, 52) for d in (-0.1, 0.1))
dr_f = np.zeros(Ld)
seg = int(0.1 * SR)
for i in range(0, Ld, seg):
    dr_f[i:i + seg] = filt(dr[max(0, i - 2048):i + seg], 150 + 900 * (i / Ld) ** 2)[-len(dr[i:i + seg]):]
add(pad, dr_f * env(Ld, 0.8, 0.5) / 7, 0)

# ---------- Hauptteil: Ostinato, Trommeln, Pads ----------
step = BEAT / 4
pos = START
while pos < FINAL - 0.01:
    root, notes = chord_at(pos)
    k = int(round((pos - START) / step))
    m = root - 12 + (12 if k % 4 == 2 else 0) + (7 if k % 8 == 6 else 0)
    L = int(step * SR)
    tt = np.arange(L) / SR
    f = midi(m)
    s = (saw(f, L) * 0.7 + np.sin(2 * np.pi * f * tt)) * np.exp(-tt * 9)
    progress = min(1.0, (pos - START) / (FINAL - START))
    s = filt(s, 500 + 2500 * progress)
    add(low, s, pos, 0.42 if k % 4 == 0 else 0.3)
    pos += step

for bi in range(int(START // BAR), int(FINAL // BAR) + 1):
    t0 = bi * BAR
    root, notes = chords[bi % 4]
    L = int(BAR * SR) + int(0.3 * SR)
    p = sum(saw(midi(n) * 2 ** (d / 12), L, rng.random()) for n in notes for d in (-0.08, 0.0, 0.09))
    p = filt(p, 1800 if t0 >= FULL else 1100) * env(L, 0.25, 0.4) / 16
    add(pad, p, max(t0, START))

b = START
while b < FINAL - 0.01:
    beat = int(round((b - START) / BEAT))
    in_bar = beat % 4
    add(drums, kick(), b, 0.8 if in_bar in (0, 2) or b >= PEAK else 0.5)
    if b >= PEAK:
        if in_bar in (1, 3):
            add(drums, snare(), b, 0.7)
        if in_bar == 3:
            add(drums, tom(110), b + 0.25, 0.45)
            add(drums, tom(80), b + 0.375, 0.45)
    else:
        if in_bar == 2:
            add(drums, tom(85), b, 0.6)
            add(drums, tom(85), b + 0.25, 0.4)
    if b >= FULL:
        add(drums, hat(), b + 0.25, 1.0)
        add(drums, hat(), b + 0.125, 0.5)
    b += BEAT

# ---------- Melodie (Glocken-Lead) ab FULL ----------
motif = [(76, 1), (72, .5), (74, .5), (76, 1), (79, 1), (77, 1), (76, .5), (74, .5), (72, 1), (71, 1),
         (72, 1), (74, .5), (76, .5), (77, 1), (76, 1), (74, 2)]
pos = FULL
while pos < FINAL - 0.5:
    for n, ln in motif:
        if pos >= FINAL - 0.3:
            break
        L = int(ln * BEAT * SR)
        tt = np.arange(L) / SR
        f = midi(n)
        bell = (np.sin(2 * np.pi * f * tt) + 0.4 * np.sin(2 * np.pi * 2.01 * f * tt) +
                0.15 * np.sin(2 * np.pi * 3.98 * f * tt)) * np.exp(-tt * 3.5)
        add(mel, bell * env(L, 0.003, 0.05), pos, 0.16)
        pos += ln * BEAT

# ---------- Szenenwechsel: Whoosh vorher, Impact (+ Braam) darauf ----------
for c in CUTS:
    big = c in (CUTS[0], CUTS[1], CUTS[-1])
    w = 1.6 if big else 1.0
    add(fx, whoosh(w), c - w, 0.55)
    add(fx, impact(True), c, 0.85 if big else 0.6)
    if big:
        add(fx, braam(chord_at(c)[0]), c, 0.9)
for c in MINOR:
    add(fx, whoosh(0.6), c - 0.6, 0.35)
    add(fx, impact(False), c, 0.35)

# ---------- Finale: großer Akkord mit Hall-Ausklang + Arpeggio ----------
Lf = N - int(FINAL * SR)
tt = np.arange(Lf) / SR
fin = sum(saw(midi(n) * 2 ** (d / 12), Lf, rng.random()) for n in (45, 57, 60, 64, 69) for d in (-0.1, 0.0, 0.1))
fin = filt(fin, 1600) * np.exp(-tt * 0.35) / 14
add(pad, fin, FINAL)
arp = [69, 72, 76, 81, 76, 72]
for i in range(int((dur - FINAL - 1.5) / (BEAT / 2))):
    L = int(0.6 * SR)
    tb = np.arange(L) / SR
    f = midi(arp[i % len(arp)])
    add(mel, np.sin(2 * np.pi * f * tb) * np.exp(-tb * 5), FINAL + 0.5 + i * BEAT / 2, 0.11 * (1 - i / 40))

# Pumpen der tiefen Spuren im Takt (Sidechain)
duck = np.where((t >= START) & (t < FINAL), 1 - 0.55 * np.exp(-((t - START) % BEAT) / BEAT * 8), 1.0)
mix = drums * 0.85 + low * duck + pad * duck + mel + fx
fade = np.ones(N)
fi = int(2.0 * SR)
fade[-fi:] = np.linspace(1, 0, fi) ** 1.5
fade[: int(0.03 * SR)] = np.linspace(0, 1, int(0.03 * SR))
mix *= fade
mix = np.tanh(mix * 1.4) / np.tanh(1.4)
mix /= np.max(np.abs(mix)) + 1e-9
mix *= 0.72
st = np.stack([mix, np.roll(mix, int(0.011 * SR)) * 0.9 + mix * 0.1], axis=1)
with wave.open(out, "wb") as w:
    w.setnchannels(2)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes((st * 32767).astype(np.int16).tobytes())
print("ok", out, round(dur, 1), "s")
