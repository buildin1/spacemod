#!/usr/bin/env python3
"""Draws the Lunar Mech-Crab King: a mining machine of the old base that has grown into something else. Run from anywhere.

One sheet with 16 tiles of 64 by 64. It looks along -z; its legs lie flat to both sides in the file and are bent by the game, which
sets every foot on the ground (see CrabKingLooks).
"""
import json
import math
import pathlib

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
s = Sheet(256, 256, 1969)
T = {}
YELLOW, RUST, METAL, DARK, BLACK = rgb("c99a2e"), rgb("7a4526"), rgb("7d858c"), rgb("40464d"), rgb("191a1d")


def tile(name, c, grain=0.03):
    n = len(T)
    x, y = T[name] = (n % 4 * 64, n // 4 * 64)
    s.fill(x, y, 64, 64, c, grain)
    return x, y


def panels(x, y, w, h):
    """Seams between plates, with a light edge below each."""
    for j in range(0, 64, h):
        s.line(x, y + j, 64, 1, 0.62), s.line(x, y + j + 1, 64, 1, 1.16)
    for k, j in enumerate(range(0, 64, h)):
        for i in range(0 if k % 2 else w // 2, 64, w):
            s.line(x + i, y + j, 1, h, 0.62), s.line(min(x + 63, x + i + 1), y + j, 1, h, 1.12)
            for a, b in ((3, 3), (3, h - 4)):
                s.set(x + (i + a) % 64, y + j + b, shade(s.px[x, y + 2], 0.55)), s.set(x + (i + a) % 64, y + j + b - 1, shade(s.px[x, y + 2], 1.25))


def worn(x, y, n, c, size=14):
    """Patches where the paint is gone, with a run below."""
    for _ in range(n):
        cx, cy = s.r.randrange(64), s.r.randrange(56)
        cells = {(cx, cy)}
        for _ in range(size * 3):
            a, b = s.r.choice(sorted(cells))
            i, j = s.r.choice(((1, 0), (-1, 0), (0, 1), (0, -1), (1, 0), (-1, 0)))
            if 0 <= a + i < 64 and 0 <= b + j < 64:
                cells.add((a + i, b + j))
            if len(cells) > size:
                break
        for a, b in cells:
            s.set(x + a, y + b, shade(c, 1 + s.r.uniform(-0.14, 0.14)))
            if (a, b + 1) not in cells and s.r.random() < 0.3:
                for k in range(s.r.randrange(2, 7)):
                    if b + 1 + k < 64:
                        s.set(x + a, y + b + 1 + k, mix(s.px[x + a, y + b + 1 + k], c, 0.55 - 0.07 * k))


x, y = tile("paint", YELLOW)
panels(x, y, 32, 16), worn(x, y, 11, RUST), worn(x, y, 7, METAL, 8)
x, y = tile("stripes", YELLOW)
for j in range(64):
    for i in range(64):
        if (i + j) // 8 % 2:
            s.set(x + i, y + j, shade(BLACK, 1 + s.r.uniform(-0.2, 0.2)))
worn(x, y, 9, METAL, 10), s.line(x, y, 64, 2, 1.2), s.line(x, y + 62, 64, 2, 0.6)
x, y = tile("metal", METAL, 0.04)
panels(x, y, 64, 16), worn(x, y, 8, RUST, 9)
x, y = tile("dark", DARK, 0.05)
panels(x, y, 16, 32)
x, y = tile("belly", DARK, 0.05)
for i in range(0, 64, 8):
    s.line(x + i, y, 3, 64, 0.6), s.line(x + i + 3, y, 1, 64, 1.3)
x, y = tile("rod", rgb("c3cbd1"), 0.02)
for i in range(64):
    s.line(x + i, y, 1, 64, 0.65 + 0.7 * abs(math.sin(i / 8 * math.pi)))
x, y = tile("drill", rgb("8f969c"), 0.04)
for j in range(64):
    for i in range(64):
        t = (i + j * 1.5) % 16
        s.set(x + i, y + j, shade(rgb("59606a" if t < 5 else "a9b1b8" if t < 13 else "e8edf0"), 1 + s.r.uniform(-0.05, 0.05)))
x, y = tile("lamp", rgb("ffe9b0"), 0.0)
for j in range(64):
    for i in range(64):
        d = max(abs(i % 16 - 7.5), abs(j % 16 - 7.5)) / 8
        s.set(x + i, y + j, mix(rgb("ffffff"), rgb("ff9a3c"), d ** 1.6))
x, y = tile("core", rgb("ff6a2a"), 0.0)
for j in range(64):
    for i in range(64):
        s.set(x + i, y + j, mix(rgb("ffd27a"), rgb("d8341c"), 0.5 + 0.5 * math.sin(i * 0.45) * math.cos(j * 0.4)))
x, y = tile("rust", RUST, 0.12)
panels(x, y, 32, 32)
x, y = tile("rubber", rgb("26272b"), 0.08)
for j in range(0, 64, 4):
    s.line(x, y + j, 64, 1, 1.5)
x, y = tile("inside", rgb("221c1c"), 0.1)
for _ in range(14):
    a, b = s.r.randrange(58), s.r.randrange(58)
    s.fill(x + a, y + b, s.r.randrange(2, 7), 2, s.r.choice((rgb("8a3b2a"), rgb("3d6f86"), rgb("b8923a"), rgb("5c5f66"))), 0.1)
x, y = tile("stone", rgb("8f8e90"), 0.08)
for _ in range(60):
    s.mul(x + s.r.randrange(64), y + s.r.randrange(64), 0.7)
x, y = tile("beam", rgb("fff3cf"), 0.0)
assert len(T) <= 16


class Rig:
    def __init__(self):
        self.bones = []

    def bone(self, name, pivot=(0, 0, 0), parent=None, turn=None):
        self.bones.append({"name": name, "pivot": list(pivot), "shapes": [], **({"parent": parent} if parent else {}), **({"turn": list(turn)} if turn else {})})
        return self

    def box(self, a, b, t, at=(0, 0)):
        (u, v), w, h = T[t], max(b[0] - a[0], b[2] - a[2]), b[1] - a[1]
        w, h = min(64 - at[0], max(1, w)), min(64 - at[1], max(1, h))
        self.bones[-1]["shapes"].append({"from": [round(q, 2) for q in a], "to": [round(q, 2) for q in b], "uv": [u + at[0], v + at[1], round(w, 2), round(h, 2)]})
        return self


def side(k, a, b):
    return (min(a[0] * k, b[0] * k), a[1], a[2]), (max(a[0] * k, b[0] * k), b[1], b[2])


HIP = 66  # height of the hips; thigh and lower leg below must be the numbers in CrabKingLooks
THIGH, LOWER = 44, 92
g = Rig()
g.bone("root", (0, 0, 0))
g.bone("body", (0, HIP, 0), "root")
g.box((-34, 58, -34), (34, 84, 36), "paint").box((-28, 84, -26), (28, 98, 30), "paint", (0, 8)).box((-19, 98, -14), (19, 108, 24), "metal").box((-30, 52, -28), (30, 58, 30), "dark")
g.box((-35, 70, -35), (35, 76, 37), "stripes").box((-12, 108, -6), (12, 114, 14), "rust").box((-26, 98, 18), (-20, 126, 24), "metal").box((-27, 124, 17), (-19, 128, 25), "stripes")  # a chimney
g.box((18, 98, 18), (28, 112, 28), "dark").box((-10, 86, -31), (10, 95, -25), "dark")
for i, (nx, px) in enumerate(((-12, 0), (0, -2), (12, 0))):  # three lamps on stalks
    n = ("left", "middle", "right")[i]
    high = 112 if i == 1 else 104
    g.bone(f"stalk_{n}", (nx, 94, -26 + px), "body").box((nx - 2, 92, -28 + px), (nx + 2, high, -24 + px), "metal")
    g.bone(f"eye_{n}", (nx, high, -26 + px), f"stalk_{n}").box((nx - 5, high - 3, -31 + px), (nx + 5, high + 6, -21 + px), "dark").box((nx - 6, high + 5, -34 + px), (nx + 6, high + 7, -21 + px), "stripes")
    g.bone(f"glow_eye_{n}", (nx, high + 1.5, -31 + px), f"eye_{n}").box((nx - 3.5, high - 2, -31.8 + px), (nx + 3.5, high + 4.6, -30.8 + px), "lamp")
for i, (a, b) in enumerate((((-37, 40, -38), (37, 60, -34)), ((-39, 42, -30), (-34, 60, 34)), ((34, 42, -30), (39, 60, 34)))):  # skirt
    n = ("front", "left", "right")[i]
    g.bone(f"skirt_{n}", ((a[0] + b[0]) / 2, 60, (a[2] + b[2]) / 2), "body").box(a, b, "stripes" if i == 0 else "rust")
g.bone("glow_core", (0, 50, 0), "body").box((-13, 44, -13), (13, 54, 13), "core")
g.box((-20, 50, -20), (20, 53, 20), "inside")
for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):  # the hatch in its belly
    g.bone(f"hatch_{i + 1}", (22 * sx, 44, 11 * sz), "body").box((min(0, 22 * sx), 41, min(0, 22 * sz)), (max(0, 22 * sx), 44, max(0, 22 * sz)), "belly")
    g.bone(f"glow_lamp_{i + 1}", (15 * sx, 41, 15 * sz), f"hatch_{i + 1}").box((15 * sx - 3, 39.6, 15 * sz - 3), (15 * sx + 3, 41, 15 * sz + 3), "lamp")
for n, k in (("right", 1), ("left", -1)):
    g.bone(f"arm_{n}", (26 * k, 70, -34), "body").box(*side(k, (20, 64, -52), (32, 76, -32)), "metal").box(*side(k, (22, 66, -58), (30, 74, -50)), "rubber")
    g.bone(f"fore_{n}", (26 * k, 70, -56), f"arm_{n}").box(*side(k, (17, 61, -78), (35, 79, -55)), "paint", (0, 16)).box(*side(k, (15, 66, -72), (37, 74, -62)), "stripes")
    g.bone(f"drill_{n}", (26 * k, 70, -78), f"fore_{n}")
    for j, (r, z0, z1) in enumerate(((9, -86, -77), (7.4, -94, -86), (5.6, -102, -94), (3.6, -109, -102), (1.6, -115, -109))):
        g.box((26 * k - r, 70 - r, z0), (26 * k + r, 70 + r, z1), "drill", (j * 3, j * 5))
    for i, z in enumerate((-22, 2, 26)):
        q = f"{n}_{i + 1}"
        g.bone(f"hip_{q}", (32 * k, HIP, z), "body").box(*side(k, (28, HIP - 8, z - 8), (40, HIP + 8, z + 8)), "dark")
        g.bone(f"thigh_{q}", (36 * k, HIP, z), f"hip_{q}").box(*side(k, (34, HIP - 5.5, z - 6), (36 + THIGH, HIP + 5.5, z + 6)), "paint", (0, 32)).box(*side(k, (44, HIP + 5, z - 2), (74, HIP + 8, z + 2)), "rod")
        p = 36 + THIGH
        g.bone(f"shin_{q}", (p * k, HIP, z), f"thigh_{q}").box(*side(k, (p - 6, HIP - 7, z - 7), (p + 7, HIP + 7, z + 7)), "metal").box(*side(k, (p, HIP - 5, z - 4.5), (p + 42, HIP + 5, z + 4.5)), "metal", (0, 16)).box(*side(k, (p + 6, HIP + 4, z - 5.5), (p + 34, HIP + 7, z + 5.5)), "stripes")
        g.bone(f"ankle_{q}", ((p + 42) * k, HIP, z), f"shin_{q}").box(*side(k, (p + 39, HIP - 5.5, z - 5.5), (p + 46, HIP + 5.5, z + 5.5)), "dark").box(*side(k, (p + 42, HIP - 3.6, z - 3.6), (p + 74, HIP + 3.6, z + 3.6)), "rust")
        g.bone(f"tip_{q}", ((p + 74) * k, HIP, z), f"ankle_{q}").box(*side(k, (p + 73, HIP - 4.6, z - 4.6), (p + 80, HIP + 4.6, z + 4.6)), "metal").box(*side(k, (p + 80, HIP - 2.8, z - 2.8), (p + LOWER, HIP + 2.8, z + 2.8)), "drill")
path = OUT / "rigs/creature/lunar_mech_crab_king.json"
path.write_text(json.dumps({"format_version": 1, "texture": "stellar_industries:textures/entity/crab_king.png", "texture_size": [256, 256], "bones": g.bones}, indent=1) + "\n")

g = Rig()  # a drill that comes flying
g.bone("drill")
for j, (r, z0, z1) in enumerate(((4, 0, 6), (3.2, -5, 0), (2.2, -10, -5), (1.1, -14, -10))):
    g.box((-r, 4 - r, z0), (r, 4 + r, z1), "drill", (j * 3, j * 5))
g.bone("glow_flame").box((-1.6, 2.4, 6), (1.6, 5.6, 13), "lamp").box((-0.8, 3.2, 13), (0.8, 4.8, 18), "core")
(OUT / "rigs/creature/drill_bolt.json").write_text(json.dumps({"format_version": 1, "texture": "stellar_industries:textures/entity/crab_king.png", "texture_size": [256, 256], "bones": g.bones}, indent=1) + "\n")
s.save(OUT / "textures/entity/crab_king.png")


# ---- things it leaves -------------------------------------------------------------------------------------------
def icon(name, seed, *parts):
    b = Sheet(16, 16, seed)
    for x, y, w, h, c, *g in parts:
        b.fill(x, y, w, h, rgb(c), g[0] if g else 0.03), b.line(x, y, w, 1, 1.15), b.line(x, y + h - 1, w, 1, 0.8)
    for y in range(16):
        for x in range(16):
            if not b.px[x, y][3] and any(0 <= x + i < 16 and 0 <= y + j < 16 and b.px[x + i, y + j][3] and b.px[x + i, y + j][:3] != (30, 32, 36) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                b.set(x, y, (30, 32, 36, 255))
    b.save(OUT / f"textures/item/{name}.png")


icon("separation_blueprint", 1, (3, 2, 10, 12, "2b5fa8"), (2, 2, 1, 12, "dfe8f2"), (13, 2, 1, 12, "dfe8f2"), (6, 4, 4, 1, "cfe2ff", 0), (6, 5, 1, 3, "cfe2ff", 0), (9, 5, 1, 3, "cfe2ff", 0), (4, 8, 8, 1, "ffd27a", 0), (6, 10, 1, 3, "cfe2ff", 0), (9, 10, 1, 3, "cfe2ff", 0))
icon("crab_bearing", 2, (5, 2, 6, 12, "8f969c"), (2, 5, 12, 6, "8f969c"), (3, 3, 10, 10, "a9b1b8"), (5, 5, 6, 6, "59606a"), (7, 4, 2, 1, "ffe9b0", 0), (7, 11, 2, 1, "ffe9b0", 0), (4, 7, 1, 2, "ffe9b0", 0), (11, 7, 1, 2, "ffe9b0", 0), (6, 6, 4, 4, "c99a2e"), (7, 7, 2, 2, "191a1d", 0))
icon("crab_relic_case", 3, (2, 5, 12, 8, "c99a2e"), (2, 8, 12, 1, "191a1d", 0), (4, 5, 2, 8, "7d858c"), (10, 5, 2, 8, "7d858c"), (6, 3, 4, 1, "40464d"), (6, 3, 1, 2, "40464d"), (9, 3, 1, 2, "40464d"), (7, 7, 2, 3, "ff8a3c", 0))
icon("magnetic_boots", 4, (3, 3, 4, 8, "7d858c"), (9, 3, 4, 8, "7d858c"), (2, 9, 5, 3, "40464d"), (8, 9, 5, 3, "40464d"), (3, 5, 4, 1, "4fc3e8", 0), (9, 5, 4, 1, "4fc3e8", 0), (2, 12, 5, 1, "d8341c", 0), (8, 12, 5, 1, "d8341c", 0))
icon("blink_thruster", 5, (5, 2, 6, 7, "cfd5da"), (6, 3, 4, 3, "8a5cd8", 0), (4, 5, 1, 4, "7d858c"), (11, 5, 1, 4, "7d858c"), (5, 9, 2, 2, "40464d"), (9, 9, 2, 2, "40464d"), (5, 11, 2, 3, "c49bff", 0), (9, 11, 2, 3, "c49bff", 0))
icon("static_gloves", 6, (4, 6, 8, 7, "545c65"), (4, 3, 2, 4, "545c65"), (7, 2, 2, 5, "545c65"), (10, 3, 2, 4, "545c65"), (2, 7, 2, 4, "545c65"), (4, 12, 8, 2, "c99a2e"), (4, 3, 2, 1, "8fe6ff", 0), (7, 2, 2, 1, "8fe6ff", 0), (10, 3, 2, 1, "8fe6ff", 0), (6, 8, 4, 2, "4fc3e8", 0))
E = Sheet(16, 16, 7)
for y, w in {1: 2, 2: 3, 3: 4, 4: 4, 5: 5, 6: 5, 7: 6, 8: 6, 9: 6, 10: 6, 11: 6, 12: 5, 13: 5, 14: 3}.items():
    for x in range(8 - w, 8 + w):
        edge = x in (8 - w, 7 + w) or y in (1, 14)
        E.set(x, y, (30, 32, 36, 255) if edge else shade(YELLOW if (x + y) // 3 % 2 else BLACK, 1.1 - 0.02 * y))
for x in (5, 7, 9):
    E.fill(x, 6, 1, 2, rgb("ffe9b0"), 0)
E.save(OUT / "textures/item/lunar_mech_crab_king_spawn_egg.png")
b = Sheet(16, 16, 8)  # what its drills leave in the ground
b.fill(0, 0, 16, 16, rgb("55535a"), 0.12)
for y in range(16):
    d = abs(y - 7.5 + 1.4 * math.sin(y * 0.9)) / 8
    for x in range(16):
        d = abs(x - 7.5 + 1.6 * math.sin(y * 0.8)) / 8
        if d < 0.62:
            b.set(x, y, mix(rgb("fff0b0"), rgb("c23a12"), min(1, d * 1.7 + b.r.uniform(-0.08, 0.08))))
b.save(OUT / "textures/block/hot_groove.png")
print(len(json.loads(path.read_text())["bones"]), "bones,", len(T), "tiles")
