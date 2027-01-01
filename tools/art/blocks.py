#!/usr/bin/env python3
"""Draws the 16 by 16 block and item textures. Run from anywhere: tools/art/blocks.py"""
import math
import pathlib
import random

import numpy as np
from PIL import Image


from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries/textures"


def noise(r, n, size=16):
    """Smooth hills that repeat without a seam, n of them from side to side."""
    g = np.array([[r.random() for _ in range(n)] for _ in range(n)])
    at = np.arange(size) * n / size
    i, f = at.astype(int), at % 1
    f = f * f * (3 - 2 * f)
    top = g[i][:, i] * (1 - f) + g[i][:, (i + 1) % n] * f
    low = g[(i + 1) % n][:, i] * (1 - f) + g[(i + 1) % n][:, (i + 1) % n] * f
    return top * (1 - f[:, None]) + low * f[:, None]


def relief(name, seed, tones, hills=0.5, grain=0.25, craters=(), stones=(), cracks=0, holes=0, layers=0.0, light=1.0):
    """Ground as a landscape of its own: heights first, then light from the upper left, then a few flat tones, as one would draw it by hand.
    craters and stones: (x, y, radius). tones: from dark to light."""
    r = random.Random(seed)
    yy, xx = np.mgrid[0:16, 0:16]
    far = lambda x, y: np.hypot((xx - x + 8) % 16 - 8, (yy - y + 8) % 16 - 8)
    h = hills * (noise(r, 4) + 0.5 * noise(r, 8)) + grain * noise(r, 16)
    if layers:
        h += layers * np.sin((yy + 1.5 * noise(r, 3)) * math.pi / 2.5)
    for x, y, size in craters:
        d = far(x, y) / size
        h += np.where(d < 1, -0.75 * (1 - d * d), 0) + 0.4 * np.exp(-((d - 1.1) / 0.3) ** 2)
    drop = np.zeros((16, 16))
    for x, y, size in stones:
        d = far(x, y) / size
        h = np.where(d < 1, h.max() * 0.4 + 0.9 * np.sqrt(np.maximum(0, 1 - d * d)) + 0.4, h)
        drop = np.maximum(drop, np.where((far(x + 1, y + 1) / size < 1) & (d >= 1), 1, 0))  # its shadow
    for _ in range(cracks):
        x, y, a = r.random() * 16, r.random() * 16, r.random() * 6.28
        for _ in range(r.randrange(7, 13)):
            h[int(y) % 16, int(x) % 16] -= 0.9
            a += r.uniform(-0.6, 0.6)
            x, y = x + math.cos(a), y + math.sin(a)
    for _ in range(holes):
        x, y = r.randrange(16), r.randrange(16)
        h[y, x] -= 0.8
        if r.random() < 0.4:
            h[y, (x + 1) % 16] -= 0.7
    slope = h - np.roll(h, (1, 1), (0, 1))  # higher than what lies towards the light: lit
    v = 0.5 + 0.22 * (h - h.mean()) + 0.34 * light * slope - 0.3 * drop
    v += 0.5 - v.mean()
    s = Sheet(16, 16, seed)
    for y in range(16):
        for x in range(16):
            s.set(x, y, tones[int(np.clip(v[y, x] * len(tones), 0, len(tones) - 1))])
    s.save(OUT / "block" / (name + ".png"))


def tones(*h):
    return [rgb(c) for c in h]


(OUT / "block").mkdir(parents=True, exist_ok=True)
(OUT / "item").mkdir(parents=True, exist_ok=True)
# several pictures of each, laid down at random, so that no pattern shows from far away; shadows a little blue, light a little warm
DUST = tones("77787d", "8a8a8d", "969695", "9e9d9b", "a6a5a1", "aeaca6", "bab7ae")
relief("moon_dust", 3, DUST, 0.5, 0.3)
relief("moon_dust_1", 31, DUST, 0.5, 0.3, craters=[(10, 5, 2.6)], stones=[(3, 13, 1.1)])
relief("moon_dust_2", 34, DUST, 0.6, 0.28, craters=[(4, 4, 1.7), (12, 12, 1.4)])
relief("moon_dust_3", 37, DUST, 0.45, 0.3, stones=[(11, 4, 1.6), (13, 7, 1.0), (4, 9, 1.1)])
relief("moon_dust_4", 40, DUST, 0.5, 0.3, craters=[(7, 8, 4.2)])
relief("moon_dust_5", 43, DUST, 0.5, 0.32, holes=3)
SOIL = tones("5c5d61", "6c6c6f", "79787a", "848381", "8d8b88", "979490", "a5a199")
relief("moon_soil", 5, SOIL, 0.6, 0.5)
relief("moon_soil_1", 51, SOIL, 0.6, 0.5, stones=[(12, 3, 1.4), (5, 12, 1.2), (8, 7, 1.1)], holes=5)
relief("moon_soil_2", 54, SOIL, 0.7, 0.45, craters=[(6, 8, 2.4)], stones=[(13, 13, 1.3)], holes=3)
relief("moon_soil_3", 57, SOIL, 0.6, 0.5, stones=[(3, 4, 1.5), (11, 10, 1.9)], holes=3)
ROCK = tones("45474d", "55575c", "63656a", "707276", "7c7d80", "8a8a8a", "9a9893")
relief("moon_rock", 11, ROCK, 1.7, 0.3, light=0.55)
relief("moon_rock_1", 111, ROCK, 1.7, 0.35, cracks=1, light=0.6)
relief("moon_rock_2", 117, ROCK, 1.6, 0.35, cracks=1, holes=2, light=0.55)
BASALT = tones("25272b", "303237", "3a3c42", "44474d", "4f5259", "5d6067", "70727a")
relief("moon_basalt", 13, BASALT, 1.1, 0.3, holes=6, light=0.6)
relief("moon_basalt_1", 131, BASALT, 1.2, 0.3, holes=8, light=0.6)
relief("moon_basalt_2", 134, BASALT, 1.1, 0.35, holes=4, cracks=1, light=0.6)
# from the side one sees that the dust only lies on top
s = Sheet(16, 16, 61)
below, top = Image.open(OUT / "block/moon_soil.png").convert("RGBA"), Image.open(OUT / "block/moon_dust.png").convert("RGBA")
for x in range(16):
    deep = (3, 4, 4, 3, 2, 3, 5, 5, 4, 3, 3, 4, 3, 2, 3, 4)[x]
    for y in range(16):
        c = top.getpixel((x, y)) if y < deep else below.getpixel((x, y))
        s.set(x, y, shade(c, 1.1 if y == 0 else 0.72 if y == deep else 1))
s.save(OUT / "block/moon_dust_side.png")

# launch pad: steel plates that fit together, a worn hazard curb that only runs around the whole, and a grate in the middle for the fire
STEEL, DARK, YELLOW = rgb("7d868e"), rgb("33383f"), rgb("e0ae38")
s = Sheet(16, 16, 21)
s.fill(0, 0, 16, 16, STEEL, 0.035)
s.line(0, 0, 16, 1, 1.1), s.line(0, 0, 1, 16, 1.07), s.line(0, 15, 16, 1, 0.74), s.line(15, 0, 1, 16, 0.8)
for y in range(2, 14):
    for x in range(2, 14):  # a tread, so that boots do not slip
        if x % 4 == 1 and y % 4 == 1 or x % 4 == 2 and y % 4 == 2:
            s.mul(x, y, 1.2)
        elif x % 4 == 3 and y % 4 == 1 or x % 4 == 2 and y % 4 == 0:
            s.mul(x, y, 0.86)
for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
    s.set(x, y, DARK)
for _ in range(9):  # where the fire has been
    s.mul(s.r.randrange(16), s.r.randrange(16), 0.8)
s.save(OUT / "block/launch_pad_top.png")
s = Sheet(16, 16, 24)
for y in range(16):
    for x in range(16):
        c = YELLOW if (x + y) // 3 % 2 else DARK
        s.set(x, y, shade(mix(c, STEEL, 0.55) if s.r.random() < 0.07 else c, s.r.uniform(0.92, 1.05)))
s.line(0, 0, 16, 1, 1.18), s.line(0, 2, 16, 1, 0.78)
s.save(OUT / "block/launch_pad_edge.png")
s = Sheet(16, 16, 25)
s.fill(0, 0, 16, 16, rgb("17181b"), 0.1)
for k in range(0, 16, 3):
    s.fill(0, k, 16, 1, rgb("565d64"), 0.06), s.line(0, k, 16, 1, 1.1)
for k in (0, 5, 10, 15):
    s.fill(k, 0, 1, 16, rgb("6b737b"), 0.05)
s.fill(0, 0, 16, 1, rgb("8a939b")), s.fill(0, 15, 16, 1, rgb("454b52"))
for y in range(16):  # burnt brown towards the middle
    for x in range(16):
        d = math.hypot(x - 7.5, y - 7.5)
        if d < 6:
            s.set(x, y, mix(s.px[x, y], rgb("3a2a20"), 0.5 * (1 - d / 6)))
s.save(OUT / "block/launch_pad_grate.png")
s = Sheet(16, 16, 22)
s.fill(0, 0, 16, 16, STEEL, 0.03)
s.line(0, 12, 16, 1, 1.2)
s.line(0, 15, 16, 1, 0.65)
for x in range(16):
    s.set(x, 13, shade(YELLOW if x // 3 % 2 else DARK, 1))
s.save(OUT / "block/launch_pad_side.png")

# the rocket as an item
s = Sheet(16, 16, 23)
WHITE, GREY, ORANGE, BLUE, SOOT = rgb("e2e6e9"), rgb("99a1a8"), rgb("d9622b"), rgb("5fb7d8"), rgb("2a292c")
rows = {0: (7, 8), 1: (7, 8), 2: (6, 9), 3: (6, 9), 4: (6, 9), 5: (5, 10), 6: (5, 10), 7: (5, 10), 8: (5, 10), 9: (5, 10), 10: (5, 10), 11: (5, 10), 12: (6, 9), 13: (6, 9)}
for y, (a, b) in rows.items():
    for x in range(a, b + 1):
        c = ORANGE if y < 4 or y == 10 else mix(WHITE, GREY, (x - a) / (b - a)) if y < 12 else SOOT
        s.set(x, y, shade(c, 1.05 if x == a else 0.8 if x == b else 1))
for x, y in ((7, 6), (8, 6), (7, 7), (8, 7)):
    s.set(x, y, shade(BLUE, 1.1 if x == 7 else 0.85))
for x, y in ((4, 9), (4, 10), (3, 10), (3, 11), (4, 11), (3, 12), (2, 12), (2, 13), (2, 14)):
    s.set(x, y, shade(ORANGE, 1.0))
    s.set(15 - x, y, shade(ORANGE, 0.8))
s.set(7, 14, rgb("ffd35a")); s.set(8, 14, rgb("ffb13a")); s.set(7, 15, rgb("ff8a2a"))
s.save(OUT / "item/rocket_t1.png")

# the picture in the list of mods: the rocket over the Moon
s = Sheet(32, 32, 31)
s.fill(0, 0, 32, 32, rgb("0a0f1d"))
for _ in range(26):
    s.set(s.r.randrange(32), s.r.randrange(24), shade(rgb("cfe0ff"), s.r.uniform(0.4, 1)))
for y in range(32):
    for x in range(32):
        d = ((x - 13) ** 2 + (y - 46) ** 2) ** 0.5
        if d < 23:
            s.set(x, y, shade(mix(rgb("c9c8c4"), rgb("6c6e74"), min(1, max(0, (x - 4) / 30 + (y - 24) / 26))), s.r.uniform(0.9, 1.06)))

im = s.im.resize((128, 128), Image.Resampling.NEAREST)
ship = Image.open(OUT / "item/rocket_t1.png").resize((96, 96), Image.Resampling.NEAREST).rotate(-24, Image.Resampling.NEAREST)
im.paste(ship, (18, 8), ship)
im.save(OUT.parent / "icon.png", optimize=True)


# what feet leave in the dust: dark where the sole pressed it down, a bright rim where it went to
(OUT / "misc").mkdir(parents=True, exist_ok=True)
s = Sheet(64, 64, 51)
INK = {"r": (214, 210, 198, 90), "R": (222, 218, 206, 150), "d": (30, 31, 38, 150), "D": (18, 19, 26, 205), "s": (30, 31, 38, 90)}


def stamp(x, y, rows):
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in INK:
                s.set(x + i, y + j, INK[ch])


BOOT = [" RRRR  ", "RDDDDr ", "RddddDr", "RDDDDDr", "RdddddR", "rDDDDr ", " rRRr  ", "RDDDDr ", "RdDDdr ", " rrrr  "]
stamp(0, 0, [row[::-1] for row in BOOT]), stamp(8, 0, BOOT)
stamp(16, 0, [" rrrr ", "rDrrDr", "rDrrDr", "rdrrdr", " DrrD ", "  rr  "]), stamp(24, 0, [" r  ", "rD r", " Dr ", " rD ", "r D ", "  r "])
for j in range(16):  # the plate at the end of a landing leg
    for i in range(16):
        d = max(abs(i - 7.5), abs(j - 7.5), (abs(i - 7.5) + abs(j - 7.5)) * 0.72)
        if d < 7.9:
            s.set(32 + i, j, INK["R" if d > 6.6 else "D" if d > 5.4 or (i + j) % 4 == 0 else "d"])
for i in range(9):  # a streak that the jet drew: no edge, only grains of the darker ground below, fewer towards both ends
    for j in range(32):
        t = (j + 0.5) / 32
        w = 4.4 * math.sin(math.pi * t ** 0.7)
        d = abs(i - 4 + 0.9 * math.sin(j * 0.45))
        if d < w and s.r.random() < 1.15 - d / w * 0.7 - abs(t - 0.45) * 0.7:
            s.set(i, 16 + j, (44, 45, 52, 105 if s.r.random() < 0.6 else 60))
stamp(16, 16, [" " * 14] * 20)
s.save(OUT / "misc/prints.png")
