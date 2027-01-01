#!/usr/bin/env python3
"""Draws the Lunar Mech-Crab King: a mining machine of the old base that has grown into something else. Run from anywhere.

It looks along -z; its legs lie flat to both sides in the file and are bent by the game, which sets every foot on the ground (see
CrabKingLooks). All of it is 16 pixels to a block, and each side of each box is drawn for itself (see skin.py).
"""
import math
import pathlib

from pixels import Sheet, mix, rgb, shade
from skin import Skin, plates

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
YELLOW, BLACK = rgb("c99a2e"), rgb("191a1d")
HIP = 66  # height of the hips; thigh and lower leg below must be the numbers in CrabKingLooks
THIGH, LOWER = 44, 92


# ---- how things look --------------------------------------------------------------------------------------------
def shell(f, side):
    """Yellow plates of its back."""
    f.area(0, 0, f.w, f.h, "paint"), plates(f, worn=0.55)
    if side not in ("up", "down"):
        f.area(0, f.h - 2, f.w, 1, add=-1)


def belt(f, side):
    """The lowest shell: a band of warning stripes under the plates."""
    f.area(0, 0, f.w, f.h, "paint")
    if side in ("up", "down"):
        return plates(f, worn=0.3)
    plates(f, hy=max(1, f.h), worn=0.5), f.hazard(0, f.h - 6, f.w, 5), f.area(0, f.h - 1, f.w, 1, "dark", 1)


def hull(f, side):
    f.area(0, 0, f.w, f.h, "dark"), plates(f, rivets=False, worn=0.25)


def steel(f, side):
    plates(f, worn=0.35)


def cabin(f, side):
    """The old driver's cabin: a dark window, a row of slots, its number at the back."""
    plates(f, worn=0.4)
    if side == "north":
        f.sunk(5, 3, f.w - 10, 5, "black", 1)
        for i in range(8, f.w - 8, 9):
            f.area(i, 5, 2, 1, "glow", 2), f.put(i, 4, "glow", 3)
        f.area(6, 4, 3, 1, "ore", 2), f.put(6, 5, "ore", 1)
    elif side in ("east", "west"):
        for j in range(3, f.h - 2, 3):
            f.area(6, j, f.w - 12, 1, "dark", 0), f.area(6, j + 1, f.w - 12, 1, step=4)
    elif side == "south":
        f.area(f.w // 2 - 9, 2, 18, 8, "paint", 3)
        f.text(f.w // 2 - 7, 3, ("### ###", "# #   #", "# #  # ", "# #  # ", "###  # "), "black", 1), f.area(f.w // 2 + 2, 4, 5, 1, "black", 1), f.area(f.w // 2 + 2, 6, 4, 1, "black", 1)


cabin.turns = True


def mouth(f, side):
    f.area(0, 0, f.w, f.h, "dark", 1)
    for i in range(1, f.w - 1, 4):
        f.area(i, 1, 2, f.h - 2, "metal", 3), f.area(i + 1, 1, 1, f.h - 2, "metal", 1), f.area(i + 2, 2, 2, f.h - 4, "glow", 0)


def skirt(f, side):
    f.area(0, 0, f.w, f.h, "rust"), plates(f, rivets=False, worn=0)
    f.area(0, 0, f.w, 3, "metal", 2), f.area(0, 2, f.w, 1, step=0)
    for i, n in enumerate((3, 1, 4, 2, 5, 2, 1, 3, 2, 4) * 8):  # a worn lower edge
        if i * 3 < f.w and side not in ("up", "down"):
            f.area(i * 3, f.h - n, 3, n, step=0 if n > 2 else 1)


def stripes(f, side):
    f.hazard(0, 0, f.w, f.h, 4)


def joint(f, side):
    """A hub with a bolt in its middle."""
    f.area(0, 0, f.w, f.h, "dark"), f.rim(0, 0, f.w, f.h)
    a, b = f.w // 2, f.h // 2
    if min(f.w, f.h) >= 10:
        f.area(a - 4, b - 4, 8, 8, "metal", 2), f.rim(a - 4, b - 4, 8, 8), f.sunk(a - 2, b - 2, 4, 4, "dark", 1), f.area(a - 1, b - 1, 2, 2, "metal", 4)


def thigh(f, side):
    f.area(0, 0, f.w, f.h, "paint")
    plates(f, wx=44, hy=16, rivets=False, worn=0.5)
    if f.w > 30:
        f.rivet(3, 3), f.rivet(f.w - 6, 3), f.sunk(12, f.h // 2 - 2, f.w - 24, 3, "dark", 1)


def rod(f, side):
    f.area(0, 0, f.w, f.h, "drill", 3), f.area(0, 0, f.w, 1, step=4), f.area(0, f.h - 1, f.w, 1, step=1)
    for i in range(0, f.w, 10):
        f.area(i, 0, 3, f.h, "dark", 2), f.area(i, 0, 3, 1, step=3)


def shin(f, side):
    plates(f, wx=21, hy=16, rivets=False, worn=0.3)
    f.area(0, f.h // 2, f.w, 1, add=-1)


def foot(f, side):
    f.area(0, 0, f.w, f.h, "rust"), plates(f, wx=16, rivets=False, worn=0)
    for i in range(6, f.w - 2, 8):
        f.area(i, 1, 2, f.h - 2, "metal", 1), f.area(i, 1, 1, f.h - 2, step=3)


def spiral(f, side):
    """The thread of a drill: bands that run on from one step to the next."""
    for j in range(f.h):
        for i in range(f.w):
            t = (i * (1 if side in ("north", "south", "up", "down") else 2) + j * 2) % 12
            f.put(i, j, "drill", (0, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 1)[t])


def housing(f, side):
    f.area(0, 0, f.w, f.h, "paint"), plates(f, worn=0.3)
    if side in ("east", "west", "up", "down"):
        f.hazard(0, 0, 6, f.h) if side in ("east", "west") else f.hazard(0, 0, f.w, 6)


def lens(f, side):
    a = min(f.w, f.h)
    for j in range(f.h):
        for i in range(f.w):
            d = min(i, j, f.w - 1 - i, f.h - 1 - j)
            f.put(i, j, "lamp", min(4, d + (1 if a > 4 else 2)))
    f.put(1, 1, "lamp", 4)


def core(f, side):
    f.area(0, 0, f.w, f.h, "glow", 1)
    for j in range(0, f.h, 5):
        f.area(0, j, f.w, 1, "dark", 1)
    for i in range(1, f.w - 1, 5):
        f.area(i, 0, 3, f.h, "glow", 3), f.area(i + 1, 0, 1, f.h, "glow", 4)
        for j in range(0, f.h, 5):
            f.area(i, j, 3, 1, "glow", 0)


def belly(f, side):
    f.area(0, 0, f.w, f.h, "dark"), f.rim(0, 0, f.w, f.h)
    if min(f.w, f.h) > 8:
        for j in range(4, f.h - 4, 4):
            f.area(3, j, f.w - 6, 2, step=0), f.area(3, j + 2, f.w - 6, 1, step=3)


def inside(f, side):
    f.area(0, 0, f.w, f.h, "black", 1)
    if min(f.w, f.h) > 8:
        for j, m in enumerate(("glow", "metal", "ore", "paint", "metal", "glow") * 2):
            f.area(2, 2 + j * 4, f.w - 4, 2, m, 1), f.area(2, 2 + j * 4, f.w - 4, 1, m, 2)


def rock(f, side):
    f.area(0, 0, f.w, f.h, "stone"), f.streaks(0, 0, f.w, f.h, 0.16), f.rim(0, 0, f.w, f.h)
    for _ in range(max(1, f.w * f.h // 70)):
        x, y = f.r.randrange(1, max(2, f.w - 3)), f.r.randrange(1, max(2, f.h - 3))
        f.area(x, y, 2, 2, "ore", 2), f.put(x, y, "ore", 4), f.put(x + 1, y + 1, "ore", 1)


def pipe(f, side):
    f.area(0, 0, f.w, f.h, "metal"), f.area(0, 0, 1, f.h, step=3), f.area(1, 0, 1, f.h, step=4), f.area(f.w - 2, 0, 1, f.h, step=1), f.area(f.w - 1, 0, 1, f.h, step=0)
    if f.h > 12:
        f.area(0, 0, f.w, 5, "black", 1), f.area(0, 5, f.w, 2, "rust", 2)
        for j in range(12, f.h, 9):
            f.area(0, j, f.w, 2, "dark", 2), f.area(0, j, f.w, 1, step=3)
    if side == "up":
        f.area(0, 0, f.w, f.h, "metal", 3), f.area(1, 1, f.w - 2, f.h - 2, "black", 0)


def side(k, a, b):
    return (min(a[0] * k, b[0] * k), a[1], a[2]), (max(a[0] * k, b[0] * k), b[1], b[2])


# ---- its body ---------------------------------------------------------------------------------------------------
g = Skin(512)
g.bone("root", (0, 0, 0))
g.bone("body", (0, HIP, 0), "root")
g.box((-28, 52, -28), (28, 58, 30), hull)
# three shells, each a cross of two boxes, so that from above it is round like a crab and not a crate
g.box((-38, 58, -28), (38, 70, 30), belt).box((-30, 58, -36), (30, 69, 38), belt)
g.box((-34, 70, -24), (34, 82, 26), shell).box((-26, 69, -31), (26, 81, 33), shell)
g.box((-27, 82, -17), (27, 91, 21), shell).box((-19, 81, -24), (19, 90, 27), shell)
g.box((-16, 90, -14), (16, 102, 10), cabin).box((-13, 102, -11), (13, 104, 7), hull).box((-5, 104, -7), (5, 107, 3), steel)
g.box((-10, 84, -28), (10, 91, -24), mouth).box((-20, 60, -39), (20, 67, -36), mouth)
g.box((-26, 88, 18), (-20, 120, 24), pipe).box((-18, 88, 20), (-13, 110, 25), pipe)  # chimneys
g.box((2, 89, 11), (22, 97, 27), hull, {"up": "black"}).box((4, 97, 13), (13, 102, 21), rock).box((11, 97, 18), (20, 100, 25), rock).box((14, 97, 12), (20, 103, 17), rock)  # the last load, never brought home
for k in (-1, 1):  # what juts out of the edge of its shell
    for z, n in ((-20, 7), (-2, 8), (16, 7)):
        g.box(*side(k, (34, 72, z), (34 + n, 79, z + 9)), shell)
for k, n in ((1, "right"), (-1, "left")):
    g.bone(f"jaw_{n}", (14 * k, 62, -36), "body").box(*side(k, (11, 56, -50), (17, 62, -36)), steel).box(*side(k, (8, 57, -54), (14, 61, -48)), spiral)
for i, (nx, px) in enumerate(((-13, 0), (0, -2), (13, 0))):  # three lamps on stalks
    n = ("left", "middle", "right")[i]
    high = 114 if i == 1 else 106
    g.bone(f"stalk_{n}", (nx, 94, -20 + px), "body").box((nx - 2, 86, -22 + px), (nx + 2, high, -18 + px), pipe)
    g.bone(f"eye_{n}", (nx, high, -20 + px), f"stalk_{n}").box((nx - 6, high - 4, -26 + px), (nx + 6, high + 7, -15 + px), hull).box((nx - 7, high + 7, -30 + px), (nx + 7, high + 9, -15 + px), stripes)
    g.bone(f"glow_eye_{n}", (nx, high + 1.5, -26 + px), f"eye_{n}").box((nx - 4, high - 2, -27 + px), (nx + 4, high + 5, -26 + px), lens)
for i, (a, b) in enumerate((((-32, 40, -40), (32, 58, -36)), ((-42, 42, -27), (-38, 60, 29)), ((38, 42, -27), (42, 60, 29)))):  # skirt
    n = ("front", "left", "right")[i]
    g.bone(f"skirt_{n}", ((a[0] + b[0]) / 2, 60, (a[2] + b[2]) / 2), "body").box(a, b, skirt)
g.bone("glow_core", (0, 50, 0), "body").box((-13, 44, -13), (13, 54, 13), core)
g.box((-20, 50, -20), (20, 53, 20), inside)
for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):  # the hatch in its belly
    g.bone(f"hatch_{i + 1}", (22 * sx, 44, 11 * sz), "body").box((0, 41, 0), (22 * sx, 44, 22 * sz), belly)
    g.bone(f"glow_lamp_{i + 1}", (15 * sx, 41, 15 * sz), f"hatch_{i + 1}").box((15 * sx - 3, 40, 15 * sz - 3), (15 * sx + 3, 41, 15 * sz + 3), lens)
for n, k in (("right", 1), ("left", -1)):
    g.bone(f"arm_{n}", (26 * k, 70, -34), "body").box(*side(k, (20, 64, -52), (32, 76, -32)), joint).box(*side(k, (22, 66, -58), (30, 74, -50)), "rubber")
    g.bone(f"fore_{n}", (26 * k, 70, -56), f"arm_{n}").box(*side(k, (16, 60, -78), (36, 80, -56)), housing).box(*side(k, (13, 65, -74), (39, 75, -62)), hull).box(*side(k, (21, 80, -74), (31, 83, -60)), steel)
    g.bone(f"drill_{n}", (26 * k, 70, -78), f"fore_{n}")
    for r, z0, z1 in ((9, -85, -78), (11, -88, -85), (7, -94, -88), (8, -97, -94), (5, -103, -97), (3, -110, -103), (1, -116, -110)):
        g.box((26 * k - r, 70 - r, z0), (26 * k + r, 70 + r, z1), spiral)
    for i, z in enumerate((-22, 2, 26)):
        q = f"{n}_{i + 1}"
        g.bone(f"hip_{q}", (32 * k, HIP, z), "body").box(*side(k, (28, HIP - 8, z - 8), (43, HIP + 8, z + 8)), joint)
        g.bone(f"thigh_{q}", (36 * k, HIP, z), f"hip_{q}").box(*side(k, (35, HIP - 6, z - 6), (36 + THIGH, HIP + 6, z + 6)), thigh).box(*side(k, (46, HIP + 6, z - 2), (74, HIP + 9, z + 2)), rod)
        p = 36 + THIGH
        g.bone(f"shin_{q}", (p * k, HIP, z), f"thigh_{q}").box(*side(k, (p - 7, HIP - 8, z - 8), (p + 8, HIP + 8, z + 8)), joint).box(*side(k, (p + 8, HIP - 5, z - 5), (p + 42, HIP + 5, z + 5)), shin).box(*side(k, (p + 12, HIP + 5, z - 6), (p + 34, HIP + 8, z + 6)), stripes)
        g.bone(f"ankle_{q}", ((p + 42) * k, HIP, z), f"shin_{q}").box(*side(k, (p + 39, HIP - 6, z - 6), (p + 46, HIP + 6, z + 6)), joint).box(*side(k, (p + 46, HIP - 4, z - 4), (p + 73, HIP + 4, z + 4)), foot)
        g.bone(f"tip_{q}", ((p + 74) * k, HIP, z), f"ankle_{q}").box(*side(k, (p + 73, HIP - 5, z - 5), (p + 80, HIP + 5, z + 5)), steel).box(*side(k, (p + 80, HIP - 3, z - 3), (p + 87, HIP + 3, z + 3)), spiral).box(*side(k, (p + 87, HIP - 2, z - 2), (p + LOWER, HIP + 2, z + 2)), spiral)
used = g.save(OUT / "rigs/creature/lunar_mech_crab_king.json", OUT / "textures/entity/crab_king.png", "stellar_industries:textures/entity/crab_king.png")
print(len(g.bones), "bones,", round(used * 100), "% of the sheet")

d = Skin(64)  # a drill that comes flying
d.bone("drill")
for r, z0, z1 in ((4, 0, 6), (3, -5, 0), (2, -10, -5), (1, -14, -10)):
    d.box((-r, 4 - r, z0), (r, 4 + r, z1), spiral)
d.bone("glow_flame").box((-2, 2, 6), (2, 6, 13), lens).box((-1, 3, 13), (1, 5, 18), core)
d.save(OUT / "rigs/creature/drill_bolt.json", OUT / "textures/entity/drill_bolt.png", "stellar_industries:textures/entity/drill_bolt.png")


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
