#!/usr/bin/env python3
"""Draws the 16 by 16 pictures of materials, parts, ores, metal blocks, lines and liquids. Run from anywhere: tools/art/items.py"""
import json
import math
import pathlib

from PIL import Image

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries/textures"
METAL = {"aluminum": rgb("d3dbe1"), "tin": rgb("c6cbb8"), "lead": rgb("6f7390"), "steel": rgb("8a949e"), "titanium": rgb("a9a4b8")}
RAW = {"aluminum": rgb("c98a6e"), "tin": rgb("a99a7c"), "lead": rgb("7a7f9d")}
OUTLINE = 0.42


def sheet(seed):
    return Sheet(16, 16, seed)


def save(s, kind, name):
    s.save(OUT / kind / (name + ".png"))


def shape(s, rows, c, x0=0, y0=0, key="#"):
    """rows of text; '#' is body, '+' light, '-' dark, 'o' outline."""
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != " ":
                k = {"#": 1, "+": 1.2, "*": 1.42, "-": 0.78, "=": 0.62, "o": OUTLINE}.get(ch)
                if k:
                    s.set(x0 + x, y0 + y, shade(c, k))


INGOT = ["", "", "", "", "          ooo", "       ooo+*#o", "    ooo++*+##-o", "  oo++*+++#--=o", " o+*++++##--==o", " o#++###--==oo", " o-###--==oo", " o=----=oo", "  o==ooo", "   oo"]
NUGGET = ["", "", "", "", "", "      ooo", "     o*+#o", "    o*+##-o", "    o+##--o", "    o##--=o", "     o--=o", "      ooo"]
PLATE = ["", "        oo", "      oo*+oo", "    oo+*+++#oo", "  oo+*+++++++#oo", " o*++++++++++##-o", " o=+++++++++##--o", " o==+++++++##--=o", "  oo=+++++##--=oo", "    oo=+##--=oo", "      oo=-=oo", "        ooo"]
LUMP = ["", "", "      oooo", "    oo+*+#oo", "   o+*++##-#o", "  o+++o##--#-o", "  o+#o-+*#--=o", " o##-#+++#-o=o", " o#--o+##-oo=o", " o-=o###--=-=o", "  oo--o--==oo", "    oo=o=oo", "      ooo"]
DUST = ["", "", "", "", "       o", "      o+o", "     o*+#o", "    o+*+##o", "   o++#+*#-o", "  o+#++#+#--o", " o+*+#+*##-#-o", " o#+#-###-#--=o", "  oo--=--=--oo", "    ooooooo"]
for n, (m, c) in enumerate(METAL.items()):
    for form, rows in (("ingot", INGOT), ("nugget", NUGGET), ("plate", PLATE)):
        s = sheet(n)
        shape(s, rows, c)
        if form == "plate":
            for x, y in ((4, 5), (11, 5), (8, 3), (8, 8)):
                s.set(x, y, shade(c, 0.7))
        save(s, "item", f"{m}_{form}")
for m, c in RAW.items():
    s = sheet(3)
    shape(s, LUMP, c)
    for x, y in ((5, 4), (8, 6), (4, 9), (9, 9)):
        s.set(x, y, shade(METAL[m], 1.05))
    save(s, "item", "raw_" + m)
for m, c in {**{k: mix(RAW[k], METAL[k], 0.45) for k in RAW}, "iron": rgb("c9a78f"), "copper": rgb("d2805a"), "gold": rgb("e8c04a")}.items():
    s = sheet(4)
    shape(s, DUST, c)
    save(s, "item", m + "_dust")

s = sheet(5)
shape(s, DUST, rgb("ece6d8"))
save(s, "item", "silica")
s = sheet(6)
shape(s, LUMP, rgb("4b4650"))
for x, y in ((6, 4), (7, 7), (4, 8), (10, 6), (8, 10)):
    s.set(x, y, rgb("a99fc4"))
save(s, "item", "ilmenite")


def disc(s, cx, cy, r, c, light=1.25, dark=0.7):
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= r:
                s.set(x, y, shade(c, OUTLINE if d > r - 1 else dark + (light - dark) * max(0, min(1, 0.5 - (x - cx + y - cy) / (3 * r)))))


s = sheet(7)  # wafer: rainbow on silicon
disc(s, 7.5, 7.5, 7, rgb("6d7fa6"))
for y in range(2, 14):
    for x in range(2, 14):
        if math.hypot(x - 7.5, y - 7.5) < 5.8:
            if x % 3 == 1 or y % 3 == 1:
                s.mul(x, y, 0.8)
            elif (x + y) % 9 < 3:
                s.set(x, y, mix(s.px[x, y], rgb("d58fd8"), 0.45))
            elif (x + y) % 9 < 5:
                s.set(x, y, mix(s.px[x, y], rgb("7ff0d0"), 0.4))
save(s, "item", "silicon_wafer")

s = sheet(8)  # chip
s.fill(3, 3, 10, 10, rgb("2c3137"))
s.line(3, 3, 10, 1, 1.5), s.line(3, 3, 1, 10, 1.3), s.line(3, 12, 10, 1, 0.6)
for i in range(4, 12, 2):
    for x, y in ((i, 1), (i, 14), (1, i), (14, i)):
        s.set(x, y, rgb("d8b45a"))
    for x, y in ((i, 2), (i, 13), (2, i), (13, i)):
        s.set(x, y, rgb("9d7f38"))
s.fill(5, 5, 6, 6, rgb("1f6b4a")), s.fill(6, 6, 4, 4, rgb("6fe08a")), s.fill(7, 7, 2, 2, rgb("d8ffe2"))
save(s, "item", "basic_chip")

s = sheet(9)  # solar cell
s.fill(1, 2, 14, 12, rgb("9fb0c6")), s.fill(2, 3, 12, 10, rgb("1a3163"))
for y in range(3, 13):
    for x in range(2, 14):
        if x in (5, 10) or y == 8:
            s.set(x, y, rgb("9fb0c6"))
        elif (x - y) % 7 < 2:
            s.mul(x, y, 1.6)
s.line(1, 13, 14, 1, 0.6)
save(s, "item", "solar_cell")

s = sheet(10)  # motor
for x in range(3, 12):
    for y in range(3, 13):
        s.set(x, y, shade(rgb("5e6871"), (0.5, 0.95, 1.25, 1.35, 1.15, 1, 0.85, 0.72, 0.6, 0.42)[y - 3]))
for x in (5, 7, 9):
    s.line(x, 3, 1, 10, 0.72)
s.fill(4, 4, 7, 1, rgb("d9622b")), s.fill(12, 6, 3, 1, rgb("e8edf0")), s.fill(12, 7, 3, 2, rgb("aeb5bb")), s.fill(12, 9, 3, 1, rgb("6a7178"))
s.fill(1, 5, 2, 2, rgb("c9734a")), s.fill(1, 9, 2, 2, rgb("c9734a")), s.line(3, 3, 1, 10, 0.6), s.line(11, 3, 1, 10, 0.6)
save(s, "item", "motor")

s = sheet(11)  # battery
for x in range(4, 12):
    s.fill(x, 3, 1, 12, shade(rgb("c6cbb8"), (0.55, 1.0, 1.25, 1.15, 1, 0.88, 0.74, 0.5)[x - 4]))
s.fill(6, 1, 4, 2, rgb("c9a24b")), s.line(6, 1, 4, 1, 1.2)
for x in range(4, 12):
    s.fill(x, 5, 1, 7, shade(rgb("2f7fb0"), (0.55, 1.0, 1.25, 1.15, 1, 0.88, 0.74, 0.5)[x - 4]))
for x, y in ((8, 6), (7, 7), (7, 8), (8, 8), (9, 8), (8, 9), (7, 10)):
    s.set(x, y, rgb("ffe48a"))
s.line(4, 14, 8, 1, 0.6)
save(s, "item", "battery")

s = sheet(12)  # valve
for y in range(8, 13):
    s.fill(1, y, 14, 1, shade(rgb("8a949e"), (1.25, 1.1, 0.95, 0.75, 0.5)[y - 8]))
s.fill(1, 7, 2, 7, rgb("6b747d")), s.fill(13, 7, 2, 7, rgb("6b747d")), s.fill(6, 6, 4, 7, rgb("747d86")), s.line(6, 6, 1, 7, 1.3)
s.fill(7, 3, 2, 3, rgb("aeb5bb")), s.fill(3, 1, 10, 2, rgb("d9622b")), s.line(3, 1, 10, 1, 1.25), s.fill(7, 1, 2, 2, rgb("8d3a16"))
save(s, "item", "valve")

s = sheet(13)  # filter
for x in range(3, 13):
    s.fill(x, 2, 1, 12, shade(rgb("e6e0cf"), (0.7, 1.05, 0.85)[x % 3]))
s.fill(3, 6, 10, 4, rgb("3a3d42"), 0.15)
for y in (1, 14):
    s.fill(2, y, 12, 1, rgb("747d86"))
s.fill(2, 2, 12, 1, rgb("9aa3ab")), s.fill(2, 13, 12, 1, rgb("565e66"))
save(s, "item", "filter")

s = sheet(14)  # fabric
CLOTH = rgb("d8dde2")
for y in range(2, 14):
    for x in range(1 + (y > 9), 15 - (y < 5)):
        s.set(x, y, shade(CLOTH, 1.08 if (x + y) % 2 else 0.94))
for i in range(2, 14):
    s.mul(i, 6 + round(math.sin(i * 0.9)), 0.72), s.mul(i, 10 + round(math.sin(i * 0.8 + 2)), 0.72)
s.fill(1, 2, 13, 1, rgb("d9622b")), s.line(2, 13, 13, 1, 0.6)
save(s, "item", "sealed_fabric")

s = sheet(15)  # lens
disc(s, 7.5, 7.5, 7, rgb("747d86"))
disc(s, 7.5, 7.5, 5.4, rgb("7fc4e0"), 1.35, 0.75)
s.fill(4, 5, 3, 1, rgb("ffffff")), s.set(4, 6, rgb("ffffff")), s.set(10, 11, rgb("d6f2ff"))
save(s, "item", "pressure_glass_lens")

s = sheet(16)  # flight data: a scorched recorder
s.fill(2, 4, 12, 9, rgb("d9622b"), 0.05), s.line(2, 4, 12, 1, 1.25), s.line(2, 12, 12, 1, 0.55), s.line(13, 4, 1, 9, 0.7)
s.fill(4, 6, 8, 5, rgb("12242c"))
for i in range(8):
    s.set(4 + i, 9 - round(3 * math.sin(i * 0.42)), rgb("6fe08a"))
s.fill(6, 2, 4, 2, rgb("6b747d")), s.fill(7, 1, 2, 1, rgb("aeb5bb"))
for x, y in ((2, 11), (3, 12), (2, 12), (13, 5), (12, 4)):
    s.set(x, y, rgb("2a2422"))
s.set(3, 5, rgb("ffd9c4"))
save(s, "item", "flight_data")

# rocket parts, taken from the rocket itself
W, G, O, B, K = rgb("e2e6e9"), rgb("99a1a8"), rgb("d9622b"), rgb("5fb7d8"), rgb("2a292c")


def round_part(s, rows, tones):
    for y, (a, b, c) in rows.items():
        for x in range(a, b + 1):
            t = (x - a) / max(1, b - a)
            s.set(x, y, shade(c, 1.12 - 0.5 * t if x not in (a, b) else (0.75 if x == a else 0.45)))


s = sheet(17)
round_part(s, {1: (7, 8, O), 2: (7, 8, O), 3: (6, 9, O), 4: (6, 9, O), 5: (5, 10, O), 6: (5, 10, O), 7: (4, 11, O), 8: (4, 11, O), 9: (4, 11, G), 10: (3, 12, W), 11: (3, 12, W), 12: (3, 12, W), 13: (3, 12, G)}, None)
s.set(7, 0, rgb("aeb5bb"))
save(s, "item", "rocket_nose_t1")
s = sheet(18)
round_part(s, {y: (3, 12, O if y == 5 else K if y in (11, 12) else W) for y in range(1, 15)}, None)
s.fill(6, 7, 4, 3, B), s.set(6, 7, rgb("ffffff")), s.line(3, 14, 10, 1, 0.6)
save(s, "item", "rocket_hull_t1")
s = sheet(19)
C = rgb("9a7b5c")
round_part(s, {1: (4, 11, G), 2: (4, 11, G), 3: (5, 10, K), 4: (6, 9, C), 5: (6, 9, C), 6: (5, 10, C), 7: (5, 10, C), 8: (4, 11, C), 9: (4, 11, C), 10: (3, 12, C), 11: (3, 12, C), 12: (2, 13, C), 13: (2, 13, K)}, None)
s.fill(12, 2, 2, 5, rgb("c9734a")), s.fill(2, 2, 2, 5, rgb("c9a24b"))
save(s, "item", "rocket_engine_t1")
s = sheet(20)
for side in (0, 1):
    for y in range(2, 14):
        for i in range(max(1, (y - 1) // 2)):
            x = 6 - i if side == 0 else 9 + i
            s.set(x, y, shade(O if y < 4 or i == (y - 1) // 2 - 1 else W, (1.1 if side == 0 else 0.8)))
save(s, "item", "basic_fins")
s = sheet(21)
for i in range(11):
    for x, k in ((3 + i // 2, 1.1), (4 + i // 2, 0.7)):
        s.set(15 - x, 1 + i, shade(G, k)), s.set(x, 1 + i, shade(G, k)) if i < 11 else None
s.fill(1, 12, 5, 2, K), s.fill(10, 12, 5, 2, K), s.fill(1, 12, 5, 1, rgb("e7b43a")), s.fill(10, 12, 5, 1, rgb("e7b43a")), s.fill(5, 6, 6, 2, rgb("6b747d"))
save(s, "item", "landing_legs")

for name, x0, x1, y0, c in (("small", 5, 10, 5, rgb("5fb7d8")), ("medium", 4, 11, 4, rgb("4fa36c")), ("large", 3, 12, 3, rgb("d9622b"))):
    s = sheet(22)
    for x in range(x0, x1 + 1):
        t = (x - x0) / (x1 - x0)
        for y in range(y0, 15):
            if y in (y0, 14) and x in (x0, x1):
                continue
            s.set(x, y, shade(c if y in (y0 + 3, y0 + 4) else rgb("dfe5ea"), (0.55 if x in (x0, x1) else 1.18 - 0.5 * t) * (0.6 if y == 14 else 1)))
    s.fill(7, y0 - 2, 2, 2, rgb("6b747d")), s.fill(6, y0 - 3, 4, 1, rgb("c9a24b"))
    save(s, "item", f"oxygen_tank_{name}")

for name, c in (("crude_oil", rgb("2a221a")), ("rocket_fuel", rgb("e39a2b")), ("liquid_oxygen", rgb("a6dcf6"))):
    s = sheet(23)
    IRON = rgb("b9c0c6")
    for y, (a, b) in {4: (2, 13), 5: (2, 13), 6: (3, 12), 7: (3, 12), 8: (3, 12), 9: (4, 11), 10: (4, 11), 11: (4, 11), 12: (5, 10), 13: (5, 10)}.items():
        for x in range(a, b + 1):
            s.set(x, y, shade(IRON, 0.4 if x in (a, b) or y == 13 else 1.15 - 0.06 * (x - a)))
    s.fill(3, 3, 10, 3, c), s.line(3, 3, 10, 1, 1.35), s.line(3, 5, 10, 1, 0.8)
    s.set(5, 4, shade(c, 1.8)), s.set(9, 3, shade(c, 1.7))
    for x, y in ((2, 3), (13, 3), (4, 2), (11, 2), (5, 1), (10, 1), (6, 0), (7, 0), (8, 0), (9, 0), (3, 2), (12, 2)):
        s.set(x, y, shade(IRON, 0.7))
    save(s, "item", name + "_bucket")
    for kind, frames, size in (("still", 16, 16), ("flow", 16, 32)):  # frames one below the other
        t = Sheet(size, size * frames, 24)
        for f in range(frames):
            a = 2 * math.pi * f / frames
            for y in range(size):
                for x in range(size):
                    u, v = 2 * math.pi * x / 16, 2 * math.pi * (y / 16 - (f / frames * (size // 16) if kind == "flow" else 0))
                    w = math.sin(u + math.sin(v + a) * 1.3 + (0 if kind == "flow" else a)) + 0.7 * math.sin(2 * v - u + (0 if kind == "flow" else a)) + 0.4 * math.sin(3 * u + v)
                    k = 1 + 0.13 * w + (0.35 if w > 1.55 else 0)
                    col = shade(c, k)
                    if name == "crude_oil" and 1.25 < w < 1.5:  # a film of colours on it
                        col = mix(col, (rgb("6b4a8c"), rgb("3f7d7a"), rgb("8c6b3a"))[(x + y) % 3], 0.45)
                    t.set(x, f * size + y, col[:3] + (255 if name == "crude_oil" else 214,))
        save(t, "block", f"{name}_{kind}")
        (OUT / f"block/{name}_{kind}.png.mcmeta").write_text(json.dumps({"animation": {"frametime": 6 if name == "crude_oil" else 3, "interpolate": True}}) + "\n")

# ---- blocks --------------------------------------------------------------------------------------------------


def stone(seed, deep):
    s = sheet(seed)
    base = [[s.r.random() for _ in range(16)] for _ in range(16)]
    for _ in range(2):
        base = [[(base[y][x] * 2 + base[y][(x + 1) % 16] + base[(y + 1) % 16][x] * (0.4 if deep else 1) + base[y][x - 1] * (2 if deep else 1)) / (5.4 if deep else 5) for x in range(16)] for y in range(16)]
    flat = sorted(v for row in base for v in row)
    t = [rgb(c) for c in (("3f3f45", "48484d", "505055", "595960") if deep else ("6e6e6e", "787878", "7f7f7f", "8a8a8a"))]
    for y in range(16):
        for x in range(16):
            s.set(x, y, t[min(3, flat.index(base[y][x]) // 64)])
    return s


SPOTS = {"bauxite": [(3, 3, 5), (10, 2, 4), (12, 9, 5), (4, 10, 6), (8, 13, 3), (8, 7, 3)], "cassiterite": [(2, 2, 4), (9, 3, 5), (13, 7, 3), (5, 8, 5), (11, 12, 5), (3, 13, 3)], "galena": [(4, 2, 4), (12, 3, 4), (7, 7, 5), (2, 9, 3), (12, 11, 5), (6, 13, 4)]}
GEM = {"bauxite": (rgb("b5583a"), rgb("e2a584")), "cassiterite": (rgb("5a4326"), rgb("d3bd86")), "galena": (rgb("4b5070"), rgb("b9c0e0"))}
for n, (o, spots) in enumerate(SPOTS.items()):
    for deep in (False, True):
        s = stone(40 + n, deep)
        c, hi = GEM[o]
        for k, (cx, cy, size) in enumerate(spots):
            cells = {(cx, cy)}
            r = s.r
            while len(cells) < size + 1:
                x, y = r.choice(sorted(cells))
                dx, dy = r.choice(((1, 0), (-1, 0), (0, 1), (0, -1)) if o != "galena" else ((1, 0), (0, 1), (1, 1), (0, 1)))
                cells.add(((x + dx) % 16, (y + dy) % 16))
            for x, y in cells:
                if ((x + 1) % 16, (y + 1) % 16) not in cells:
                    s.mul((x + 1) % 16, (y + 1) % 16, 0.72)
            for x, y in sorted(cells):
                up = ((x - 1) % 16, (y - 1) % 16) not in cells
                s.set(x, y, hi if up and (x + y) % 3 else shade(c, 1.15 if up else 0.85))
        save(s, "block", ("deepslate_" if deep else "") + o + "_ore")
s = sheet(50)
for y in range(16):
    for x in range(16):
        s.set(x, y, shade(rgb("e7dfcb"), s.r.choice((0.9, 0.95, 1, 1, 1.05))))
for _ in range(14):
    s.set(s.r.randrange(16), s.r.randrange(16), rgb("ffffff"))
for _ in range(9):
    s.set(s.r.randrange(16), s.r.randrange(16), rgb("b9ae95"))
save(s, "block", "silica_sand")
for n, (m, c) in enumerate(METAL.items()):
    s = sheet(60 + n)
    s.fill(0, 0, 16, 16, c, 0.02)
    for y in range(16):
        s.line(0, y, 16, 1, 1.06 - 0.012 * y)
    s.line(0, 0, 16, 1, 1.18), s.line(0, 0, 1, 16, 1.1), s.line(0, 15, 16, 1, 0.68), s.line(15, 0, 1, 16, 0.76)
    s.line(1, 7, 14, 1, 0.78), s.line(1, 8, 14, 1, 1.12)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13), (2, 5), (13, 5), (2, 10), (13, 10)):
        s.set(x, y, shade(c, 0.62)), s.set(x, y - 1, shade(c, 1.22))
    save(s, "block", m + "_block")
    if m in RAW:
        s = sheet(70 + n)
        for y in range(16):
            for x in range(16):
                s.set(x, y, shade(RAW[m], s.r.uniform(0.86, 1.08)))
        for _ in range(9):
            x, y = s.r.randrange(16), s.r.randrange(16)
            for i, (dx, dy) in enumerate(((0, 0), (1, 0), (2, 0), (0, 1), (1, 1), (2, 1), (1, 2))):
                s.set((x + dx) % 16, (y + dy) % 16, shade(RAW[m] if i % 3 else METAL[m], 1.18 - 0.09 * i))
            for dx in range(3):
                s.mul((x + dx) % 16, (y + 3) % 16, 0.66)
        save(s, "block", f"raw_{m}_block")

s = sheet(80)  # wire: cloth over metal
for y in range(16):
    for x in range(16):
        s.set(x, y, shade(rgb("3b4048"), (1.25, 1.0, 0.9, 0.7)[y % 4] * (1.15 if (x + y) % 4 == 0 else 1)))
for x in range(0, 16, 8):
    s.fill(x, 0, 2, 16, rgb("d9622b"), 0.05)
save(s, "block", "aluminum_wire_side")
s = sheet(81)
s.fill(0, 0, 16, 16, rgb("3b4048"), 0.05), s.fill(1, 1, 2, 2, rgb("d3dbe1"))
save(s, "block", "aluminum_wire_end")
s = sheet(82)  # pipe
for y in range(16):
    for x in range(16):
        s.set(x, y, shade(rgb("aeb6a6"), (0.8, 1.15, 1.25, 1.05, 0.88, 0.66)[y % 6]))
s.line(7, 0, 1, 16, 0.75), s.line(8, 0, 1, 16, 1.1)
save(s, "block", "fluid_pipe_side")
s = sheet(83)
s.fill(0, 0, 16, 8, rgb("8d9587"), 0.04), s.fill(1, 1, 4, 4, rgb("3a3f3a")), s.line(0, 0, 6, 1, 1.2), s.line(0, 5, 6, 1, 0.7)
s.fill(0, 8, 16, 8, rgb("747d86"), 0.04), s.line(0, 8, 16, 1, 1.25)
save(s, "block", "fluid_pipe_end")
print("drawn")
