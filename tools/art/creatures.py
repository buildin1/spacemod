#!/usr/bin/env python3
"""Draws what lives (or still walks) on the Moon. Run from anywhere: tools/art/creatures.py

One sheet of 16 by 16 tiles. Everything looks along -z and stands on y = 0; lengths are pixels, 16 to a block.
"""
import json
import math
import pathlib

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
s = Sheet(256, 256, 91)
T = {}


def tile(name, c=None, grain=0.03, edge=True):
    n = len(T)
    x, y = T[name] = (n % 16 * 16, n // 16 * 16)
    if c:
        s.fill(x, y, 16, 16, c, grain)
        if edge:
            s.line(x, y, 16, 1, 1.07), s.line(x, y, 1, 16, 1.04), s.line(x, y + 15, 16, 1, 0.8), s.line(x + 15, y, 1, 16, 0.88)
    return x, y


# ---- the hare: dust above, pale below, and a little light in the ears
FUR, PALE, INNER = rgb("8d8c8f"), rgb("cfcdca"), rgb("b7a6c9")
x, y = tile("fur", FUR, 0.09, edge=False)
for _ in range(26):
    i, j = s.r.randrange(16), s.r.randrange(15)
    s.mul(x + i, y + j, 0.82), s.mul(x + i, y + j + 1, 1.14)
tile("fur_pale", PALE, 0.05, edge=False)
x, y = tile("fur_side", None)
for j in range(16):
    for i in range(16):
        s.set(x + i, y + j, shade(mix(FUR, PALE, min(1, max(0, (j - 8 + s.r.random() * 3) / 5))), 1 + s.r.uniform(-0.05, 0.05)))
x, y = tile("ear", INNER, 0.05, edge=False)
s.line(x, y, 3, 16, 0.75), s.line(x + 13, y, 3, 16, 0.75)
x, y = tile("eye", rgb("17141f"), 0, edge=False)
s.fill(x + 2, y + 2, 6, 6, rgb("bfe9ff")), s.fill(x + 10, y + 10, 3, 3, rgb("6d5b8c"))
tile("nose", rgb("d59aa8"), 0.05)
tile("mound", rgb("8f8d8b"), 0.06, edge=False)

# ---- the glass crab
GLASS, DEEP = rgb("9fe4e0"), rgb("2f6f86")
x, y = tile("glass", None)
for j in range(16):
    for i in range(16):
        c = mix(GLASS, DEEP, 0.15 + 0.55 * j / 15)
        if (i + 2 * j) % 11 < 2:
            c = mix(c, rgb("f4ffff"), 0.65)
        s.set(x + i, y + j, shade(c, 1 + s.r.uniform(-0.03, 0.03)))
s.line(x, y, 16, 1, 1.25), s.line(x, y, 1, 16, 1.15), s.line(x, y + 15, 16, 1, 0.7)
x, y = tile("glass_dark", rgb("3d7f93"), 0.05)
s.line(x + 3, y, 2, 16, 1.4)
x, y = tile("glass_core", rgb("0f3344"), 0.08, edge=False)
for k in range(5):
    s.fill(x + 2 + 3 * k % 13, y + 3 + 5 * k % 11, 2, 2, rgb("5fd0c8"))
tile("flash", rgb("ffffff"), 0, edge=False)
x, y = tile("crab_eye", rgb("ffb14a"), 0, edge=False)
s.fill(x + 6, y, 4, 16, rgb("301a10"))

# ---- the empty suit: what a mission left behind
CLOTH = rgb("bdb8ab")
x, y = tile("old_cloth", CLOTH, 0.06)
for _ in range(16):
    s.fill(x + s.r.randrange(15), y + s.r.randrange(15), 2, 1, shade(CLOTH, 0.76), 0.05)
x, y = tile("torn", CLOTH, 0.06, edge=False)
for i in range(16):
    for j in range(13 + s.r.randrange(4) - (4 if i % 5 == 0 else 0), 16):
        s.set(x + i, y + j, (0, 0, 0, 0))
    if i % 4 == 1:
        s.fill(x + i, y + 4, 1, 5, rgb("17161a"))
x, y = tile("old_orange", rgb("a65c3c"), 0.08)
tile("old_metal", rgb("7c8084"), 0.07)
x, y = tile("old_visor", rgb("121017"), 0.05)
for a, b in ((3, 2), (4, 3), (5, 4), (5, 5), (6, 6), (7, 6), (8, 7), (6, 7), (5, 8), (8, 8), (9, 9), (10, 9), (11, 10)):  # a crack, and gold where it still holds
    s.set(x + a, y + b, rgb("cfd8dc"))
for j in range(16):
    for i in range(16):
        if i + j > 21 + (i * 7 + j * 3) % 4:
            s.set(x + i, y + j, shade(rgb("b8843a"), 1.15 - 0.03 * j))
tile("void", rgb("08070b"), 0, edge=False)
x, y = tile("lamp", rgb("ff8f5a"), 0, edge=False)
s.fill(x + 4, y + 4, 8, 8, rgb("ffe2b8"))
x, y = tile("old_boot", rgb("4a474a"), 0.08)
x, y = tile("jet", None)
for j in range(16):
    for i in range(16):
        s.set(x + i, y + j, mix(rgb("ffffff"), rgb("8fb8d8"), j / 15)[:3] + (255 if (i * 5 + j * 3) % 7 > j / 3 else 0,))
assert len(T) <= 256


class Rig:
    def __init__(self, name):
        self.name, self.bones, self.at = name, [], {}

    def bone(self, name, pivot=(0, 0, 0), parent=None):
        self.bones.append({"name": name, "pivot": list(pivot), "shapes": [], **({"parent": parent} if parent else {})})
        self.at[name] = pivot
        return self

    def box(self, a, b, t, turn=None):
        (u, v), w, h = T[t], max(b[0] - a[0], b[2] - a[2]), b[1] - a[1]
        self.bones[-1]["shapes"].append({"from": [round(q, 3) for q in a], "to": [round(q, 3) for q in b], "uv": [u, v, round(min(16, max(1, w)), 2), round(min(16, max(1, h)), 2)], **({"turn": list(turn)} if turn else {})})
        return self

    def ring(self, y0, y1, r0, r1, t, **caps):
        u, v = T[t]
        self.bones[-1]["shapes"].append({"ring": 8, "y": [y0, y1], "radius": [r0, r1], "uv": [u, v, 16, min(16, max(1, round(y1 - y0)))], **{k: [*T[c], 16, 16] for k, c in caps.items()}})
        return self

    def save(self):
        path = OUT / f"rigs/creature/{self.name}.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps({"format_version": 1, "texture": "stellar_industries:textures/entity/creatures.png", "texture_size": [256, 256], "bones": self.bones}, indent=1) + "\n")


def side(k, a, b):
    """A box for the right side (k = 1) or its mirror picture."""
    return (min(a[0] * k, b[0] * k), a[1], a[2]), (max(a[0] * k, b[0] * k), b[1], b[2])


SIDES = (("right", 1), ("left", -1))

# ---- hare, 11 pixels high without its ears
g = Rig("moondust_hare")
g.bone("root", (0, 3, 1))
g.bone("body", (0, 4, 3), "root").box((-2.6, 2.4, -1.6), (2.6, 7.2, 5), "fur_side").box((-2.2, 7, -0.8), (2.2, 7.9, 4.2), "fur")
g.bone("chest", (0, 5, -1), "body").box((-2.1, 2.6, -4), (2.1, 6.8, -1), "fur_side")
g.bone("tail", (0, 5.4, 5), "body").box((-1.1, 4.6, 4.8), (1.1, 6.8, 6.6), "fur_pale")
g.bone("head", (0, 6.6, -3.4), "chest").box((-1.9, 6, -7), (1.9, 9.6, -3.2), "fur").box((-1.2, 6, -7.8), (1.2, 7.8, -6.8), "fur_pale").box((-0.4, 7.2, -8), (0.4, 7.8, -7.7), "nose")
for n, k in SIDES:
    g.box(*side(k, (1.7, 7.6, -6.1), (2.05, 8.8, -4.9)), "eye")
for n, k in SIDES:
    g.bone("ear_" + n, (1 * k, 9.4, -3.8), "head").box(*side(k, (0.3, 9.4, -4.3), (1.7, 13.4, -3.4)), "fur").box(*side(k, (0.6, 9.8, -4.45), (1.4, 13.4, -4.25)), "ear")
    g.bone("ear_tip_" + n, (1 * k, 13.4, -3.8), "ear_" + n).box(*side(k, (0.3, 13.4, -4.3), (1.7, 16.6, -3.4)), "fur").box(*side(k, (0.6, 13.4, -4.45), (1.4, 16.2, -4.25)), "ear")
for n, k in SIDES:
    g.bone("arm_" + n, (1.4 * k, 4, -2.8), "chest").box(*side(k, (0.7, 0, -3.5), (2, 4.4, -2.1)), "fur")
    g.bone("leg_" + n, (2.4 * k, 4.4, 3.4), "body").box(*side(k, (1.7, 1.4, 1.2), (3.3, 6, 5)), "fur")
    g.bone("foot_" + n, (2.4 * k, 1.8, 4.4), "leg_" + n).box(*side(k, (1.7, 0, 0.2), (3.3, 1.6, 5)), "fur_pale")
g.bone("mound", (0, 0, 0)).ring(0, 1.6, 6.5, 4.6, "mound").ring(1.6, 2.7, 4.6, 2, "mound", top="mound")
g.save()

# ---- glass crab, 9 pixels high and 20 wide
g = Rig("glass_crab")
g.bone("body", (0, 5, 0)).box((-5.5, 3.6, -4), (5.5, 7, 4.6), "glass").box((-4.4, 7, -3), (4.4, 8.3, 3.6), "glass").box((-3, 8.3, -1.8), (3, 9, 2.2), "glass").box((-4.6, 2.9, -3.2), (4.6, 3.6, 3.8), "glass_dark").box((-2.6, 4, -4.4), (2.6, 5.8, -3.8), "glass_core")
g.bone("glow_flash", (-2.6, 9, -1), "body").box((-6.6, 8.9, -1.1), (1.4, 9.1, -0.9), "flash").box((-2.7, 5, -1.1), (-2.5, 13, -0.9), "flash").box((-4.6, 8.8, -1.15), (-0.6, 9.2, -0.85), "flash", None)
for n, k in SIDES:
    g.bone("stalk_" + n, (1.6 * k, 6.8, -3.4), "body").box(*side(k, (1.2, 6.8, -3.8), (2, 9.6, -3)), "glass_dark").box(*side(k, (0.9, 9.4, -4.2), (2.3, 11, -2.8)), "crab_eye")
    g.bone("arm_" + n, (5 * k, 5, -3), "body").box(*side(k, (3.8, 4.1, -5.6), (6.8, 6.1, -2)), "glass_dark")
    g.bone("claw_" + n, (6 * k, 5.2, -5.2), "arm_" + n).box(*side(k, (4.2, 3.8, -9), (7.6, 6.2, -5)), "glass").box(*side(k, (4.2, 3.8, -12), (5.5, 5.4, -9)), "glass_dark")
    g.bone("pincer_" + n, (7 * k, 5.2, -8.8), "claw_" + n).box(*side(k, (6, 3.9, -12.4), (7.5, 5.6, -8.6)), "glass")
    for i, z in enumerate((-1.6, 0.8, 3.2)):
        g.bone(f"leg_{n}_{i}", (5.2 * k, 4.6, z), "body").box(*side(k, (5, 4, z - 0.6), (8.6, 5.2, z + 0.6)), "glass_dark")
        g.bone(f"shin_{n}_{i}", (8.4 * k, 4.6, z), f"leg_{n}_{i}").box(*side(k, (7.9, 0, z - 0.5), (9, 5, z + 0.5)), "glass")
g.save()

# ---- the empty suit, 32 pixels high
g = Rig("hollow_suit")
g.bone("root", (0, 13, 0))
g.bone("body", (0, 12.5, 0), "root").box((-4.4, 12, -2.4), (4.4, 24, 2.4), "old_cloth").box((-4.5, 12.8, -2.5), (4.5, 14.2, 2.5), "old_orange").box((-2.6, 17, -3.4), (2.6, 21, -2.3), "old_metal").box((-1.8, 18.6, -3.6), (-0.8, 19.6, -3.3), "lamp")
g.bone("tank", (0, 22, 2.4), "body").box((-3.4, 13.6, 2.3), (3.4, 23.4, 4.6), "old_metal").box((-3, 14.4, 4.6), (-0.4, 22.6, 7), "old_orange").box((0.4, 14.4, 4.6), (3, 22.6, 7), "old_orange").box((-0.4, 22.8, 4.6), (0.4, 24.4, 6), "old_metal")
g.bone("glow_jet", (1.7, 14.6, 5.8), "tank").box((0.9, 8.6, 5), (2.5, 14.6, 6.6), "jet").box((0.4, 3.6, 4.5), (3, 9.6, 7.1), "jet")
g.bone("head", (0, 24, 0), "body").box((-4.8, 23.8, -4.6), (4.8, 25.2, 4.8), "old_metal").box((-4.7, 31, -4.4), (4.7, 32.6, 4.8), "old_cloth").box((-4.7, 25.2, 4), (4.7, 31, 4.8), "old_cloth").box((-4.8, 25.2, -2.6), (-4, 31, 4), "old_cloth").box((4, 25.2, -2.6), (4.8, 31, 4), "old_cloth").box((-4, 25.2, -2.6), (4, 31, 4), "void")
g.box((-4.6, 25.1, -5), (4.6, 31.4, -4.3), "old_visor").box((-5.1, 27.2, -1.4), (-4.7, 29.6, 1.2), "lamp")
for n, k in SIDES:
    g.bone("arm_" + n, (5.8 * k, 22.4, 0), "body").box(*side(k, (4.3, 17.4, -2.1), (8.1, 24, 2.1)), "old_cloth").box(*side(k, (4.2, 21.4, -2.2), (8.2, 22.4, 2.2)), "old_orange")
    g.bone("hand_" + n, (6.2 * k, 17.6, 0), "arm_" + n).box(*side(k, (4.5, 13.6, -1.9), (7.9, 18, 1.9)), "old_cloth").box(*side(k, (4.4, 11.4, -2), (8, 14, 2)), "old_boot")
    g.bone("leg_" + n, (2.1 * k, 12.4, 0), "body").box(*side(k, (0.1, 6, -2.2), (4.2, 12.6, 2.2)), "old_cloth")
    g.bone("shin_" + n, (2.1 * k, 6.4, 0), "leg_" + n).box(*side(k, (0.2, 1.4, -2.1), (4.1, 6.6, 2.1)), "old_cloth").box(*side(k, (0, 0, -2.9), (4.4, 3.2, 2.5)), "old_boot")
g.save()

s.save(OUT / "textures/entity/creatures.png")


def icon(name, seed, *parts):
    b = Sheet(16, 16, seed)
    for p in parts:
        p(b)
    for y in range(16):
        for x in range(16):
            if not b.px[x, y][3] and any(0 <= x + i < 16 and 0 <= y + j < 16 and b.px[x + i, y + j][3] and b.px[x + i, y + j][:3] != (30, 32, 36) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                b.set(x, y, (30, 32, 36, 255))
    b.save(OUT / f"textures/item/{name}.png")


def f(x, y, w, h, c, grain=0.03):
    def draw(b):
        b.fill(x, y, w, h, rgb(c), grain), b.line(x, y, w, 1, 1.15), b.line(x, y + h - 1, w, 1, 0.78)
    return draw


def egg(name, seed, shell, spots, extra=()):
    rows = {1: 2, 2: 3, 3: 4, 4: 4, 5: 5, 6: 5, 7: 6, 8: 6, 9: 6, 10: 6, 11: 6, 12: 5, 13: 5, 14: 3}

    def draw(b):
        for y, w in rows.items():
            for x in range(8 - w, 8 + w):
                b.set(x, y, shade(rgb(shell), 1.12 - 0.35 * ((x - 5) / 12 + y / 40)))
        for x, y, w, h in ((5, 4, 2, 2), (9, 6, 3, 2), (4, 9, 3, 3), (9, 11, 2, 2)):
            b.fill(x, y, w, h, rgb(spots), 0.05)
        for q in extra:
            b.fill(*q[:4], rgb(q[4]))
    icon(name, seed, draw)


egg("moondust_hare_spawn_egg", 1, "9a999c", "d8d5d0", ((7, 2, 1, 3, "b7a6c9"), (9, 2, 1, 3, "b7a6c9")))
egg("glass_crab_spawn_egg", 2, "8fdcd8", "2f6f86", ((6, 3, 1, 1, "ffffff"), (5, 7, 1, 1, "ffffff")))
egg("hollow_suit_spawn_egg", 3, "bdb8ab", "a65c3c", ((6, 7, 5, 3, "121017"), (9, 8, 2, 1, "b8843a")))
icon("moon_fluff", 4, f(4, 6, 8, 6, "c9c7c6", 0.08), f(6, 4, 5, 3, "dcdad8", 0.08), f(3, 8, 2, 3, "b3b1b2", 0.08), f(11, 7, 2, 4, "a9a7aa", 0.08), f(7, 7, 2, 1, "b7a6c9", 0))
icon("crab_glass", 5, f(4, 5, 7, 7, "9fe4e0", 0.03), f(9, 3, 3, 5, "6cc0c6", 0.03), f(5, 6, 2, 2, "f4ffff", 0), f(6, 12, 3, 2, "3d7f93", 0.03))
icon("suit_scrap", 6, f(3, 4, 9, 8, "bdb8ab", 0.07), f(10, 7, 4, 6, "a9a497", 0.07), f(3, 8, 9, 2, "a65c3c", 0.05), f(5, 12, 2, 2, "bdb8ab", 0.05), f(6, 5, 1, 2, "17161a", 0))
print(len(T), "tiles")
