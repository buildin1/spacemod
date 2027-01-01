#!/usr/bin/env python3
"""Draws what people wear in space, the small carrier rocket and the airlock door. Run from anywhere: tools/art/gear.py

One sheet of 8 by 8 tiles for all of them. The suit has a bone for every part of a player's body, and stands with its feet on y = 0
looking along -z, so its right hand is at +x.
"""
import json
import math
import pathlib

from PIL import Image

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
s = Sheet(128, 128, 77)
T = {}
WHITE, GREY, DARK, ORANGE, BLACK, GOLD = rgb("e4e7e9"), rgb("9aa3ab"), rgb("3b424a"), rgb("d9622b"), rgb("1c1e22"), rgb("e0a33a")


def tile(name, c=None, grain=0.03, edge=True):
    n = len(T)
    x, y = T[name] = (n % 8 * 16, n // 8 * 16)
    if c:
        s.fill(x, y, 16, 16, c, grain)
        if edge:
            s.line(x, y, 16, 1, 1.08), s.line(x, y, 1, 16, 1.05), s.line(x, y + 15, 16, 1, 0.78), s.line(x + 15, y, 1, 16, 0.86)
    return x, y


x, y = tile("cloth", WHITE, 0.035)  # quilted
for j in range(16):
    for i in range(16):
        if (i + j) % 8 == 0 or (i - j) % 8 == 0:
            s.mul(x + i, y + j, 0.9)
x, y = tile("folds", shade(WHITE, 0.97), 0.03)  # elbows and knees
for j in range(0, 16, 3):
    s.line(x, y + j, 16, 1, 0.8), s.line(x, y + j + 1, 16, 1, 1.07)
tile("orange", ORANGE, 0.04)
x, y = tile("glove", rgb("4a525b"), 0.05)
s.line(x, y + 2, 16, 2, 0.75)
x, y = tile("boot", rgb("545c65"), 0.05)
s.fill(x, y + 12, 16, 4, BLACK, 0.1), s.line(x, y + 5, 16, 1, 1.25)
x, y = tile("panel", rgb("59636d"), 0.03)
s.fill(x + 2, y + 2, 7, 6, rgb("0f2c38"))
for i in range(7):
    s.set(x + 2 + i, y + 5 - round(1.6 * math.sin(i * 1.1)), rgb("8fe6ff"))
for k, c in enumerate(("6fe08a", "e7b43a", "e4503c")):
    s.fill(x + 11, y + 2 + 3 * k, 3, 2, rgb(c))
s.fill(x + 2, y + 10, 12, 1, BLACK), s.fill(x + 2, y + 12, 12, 2, rgb("9aa3ab"))
x, y = tile("visor", GOLD, 0.0, edge=False)
for j in range(16):
    for i in range(16):
        t = j / 15
        s.set(x + i, y + j, mix(rgb("ffdf8a"), rgb("8a4f1c"), t * 0.9 + 0.08 * math.sin(i * 0.5)))
for i in range(7):
    for k in range(2):
        s.set(x + 2 + i + k, y + 9 - i, rgb("fff6d8"))
tile("rim", GREY, 0.03)
x, y = tile("pack", rgb("cfd5da"), 0.03)
for j in (4, 10):
    s.line(x, y + j, 16, 1, 0.75), s.line(x, y + j + 1, 16, 1, 1.08)
s.fill(x + 5, y + 6, 6, 3, rgb("5a646e"))
for name, c in (("small", "5fb7d8"), ("medium", "4fa36c"), ("large", "d9622b")):
    x, y = tile("bottle_" + name, rgb(c), 0.02, edge=False)
    for i, k in enumerate((0.62, 0.9, 1.2, 1.32, 1.15, 1, 0.85, 0.7) * 2):
        s.line(x + i, y, 1, 16, k)
    s.fill(x, y + 2, 16, 2, WHITE)
x, y = tile("hose", rgb("2b2e33"), 0.05, edge=False)
for j in range(0, 16, 2):
    s.line(x, y + j, 16, 1, 1.5)
x, y = tile("tube", WHITE, 0.02, edge=False)
s.fill(x, y + 5, 16, 2, ORANGE), s.line(x, y + 13, 16, 1, 0.78)
tile("nozzle", rgb("9a7b5c"), 0.06)
x, y = tile("flame", rgb("ffd35a"), 0.05, edge=False)
for j in range(16):
    for i in range(16):
        s.set(x + i, y + j, mix(rgb("fff3c0"), rgb("ff6a1e"), j / 15))
x, y = tile("chute", rgb("f2f2ee"), 0.03, edge=False)
s.fill(x + 8, y, 8, 16, ORANGE, 0.03)
x, y = tile("solar", rgb("15274f"), 0.05)
for i in range(0, 16, 4):
    s.line(x + i, y, 1, 16, 2.2)
tile("gold", rgb("d8a838"), 0.12)
x, y = tile("slat", rgb("aeb7be"), 0.025)  # one leaf of the airlock door
s.line(x, y + 5, 16, 1, 0.75), s.line(x, y + 6, 16, 1, 1.1), s.line(x, y + 10, 16, 1, 0.75), s.line(x, y + 11, 16, 1, 1.1)
x, y = tile("slat_edge", rgb("e7b43a"), 0.03, edge=False)
for j in range(16):
    for i in range(16):
        if (i + j) // 3 % 2:
            s.set(x + i, y + j, BLACK)


class Rig:
    def __init__(self, name):
        self.name, self.bones = name, []

    def bone(self, name, pivot=(0, 0, 0), parent=None):
        self.bones.append({"name": name, "pivot": list(pivot), "shapes": [], **({"parent": parent} if parent else {})})
        return self

    def box(self, a, b, t, turn=None):
        (u, v), w, h = T[t], max(b[0] - a[0], b[2] - a[2]), b[1] - a[1]
        self.bones[-1]["shapes"].append({"from": list(a), "to": list(b), "uv": [u, v, round(min(16, max(1, w)), 2), round(min(16, max(1, h)), 2)], **({"turn": list(turn)} if turn else {})})
        return self

    def ring(self, y0, y1, r0, r1, t, **caps):
        u, v = T[t]
        self.bones[-1]["shapes"].append({"ring": 8, "y": [y0, y1], "radius": [r0, r1], "uv": [u, v, 16, min(16, max(1, round(y1 - y0)))], **{k: [*T[c], 16, 16] for k, c in caps.items()}})
        return self

    def save(self):
        (OUT / f"rigs/{self.name}.json").parent.mkdir(parents=True, exist_ok=True)
        (OUT / f"rigs/{self.name}.json").write_text(json.dumps({"format_version": 1, "texture": "stellar_industries:textures/entity/gear.png", "texture_size": [128, 128], "bones": self.bones}, indent=1) + "\n")


# What suits are made of. Each thing one can wear together is one model with one picture, made here, so that nothing has to be drawn in layers.
def quilt(name, c, line, gap=8, trim=None):
    x, y = tile(name, c, 0.035)
    for j in range(16):
        for i in range(16):
            if (i + j) % gap == 0 or (i - j) % gap == 0:
                s.mul(x + i, y + j, line)
    x, y = tile(name + "_folds", shade(c, 0.97), 0.03)
    for j in range(0, 16, 3):
        s.line(x, y + j, 16, 1, 0.8), s.line(x, y + j + 1, 16, 1, 1.07)


quilt("lunar", rgb("c9ced6"), 0.84, 4)
quilt("night", rgb("2c3550"), 0.8, 8)
quilt("foil", rgb("d9c08a"), 0.86, 5)
quilt("sack", rgb("f0b52e"), 0.9, 8)
tile("blue", rgb("2f78b4"), 0.04)
tile("red", rgb("b93a2c"), 0.04)
x, y = tile("plate", rgb("5b646d"), 0.03)
s.fill(x + 3, y + 3, 10, 10, rgb("6d7780"), 0.03), s.line(x + 3, y + 3, 10, 1, 1.2), s.line(x + 3, y + 12, 10, 1, 0.7)
for a_, b_ in ((1, 1), (14, 1), (1, 14), (14, 14)):
    s.set(x + a_, y + b_, rgb("a9b2ba"))
x, y = tile("ember", rgb("7a2f18"), 0.05)
for j in range(16):
    for i in range(16):
        if (i * 5 + j * 3) % 11 == 0:
            s.set(x + i, y + j, rgb("ff9a3c"))
x, y = tile("lens", rgb("bfeaff"), 0.02, edge=False)
s.fill(x + 3, y + 3, 10, 10, rgb("ffffff"))
x, y = tile("clear", rgb("6f8794"), 0.0, edge=False)
for j in range(16):
    for i in range(16):
        s.set(x + i, y + j, mix(rgb("b9d4df"), rgb("4c6572"), j / 15))
for i in range(6):
    s.set(x + 2 + i, y + 8 - i, rgb("ffffff"))
x, y = tile("canvas", rgb("4d5a45"), 0.05)
s.line(x, y + 4, 16, 1, 0.7), s.line(x, y + 11, 16, 1, 0.7), s.fill(x + 6, y, 4, 16, rgb("6b7860"), 0.04)

MAIN = {"orbital": ("cloth", "folds", "orange", "visor"), "lunar": ("lunar", "lunar_folds", "blue", "visor")}
SHELLS = ("none", "eva", "assault", "cave", "lava")


def wear(name, main, shell):
    """One suit with what is worn over it, and what may hang on its back."""
    g = Rig(name)
    if main:
        cloth, folds, trim, visor = MAIN[main]
    else:
        cloth, folds, trim, visor = "sack", "sack_folds", "red", "clear"
    if shell == "cave":
        cloth, folds = "night", "night_folds"
    elif shell == "lava":
        cloth, folds, trim = "foil", "foil_folds", "red"
    elif shell == "eva":
        trim = "slat_edge"
    worn = main or shell == "emergency"
    g.bone("body", (0, 24, 0))
    if worn:
        g.box((-4.45, 11.7, -2.5), (4.45, 24.3, 2.5), cloth).box((-4.6, 12.6, -2.65), (4.6, 14, 2.65), trim)
    if main:
        g.box((-2.8, 16.2, -3.5), (2.8, 20.4, -2.4), "panel").box((-3.6, 13.2, 2.4), (3.6, 23.8, 4.8), "pack").box((-3.9, 21, -2.7), (-2.9, 23.6, 4.9), trim).box((2.9, 21, -2.7), (3.9, 23.6, 4.9), trim)
        g.box((-4.2, 18.4, -3.2), (-2.6, 19.2, -2.4), "hose").box((-4.9, 18.4, -3.2), (-4.1, 19.2, 3.2), "hose").box((2.6, 18.4, -3.2), (4.2, 19.2, -2.4), "hose").box((4.1, 18.4, -3.2), (4.9, 19.2, 3.2), "hose")
        if main == "lunar":  # it throws its heat away through fins
            for k in range(5):
                g.box((-3.2 + k * 1.5, 23.4, 2.6), (-2.7 + k * 1.5, 25.6, 4.6), "rim")
    elif shell == "emergency":
        g.box((-2, 15, -3.1), (2, 18.4, -2.4), "red").box((-0.5, 14.2, -3.2), (0.5, 24, -2.4), "rim")
    if shell == "eva":  # a chair without a seat: two arms with handles and nozzles
        g.box((-4.8, 12.4, 2.6), (4.8, 24.6, 5.2), "pack")
        for k in (-1, 1):
            a, b = sorted((6.2 * k, 7.6 * k))
            g.box((a, 14.6, -5.4), (b, 15.8, 4.6), "rim").box((min(4.6 * k, 7.6 * k), 14.4, 3.2), (max(4.6 * k, 7.6 * k), 16, 4.8), "rim").box((a - 0.1, 15.6, -5.6), (b + 0.1, 17.6, -4.2), "hose")
            g.box((a - 0.3, 22, 3), (b + 0.3, 24.4, 5), "nozzle").box((min(4.6 * k, 6.4 * k), 22.6, 3.4), (max(4.6 * k, 6.4 * k), 23.8, 4.6), "rim")
        g.box((-4.9, 11.2, -3), (4.9, 12.8, 2.9), "hose").box((-4.2, 9.6, -3.3), (-2.2, 12, -2.5), "orange").box((1.6, 9.8, -3.3), (3.9, 12, -2.5), "panel")
    elif shell == "assault":
        g.box((-4.7, 15, -3.9), (4.7, 24.2, -2.5), "plate").box((-1, 15, -4.2), (1, 24, -3.8), "red").box((-4.75, 11.9, -2.9), (4.75, 14.6, 2.9), "plate").box((-4.2, 14.4, 4.7), (4.2, 23, 5.3), "plate")
    elif shell == "cave":
        g.box((-4.6, 19.6, -2.75), (4.6, 20.4, 2.75), "blue")
    elif shell == "lava":
        g.box((-4.9, 8.6, -3), (4.9, 13.4, 3), "foil").box((-4.95, 8.4, -3.05), (4.95, 9.3, 3.05), "ember")
    for side, k in (("right", 1), ("left", -1)):  # a bottle of each size, of which one is shown
        for size, r, top in (("small", 1.1, 19), ("medium", 1.3, 21), ("large", 1.6, 23)):
            g.bone(f"{size}_{side}", (1.8 * k, 14, 6.3), "body")
            if main:
                g.box((1.8 * k - r, 14, 6.3 - r), (1.8 * k + r, top, 6.3 + r), "bottle_" + size).box((1.8 * k - 0.6, top, 5.7), (1.8 * k + 0.6, top + 1.2, 6.9), "rim")
    z = 2.5 if worn else 2.1
    g.bone("reentry", (0, 12, 0), "body").box((-4.2, 9.2, z + 0.2), (4.2, 13.4, z + 4.4), "canvas").box((-4.4, 8.8, z), (4.4, 9.6, z + 4.6), "ember").box((-3.2, 13.2, z + 0.8), (3.2, 14.2, z + 3.6), "canvas").box((-4.35, 10.8, z + 1.2), (4.35, 11.6, z + 4.55), "orange")
    g.box((-3.9, 13, -z - 0.25), (-2.9, 24.5, -z + 0.1), "canvas").box((2.9, 13, -z - 0.25), (3.9, 24.5, -z + 0.1), "canvas").box((-3.9, 24.1, -z - 0.2), (-2.9, 24.6, z + 0.3), "canvas").box((2.9, 24.1, -z - 0.2), (3.9, 24.6, z + 0.3), "canvas")
    g.box((3.9, 15.6, -z - 0.5), (4.5, 17, -z - 0.1), "red")
    g.bone("head", (0, 24, 0))
    if main:
        g.box((-5, 23.5, -4.9), (5, 25.2, 4.9), "rim").box((-4.9, 31.7, -4.6), (4.9, 33.1, 4.9), cloth).box((-4.9, 25.2, 4.1), (4.9, 31.7, 5), cloth).box((-5, 25.2, -2.4), (-4.1, 31.7, 4.1), cloth).box((4.1, 25.2, -2.4), (5, 31.7, 4.1), cloth)
        g.box((-5.7, 27.4, -1.2), (-5, 30.2, 1.6), trim).box((5, 27.4, -1.2), (5.7, 30.2, 1.6), trim).box((-1, 33.1, -3), (1, 33.8, 4), trim)
        if shell == "assault":
            g.box((-5.3, 30.6, -5), (5.3, 33.5, 5.2), "plate").box((-0.8, 33.4, -4.4), (0.8, 35.2, 4.6), "red").box((-5.5, 25, -3), (-4.9, 27.6, 4.6), "plate").box((4.9, 25, -3), (5.5, 27.6, 4.6), "plate")
        elif shell == "cave":
            for k in (-1, 1):
                g.box((min(4.6 * k, 7 * k), 30.6, -4), (max(4.6 * k, 7 * k), 33, 0.4), "rim")
        elif shell == "lava":
            g.box((-5.4, 31.2, -6.4), (5.4, 33.7, 5.4), "foil").box((-5.5, 23.2, -1.6), (-4.9, 31.4, 5.3), "foil").box((4.9, 23.2, -1.6), (5.5, 31.4, 5.3), "foil")
    elif shell == "emergency":
        g.box((-5.2, 23.6, -5), (5.2, 24.9, 5), "red").box((-5.1, 24.9, -2.2), (5.1, 33.6, 5.1), cloth).box((-5.1, 32.4, -5), (5.1, 33.6, -2.2), cloth)
    if shell == "cave":
        g.bone("glow_lamps", (0, 31, 0), "head").box((-6.8, 30.9, -4.3), (-4.9, 32.7, -3.9), "lens").box((4.9, 30.9, -4.3), (6.8, 32.7, -3.9), "lens")
    g.bone("visor", (0, 28.8, 0.2), "head")
    if worn:
        g.box((-4.75, 25.1, -5.3), (4.75, 31.8, -4.5), visor).box((-5.25, 25.1, -5.1), (-4.65, 31.8, -2.2), visor).box((4.65, 25.1, -5.1), (5.25, 31.8, -2.2), visor)
        if main:
            g.box((-4.9, 31.6, -5.4), (4.9, 32.4, -4.4), "rim")
    for side, k in (("right", 1), ("left", -1)):
        def m(a, b):
            return ((min(a[0] * k, b[0] * k), a[1], a[2]), (max(a[0] * k, b[0] * k), b[1], b[2]))
        g.bone(side + "_arm", (5 * k, 22, 0))
        if worn:
            glove = "glove" if main else cloth
            g.box(*m((3.75, 13.5, -2.4), (8.4, 24.4, 2.4)), cloth).box(*m((3.65, 17, -2.55), (8.55, 19, 2.55)), folds).box(*m((3.6, 21.4, -2.6), (8.6, 22.6, 2.6)), trim).box(*m((3.6, 11.5, -2.55), (8.55, 14.4, 2.55)), glove)
        if shell == "assault":
            g.box(*m((3.4, 21.6, -3), (9.4, 25.2, 3)), "plate").box(*m((8, 14.6, -2.8), (9, 19.6, 2.8)), "plate")
        elif shell == "lava":
            g.box(*m((3.5, 11.2, -2.75), (8.75, 15.6, 2.75)), "foil")
        g.bone(side + "_leg", (1.9 * k, 12, 0))
        if worn:
            g.box(*m((-0.15, 3, -2.4), (4.35, 12.2, 2.4)), cloth).box(*m((-0.2, 5.6, -2.55), (4.5, 8, 2.55)), folds).box(*m((-0.25, -0.15, -3), (4.6, 4, 2.6)), "boot" if main else cloth)
        if main:
            g.box(*m((0.4, 8.6, -3), (3.8, 10.6, -2.3)), trim)
        if main == "lunar" and shell != "lava":  # thick soles against the cold ground
            g.box(*m((-0.35, -0.15, -3.5), (4.8, 1.2, 3)), "rim")
        if shell == "assault":
            g.box(*m((0, 5.4, -3.4), (4.4, 8.6, -2.4)), "plate")
        elif shell == "lava":
            g.box(*m((-0.35, -0.15, -3.5), (4.9, 5.4, 3)), "foil").box(*m((-0.4, -0.2, -3.6), (5, 0.9, 3.1)), "ember")
    g.save()


for main in MAIN:
    for shell in SHELLS:
        wear(f"suit/{main}_{shell}", main, shell)
wear("suit/emergency", None, "emergency")
wear("suit/bare", None, None)  # nothing but what hangs on the back

g = Rig("carrier")
g.bone("stage").ring(4, 32, 4, 4, "tube").ring(1, 4, 3.4, 2.4, "nozzle", bottom="nozzle").ring(32, 38, 4, 2.6, "orange").ring(38, 42, 2.6, 0.5, "orange", top="orange")
for k in range(4):
    a, b = ((4, 3, -0.4), (9, 10, 0.4)) if k == 0 else ((-9, 3, -0.4), (-4, 10, 0.4)) if k == 1 else ((-0.4, 3, 4), (0.4, 10, 9)) if k == 2 else ((-0.4, 3, -9), (0.4, 10, -4))
    g.box(a, b, "orange")
g.bone("glow_flame", (0, 1, 0)).ring(-14, 1, 0.4, 2.2, "flame")
g.bone("capsule").box((-3.5, 1, -3.5), (3.5, 8, 3.5), "gold").box((-3.9, 0, -3.9), (3.9, 1.4, 3.9), "rim").box((-2, 8, -2), (2, 9.6, 2), "rim").box((-0.3, 9, -0.3), (0.3, 14, 0.3), "hose").box((-10.5, 3.6, -1.8), (-3.5, 4.2, 1.8), "solar").box((3.5, 3.6, -1.8), (10.5, 4.2, 1.8), "solar")
g.bone("chute", (0, 9, 0)).ring(34, 40, 14, 11.5, "chute").ring(40, 45, 11.5, 5, "chute", top="chute")
for a, b in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
    for i in range(12):
        t = i / 12
        g.box((a * (0.4 + 11 * t) - 0.2, 9.5 + 25 * t, b * (0.4 + 7 * t) - 0.2), (a * (0.4 + 11 * t) + 0.2 + 0.7, 9.5 + 25 * (t + 1 / 12) + 0.4, b * (0.4 + 7 * t) + 0.2), "hose")
g.save()

g = Rig("airlock")
g.bone("slat").box((-4, 0, -2), (4, 16, 2), "slat")
g.save()
g = Rig("airlock_edge")
g.bone("slat").box((-4, 0, -2), (3, 16, 2), "slat").box((3, 0, -2.2), (4, 16, 2.2), "slat_edge")
g.save()
(OUT / "textures/entity").mkdir(parents=True, exist_ok=True)
s.save(OUT / "textures/entity/gear.png")

# ---- blocks and items ----------------------------------------------------------------------------------------


def ground(name, seed):
    b = Sheet(16, 16, seed)
    b.im = Image.open(OUT / f"textures/block/{name}.png").convert("RGBA").crop((0, 0, 16, 16))
    b.px = b.im.load()
    return b


def lumps(b, spots, dark, light, size=5):
    for cx, cy in spots:
        cells = {(cx, cy)}
        while len(cells) < size:
            x, y = b.r.choice(sorted(cells))
            dx, dy = b.r.choice(((1, 0), (-1, 0), (0, 1), (0, -1)))
            cells.add(((x + dx) % 16, (y + dy) % 16))
        for x, y in sorted(cells):
            up = ((x - 1) % 16, (y - 1) % 16) not in cells
            b.set(x, y, light if up and (x + y) % 3 else shade(dark, 1.15 if up else 0.85))
            if ((x + 1) % 16, (y + 1) % 16) not in cells:
                b.mul((x + 1) % 16, (y + 1) % 16, 0.75)


b = ground("moon_basalt", 1)
lumps(b, [(3, 3), (10, 2), (12, 9), (4, 11), (8, 7)], rgb("2f2b3c"), rgb("a99fc4"))
b.save(OUT / "textures/block/ilmenite_ore.png")
b = ground("moon_rock", 6)  # cracked through, with nothing behind it
for k, (cx, cy, d) in enumerate(((8, 7, 0.3), (8, 7, 1.7), (8, 7, 2.9), (8, 7, 4.1), (8, 7, 5.3))):
    x, y = cx, cy
    for i in range(10):
        b.set(round(x) % 16, round(y) % 16, rgb("2b2a2f")), b.mul(round(x + 1) % 16, round(y + 1) % 16, 1.18)
        d += b.r.uniform(-0.55, 0.55)
        x, y = x + math.cos(d), y + math.sin(d)
b.save(OUT / "textures/block/crumbling_rock.png")
b = ground("moon_rock", 2)
lumps(b, [(2, 4), (9, 3), (13, 12), (6, 10)], rgb("3f8f74"), rgb("a8f0c8"), 4)
lumps(b, [(12, 6), (3, 13)], rgb("b0578c"), rgb("f0b4dc"), 3)
b.save(OUT / "textures/block/rare_earth_ore.png")
b = ground("moon_rock", 3)
for j in range(16):
    for i in range(16):
        b.mul(i, j, 0.62)
lumps(b, [(3, 2), (10, 4), (5, 9), (12, 11), (1, 13)], rgb("6fb4d8"), rgb("e2f7ff"), 8)
b.save(OUT / "textures/block/lunar_ice_ore.png")
b = ground("moon_dust", 4)
for _ in range(22):
    b.set(b.r.randrange(16), b.r.randrange(16), b.r.choice((rgb("e6cf8a"), rgb("fff0b8"), rgb("b49a5c"))))
b.save(OUT / "textures/block/helium3_regolith.png")
b = Sheet(16, 16, 5)
b.fill(0, 0, 16, 16, rgb("b4bcc3"), 0.025), b.line(0, 0, 16, 1, 1.12), b.line(0, 0, 1, 16, 1.08), b.line(0, 15, 16, 1, 0.75), b.line(15, 0, 1, 16, 0.82)
b.fill(3, 3, 10, 10, rgb("7d8790"), 0.03), b.line(3, 3, 10, 1, 0.72), b.line(3, 12, 10, 1, 1.2)
for a, c in ((1, 1), (12, 1), (1, 12), (12, 12)):
    b.fill(a, c, 3, 3, ORANGE, 0.04)
b.save(OUT / "textures/block/airlock_frame.png")
b.fill(4, 4, 8, 5, rgb("0f2c38")), b.fill(5, 6, 6, 1, rgb("8fe6ff")), b.fill(4, 10, 2, 2, rgb("6fe08a")), b.fill(7, 10, 2, 2, rgb("e7b43a")), b.fill(10, 10, 2, 2, rgb("e4503c"))
b.save(OUT / "textures/block/airlock_controller.png")


def icon(name, seed, *parts):
    b = Sheet(16, 16, seed)
    for p in parts:
        p(b)
    for y in range(16):  # an outline around everything
        for x in range(16):
            if not b.px[x, y][3] and any(0 <= x + i < 16 and 0 <= y + j < 16 and b.px[x + i, y + j][3] and b.px[x + i, y + j][:3] != (30, 32, 36) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                b.set(x, y, (30, 32, 36, 255))
    b.save(OUT / f"textures/item/{name}.png")


def f(x, y, w, h, c, grain=0.03):
    def draw(b):
        b.fill(x, y, w, h, c if isinstance(c, tuple) else rgb(c), grain)
        b.line(x, y, w, 1, 1.15), b.line(x, y + h - 1, w, 1, 0.75), b.line(x + w - 1, y, 1, h, 0.85)
    return draw


icon("orbital_suit", 1, f(4, 6, 8, 8, WHITE), f(2, 6, 2, 6, WHITE), f(12, 6, 2, 6, WHITE), f(4, 1, 8, 6, GREY), f(5, 2, 6, 4, GOLD, 0), f(5, 2, 2, 1, "fff6d8", 0), f(6, 8, 4, 2, "0f2c38", 0), f(4, 11, 8, 1, ORANGE), f(2, 11, 2, 1, DARK), f(12, 11, 2, 1, DARK))
icon("small_rocket_tube", 2, f(6, 1, 4, 13, WHITE), f(6, 4, 4, 2, ORANGE), f(5, 13, 6, 1, DARK))
icon("station_kit", 21, f(4, 4, 8, 8, "c9ced3"), f(4, 7, 8, 1, "d9622b", 0), f(1, 5, 3, 6, "2d6fa8"), f(12, 5, 3, 6, "2d6fa8"), f(6, 5, 4, 1, "5fb7d8", 0), f(7, 2, 2, 2, "9aa3ab"), f(6, 9, 4, 2, "5a646e"))
icon("satellite_carrier", 3, f(6, 5, 4, 8, WHITE), f(7, 1, 2, 2, ORANGE), f(6, 3, 4, 2, ORANGE), f(3, 10, 3, 4, ORANGE), f(10, 10, 3, 4, ORANGE), f(6, 7, 4, 1, "5fb7d8", 0), f(7, 13, 2, 2, "ffb14a", 0))
icon("rescue_beacon", 4, f(4, 7, 8, 7, ORANGE), f(5, 9, 6, 2, WHITE), f(7, 3, 2, 4, GREY), f(6, 1, 4, 2, "ff5a42", 0), f(2, 13, 12, 2, DARK))
icon("sensor", 5, f(3, 9, 10, 5, "1f6b4a"), f(4, 10, 8, 1, "d8b45a", 0), f(6, 4, 4, 5, GREY), f(6, 2, 4, 3, "c08bea", 0), f(7, 2, 1, 1, "ffffff", 0), f(4, 14, 1, 1, "d8b45a", 0), f(11, 14, 1, 1, "d8b45a", 0))
icon("lunar_ice", 6, f(4, 5, 8, 7, "a8dcf0", 0.06), f(6, 3, 5, 3, "cdeffa", 0.05), f(5, 6, 2, 3, "ffffff", 0), f(9, 9, 2, 2, "6fb4d8", 0))
icon("heat_tile", 9, f(3, 3, 10, 10, "2a2625", 0.06), f(4, 4, 8, 8, "3b3330", 0.08), f(3, 12, 10, 2, "e9e2d6", 0.04), f(5, 5, 2, 2, "5a4a44", 0), f(9, 8, 2, 2, "5a4a44", 0))
icon("thermal_cloth", 10, f(2, 5, 12, 8, "c9ced6", 0.05), f(2, 8, 12, 1, "9aa3ab", 0), f(5, 5, 1, 8, "9aa3ab", 0), f(10, 5, 1, 8, "9aa3ab", 0), f(3, 3, 11, 2, "e4e7e9", 0.04))
icon("lead_lining", 11, f(3, 4, 10, 9, "4f5563", 0.06), f(5, 6, 6, 5, "626a7a", 0.05), f(3, 4, 10, 1, "7d869a", 0), f(4, 13, 10, 1, WHITE))
icon("rare_earth", 7, f(3, 8, 5, 4, "6fc49c", 0.12), f(8, 5, 4, 4, "c86fa4", 0.12), f(9, 10, 4, 3, "8a7fd0", 0.12), f(5, 4, 3, 3, "d8d49a", 0.12))
icon("helium3_dust", 8, f(3, 10, 10, 4, "c9b272", 0.14), f(5, 8, 6, 2, "e6cf8a", 0.14), f(7, 6, 3, 2, "fff0b8", 0.1), f(4, 4, 1, 1, "fff0b8", 0), f(11, 3, 1, 1, "fff0b8", 0))
assert len(T) <= 64
print(len(T), "tiles")
