#!/usr/bin/env python3
"""Draws the blocks of the halls under the old base: dark plates, ribs, grates, warning stripes, crates, desks, lamps, the gate. 16 by 16,
a few flat steps of colour, no noise (see skin.py)."""
import pathlib

from PIL import Image

from pixels import rgb
from skin import STEPS, Face

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries/textures/block"
for k, v in {
    "plate": ("23272f", "323842", "434b57", "56606c", "6d7883"),
    "deck": ("3d4148", "53585f", "6a7077", "81878d", "9a9fa4"),
    "crate": ("54301a", "774a24", "9a6a33", "b98a48", "d6ad68"),
    "shelf": ("2b3a3a", "3c5352", "517070", "6a8d8b", "8caca8"),
    "red": ("4a0f12", "7d1a1a", "c0302a", "f0604a", "ffb49a"),
    "green": ("0f3a24", "1a6a3c", "2fa85a", "66d884", "c8ffd2"),
    "blue": ("0e2438", "174566", "2677a4", "4fb4dc", "b4ecff"),
    "dead": ("2c2f33", "3c4045", "4e5359", "62686e", "7a8086"),
}.items():
    STEPS[k] = [rgb(c) for c in v]
n = 0


def tile(name, mat, draw):
    global n
    n += 1
    f = Face(16, 16, mat, 31 * n)
    draw(f)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), STEPS[f.m[y][x]][f.s[y][x]] if f.m[y][x] != "none" else (0, 0, 0, 0))
    im.save(OUT / f"{name}.png", optimize=True)


def plating(f):
    f.streaks(1, 1, 14, 14, 0.07), f.rim(0, 0, 16, 16), f.rivet(2, 2), f.rivet(12, 2), f.rivet(2, 12), f.rivet(12, 12)


def cracked(f):
    plating(f)
    for x, y in ((7, 0), (7, 1), (6, 2), (6, 3), (7, 4), (8, 5), (8, 6), (9, 7), (8, 8), (7, 9), (7, 10), (6, 11), (5, 12), (10, 8), (11, 9), (5, 4), (4, 5)):
        f.put(x, y, step=0), f.put(x + 1, y, add=1)
    f.rust(13, 14, 7)


def rib(f):
    f.area(0, 0, 3, 16, add=-1), f.area(13, 0, 3, 16, add=-1), f.area(3, 0, 1, 16, step=4), f.area(4, 0, 2, 16, step=3), f.area(11, 0, 1, 16, step=1), f.area(12, 0, 1, 16, step=0), f.area(7, 0, 2, 16, step=1)
    for y in (3, 11):
        f.rivet(5, y), f.rivet(9, y)


def floor(f):
    f.streaks(0, 0, 16, 16, 0.05)
    for x, y in ((0, 0), (8, 8)):
        f.rim(x, y, 8, 8)
    for x, y in ((8, 0), (0, 8)):
        f.area(x, y, 8, 8, add=-1), f.rim(x, y, 8, 8)


def grate(f):
    f.area(0, 0, 16, 16, "black", 0)
    for i in range(0, 16, 4):
        f.area(i, 0, 1, 16, "deck", 3), f.area(i + 1, 0, 1, 16, "deck", 1), f.area(0, i, 16, 1, "deck", 3), f.area(0, i + 1, 16, 1, "deck", 1)
    f.area(0, 0, 16, 1, "deck", 4), f.area(0, 15, 16, 1, "deck", 0)


def stripe(f):
    f.streaks(0, 0, 16, 16, 0.05), f.hazard(0, 4, 16, 8, 4), f.area(0, 3, 16, 1, step=0), f.area(0, 12, 16, 1, step=3)


def gate(f):
    f.rim(0, 0, 16, 16), f.area(0, 6, 16, 4, "dark", 1), f.area(0, 6, 16, 1, "dark", 0)
    for x in range(1, 16, 5):
        f.area(x, 7, 3, 2, "red", 2), f.put(x, 7, "red", 3)
    f.hazard(0, 12, 16, 3, 4)


def seal(f):
    f.rim(0, 0, 16, 16), f.rim(3, 3, 10, 10), f.sunk(6, 5, 4, 6, "dark", 1), f.area(7, 6, 2, 4, "paint", 3)


def crate(f):
    f.streaks(0, 0, 16, 16, 0.12), f.rim(0, 0, 16, 16), f.area(0, 0, 3, 16, "dark", 2), f.area(13, 0, 3, 16, "dark", 2), f.area(2, 0, 1, 16, "dark", 0), f.area(13, 0, 1, 16, "dark", 3)
    f.area(3, 7, 10, 1, step=0), f.area(3, 8, 10, 1, step=3), f.area(6, 3, 4, 2, "deck", 4), f.area(6, 5, 4, 1, "black", 1)


def crate_top(f):
    f.streaks(0, 0, 16, 16, 0.12), f.rim(0, 0, 16, 16), f.rim(2, 2, 12, 12), f.area(0, 7, 16, 2, "dark", 2), f.area(0, 9, 16, 1, step=0)


def shelf(f):
    f.area(0, 0, 16, 16, "black", 0)
    for y, row in ((1, (("crate", 4), ("red", 3), ("deck", 5), ("crate", 3))), (9, (("deck", 3), ("blue", 4), ("crate", 5), ("green", 2)))):
        x = 1
        for m, w in row:
            f.area(x, y + 1, w - 1, 5, m, 2), f.area(x, y + 1, w - 1, 1, m, 3)
            x += w
    for y in (0, 7, 15):
        f.area(0, y, 16, 1, "shelf", 3)
    f.area(0, 8, 16, 1, "shelf", 1), f.area(0, 0, 1, 16, "shelf", 3), f.area(15, 0, 1, 16, "shelf", 1)


def console(f):
    f.rim(0, 0, 16, 16), f.sunk(2, 2, 12, 6, "blue", 1)
    for x, h in ((3, 2), (5, 4), (7, 3), (9, 5), (11, 2)):
        f.area(x, 8 - h, 1, h - 1, "blue", 3)
    for x in range(2, 14, 3):
        f.area(x, 10, 2, 1, ("green", "red", "paint", "deck")[x // 3 % 4], 3), f.area(x, 12, 2, 2, "deck", 3)


def console_top(f):
    f.rim(0, 0, 16, 16)
    for y in range(3, 12, 3):
        for x in range(2, 14, 3):
            f.area(x, y, 2, 2, "deck", 3 if (x + y) % 4 else 4), f.put(x + 1, y + 1, "deck", 1)
    f.area(2, 13, 12, 1, "green", 2)


def screen(f):
    f.rim(0, 0, 16, 16), f.area(1, 1, 14, 14, "blue", 0)
    for y, a, b in ((3, 2, 9), (5, 2, 6), (7, 2, 11), (9, 2, 5), (11, 2, 8), (13, 2, 3)):
        f.area(a, y, b, 1, "blue", 3 if y % 4 == 3 else 2)
    f.put(12, 3, "red", 3), f.put(13, 3, "red", 3)


def tank(f):
    f.area(0, 0, 2, 16, step=1), f.area(2, 0, 2, 16, step=3), f.area(4, 0, 1, 16, step=4), f.area(12, 0, 2, 16, step=1), f.area(14, 0, 2, 16, step=0)
    f.area(0, 2, 16, 2, "dark", 2), f.area(0, 12, 16, 2, "dark", 2), f.area(0, 2, 16, 1, "dark", 4), f.area(0, 12, 16, 1, "dark", 4), f.sunk(6, 5, 4, 6, "black", 1), f.area(7, 8, 2, 3, "blue", 3)


def beam(f):
    f.area(0, 0, 16, 16, "none", 0), f.area(5, 0, 6, 16, "deck", 2), f.area(5, 0, 1, 16, "deck", 4), f.area(10, 0, 1, 16, "deck", 0), f.area(6, 3, 4, 2, "paint", 3), f.area(6, 11, 4, 2, "paint", 3)


def light(kind):
    def draw(f):
        f.rim(0, 0, 16, 16)
        for j in range(3, 13):
            for i in range(3, 13):
                f.put(i, j, kind, min(4, 1 + min(i - 3, j - 3, 12 - i, 12 - j)))
        f.area(2, 2, 12, 1, "dark", 0), f.area(2, 13, 12, 1, "dark", 3), f.area(2, 2, 1, 12, "dark", 0), f.area(13, 2, 1, 12, "dark", 3)
    return draw


def valve(f):
    f.rim(0, 0, 16, 16)
    for a, b in ((7, 2), (8, 2), (7, 13), (8, 13), (2, 7), (2, 8), (13, 7), (13, 8), (4, 3), (11, 3), (4, 12), (11, 12), (3, 4), (12, 4), (3, 11), (12, 11), (5, 2), (6, 2), (9, 2), (10, 2), (5, 13), (6, 13), (9, 13), (10, 13), (2, 5), (2, 6), (2, 9), (2, 10), (13, 5), (13, 6), (13, 9), (13, 10)):
        f.put(a, b, "red", 3 if a + b < 15 else 2)
    f.area(7, 3, 2, 10, "red", 2), f.area(3, 7, 10, 2, "red", 2), f.area(6, 6, 4, 4, "deck", 3), f.area(7, 7, 2, 2, "deck", 4)


def valve_open(f):
    f.rim(0, 0, 16, 16)
    for k in range(3, 13):
        f.put(k, k, "dead", 3), f.put(k, 15 - k, "dead", 2)
    f.area(6, 6, 4, 4, "deck", 3), f.area(7, 7, 2, 2, "green", 3), f.area(6, 1, 4, 1, "green", 3)


def cable(f):
    floor(f)
    for k, m in ((5, "red"), (7, "paint"), (9, "blue")):
        f.area(0, k, 16, 1, m, 2), f.area(0, k + 1, 16, 1, "black", 1)
    f.area(3, 4, 2, 7, "dark", 3), f.area(11, 4, 2, 7, "dark", 3)


for name, mat, draw in (("base_plating", "plate", plating), ("cracked_base_plating", "plate", cracked), ("base_rib", "plate", rib), ("base_floor", "deck", floor), ("base_grate", "deck", grate), ("base_stripes", "plate", stripe),
                        ("base_gate", "metal", gate), ("base_seal", "metal", seal), ("supply_crate", "crate", crate), ("supply_crate_top", "crate", crate_top), ("supply_shelf", "shelf", shelf), ("base_console", "plate", console),
                        ("base_console_top", "plate", console_top), ("base_screen", "plate", screen), ("base_tank", "metal", tank), ("base_beam", "deck", beam), ("base_lamp", "plate", light("lamp")), ("red_base_lamp", "plate", light("red")),
                        ("green_base_lamp", "plate", light("green")), ("dead_base_lamp", "plate", light("dead")), ("base_valve", "plate", valve), ("base_valve_open", "plate", valve_open), ("base_cable", "deck", cable)):
    tile(name, mat, draw)
# the card, as an item
card = Image.new("RGBA", (16, 16))
ROWS = ("................", "................", "................", ".kkkkkkkkkkkkkk.", ".kwwwwwwwwwwwwk.", ".krrrrrrrrrrrrk.", ".krrrrrrrrrrrrk.", ".kwggwwwwwwwwwk.", ".kwgGwddddddwwk.", ".kwggwwwwwwwwwk.", ".kwwwwddddwwwwk.", ".ksssssssssssLk.", ".kkkkkkkkkkkkkk.", "................", "................", "................")
INK = {"k": "23272f", "w": "e6e9ea", "r": "c0302a", "g": "d6ad68", "G": "9a6a33", "d": "81878d", "s": "b9bec2", "L": "66d884"}
for y, row in enumerate(ROWS):
    for x, c in enumerate(row):
        if c != ".":
            card.putpixel((x, y), (*rgb(INK[c])[:3], 255))
card.save(OUT.parent / "item/gate_card.png", optimize=True)
card.save(OUT / "gate_card.png", optimize=True)  # blocks can only use pictures of blocks
print(n, "blocks")
