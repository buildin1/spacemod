#!/usr/bin/env python3
"""Draws the 16 by 16 block and item textures. Run from anywhere: tools/art/blocks.py"""
import pathlib

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries/textures"


def ground(name, seed, tones, blobs, size, pits=0):
    """A rough tile that repeats without a seam: tones from dark to light in small patches."""
    s = Sheet(16, 16, seed)
    base = [[s.r.random() for _ in range(16)] for _ in range(16)]
    for _ in range(2):  # soft patches
        base = [[(base[y][x] * 2 + base[y][(x + 1) % 16] + base[(y + 1) % 16][x] + base[y][x - 1] + base[y - 1][x]) / 6 for x in range(16)] for y in range(16)]
    for _ in range(blobs):
        cx, cy, up = s.r.randrange(16), s.r.randrange(16), s.r.choice((-0.22, 0.2))
        for dy in range(-size, size + 1):
            for dx in range(-size, size + 1):
                if dx * dx + dy * dy <= size * size + s.r.random():
                    base[(cy + dy) % 16][(cx + dx) % 16] += up * s.r.uniform(0.5, 1)
    flat = sorted(v for row in base for v in row)
    for y in range(16):
        for x in range(16):
            rank = flat.index(base[y][x]) / 255
            s.set(x, y, tones[min(len(tones) - 1, int(rank * len(tones)))])
    for _ in range(pits):  # tiny craters, lit from the upper left
        x, y = s.r.randrange(16), s.r.randrange(16)
        s.set(x, y, shade(tones[0], 0.9))
        s.set((x + 1) % 16, y, shade(tones[0], 1.0))
        s.set((x + 1) % 16, (y + 1) % 16, shade(tones[-1], 1.08))
        s.set(x, (y + 1) % 16, shade(tones[-1], 1.02))
    s.save(OUT / "block" / (name + ".png"))


def tones(*h):
    return [rgb(c) for c in h]


(OUT / "block").mkdir(parents=True, exist_ok=True)
(OUT / "item").mkdir(parents=True, exist_ok=True)
ground("moon_dust", 3, tones("999998", "9d9d9c", "a09f9e", "a3a2a0", "a7a6a3"), 5, 1)
ground("moon_soil", 5, tones("7b7a79", "848382", "8b8a88", "92918e"), 6, 1, 1)
ground("moon_rock", 11, tones("5f6063", "696a6d", "717275", "7a7b7d", "838486"), 9, 1)
ground("moon_basalt", 13, tones("36383d", "3e4045", "45474d", "4d4f55"), 9, 1, 2)

# launch pad: a steel plate with a worn hazard edge, and its narrow side
STEEL, DARK, YELLOW = rgb("7d868e"), rgb("33383f"), rgb("e0ae38")
s = Sheet(16, 16, 21)
s.fill(0, 0, 16, 16, STEEL, 0.03)
for y in range(16):
    for x in range(16):
        if min(x, y, 15 - x, 15 - y) < 2:
            s.set(x, y, shade(YELLOW if (x + y) // 3 % 2 else DARK, s.r.uniform(0.92, 1.04)))
        elif (x - y) % 4 == 0 and (x + y) % 4 == 0:
            s.mul(x, y, 1.18)
            s.mul(x, y + 1, 0.82)
for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
    s.set(x, y, DARK)
s.save(OUT / "block/launch_pad_top.png")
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
from PIL import Image
im = s.im.resize((128, 128), Image.Resampling.NEAREST)
ship = Image.open(OUT / "item/rocket_t1.png").resize((96, 96), Image.Resampling.NEAREST).rotate(-24, Image.Resampling.NEAREST)
im.paste(ship, (18, 8), ship)
im.save(OUT.parent / "icon.png", optimize=True)
