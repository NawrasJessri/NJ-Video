"""Erzeugt mitreißende, lizenzfreie Werbemusik (eigene Synthese, kein fremdes Material) als WAV.

Aufruf: python3 music_upbeat.py ausgabe.wav [dauer_sekunden=60]
Benötigt: numpy, scipy.
Aufbau (124 BPM, a-Moll: Am–F–C–G): Intro mit Filter-Öffnung → Drop 1 (Kick, Clap, Hi-Hats, Supersaw-Akkorde
mit Sidechain, Pluck-Arpeggio, Bass) → kurzer Breakdown mit Snare-Wirbel und Riser → Drop 2 mit Lead-Melodie → Ausklang.
"""
import sys
import wave

import numpy as np
from scipy.signal import butter, sosfilt

SR = 44100
out = sys.argv[1] if len(sys.argv) > 1 else "music_upbeat.wav"
dur = float(sys.argv[2]) if len(sys.argv) > 2 else 60.0
N = int(SR * dur)
BPM = 124
BEAT = 60 / BPM
BAR = 4 * BEAT
rng = np.random.default_rng(7)


def midi(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def lp(x, f, order=2):
    return sosfilt(butter(order, min(f, SR / 2 - 100) / (SR / 2), "low", output="sos"), x)


def hp(x, f, order=2):
    return sosfilt(butter(order, f / (SR / 2), "high", output="sos"), x)


def bp(x, lo, hi):
    return sosfilt(butter(2, [lo / (SR / 2), hi / (SR / 2)], "band", output="sos"), x)


def saw(freq, length, phase=0.0):
    t = np.arange(length) / SR
    return 2 * ((t * freq + phase) % 1.0) - 1


def env_adsr(length, a=0.005, d=0.1, s=0.6, r=0.1):
    e = np.full(length, s, dtype=float)
    ai, di, ri = int(a * SR), int(d * SR), int(r * SR)
    ai = max(1, min(ai, length))
    e[:ai] = np.linspace(0, 1, ai)
    if ai + di < length:
        e[ai:ai + di] = np.linspace(1, s, di)
    if ri < length:
        e[-ri:] *= np.linspace(1, 0, ri)
    return e


def add(buf, sig, start):
    i = int(start * SR)
    if i >= len(buf):
        return
    j = min(len(buf), i + len(sig))
    buf[i:j] += sig[: j - i]


# Abschnitte (Sekunden)
INTRO_END = 4 * BAR          # ~7.7 s
BREAK_START = 20 * BAR       # ~38.7 s
DROP2 = 24 * BAR             # ~46.5 s
OUTRO = dur - 2.5

chords = [(45, [57, 60, 64]), (41, [57, 60, 65]), (48, [55, 60, 64]), (43, [55, 59, 62])]  # Am F C G

drums = np.zeros(N)
bass = np.zeros(N)
chordbuf = np.zeros(N)
pluck = np.zeros(N)
lead = np.zeros(N)
fx = np.zeros(N)

# ---------- Drums ----------
def kick():
    L = int(0.35 * SR)
    t = np.arange(L) / SR
    f = 45 + 110 * np.exp(-t * 28)
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * np.exp(-t * 7) * 1.0 + 0.15 * np.sin(ph * 2) * np.exp(-t * 40)


def clap():
    L = int(0.25 * SR)
    t = np.arange(L) / SR
    n = bp(rng.standard_normal(L), 900, 5000)
    e = np.exp(-t * 18) * (1 + 0.6 * np.exp(-((t - 0.012) ** 2) / 0.00001))
    return n * e * 0.55 + 0.25 * np.sin(2 * np.pi * 190 * t) * np.exp(-t * 30)


def hat(open_=False):
    L = int((0.18 if open_ else 0.05) * SR)
    t = np.arange(L) / SR
    return hp(rng.standard_normal(L), 7000) * np.exp(-t * (14 if open_ else 70)) * 0.22


K, C, H, HO = kick(), clap(), hat(), hat(True)
beats = int(dur / BEAT) + 1
for b in range(beats):
    t0 = b * BEAT
    in_main = INTRO_END <= t0 < BREAK_START or DROP2 <= t0 < OUTRO
    in_break = BREAK_START <= t0 < DROP2
    if in_main:
        add(drums, K, t0)
        if b % 2 == 1:
            add(drums, C, t0)
        for s in range(4):
            add(drums, H * (1.0 if s % 2 else 0.6), t0 + s * BEAT / 4)
        add(drums, HO, t0 + BEAT / 2)
    elif t0 < INTRO_END and t0 >= 2 * BAR:
        add(drums, H * 0.7, t0 + BEAT / 2)
# Snare-Wirbel vor Drop 2 (beschleunigend)
roll_start = DROP2 - 2 * BAR
pos = roll_start
step = BEAT / 2
while pos < DROP2 - 0.02:
    g = 0.3 + 0.7 * (pos - roll_start) / (2 * BAR)
    add(drums, C * g * 0.8, pos)
    step = max(BEAT / 8, step * 0.9)
    pos += step

# Sidechain-Hüllkurve (Pumpen im Takt)
t = np.arange(N) / SR
phase = (t % BEAT) / BEAT
duck = 1 - 0.75 * np.exp(-phase * 9)
main_mask = ((t >= INTRO_END) & (t < BREAK_START)) | ((t >= DROP2) & (t < OUTRO))
duck = np.where(main_mask, duck, 1.0)

# ---------- Akkorde (Supersaw) & Bass ----------
bars = int(dur / BAR) + 1
for bi in range(bars):
    t0 = bi * BAR
    root, notes = chords[bi % 4]
    L = int(BAR * SR) + int(0.2 * SR)
    pad = np.zeros(L)
    for m in notes + [notes[0] + 12]:
        for d in (-0.12, -0.05, 0.0, 0.06, 0.13):
            pad += saw(midi(m) * 2 ** (d / 12), L, phase=rng.random())
    pad *= env_adsr(L, a=0.02, d=0.3, s=0.8, r=0.2) / 18
    add(chordbuf, pad, t0)
    # Bass: Achtel-Puls mit Oktavsprung in den Drops, im Intro lang
    if INTRO_END <= t0 < BREAK_START or DROP2 <= t0 < OUTRO:
        for e in range(8):
            Lb = int(BEAT / 2 * SR)
            f = midi(root - 12 + (12 if e % 2 else 0))
            tb = np.arange(Lb) / SR
            sig = (np.sin(2 * np.pi * f * tb) * 0.8 + 0.25 * saw(f, Lb)) * env_adsr(Lb, a=0.004, d=0.08, s=0.7, r=0.04)
            add(bass, sig * 0.55, t0 + e * BEAT / 2)
    else:
        Lb = int(BAR * SR)
        tb = np.arange(Lb) / SR
        add(bass, np.sin(2 * np.pi * midi(root - 12) * tb) * env_adsr(Lb, a=0.05, d=0.2, s=0.6, r=0.3) * 0.35, t0)
    # Pluck-Arpeggio (16tel)
    if t0 >= 2 * BAR and t0 < OUTRO:
        seq = [notes[0] + 12, notes[1] + 12, notes[2] + 12, notes[1] + 12]
        for s in range(16):
            Lp = int(0.18 * SR)
            f = midi(seq[s % 4] + (12 if s % 8 == 7 else 0))
            tp = np.arange(Lp) / SR
            sig = (saw(f, Lp) * 0.6 + np.sin(2 * np.pi * f * tp)) * np.exp(-tp * 22)
            add(pluck, sig * 0.16, t0 + s * BEAT / 4)

# Lead-Melodie in Drop 2 (eingängiges Motiv)
motif = [(76, 1), (74, 0.5), (72, 0.5), (74, 1), (76, 1), (79, 1.5), (76, 0.5), (74, 1), (72, 1),
         (72, 0.5), (74, 0.5), (76, 1), (74, 1), (72, 1), (69, 2)]
pos = DROP2
while pos < OUTRO - 0.5:
    for m, ln in motif:
        if pos >= OUTRO - 0.3:
            break
        L = int(ln * BEAT * SR)
        tl = np.arange(L) / SR
        f = midi(m)
        vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * tl)
        sig = (saw(f, L) * 0.5 + saw(f * 1.004, L) * 0.5) * vib[: L]
        sig = lp(sig, 4200) * env_adsr(L, a=0.01, d=0.15, s=0.7, r=0.08)
        add(lead, sig * 0.22, pos)
        pos += ln * BEAT

# ---------- Effekte: Riser vor den Drops, Impact ----------
for drop in (INTRO_END, DROP2):
    Lr = int(2 * BAR * SR) if drop == DROP2 else int(BAR * SR)
    tr = np.arange(Lr) / SR
    noise = rng.standard_normal(Lr)
    rise = np.linspace(0, 1, Lr) ** 2
    sweep = np.zeros(Lr)
    for k, cf in enumerate(np.linspace(400, 9000, 32)):
        a, b = k * Lr // 32, (k + 1) * Lr // 32
        sweep[a:b] = bp(noise, max(200, cf * 0.6), min(SR / 2 - 200, cf * 1.4))[a:b]
    up = np.sin(2 * np.pi * np.cumsum(np.linspace(200, 1200, Lr)) / SR) * 0.15
    add(fx, (sweep * 0.5 + up) * rise * 0.5, drop - Lr / SR)
    Li = int(1.5 * SR)
    ti = np.arange(Li) / SR
    impact = (np.sin(2 * np.pi * 40 * ti) * 0.9 + lp(rng.standard_normal(Li), 1500) * 0.4) * np.exp(-ti * 3)
    add(fx, impact * 0.6, drop)

# ---------- Intro-Filter auf Akkorde ----------
filtered = np.zeros(N)
seg = int(0.25 * SR)
for i in range(0, N, seg):
    tt = i / SR
    if tt < INTRO_END:
        f = 300 + (5000 - 300) * (tt / INTRO_END) ** 2
    elif BREAK_START <= tt < DROP2:
        f = 1200 + 3000 * ((tt - BREAK_START) / (DROP2 - BREAK_START))
    else:
        f = 9000
    filtered[i:i + seg] = lp(chordbuf[max(0, i - 2048):i + seg], f)[-len(chordbuf[i:i + seg]):]

mix = drums * 0.9 + bass * duck + filtered * duck * 1.0 + pluck * duck + lead + fx
# Ausklang
fade = np.ones(N)
fi = int(2.5 * SR)
fade[-fi:] = np.linspace(1, 0, fi) ** 1.5
fade[: int(0.05 * SR)] = np.linspace(0, 1, int(0.05 * SR))
mix *= fade
# sanfter Limiter
mix = np.tanh(mix * 1.3) / np.tanh(1.3)
mix /= np.max(np.abs(mix)) + 1e-9
mix *= 0.7
st = np.stack([mix, np.roll(mix, int(0.012 * SR)) * 0.92 + mix * 0.08], axis=1)
with wave.open(out, "wb") as w:
    w.setnchannels(2)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes((st * 32767).astype(np.int16).tobytes())
print("ok", out, round(dur, 1), "s")
