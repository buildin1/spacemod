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
ORANGE, YELLOW, BLUE, SOOT = rgb("d9622b"), rgb("e7b43a"), rgb("5fb7d8"), rgb("1c1b1d")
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
        s.line(f * F, v, 1, h, 1.06)
        s.line(f * F + F - 1, v, 1, h, 0.86)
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
s.fill(F * 2 + 2, 6, 10, 26, shade(WHITE, 0.93), 0.02)  # frame of the hatch
for x, y, w, h in ((F * 2 + 2, 6, 10, 1), (F * 2 + 2, 31, 10, 1), (F * 2 + 2, 6, 1, 26), (F * 2 + 11, 6, 1, 26)):
    s.fill(x, y, w, h, STEEL)
s.fill(F * 2 + 3, 7, 8, 24, rgb("2a2622"), 0.06)  # the way in, seen only while the hatch is open
s.fill(F * 2 + 5, 8, 4, 2, rgb("ffe2a0")), s.fill(F * 2 + 4, 10, 6, 5, rgb("5c4a34"), 0.05)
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
# shoulder 12 high, v 78; nose 16 high, v 90; tip 10 high, v 106
hull(78, 12, shade(WHITE, 0.98), (6,))
hull(90, 16, ORANGE, (8,), 0.035)
hull(106, 10, shade(ORANGE, 0.86), (), 0.04)
# engine mount 6 high, v 116; bell 12 high, v 122
hull(116, 6, STEEL, (), 0.06)
for y in range(12):
    s.fill(0, 122 + y, F * 8, 1, mix(rgb("9a7b5c"), SOOT, y / 13), 0.08)
for x in range(0, F * 8, 2):
    s.line(x, 122, 1, 12, 0.84)
# caps and plain metals, from v 136
s.fill(0, 136, 32, 32, STEEL, 0.05)
s.fill(4, 140, 24, 24, shade(STEEL, 0.82), 0.05)
s.fill(32, 136, 16, 48, GREY, 0.05)      # struts
for y in range(136, 184, 8):
    s.line(32, y, 16, 1, 0.75)
s.fill(48, 136, 16, 16, DARK, 0.08)      # feet
s.fill(48, 152, 16, 16, YELLOW, 0.05)    # warning stripes
for y in range(16):
    for x in range(16):
        if (x + y) // 4 % 2:
            s.set(48 + x, 152 + y, SOOT)
s.fill(64, 136, 20, 36, WHITE, 0.03)     # fins
s.fill(64, 136, 20, 4, ORANGE, 0.05)
s.line(64, 140, 20, 1, 0.75)
s.line(64, 158, 20, 1, 0.8)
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
