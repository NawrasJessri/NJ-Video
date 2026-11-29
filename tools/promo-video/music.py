"""Erzeugt eine ruhige, lizenzfreie Hintergrundmusik (eigene Synthese) als WAV.

Aufruf: python3 music.py ausgabe.wav [dauer_sekunden]
Akkordfolge I–V–vi–IV in C-Dur, 96 BPM: weiche Flächen, Glocken-Arpeggio, leiser Bass.
"""
import sys
import wave

import numpy as np

SR = 44100
out = sys.argv[1] if len(sys.argv) > 1 else "music.wav"
dur = float(sys.argv[2]) if len(sys.argv) > 2 else 75.0
n = int(SR * dur)
t = np.arange(n) / SR
bpm = 96
beat = 60 / bpm
bar = 4 * beat


def midi(m):
    return 440.0 * 2 ** ((m - 69) / 12)


# C, G, Am, F (Grundton-MIDI und Dreiklang)
chords = [(48, [60, 64, 67]), (43, [59, 62, 67]), (45, [57, 60, 64]), (41, [57, 60, 65])]
mix = np.zeros(n)


def env(length, a, r):
    e = np.ones(length)
    ai, ri = int(a * SR), int(r * SR)
    e[:ai] = np.linspace(0, 1, ai)
    e[-ri:] = np.linspace(1, 0, ri)
    return e


bars = int(dur / bar) + 1
for b in range(bars):
    root, notes = chords[b % 4]
    s = int(b * bar * SR)
    L = min(int(bar * SR), n - s)
    if L <= 0:
        break
    tt = np.arange(L) / SR
    # Fläche: mehrere leicht verstimmte Sinus-Obertöne
    pad = np.zeros(L)
    for m in notes:
        f = midi(m)
        for det in (-0.12, 0.0, 0.12):
            ff = f * 2 ** (det / 12)
            pad += np.sin(2 * np.pi * ff * tt) + 0.25 * np.sin(2 * np.pi * 2 * ff * tt)
    pad *= env(L, 0.6, 0.6) * 0.035
    # Bass
    bass = np.sin(2 * np.pi * midi(root) * tt) * env(L, 0.05, 0.4) * 0.12
    # Glocken-Arpeggio in Achteln
    arp = np.zeros(L)
    seq = notes + [notes[1] + 12, notes[2] + 12, notes[1] + 12, notes[0] + 12, notes[2]]
    step = beat / 2
    for i in range(8):
        st = int(i * step * SR)
        if st >= L:
            break
        ln = min(int(1.2 * SR), L - st)
        tk = np.arange(ln) / SR
        f = midi(seq[i % len(seq)] + 12)
        tone = (np.sin(2 * np.pi * f * tk) + 0.3 * np.sin(2 * np.pi * 3 * f * tk)) * np.exp(-tk * 4.5)
        arp[st : st + ln] += tone * 0.05
    # sanfter Puls auf jedem Schlag (ab Takt 3)
    pulse = np.zeros(L)
    if b >= 2:
        for i in range(4):
            st = int(i * beat * SR)
            ln = min(int(0.25 * SR), L - st)
            if ln <= 0:
                continue
            tk = np.arange(ln) / SR
            pulse[st : st + ln] += np.sin(2 * np.pi * 55 * tk * (1 + 2 * np.exp(-tk * 30))) * np.exp(-tk * 18) * 0.18
    mix[s : s + L] += pad + bass + arp + pulse

# einfacher Hall (Rückkopplungs-Verzögerungen)
wet = np.zeros(n)
for d, g in ((0.037, 0.5), (0.053, 0.45), (0.071, 0.4), (0.113, 0.35)):
    k = int(d * SR)
    buf = mix.copy()
    for _ in range(6):
        buf = np.concatenate([np.zeros(k), buf[:-k]]) * g
        wet += buf
mix = mix * 0.8 + wet * 0.25

# Ein- und Ausblenden, normalisieren (Spitze -3 dB)
fade_in, fade_out = int(2 * SR), int(3.5 * SR)
mix[:fade_in] *= np.linspace(0, 1, fade_in)
mix[-fade_out:] *= np.linspace(1, 0, fade_out)
mix /= np.max(np.abs(mix)) + 1e-9
mix *= 0.7
stereo = np.stack([mix, np.concatenate([np.zeros(300), mix[:-300]])], axis=1)
with wave.open(out, "wb") as w:
    w.setnchannels(2)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes((stereo * 32767).astype(np.int16).tobytes())
print("Musik:", out, dur, "s")
