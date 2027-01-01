#!/usr/bin/env python3
"""Draws the basic rocket: its skeleton (JSON) and its texture. Run from anywhere: tools/art/rocket.py

Lengths are in pixels, 16 to a block, y is up and the rocket stands on y = 0.
A "ring" is an eight-sided piece of hull, a "cube" is a box as in every Minecraft model.
"""
import json
import pathlib

from pixels import Sheet, mix, rgb, shade

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "src/client/resources/assets/stellar_industries"
W, H = 128, 256
WHITE, GREY, DARK, STEEL = rgb("dfe3e6"), rgb("8d969e"), rgb("33383f"), rgb("6b747d")
ORANGE, YELLOW, BLUE, SOOT, RED = rgb("d9622b"), rgb("e7b43a"), rgb("5fb7d8"), rgb("1c1b1d"), rgb("c93a2b")
s = Sheet(W, H, 7)
bones = []


def bone(name, parent=None, pivot=(0, 0, 0)):
    b = {"name": name, "pivot": list(pivot), "shapes": []}
    if parent:
        b["parent"] = parent
    bones.append(b)
    return b["shapes"]


def ring(shapes, y0, y1, r0, r1, v, h, facet=14, cap_top=None, cap_bottom=None):
    d = {"ring": 8, "y": [y0, y1], "radius": [r0, r1], "uv": [0, v, facet * 8, h]}
    if cap_top:
        d["top"] = cap_top
    if cap_bottom:
        d["bottom"] = cap_bottom
    shapes.append(d)


def cube(shapes, a, b, uv, turn=None):
    """uv: one rectangle [u, v, w, h] used on every side."""
    d = {"from": list(a), "to": list(b), "uv": uv}
    if turn:
        d["turn"] = list(turn)
    shapes.append(d)


# ---- texture -------------------------------------------------------------------------------------------------
F = 14  # pixels of texture on one side of the hull


def hull(v, h, base, seams=(), grain=0.025):
    s.fill(0, v, F * 8, h, base, grain)
    for f in range(8):  # every side a little different, with a light and a dark edge
        s.line(f * F, v, F, h, 1 + 0.018 * ((f * 5) % 3 - 1))
        s.line(f * F, v, 1, h, 1.1)
        s.line(f * F + F - 1, v, 1, h, 0.8)
        for _ in range(2):  # where rain and frost ran down
            x, y = f * F + s.r.randint(1, F - 2), v + s.r.randint(0, max(0, h - 6))
            for k in range(min(s.r.randint(4, 11), v + h - y)):
                s.mul(x, y + k, 0.93)
    for y in seams:
        s.line(0, v + y, F * 8, 1, 0.72)
        s.line(0, v + y + 1, F * 8, 1, 1.07)
        for x in range(2, F * 8, 4):
            s.mul(x, v + y - 2, 0.8)


# lower hull, 48 high, v 0
hull(0, 48, WHITE, (12, 30))
for f in range(8):  # black and white test pattern
    if f % 2 == 0:
        s.fill(f * F, 32, F, 12, DARK, 0.05)
s.fill(0, 13, F * 8, 3, ORANGE, 0.05)
for x in range(F * 8):  # soot creeping up from the engine
    top = s.r.randint(1, 5)
    for y in range(48 - top, 48):
        s.set(x, y, mix(s.px[x, y], SOOT, 0.35 + 0.13 * (y - 48 + top)))
W0 = 16  # frame of the hatch, as high as the hatch itself
s.fill(F * 2 + 2, W0, 10, 26, shade(WHITE, 0.93), 0.02)
for x, y, w, h in ((F * 2 + 2, W0, 10, 1), (F * 2 + 2, W0 + 25, 10, 1), (F * 2 + 2, W0, 1, 26), (F * 2 + 11, W0, 1, 26)):
    s.fill(x, y, w, h, STEEL)
s.fill(F * 2 + 3, W0 + 1, 8, 24, rgb("2a2622"), 0.06)  # the way in, seen only while the hatch is open
s.fill(F * 2 + 5, W0 + 2, 4, 2, rgb("ffe2a0")), s.fill(F * 2 + 4, W0 + 4, 6, 5, rgb("5c4a34"), 0.05)
# band, 4 high, v 48
s.fill(0, 48, F * 8, 4, DARK, 0.06)
for x in range(0, F * 8, 7):
    s.set(x + 3, 50, YELLOW)
# upper hull, 26 high, v 52
hull(52, 26, WHITE, (20,))
for f in (0, 4):
    s.fill(f * F + 4, 72, 6, 3, ORANGE, 0.04)
for f in range(8):
    for y in range(3):  # small vents
        s.fill(f * F + 5, 74 + y * 2 - 2, 4, 1, shade(GREY, 0.8)) if f % 2 else None
# signs and things on the skin
EMBLEM = ["  ####  ", " #oooo# ", "#oo..oo#", "#o...^o#", "#o.^...#", "#oo.^oo#", " #oooo# ", "  ####  "]
for f in (1, 5):  # the Moon, and a ship on its way
    for y, row in enumerate(EMBLEM):
        for x, ch in enumerate(row):
            if ch != " ":
                s.set(f * F + 3 + x, 58 + y, {"#": rgb("2c4a6b"), "o": rgb("16263c"), ".": rgb("d8d6cf"), "^": ORANGE}[ch])
DIGIT = {"0": ("###", "# #", "# #", "# #", "###"), "7": ("###", "  #", " # ", " # ", " # ")}
for f in (3, 7):  # its number
    for i, d in enumerate("07"):
        for y, row in enumerate(DIGIT[d]):
            for x, ch in enumerate(row):
                if ch == "#":
                    s.set(f * F + 3 + i * 4 + x, 56 + y, rgb("2b2f35"))
    s.fill(f * F + 3, 62, 7, 1, ORANGE)
for f in (1, 5, 7):  # a small door with four screws, and an arrow: lift here
    s.fill(f * F + 3, 19, 8, 7, shade(WHITE, 0.9), 0.02), s.line(f * F + 3, 19, 8, 1, 0.75), s.line(f * F + 3, 19, 1, 7, 0.8), s.line(f * F + 3, 25, 8, 1, 1.12)
    for x, y in ((4, 20), (9, 20), (4, 24), (9, 24)):
        s.set(f * F + x, y, rgb("59616a"))
for f in (3, 6):
    for y, w in enumerate((1, 3, 5, 1, 1)):
        s.fill(f * F + 7 - w // 2, 20 + y, w, 1, RED)
    s.fill(f * F + 4, 26, 7, 1, rgb("3a4047"))
for x in range(F * 8):  # frost over the cold tank
    if s.r.random() < 0.55:
        for y in range(s.r.randint(1, 3)):
            s.set(x, y + 1, mix(s.px[x, y + 1], rgb("f4fbff"), 0.6))
# shoulder 12 high, v 78; nose 16 high, v 90; tip 10 high, v 106
hull(78, 12, shade(WHITE, 0.98), (6,))
hull(90, 16, ORANGE, (8,), 0.035)
hull(106, 10, shade(ORANGE, 0.86), (), 0.04)
# engine mount 6 high, v 116; bell 12 high, v 122
hull(116, 6, STEEL, (), 0.06)
for y in range(12):  # the bell: small tubes side by side, blue and straw coloured from the heat, held by two rings
    c = (rgb("8d9299"), rgb("8a8ea0"), rgb("7d7f9c"), rgb("8b7a86"), rgb("a08468"), rgb("a5845a"), rgb("97754f"), rgb("82654a"), rgb("6b5444"), rgb("51423a"), rgb("3a3230"), rgb("28252a"))[y]
    s.fill(0, 122 + y, F * 8, 1, c, 0.05)
for x in range(0, F * 8, 2):
    s.line(x, 122, 1, 12, 0.78)
for y in (3, 8):
    s.fill(0, 122 + y, F * 8, 1, rgb("aab1b8"), 0.04), s.line(0, 123 + y, F * 8, 1, 0.7)
for x in range(3, F * 8, 7):  # bolts on the mount
    s.set(x, 118, rgb("aab1b8")), s.set(x, 119, rgb("3a4047"))
# caps and plain metals, from v 136
s.fill(0, 136, 32, 32, STEEL, 0.05)
s.fill(4, 140, 24, 24, shade(STEEL, 0.82), 0.05)
s.fill(32, 136, 16, 48, GREY, 0.05)      # struts
for y in range(136, 184, 8):
    s.line(32, y, 16, 1, 0.75)
s.fill(48, 136, 16, 16, DARK, 0.08)      # feet, yellow along the edge
s.fill(48, 136, 8, 1, YELLOW, 0.05), s.fill(48, 143, 8, 1, shade(YELLOW, 0.7), 0.05), s.fill(50, 138, 4, 4, rgb("59616a"), 0.05)
s.fill(48, 152, 16, 16, YELLOW, 0.05)    # warning stripes
for y in range(16):
    for x in range(16):
        if (x + y) // 4 % 2:
            s.set(48 + x, 152 + y, SOOT)
s.fill(64, 136, 20, 36, WHITE, 0.03)     # fins
s.fill(64, 136, 20, 4, ORANGE, 0.05)
s.line(64, 140, 20, 1, 0.75)
s.line(64, 158, 20, 1, 0.8)
for k in range(4):  # each step of a fin: bare metal in front, two rivets, an orange end
    s.fill(64 + k * 4 + 3, 141, 1, 31, rgb("8d969e"), 0.04), s.line(64 + k * 4, 141, 1, 31, 0.9)
    for y in range(144, 170, 6):
        s.set(65 + k * 4, y, rgb("9aa2a9"))
    s.fill(64 + k * 4, 169, 4, 2, ORANGE, 0.04)
s.fill(84, 136, 12, 12, STEEL, 0.03)     # window: frame and glass
s.fill(86, 138, 8, 8, BLUE)
for y in range(8):
    for x in range(8):
        s.set(86 + x, 138 + y, mix(rgb("bfeeff"), rgb("23506e"), min(1, (x + y * 1.6) / 17)))
s.fill(87, 139, 2, 1, rgb("ffffff"))
s.fill(84, 148, 10, 26, shade(WHITE, 0.97), 0.02)  # the hatch itself
s.line(84, 148, 10, 1, 0.7), s.line(84, 173, 10, 1, 0.7), s.line(84, 148, 1, 26, 0.75), s.line(93, 148, 1, 26, 0.75)
s.fill(86, 151, 6, 5, STEEL), s.fill(87, 152, 4, 3, shade(BLUE, 0.7)), s.fill(91, 162, 2, 3, ORANGE)
s.fill(96, 136, 4, 16, rgb("c6ced4"), 0.05)        # aerial
s.fill(100, 136, 4, 4, rgb("ff5340"))              # lamp

s.fill(0, 192, 16, 16, rgb("b9c0c6"), 0.03), s.line(0, 192, 16, 1, 1.15), s.line(0, 192, 1, 16, 1.1)  # pods of the small jets
s.fill(2, 196, 5, 4, SOOT), s.fill(3, 197, 3, 2, rgb("3c4650"))
s.fill(16, 192, 4, 48, rgb("c9ced3"), 0.03)  # a pipe down the side, with clamps
s.line(16, 192, 1, 48, 1.12), s.line(19, 192, 1, 48, 0.72)
for y in range(194, 240, 9):
    s.fill(16, y, 4, 2, rgb("4a525b"))
s.fill(24, 192, 8, 8, rgb("dfe3e6"), 0.03), s.fill(26, 194, 4, 4, rgb("59616a"))  # dish
POD, PIPE, DISH = [0, 192, 8, 8], [16, 192, 4, 48], [24, 192, 8, 8]
STRUT, FOOT, WARN, FIN, WINDOW, HATCH, AERIAL, LAMP, CAP = [32, 136, 8, 28], [48, 136, 8, 8], [48, 152, 16, 8], [64, 136, 20, 32], [84, 136, 12, 12], [84, 148, 10, 26], [96, 136, 2, 12], [100, 136, 2, 2], [0, 136, 32, 32]

# ---- skeleton ------------------------------------------------------------------------------------------------
bone("root")
root = bone("hull", "root", (0, 22, 0))
ring(root, 22, 70, 17, 17, 0, 48, cap_bottom=CAP)
ring(root, 70, 74, 17.6, 17.6, 48, 4)
ring(root, 74, 100, 17, 17, 52, 26)
ring(root, 100, 112, 17, 12.5, 78, 12)
for turn, side in ((0, 1), (180, 1)):  # windows of the cabin, front and back
    cube(root, (-5, 80, 16.4), (5, 92, 18), WINDOW, (0, turn, 0))
for turn in (0, 90, 180, 270):  # four pods with jets, where the gas comes out when the ship turns
    cube(root, (14.2, 103, -2.2), (16.6, 108, 2.2), POD, (0, turn, 0))
    cube(root, (16.4, 104.4, -1.1), (17.4, 106.6, 1.1), [2, 196, 5, 4], (0, turn, 0))
for turn in (68, 248):  # the pipes from tank to tank
    cube(root, (16.8, 24, -1), (18.6, 72, 1), PIPE, (0, turn, 0))
cube(root, (16.6, 93, -2), (17.6, 97, 2), DISH, (0, 135, 0))
nose = bone("nose", "root", (0, 112, 0))
ring(nose, 112, 128, 12.5, 6, 90, 16)
ring(nose, 128, 138, 6, 1.6, 106, 10)
aerial = bone("aerial", "nose", (0, 137, 0))
cube(aerial, (-0.7, 137, -0.7), (0.7, 150, 0.7), AERIAL)
lamp = bone("lamp", "aerial", (0, 150, 0))
cube(lamp, (-1.2, 149.5, -1.2), (1.2, 152, 1.2), LAMP)
engine = bone("engine", "root", (0, 22, 0))
ring(engine, 16, 22, 11, 13, 116, 6, cap_bottom=CAP)
ring(engine, 5, 17, 9.5, 4.5, 122, 12, cap_bottom=[0, 172, 16, 16])
s.fill(0, 172, 16, 16, SOOT, 0.2)
for turn in (20, 110, 200, 290):  # what brings fuel to it
    cube(engine, (5.4, 13, -0.8), (7.2, 21, 0.8), [16, 200, 4, 8], (0, turn, 0))
cube(engine, (-2.4, 14.5, 5), (2.4, 19.5, 9), [0, 136, 8, 8])
hatch = bone("hatch", "root", (17, 41, -5.2))
cube(hatch, (16.6, 28, -5), (17.8, 54, 5), HATCH)
for i in range(4):
    a = 45 + 90 * i
    fin = bone(f"fin_{i + 1}", "root", (0, 0, 0))
    for k, (x0, x1, y0, y1) in enumerate(((15.5, 20, 24, 56), (20, 24, 20, 46), (24, 28, 16, 37), (28, 31, 13, 30))):
        cube(fin, (x0, y0, -1 + 0.03 * k), (x1, y1, 1 - 0.03 * k), [FIN[0] + k * 4, FIN[1] + (0 if k == 3 else 5), 4, y1 - y0 if y1 - y0 < 30 else 30], (0, a, 0))
    leg = bone(f"leg_{i + 1}", "root", (15.5, 34, 0))
    bones[-1]["turn"] = [0, 90 * i, 0]
    cube(leg, (15.2, 6, -1.6), (18, 35, 1.6), STRUT)
    cube(leg, (15.8, 2, -1), (17.4, 8, 1), [40, 136, 4, 8])
    if i == 0:  # this one is also the ladder to the hatch
        for k in range(6):
            cube(leg, (17.6, 6 + 4.4 * k, -4), (18.8, 7 + 4.4 * k, 4), [40, 144, 8, 2])
    foot = bone(f"foot_{i + 1}", f"leg_{i + 1}", (16.6, 2, 0))
    cube(foot, (13, 0.4, -3.6), (20.2, 2.2, 3.6), FOOT)

# ---- the mast beside the ship, a skeleton of its own on the same sheet -----------------------------------------
s.fill(104, 136, 6, 64, rgb("a8452a"), 0.04)
for y in range(136, 200, 4):
    for x in range(6):
        if (x + y // 4 * 0) in (0, 5) or (y // 4) % 2 == 0 and x == y % 6:
            s.set(104 + x, y + x % 4, rgb("7c3220"))
for y in range(136, 200, 8):  # see through between the bars
    for k in range(4):
        for x in range(1, 5):
            for v in (y + 1 + k, y + 7 - k):
                if x not in (1 + k, 4 - k) and v % 8:
                    s.px[104 + x, v] = (0, 0, 0, 0)
s.fill(112, 136, 12, 4, STEEL, 0.04), s.line(112, 139, 12, 1, 0.7)
s.fill(112, 142, 12, 3, rgb("2b2d31"), 0.1)
s.fill(112, 146, 6, 6, YELLOW, 0.05)
MAST, ARM, HOSE, CLAMP = [104, 136, 6, 60], [112, 136, 12, 4], [112, 142, 12, 3], [112, 146, 6, 6]
ship_bones, bones = bones, []
mast = bone("mast", None, (-23, 0, -12))
cube(mast, (-25, 0, -14), (-21, 104, -10), MAST)
cube(mast, (-26.5, 0, -15.5), (-19.5, 3, -8.5), [0, 136, 16, 8])
for i, (y, reach) in enumerate(((58, 9.5), (92, 9.5))):
    arm = bone(f"arm_{i + 1}", "mast", (-23, y, -12))
    bones[-1]["turn"] = [0, 27, 0]  # points at the middle of the ship
    x0 = -21
    cube(arm, (x0, y, -13.2), (x0 + reach, y + 2.4, -10.8), ARM)
    cube(arm, (x0 + reach - 1.4, y - 1, -14), (x0 + reach, y + 3.4, -10), CLAMP)
    hose = bone(f"hose_{i + 1}", f"arm_{i + 1}", (x0 + 1, y, -12))
    cube(hose, (x0 + 0.4, y - 7, -12.6), (x0 + 1.6, y, -11.4), HOSE)
    cube(hose, (x0 + 1.6, y - 7, -12.6), (x0 + 5, y - 5.8, -11.4), HOSE)
gantry, bones = bones, ship_bones

OUT.joinpath("textures/entity").mkdir(parents=True, exist_ok=True)
OUT.joinpath("rigs").mkdir(parents=True, exist_ok=True)
s.save(OUT / "textures/entity/rocket_t1.png")
rig = {"format_version": 1, "texture": "stellar_industries:textures/entity/rocket_t1.png", "texture_size": [W, H], "bones": bones}
text = json.dumps(rig, indent=1)
OUT.joinpath("rigs/rocket_t1.json").write_text(text + "\n")
rig["bones"] = gantry
OUT.joinpath("rigs/gantry_t1.json").write_text(json.dumps(rig, indent=1) + "\n")
print(len(bones), "bones")
