"""Edle, interaktive Filmmusik für die Erklärvideos – echte Instrumentenklänge (FluidSynth + FluidR3_GM-SoundFont).

Aufruf: python3 score.py ereignisse.json musik.wav dauer_sekunden
Benötigt: fluidsynth, /usr/share/sounds/sf2/FluidR3_GM.sf2 (apt: fluidsynth fluid-soundfont-gm), pip: mido, pedalboard, numpy.

Idee: Die Musik „spielt mit“. Klavier, Streicher, Pizzicato, Harfe, Celesta und leichte Percussion (120 BPM, Taktraster 0,5 s).
- Jede Szene beginnt auf der Eins; davor schwellen die Streicher an (Pauken-Wirbel), auf dem Wechsel Becken + Pauke.
- Energie steigt von Szene zu Szene (Intro ruhig → Klavier-Arpeggien → Rhythmus-Streicher → Finale mit Melodie und Hörnern).
- Bedien-Klänge sind Musik: Antippen = Celesta-Ton, Pop = Marimba, Hinweis = Glockenspiel, Erfolg = Harfen-Arpeggio –
  immer aus dem gerade klingenden Akkord, deshalb klingt alles wie ein Stück.
"""
import json
import os
import subprocess
import sys
import tempfile

import mido
import numpy as np
from pedalboard import Compressor, Gain, HighShelfFilter, Limiter, Pedalboard, Reverb
from pedalboard.io import AudioFile

SF2 = "/usr/share/sounds/sf2/FluidR3_GM.sf2"
events_file, out, dur = sys.argv[1], sys.argv[2], float(sys.argv[3])
STYLE = next((a.split("=", 1)[1] for a in sys.argv[4:] if a.startswith("--style=")), "cinematic")
data = json.load(open(events_file))
events = data.get("events", [])
cuts = [c for c in data.get("cuts", []) if 0.5 < c < dur - 1]
BPM, TPB = 120, 480
BEAT = 60 / BPM
BAR = 4 * BEAT
TPS = TPB / BEAT  # Ticks pro Sekunde

# Kanäle / Programme (General MIDI, 0-basiert)
CH = dict(piano=0, strings=1, pizz=2, bass=3, celesta=4, marimba=5, glock=6, harp=7, horn=8, drums=9, timp=10, pad=11, vib=12, cello=13)
PROG = dict(piano=0, strings=48, pizz=45, bass=33, celesta=8, marimba=12, glock=9, harp=46, horn=60, timp=47, pad=89, vib=11, cello=42)

# Akkorde: Cmaj9 – Am9 – Fmaj7(#11) – Gsus4→G  (warm, modern, zuversichtlich)
CHORDS = [
    (36, [48, 55, 59, 62, 64]),
    (45, [45, 52, 55, 59, 60]),
    (41, [41, 48, 52, 55, 57]),
    (43, [43, 50, 55, 57, 59]),
]
MELODY = [(0, 76, 1), (1, 74, .5), (1.5, 72, .5), (2, 74, 2), (4, 72, 1), (5, 71, .5), (5.5, 69, .5), (6, 72, 2),
          (8, 69, 1), (9, 71, .5), (9.5, 72, .5), (10, 76, 1.5), (11.5, 74, .5), (12, 74, 1), (13, 72, 1), (14, 71, 2)]

# ---------------- Stile ----------------
# cinematic: Klavier + Streicher (edel, Film) · pop: elektronisch, mitreißend · arabic: modern arabisch (Hijaz, Santur, Ney, Maqsum)
# lofi: ruhig-modern (Rhodes, Halbtempo) · epic: groß und kraftvoll (Blech, Chor, Taiko)
STYLES = {
    "cinematic": dict(),
    "pop": dict(
        prog=dict(piano=80, strings=90, pizz=1, bass=38, horn=81, pad=95, cello=38, celesta=8, harp=46),
        chords=[(45, [45, 52, 57, 60, 64]), (41, [41, 48, 53, 57, 60]), (36, [48, 55, 60, 64, 67]), (43, [43, 50, 55, 59, 62])],
        melody=[(0, 76, .5), (.5, 76, .5), (1, 79, 1), (2, 77, .5), (2.5, 76, .5), (3, 74, 1), (4, 72, .5), (4.5, 72, .5), (5, 76, 1),
                (6, 74, 2), (8, 76, .5), (8.5, 79, .5), (9, 81, 1), (10, 79, .5), (10.5, 77, .5), (11, 76, 1), (12, 74, 1), (13, 76, 1), (14, 72, 2)],
        arp={1: 2, 2: 4, 3: 4}, drums="pop"),
    "arabic": dict(
        prog=dict(piano=24, strings=49, pizz=15, bass=35, horn=73, pad=48, cello=42, celesta=15, marimba=107, harp=46, glock=9),
        chords=[(38, [50, 54, 57, 62, 66]), (43, [43, 50, 55, 58, 62]), (36, [48, 55, 60, 63, 67]), (38, [50, 54, 57, 60, 63])],
        melody=[(0, 74, .5), (.5, 75, .5), (1, 78, 1), (2, 79, .5), (2.5, 78, .5), (3, 75, 1), (4, 74, 2), (6, 81, 1), (7, 79, .5),
                (7.5, 78, .5), (8, 79, 1), (9, 81, .5), (9.5, 82, .5), (10, 81, 1), (11, 79, 1), (12, 78, .5), (12.5, 75, .5), (13, 74, 3)],
        arp={1: 2, 2: 2, 3: 4}, drums="maqsum"),
    "lofi": dict(
        prog=dict(piano=4, strings=89, pizz=11, bass=32, horn=4, pad=89, cello=32, celesta=11, marimba=11, glock=11, harp=46),
        chords=[(41, [53, 57, 60, 64, 67]), (40, [52, 55, 59, 62, 64]), (38, [50, 53, 57, 60, 64]), (43, [53, 57, 59, 64, 65])],
        melody=[(0, 76, 1.5), (1.5, 74, .5), (2, 72, 2), (4, 74, 1), (5, 72, 1), (6, 71, 2), (8, 72, 1.5), (9.5, 74, .5), (10, 76, 2),
                (12, 79, 1), (13, 76, 1), (14, 74, 2)],
        arp={1: 1, 2: 2, 3: 2}, drums="lofi"),
    "epic": dict(
        prog=dict(piano=48, strings=52, pizz=45, bass=43, horn=61, pad=48, cello=42, celesta=8, harp=46),
        chords=[(38, [50, 53, 57, 62, 65]), (34, [46, 50, 53, 58, 62]), (41, [53, 57, 60, 65, 69]), (36, [48, 52, 55, 60, 64])],
        melody=[(0, 74, 1.5), (1.5, 76, .5), (2, 77, 2), (4, 76, 1), (5, 74, 1), (6, 72, 2), (8, 74, 1.5), (9.5, 77, .5), (10, 81, 2),
                (12, 79, 1), (13, 77, 1), (14, 76, 2)],
        arp={1: 4, 2: 4, 3: 4}, drums="epic"),
}
_st = STYLES.get(STYLE, {})
PROG.update(_st.get("prog", {}))
CHORDS = _st.get("chords", CHORDS)
MELODY = _st.get("melody", MELODY)
ARP = _st.get("arp", {1: 2, 2: 2, 3: 4})
DRUMS = _st.get("drums", "cinematic")

bounds = [0.0] + cuts + [dur]
sections = list(zip(bounds[:-1], bounds[1:]))


def sec_of(t):
    for i, (a, b) in enumerate(sections):
        if a <= t < b:
            return i, a, b
    return len(sections) - 1, *sections[-1]


def energy(i):
    n = len(sections)
    if i == 0:
        return 0
    if i == n - 1:
        return 3
    return 1 if i < 2 else (2 if i % 2 == 0 else 1)


def chord_at(t):
    return CHORDS[int(t // BAR) % 4]


notes = []  # (start_s, dur_s, ch, note, vel)
cc = []  # (t, ch, ctrl, val)


def N(t, d, ch, n, v):
    if 0 <= t < dur - 0.05:
        notes.append((t, max(0.03, min(d, dur - t)), CH[ch], int(n), int(max(1, min(127, v)))))


# ---------------- Begleitung ----------------
bars = int(dur / BAR) + 1
for bi in range(bars):
    t0 = bi * BAR
    if t0 >= dur - 1.8:
        break
    i, sa, sb = sec_of(t0 + 0.01)
    e = energy(i)
    root, ch = chord_at(t0)
    # Streicher-Teppich (immer), Pad leise darunter
    for n in ch[1:4]:
        N(t0, BAR, "strings", n + 12, 48 + 12 * e)
    N(t0, BAR, "pad", ch[0] + 12, 34)
    N(t0, BAR, "cello", root, 40 + 10 * e)
    # Klavier: Intro breite Akkorde, sonst Arpeggio (Achtel / Sechzehntel im Finale)
    if e == 0:
        for k, n in enumerate([ch[0] + 12, ch[2] + 12, ch[4] + 12]):
            N(t0 + k * 0.04, BAR, "piano", n, 52)
        N(t0 + 2 * BEAT, BEAT * 2, "piano", ch[3] + 24, 46)
    else:
        arp = [ch[0] + 12, ch[2] + 12, ch[3] + 12, ch[4] + 12, ch[2] + 24, ch[4] + 12, ch[3] + 12, ch[2] + 12]
        step = BEAT / ARP.get(e, 2)
        for k in range(int(BAR / step)):
            v = 58 + (10 if k % 4 == 0 else 0) + 4 * e
            N(t0 + k * step, step * 1.6, "piano", arp[k % len(arp)], v)
    # Bass + Pizzicato ab Energie 1
    if e >= 1:
        for k, off in enumerate((0, 1.5, 2, 3.5)):
            N(t0 + off * BEAT, BEAT * 0.9, "bass", root + (0 if k % 2 == 0 else 7), 82)
        for k in range(8):
            if k % 2 == 1 or e >= 2:
                N(t0 + k * BEAT / 2, 0.2, "pizz", ch[(k % 3) + 2] + 12, 56 + 6 * e)
    # Rhythmus-Streicher (Spiccato) bei Energie 2+
    if e >= 2:
        for k in range(16):
            if k % 4 != 3:
                N(t0 + k * BEAT / 4, 0.1, "strings", ch[3] + 24, 50 + (14 if k % 4 == 0 else 0))
    # Finale: Melodie (Klavier + Streicher oktaviert) und weiche Hörner
    if e == 3:
        base = (t0 - sa)
        for (b, n, l) in MELODY:
            tt = sa + b * BEAT
            if t0 <= tt < t0 + BAR:
                N(tt, l * BEAT, "piano", n + 12, 86)
                N(tt, l * BEAT, "strings", n, 62)
        for n in ch[1:3]:
            N(t0, BAR, "horn", n, 52)

# ---------------- Percussion (je Stil) ----------------
beats = int(dur / BEAT)
for b in range(beats):
    t = b * BEAT
    if t >= dur - 1.8:
        break
    i, sa, _ = sec_of(t + 0.01)
    e = energy(i)
    local = int(round((t - sa) / BEAT))
    if e == 0:
        if t > 1:
            N(t + BEAT / 2, 0.05, "drums", 70 if DRUMS != "maqsum" else 54, 30)
        continue
    if DRUMS == "pop":  # Four-on-the-floor
        N(t, 0.1, "drums", 36, 100)
        if local % 2 == 1:
            N(t, 0.1, "drums", 39, 80)
            N(t, 0.1, "drums", 38, 50)
        N(t + BEAT / 2, 0.1, "drums", 46, 52)
        if e >= 2:
            for q in (0.25, 0.75):
                N(t + q * BEAT, 0.05, "drums", 42, 42)
    elif DRUMS == "maqsum":  # Dum-Tak: D T . T | D . T .
        slots = {0: ("d", "t"), 1: (None, "t"), 2: ("d", None), 3: ("t", None)}[local % 4]
        for k, kind in enumerate(slots):
            tt = t + k * BEAT / 2
            if kind == "d":
                N(tt, 0.1, "drums", 64, 96)
                N(tt, 0.1, "drums", 36, 60)
            elif kind == "t":
                N(tt, 0.1, "drums", 63, 84)
                N(tt, 0.05, "drums", 37, 40)
        N(t + BEAT / 2, 0.05, "drums", 54, 34 + 10 * e)
        if e >= 2:
            N(t + BEAT / 4, 0.05, "drums", 60, 40)
    elif DRUMS == "lofi":  # Halbtempo, weich
        if local % 4 == 0 or (local % 4 == 1 and b % 8 == 5):
            N(t + (BEAT / 2 if local % 4 == 1 else 0), 0.1, "drums", 36, 72)
        if local % 4 == 2:
            N(t, 0.1, "drums", 38, 60)
        N(t, 0.05, "drums", 42, 36)
        N(t + BEAT * 0.58, 0.05, "drums", 42, 28)  # leichter Swing
    elif DRUMS == "epic":  # Taiko + große Trommeln
        N(t, 0.2, "drums", 41 if local % 2 == 0 else 45, 96 if local % 2 == 0 else 74)
        if local % 4 == 0:
            N(t, 0.2, "drums", 36, 110)
        if e >= 2:
            N(t + BEAT / 2, 0.1, "drums", 43, 70)
            N(t + 3 * BEAT / 4, 0.1, "drums", 43, 60)
    else:  # cinematic
        if local % 2 == 0:
            N(t, 0.1, "drums", 36, 88 if e >= 2 else 70)
        if local % 2 == 1:
            N(t, 0.1, "drums", 39 if e >= 2 else 37, 62)
        N(t + BEAT / 2, 0.05, "drums", 42, 46)
        if e >= 2:
            N(t + BEAT / 4, 0.05, "drums", 70, 40)
            N(t + 3 * BEAT / 4, 0.05, "drums", 70, 34)

# ---------------- Übergänge ----------------
for c in cuts:
    # Streicher schwellen an (Expression), Pauken-Wirbel, dann Becken + Pauke
    for k in range(17):
        tt = c - 2.0 + k * 0.125
        cc.append((tt, CH["strings"], 11, int(70 + 57 * k / 16)))
    cc.append((c + 0.05, CH["strings"], 11, 100))
    tt = c - 1.0
    while tt < c - 0.03:
        N(tt, 0.08, "timp", chord_at(c)[0], int(50 + 50 * (1 - (c - tt))))
        tt += 0.0625
    N(c, 1.6, "timp", chord_at(c)[0], 110)
    N(c, 2.0, "drums", 49, 96)  # Crash
    N(c, 0.2, "drums", 36, 110)
    N(c, 2.0, "harp", chord_at(c)[1][0] + 24, 70)
# Schluss
end = dur - 1.8
_r, _c = CHORDS[0]
for n in [_r, _r + 12] + _c + [_c[-1] + 12]:
    N(end, 1.8, "strings", n + 12, 80)
    N(end, 1.8, "piano", n + 12, 70)
N(end, 1.8, "drums", 49, 90)
N(end, 1.6, "timp", _r, 100)

# ---------------- Interaktive Bedien-Klänge (im Akkord) ----------------
for ev in events:
    t, kind = float(ev["t"]), ev["kind"]
    if t >= dur - 0.3:
        continue
    root, ch = chord_at(t)
    top = sorted(n + 24 for n in ch)
    if kind == "tap":
        N(t, 0.6, "celesta", top[-1] + 12 if top[-1] < 84 else top[-1], 96)
    elif kind == "pop":
        N(t, 0.4, "marimba", top[2] + 12, 92)
    elif kind == "ding":
        N(t, 0.9, "glock", top[-1] + 12, 90)
        N(t + 0.12, 0.9, "glock", top[-2] + 12, 80)
    elif kind == "success":
        for k, n in enumerate(top):
            N(t + k * 0.07, 1.4, "harp", n + 12, 90)
    elif kind == "focus":
        N(t, 0.8, "vib", top[1] + 12, 70)
    elif kind == "soft":
        N(t, 0.5, "vib", top[3] + 12, 58)

# ---------------- MIDI schreiben + mit FluidSynth spielen ----------------
mid = mido.MidiFile(ticks_per_beat=TPB)
msgs = [(0, mido.MetaMessage("set_tempo", tempo=mido.bpm2tempo(BPM)))]
for name, ch in CH.items():
    if name == "drums":
        continue
    msgs.append((0, mido.Message("program_change", channel=ch, program=PROG[name])))
    msgs.append((0, mido.Message("control_change", channel=ch, control=91, value=50)))  # Hall-Anteil
    msgs.append((0, mido.Message("control_change", channel=ch, control=7, value=100)))
vol = dict(piano=104, strings=92, pizz=80, bass=96, celesta=100, marimba=96, glock=86, harp=100, horn=74, timp=96, pad=60, vib=84, cello=84)
for name, v in vol.items():
    msgs.append((0, mido.Message("control_change", channel=CH[name], control=7, value=v)))
for (t, d, ch, n, v) in notes:
    msgs.append((int(t * TPS), mido.Message("note_on", channel=ch, note=n, velocity=v)))
    msgs.append((int((t + d) * TPS), mido.Message("note_off", channel=ch, note=n, velocity=0)))
for (t, ch, ctl, val) in cc:
    if t >= 0:
        msgs.append((int(t * TPS), mido.Message("control_change", channel=ch, control=ctl, value=val)))
msgs.sort(key=lambda m: (m[0], 0 if m[1].type in ("set_tempo", "program_change", "control_change") else (1 if m[1].type == "note_off" else 2)))
track = mido.MidiTrack()
last = 0
for tick, m in msgs:
    track.append(m.copy(time=tick - last))
    last = tick
mid.tracks.append(track)

tmp = tempfile.mkdtemp()
mpath, raw = os.path.join(tmp, "score.mid"), os.path.join(tmp, "raw.wav")
mid.save(mpath)
subprocess.run(["fluidsynth", "-ni", "-g", "0.7", "-r", "44100", "-o", "synth.reverb.active=1", "-o", "synth.chorus.active=0",
                "-F", raw, SF2, mpath], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

with AudioFile(raw) as f:
    audio = f.read(f.frames)
    sr = f.samplerate
board = Pedalboard([
    HighShelfFilter(cutoff_frequency_hz=8000, gain_db=2.5),
    Reverb(room_size=0.55, damping=0.5, wet_level=0.16, dry_level=0.9, width=1.0),
    Compressor(threshold_db=-18, ratio=2.5, attack_ms=15, release_ms=180),
    Gain(gain_db=3),
    Limiter(threshold_db=-1.0),
])
audio = board(audio, sr)
n = int(dur * sr)
if audio.shape[1] < n:
    audio = np.pad(audio, ((0, 0), (0, n - audio.shape[1])))
audio = audio[:, :n]
fade = int(0.8 * sr)
audio[:, -fade:] *= np.linspace(1, 0, fade)
with AudioFile(out, "w", sr, audio.shape[0]) as f:
    f.write(audio)
print("Musik:", out, f"{len(notes)} Noten, {len(cuts)} Szenenwechsel")
