#!/usr/bin/env python3
"""Übersichtsbögen aus den Prüfbildern: eine Datei je Seite (ar/de × hell/dunkel × klein/groß). Braucht Pillow.

sheets.py <ordner mit ar_small_home_light.jpg …> <zielordner>
"""
import collections
import pathlib
import sys

from PIL import Image, ImageDraw

src, dst = map(pathlib.Path, sys.argv[1:3])
dst.mkdir(parents=True, exist_ok=True)
H = 900
pages = collections.defaultdict(dict)
for f in src.glob("*_*_*_*.jpg"):
    lang, size, page, mode = f.stem.split("_")
    pages[page][(size, lang, mode)] = f
for page, shots in pages.items():
    ims = []
    for key in sorted(shots):
        im = Image.open(shots[key]).convert("RGB")
        ims.append((" ".join(key), im.resize((im.width * H // im.height, H), Image.LANCZOS)))
    w = sum(i.width + 14 for _, i in ims) + 14
    sheet = Image.new("RGB", (w, H + 44), "#20242c")
    d, x = ImageDraw.Draw(sheet), 14
    for name, im in ims:
        d.text((x, 10), name, fill="white", font_size=18)
        sheet.paste(im, (x, 36))
        x += im.width + 14
    sheet.save(dst / f"{page}.jpg", quality=88)
    print(dst / f"{page}.jpg", len(ims))
