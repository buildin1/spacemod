#!/usr/bin/env python3
"""Builds the solid models of everything one can hold that is a thing and not a lump of stuff. Run from anywhere: tools/art/items3d.py [folder for pictures]

One sheet of 8 by 8 tiles for all of them, the same skeleton files as for machines, and for each item the way it sits in the hand, in
the slot, on the ground and in a frame. Lengths are pixels, the front looks along -z. How large it is in the slot is measured here.
"""
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

import preview
from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
NS = "stellar_industries:"
s = Sheet(128, 128, 91)
T = {}
WHITE, ALU, STEEL, DARK, BLACK = rgb("e6e9eb"), rgb("c3cad0"), rgb("7b858e"), rgb("3c434b"), rgb("1c1e22")
ORANGE, YELLOW, BLUE, CYAN, GREEN, RED = rgb("d9622b"), rgb("e7b43a"), rgb("2f78b4"), rgb("62d3f2"), rgb("3f9a62"), rgb("d8442f")
COPPER, BRASS, VIOLET, GOLD = rgb("c9734a"), rgb("c9a24b"), rgb("9a62e0"), rgb("e2ae3f")


def tile(name, c, grain=0.03, edge=True):
    n = len(T)
    x, y = T[name] = (n % 8 * 16, n // 8 * 16)
    s.fill(x, y, 16, 16, c, grain)
    if edge:
        s.line(x, y, 16, 1, 1.13), s.line(x, y, 1, 16, 1.08)
    return x, y


def rounded(x, y, step=8):
    """Light as on a bottle, over the sides of a ring."""
    for i in range(16):
        s.line(x + i, y, 1, 16, (0.78, 0.95, 1.18, 1.28, 1.1, 0.98, 0.84, 0.7)[i * 8 // 16] if step == 8 else 1)


for name, c in (("white", WHITE), ("alu", ALU), ("steel", STEEL), ("dark", DARK), ("black", BLACK), ("orange", ORANGE), ("yellow", YELLOW), ("blue", BLUE), ("green", GREEN), ("red", RED), ("copper", COPPER), ("brass", BRASS), ("gold", GOLD), ("violet", VIOLET)):
    tile(name, c, 0.035)
for name, c in (("t_white", WHITE), ("t_steel", STEEL), ("t_brass", BRASS), ("t_dark", DARK), ("t_blue", BLUE), ("t_green", GREEN), ("t_orange", ORANGE), ("t_copper", COPPER)):
    rounded(*tile(name, c, 0.02, edge=False))
for name, c in (("glow_cyan", CYAN), ("glow_green", rgb("6fe08a")), ("glow_violet", rgb("c79bff")), ("glow_red", rgb("ff6b57"))):
    x, y = tile(name, c, 0.04, edge=False)
    s.fill(x + 1, y + 1, 3, 2, mix(c, rgb("ffffff"), 0.6))
x, y = tile("coil", COPPER, 0.03, edge=False)
for j in range(16):
    s.line(x, y + j, 16, 1, (1.22, 1, 0.6)[j % 3])
x, y = tile("fins", STEEL, 0.02, edge=False)
for j in range(16):
    s.line(x, y + j, 16, 1, (1.2, 0.55)[j % 2])
x, y = tile("paper", rgb("ece4cf"), 0.02, edge=False)  # a filter, folded
for i in range(16):
    s.line(x + i, y, 1, 16, (1.05, 0.72)[i % 2])
for name, c, gap in (("c_lunar", rgb("c9ced6"), 4), ("c_sack", rgb("f0b52e"), 8), ("c_night", rgb("2c3550"), 8), ("c_foil", rgb("d9c08a"), 5)):
    x, y = tile(name, c, 0.035)
    for j in range(16):
        for i in range(16):
            if (i + j) % gap == 0 or (i - j) % gap == 0:
                s.mul(x + i, y + j, 0.85)
x, y = tile("c_canvas", rgb("4d5a45"), 0.05)
s.line(x, y + 4, 16, 1, 0.75), s.line(x, y + 11, 16, 1, 0.75)
x, y = tile("ember", rgb("2a2625"), 0.08)
for k in range(9):
    s.set(x + s.r.randrange(1, 15), y + s.r.randrange(1, 15), rgb("ff9a3c"))
x, y = tile("board", rgb("1f7a4d"), 0.05)
for a, b, w, h in ((2, 3, 7, 1), (8, 3, 1, 6), (3, 9, 1, 5), (3, 12, 9, 1), (12, 5, 1, 8)):
    s.fill(x + a, y + b, w, h, rgb("e0b04a"))
s.fill(x + 4, y + 5, 3, 3, BLACK), s.fill(x + 9, y + 9, 2, 2, rgb("aeb5bb"))
x, y = tile("bolt", BLUE, 0.02, edge=False)  # the sign on a battery
for a, b in ((9, 2), (8, 3), (7, 4), (6, 5), (6, 6), (7, 6), (8, 6), (9, 6), (8, 7), (7, 8), (6, 9), (5, 10)):
    s.set(x + a, y + b, rgb("ffe16a")), s.set(x + a + 1, y + b, rgb("ffe16a"))
x, y = tile("cloth", WHITE, 0.03)
for j in range(16):
    for i in range(16):
        if (i + j) % 6 == 0 or (i - j) % 6 == 0:
            s.mul(x + i, y + j, 0.9)
x, y = tile("visor", GOLD, 0, edge=False)
for j in range(16):
    for i in range(16):
        s.set(x + i, y + j, mix(rgb("ffe08c"), rgb("8a4f1c"), min(1, j / 9)))
for i in range(4):
    s.set(x + 1 + i, y + 5 - i, rgb("fff8dc")), s.set(x + 2 + i, y + 5 - i, rgb("fff8dc"))
x, y = tile("hazard", YELLOW, 0.03, edge=False)
for j in range(16):
    for i in range(16):
        if (i + j) // 2 % 2:
            s.set(x + i, y + j, BLACK)
x, y = tile("solar", rgb("1b3a78"), 0.06)
for i in range(0, 16, 4):
    s.line(x + i, y, 1, 16, 1.7), s.line(x, y + i, 16, 1, 1.7)
x, y = tile("shell", rgb("b9c0c4"), 0.06)  # the king's: old metal with scratches
for a, b, n in ((2, 4, 5), (9, 8, 4), (4, 12, 6)):
    for i in range(n):
        s.mul(x + a + i, y + b + i // 2, 0.7)
x, y = tile("screen", rgb("0f2c38"), 0.05, edge=False)
for i in range(16):
    s.set(x + i, y + 3 - round(1.5 * math.sin(i * 1.3)), rgb("8fe6ff"))
x, y = tile("nozzle", rgb("8c6f54"), 0.05)
for j in range(0, 16, 3):
    s.line(x, y + j, 16, 1, 0.72)

bones = []


def bone(name, parent=None, pivot=(0, 0, 0), turn=None):
    b = {"name": name, "pivot": list(pivot), "shapes": []}
    if parent:
        b["parent"] = parent
    if turn:
        b["turn"] = list(turn)
    bones.append(b)
    return b["shapes"]


def box(b, x0, y0, z0, x1, y1, z1, t, turn=None):
    d = {"from": [x0, y0, z0], "to": [x1, y1, z1], "uv": list(T[t])}  # two numbers: every side is cut from the tile in its own size
    if turn:
        d["turn"] = list(turn)
    b.append(d)


def ring(b, y0, y1, r0, r1, t, top=None, bottom=None, n=8):
    d = {"ring": n, "y": [y0, y1], "radius": [r0, r1], "uv": [*T[t], 16, max(1, min(16, round(abs(y1 - y0) + abs(r1 - r0))))]}
    if top:
        d["top"] = [*T[top], 2 * r1 + 1, 2 * r1 + 1]
    if bottom:
        d["bottom"] = [*T[bottom], 2 * r0 + 1, 2 * r0 + 1]
    b.append(d)


def own(*names):
    """Some bones of the rocket that flies, as they are there."""
    return [dict(b) for b in ROCKET["bones"] if b["name"] in names]


def matrix(roll, pitch, yaw):
    return preview.rot(0, 0, roll) @ preview.rot(pitch, 0, 0) @ preview.rot(0, yaw, 0)


def euler(m):
    """The same turn as Rx * Ry * Rz, which is how the game wants it."""
    y = math.asin(max(-1, min(1, m[0][2])))
    return [round(math.degrees(v), 2) for v in (math.atan2(-m[1][2], m[2][2]), y, math.atan2(-m[0][1], m[0][0]))]


def solve(rig):
    mats, out = {}, []
    for b in rig["bones"]:
        p = np.array(b["pivot"], float)
        M = preview.rot(*b.get("turn", (0, 0, 0)))
        t = p - M @ p if b.get("turn") else np.zeros(3)
        if "parent" in b:
            PM, PT = mats[b["parent"]]
            M, t = PM @ M, PM @ t + PT
        mats[b["name"]] = (M, t)
        for sh in b["shapes"]:
            for c, uv in preview.quads(sh):
                out.append(([M @ np.array(q, float) + t for q in c], uv, b["name"].startswith("glow_")))
    return out


MADE = []


def save(name, held, look=(0, 30, 215), third=None, first=None, texture="entity/items", ground=None, rig=None):
    """held: how many blocks long it is in the hand. look: roll, pitch and yaw in the slot."""
    global bones
    rig = rig or {"texture": f"{NS}textures/{texture}.png", "texture_size": [128, 256] if "rocket" in texture else [128, 128], "bones": bones}
    bones = []
    (OUT / "rigs/item").mkdir(parents=True, exist_ok=True)
    (OUT / f"rigs/item/{name}.json").write_text(json.dumps(rig, separators=(",", ":")) + "\n")
    q = solve(rig)
    assert len(q) <= 280, (name, len(q))
    P = np.array([p for c, _, _ in q for p in c])
    lo, hi = P.min(0), P.max(0)
    unit, mid = (hi - lo).max(), (lo + hi) / 2
    V = matrix(*look)
    seen = ((P - mid) / unit) @ V.T
    span = seen.max(0) - seen.min(0)
    slot = 0.92 / max(span[0], span[1])
    off = -(seen.max(0) + seen.min(0)) / 2 * slot * 16
    low = (hi - lo)[1] / unit / 2
    third, first = third or {}, first or {}
    hand = {"rotation": third.get("rotation", [75, 45, 0]), "translation": third.get("translation", [0, 2.5, 0]), "scale": [held] * 3}
    eye = {"rotation": first.get("rotation", [0, 205, 0]), "translation": first.get("translation", [0.6, 2.4, 0]), "scale": [round(first.get("size", min(0.44, held * 0.85)), 3)] * 3}
    g = ground or held * 0.8
    d = {"gui": {"rotation": euler(V), "translation": [round(float(off[0]), 3), round(float(off[1]), 3), 0], "scale": [round(float(slot), 4)] * 3},
         "ground": {"rotation": [0, 0, 0], "translation": [0, round(16 * g * low - 4 + 2, 2), 0], "scale": [round(g, 3)] * 3},
         "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.72] * 3},
         "on_shelf": {"rotation": [0, 0, 0], "translation": [0, round(16 * 0.72 * (low - 0.5), 2), 0], "scale": [0.72] * 3},
         "thirdperson_righthand": hand, "firstperson_righthand": eye}
    (OUT / f"models/item/{name}.json").write_text(json.dumps({"gui_light": "side", "textures": {"particle": NS + "block/aluminum_block"}, "display": d}, indent=2) + "\n")
    (OUT / f"items/{name}.json").write_text(json.dumps({"model": {"type": "minecraft:special", "base": f"{NS}item/{name}", "model": {"type": NS + "rig", "rig": f"{NS}item/{name}"}}}, indent=2) + "\n")
    MADE.append((name, rig, V, slot, off, mid, unit, len(q)))


ROCKET = json.loads((OUT / "rigs/rocket_t1.json").read_text())
HUG = dict(third={"rotation": [88, 0, 0], "translation": [0, 1, 1]}, first={"rotation": [-8, 20, -6], "translation": [1.4, 3.4, 0], "size": 0.62})
UPRIGHT = dict(third={"rotation": [80, 180, 0], "translation": [0, 2, 1]}, first={"rotation": [0, 205, 0], "translation": [0.8, 2.6, 0]})


def whole():
    parts = own("root", "hull", "nose", "aerial", "lamp", "engine", "hatch")
    parts[1]["shapes"] = [q for q in parts[1]["shapes"] if "ring" in q or q["uv"] in ([84, 136, 12, 12], [0, 192, 8, 8])]
    parts[5]["shapes"] = parts[5]["shapes"][:2]
    for k in range(4):
        f = own(f"fin_{k + 1}")[0]
        f["shapes"] = f["shapes"][:3]
        parts.append(f)
        leg, foot = own("leg_1")[0], own("foot_1")[0]
        stand = {"name": f"stand_{k}", "parent": "root", "pivot": [0, 0, 0], "turn": [0, 90 * k, 0], "shapes": []}
        leg.update(name=f"leg_{k + 1}", parent=f"stand_{k}", turn=[0, 0, 20], shapes=leg["shapes"][:2])
        foot.update(name=f"foot_{k + 1}", parent=f"leg_{k + 1}", turn=[0, 0, -20])
        parts += [stand, leg, foot]
    return parts


bones = whole()
save("rocket_t1", 0.9, (-38, 22, 205), texture="entity/rocket_t1", ground=0.7, **HUG)
bones = own("root", "nose", "aerial", "lamp")
bones[1]["shapes"] = [{**bones[1]["shapes"][0], "bottom": [0, 136, 32, 32]}, *bones[1]["shapes"][1:], {"ring": 8, "y": [110, 112.5], "radius": [12.9, 12.9], "uv": [0, 48, 112, 4], "bottom": [0, 136, 32, 32]}]
save("rocket_nose_t1", 0.5, (-14, 24, 205), texture="entity/rocket_t1", **UPRIGHT)
bones = own("root", "hull", "hatch")
save("rocket_hull_t1", 0.55, (-14, 24, 160), texture="entity/rocket_t1", **UPRIGHT)
bones = own("root", "engine")
e = bones[1]["shapes"]  # the pump and the pipes one never sees under the hull
e += [{"ring": 8, "y": [22, 26], "radius": [7, 7], "uv": [0, 116, 112, 4], "top": [0, 136, 32, 32]}, {"from": [5, 15, -2.4], "to": [11.5, 20, 2.4], "uv": [40, 136, 4, 5]}, {"from": [-11.5, 13, -2], "to": [-5, 21, 2], "uv": [40, 136, 4, 8]},
      {"from": [-1, 10, -12], "to": [1, 22, -9], "uv": [40, 136, 2, 8]}]
save("rocket_engine_t1", 0.5, (0, 20, 205), texture="entity/rocket_t1", **UPRIGHT)
bones = []
for k, (x, turn) in enumerate(((-7, 12), (0, 0), (7, -12))):  # three of them, fanned out
    b = bone(f"fin{k}", pivot=(0, 20, 0), turn=(0, 0, turn))
    for a, c, uv in (((15.5, 24), (20, 56), [64, 141, 4, 30]), ((20, 20), (24, 46), [68, 141, 4, 26]), ((24, 16), (28, 37), [72, 141, 4, 21])):
        b.append({"from": [a[0] - 21, a[1], x / 2 - 1], "to": [c[0] - 21, c[1], x / 2 + 1], "uv": uv})
        b.append({"from": [c[0] - 22.2, a[1] - .2, x / 2 - 1.15], "to": [c[0] - 20.8, c[1] + .2, x / 2 + 1.15], "uv": [16, 90, 2, 14]})
save("basic_fins", 0.5, (0, 18, 200), texture="entity/rocket_t1", **UPRIGHT)
for k in range(4):
    bone(f"stand{k}", pivot=(0, 0, 0), turn=(0, 90 * k + 45, 0))
    leg, foot = own("leg_1")[0], own("foot_1")[0]
    for part, up in ((leg, f"stand{k}"), (foot, f"leg{k}")):
        part["shapes"] = [{**sh, "from": [sh["from"][0] - 11, *sh["from"][1:]], "to": [sh["to"][0] - 11, *sh["to"][1:]]} for sh in part["shapes"][:2]]
        part["pivot"] = [part["pivot"][0] - 11, *part["pivot"][1:]]
        part["parent"] = up
    leg.update(name=f"leg{k}", turn=[0, 0, 24])
    foot.update(name=f"foot{k}", turn=[0, 0, -24])
    bones += [leg, foot]
b = bone("hub")
b.append({"ring": 8, "y": [32, 37], "radius": [6, 6], "uv": [0, 116, 112, 5], "top": [0, 136, 32, 32], "bottom": [0, 136, 32, 32]})
save("landing_legs", 0.5, (0, 22, 215), texture="entity/rocket_t1", **UPRIGHT)

b = bone("tube")
ring(b, 1, 14, 2.6, 2.6, "t_white", "dark", "black"), ring(b, 9, 11, 2.75, 2.75, "t_orange"), ring(b, 0, 1.4, 3, 3, "t_dark", bottom="black"), ring(b, 13.4, 14.4, 2.9, 2.9, "t_steel", "dark")
box(b, -0.6, 4, -3.1, 0.6, 7, -2.3, "dark")
save("small_rocket_tube", 0.5, (-35, 25, 205), **UPRIGHT)

for name, r, h, band in (("small", 2.6, 9, "blue"), ("medium", 3.2, 11, "green"), ("large", 4, 13, "orange")):
    b = bone("bottle")
    ring(b, 1, h, r, r, "t_white", bottom="steel"), ring(b, h, h + 1.6, r, r * 0.45, "t_white"), ring(b, h + 1.6, h + 2.6, 0.9, 0.9, "t_brass"), ring(b, h - 3, h - 1.4, r + 0.12, r + 0.12, "t_" + band)
    ring(b, 0, 1.1, r + 0.3, r + 0.3, "t_dark", "dark", "black")
    box(b, -2, h + 2.5, -0.6, 2, h + 3.5, 0.6, band), box(b, -0.5, h + 1.8, -2, 0.5, h + 2.5, -0.6, "brass")
    box(b, -1, 1.9, -r - 0.35, 1, h - 3.5, -r + 0.4, "black")  # the gauge
    for k in range(5):
        y0, y1 = 2.3 + (h - 6.2) * k / 5, 2.3 + (h - 6.2) * (k + 1) / 5 - 0.25
        box(bone(f"glow_level_{k + 1}"), -0.6, y0, -r - 0.5, 0.6, y1, -r + 0.2, "glow_red" if k == 0 else "glow_cyan")
    save(f"oxygen_tank_{name}", {"small": 0.42, "medium": 0.5, "large": 0.52}[name], (-20, 22, 195), **UPRIGHT)

b = bone("cell")
ring(b, 1, 11, 3.6, 3.6, "t_blue", bottom="steel"), ring(b, 11, 12.4, 3.7, 3.7, "t_brass", "brass"), ring(b, 0, 1.4, 3.7, 3.7, "t_steel", bottom="dark"), ring(b, 12.4, 13.6, 1.4, 1.4, "t_steel", "alu")
b.append({"from": [-2.6, 3, -3.95], "to": [2.6, 10, -3.2], "uv": [T["bolt"][0] + 4, T["bolt"][1] + 1, 7, 11]})
save("battery", 0.42, (-20, 24, 200), **UPRIGHT)

b = bone("motor", pivot=(0, 0, 0), turn=(0, 0, 90))  # lies on its side
ring(b, -6, 4, 4.2, 4.2, "fins", "alu", "alu"), ring(b, 4, 6, 3, 2.2, "t_steel", "steel"), ring(b, 6, 10, 1, 1, "t_steel", "alu"), ring(b, -7.4, -6, 3.6, 3.9, "t_orange", bottom="orange")
box(b, 3.6, -3, -2, 5.6, 1.4, 2, "dark")
b = bone("foot")
box(b, -4, -5.4, -4, 6, -4, 4, "steel"), box(b, -2.5, -4.2, -2.5, 4.5, -3, 2.5, "dark")
b = bone("wire")
box(b, 0.4, 5.2, -1.2, 1.4, 7, -0.2, "red"), box(b, 0.4, 5.2, 0.2, 1.4, 7.6, 1.2, "copper")
save("motor", 0.45, (0, 28, 215))

b = bone("pipe", pivot=(0, 0, 0), turn=(0, 0, 90))
ring(b, -7, 7, 2, 2, "t_steel", "black", "black"), ring(b, -7.4, -5.6, 3.1, 3.1, "t_steel", "steel", "steel"), ring(b, 5.6, 7.4, 3.1, 3.1, "t_steel", "steel", "steel")
b = bone("neck")
ring(b, -2.8, 2.6, 2.9, 2.9, "t_steel", "steel", "steel"), ring(b, 2.6, 6, 0.9, 0.9, "t_brass")
b = bone("wheel", pivot=(0, 6, 0), turn=(0, 22, 0))
for k in range(8):
    box(b, 3.4, 5.6, -1.75, 4.6, 6.8, 1.75, "red", (0, 45 * k, 0))
box(b, -3.6, 5.8, -0.5, 3.6, 6.6, 0.5, "orange"), box(b, -0.5, 5.8, -3.6, 0.5, 6.6, 3.6, "orange"), box(b, -1, 5.6, -1, 1, 7.2, 1, "brass")
save("valve", 0.42, (0, 30, 215))

b = bone("filter")
ring(b, 1.6, 10.4, 3.9, 3.9, "paper"), ring(b, 0, 1.8, 4.6, 4.6, "t_steel", "steel", "steel"), ring(b, 10.2, 12, 4.6, 4.6, "t_steel", "steel", "steel"), ring(b, 12, 13, 1.8, 1.8, "t_dark", "black"), ring(b, 5.5, 6.5, 4.1, 4.1, "t_orange")
save("filter", 0.42, (-15, 26, 215), **UPRIGHT)

b = bone("base")
box(b, -6, 0, -5, 6, 1.4, 5, "board"), box(b, -6, 1.4, -5, -4, 2.2, 5, "brass"), box(b, -2.4, 1.4, -2.4, 2.4, 3.6, 2.4, "dark"), box(b, 3, 1.4, 1, 5, 3, 3.6, "black"), box(b, 3, 1.4, -3.6, 5, 2.4, -1, "alu")
ring(b, 3.6, 6.4, 2, 2, "t_steel"), ring(b, 6.2, 7.2, 2.8, 2.8, "t_brass", "brass")
b = bone("glow_eye")
ring(b, 7.2, 9.6, 2.2, 1.9, "glow_violet"), ring(b, 9.6, 10.8, 1.9, 0.7, "glow_violet", "glow_violet")
save("sensor", 0.42, (0, 30, 215))

# the suit, folded over its own helmet as it comes off the bench
def folded(name, cloth, trim, visor="visor", bare=False, turn=205):
    b = bone("suit")
    box(b, -5.5, 0, -3, 5.5, 9, 3, cloth), box(b, -5.7, 2, -3.2, 5.7, 3.4, 3.2, trim), box(b, -8.2, 1.2, -2.2, -5.5, 8.4, 2.2, cloth), box(b, 5.5, 1.2, -2.2, 8.2, 8.4, 2.2, cloth)
    box(b, -4.6, 10, -3.8, 4.6, 18, 4.6, "white" if cloth == "cloth" else cloth), box(b, -3.8, 11.2, -4.6, 3.8, 16.8, -3.6, visor), box(b, -4.4, 9, -3.4, 4.4, 10.2, 3.6, trim if bare else "steel")
    if not bare:
        box(b, -2.6, 4.6, -4, 2.6, 8, -2.6, "steel"), box(b, -8.3, 1, -2.3, -5.4, 2.6, 2.3, "dark"), box(b, 5.4, 1, -2.3, 8.3, 2.6, 2.3, "dark"), box(b, -4, 1.4, 3, 4, 8.6, 5.4, "alu")
        box(b, -5.2, 12.4, -1.2, -4.5, 15.6, 2, trim), box(b, 4.5, 12.4, -1.2, 5.2, 15.6, 2, trim)
        box(bone("glow_sign"), -1.9, 5.4, -4.15, 1.9, 7.3, -3.9, "glow_cyan")
    return b


folded("orbital_suit", "cloth", "orange")
save("orbital_suit", 0.54, (0, 22, 205), **UPRIGHT)
b = folded("lunar_suit", "c_lunar", "blue")
for k in range(4):
    box(b, -3.4 + k * 1.9, 8.2, 3.4, -2.8 + k * 1.9, 10.8, 5.6, "alu")
save("lunar_suit", 0.54, (0, 22, 205), **UPRIGHT)
b = folded("emergency_suit", "c_sack", "red", "screen", True)
box(b, -2, 4.4, -3.6, 2, 7.4, -2.8, "red")
save("emergency_suit", 0.5, (0, 22, 205), **UPRIGHT)

b = bone("shell")  # what goes over a suit hangs on a stand: no face behind it
box(b, -4.6, 3, -2.6, 4.6, 13.6, 2.6, "white"), box(b, -4.8, 2.4, -2.8, 4.8, 4, 2.8, "dark"), box(b, -2.6, 6, -3.2, 2.6, 9, -2.4, "yellow")
for x in (-1, 1):
    c, d = sorted((5 * x, 7 * x))
    box(b, c, 5.4, -6, d, 7, 4, "steel"), box(b, c - 0.1, 6.8, -6.2, d + 0.1, 8.8, -4.6, "dark"), box(b, c, 11.4, 0.6, d, 14, 3, "nozzle"), box(b, min(4.4 * x, 5.4 * x), 11.8, 1, max(4.4 * x, 5.4 * x), 13.4, 2.4, "steel")
save("eva_shell", 0.5, (0, 22, 205), **UPRIGHT)
b = bone("shell")
box(b, -4.8, 3, -2.8, 4.8, 13.8, 2.8, "steel"), box(b, -1, 3.4, -3.3, 1, 13.9, -2.4, "red"), box(b, -5, 2.2, -3, 5, 4, 3, "dark")
for x in (-1, 1):
    c, d = sorted((4.2 * x, 8 * x))
    box(b, c, 10.4, -3.2, d, 14.6, 3.2, "alu"), box(b, c, 10, -3.3, d, 11, 3.3, "dark")
box(b, -4, 14, -3.4, 4, 17, 3.6, "steel"), box(b, -0.8, 16.8, -3, 0.8, 18.4, 3.2, "red")
save("assault_shell", 0.52, (0, 22, 205), **UPRIGHT)
b = bone("shell")
box(b, -4.6, 2, -2.6, 4.6, 12, 2.6, "c_night"), box(b, -7.2, 3.6, -2, -4.6, 11.6, 2, "c_night"), box(b, 4.6, 3.6, -2, 7.2, 11.6, 2, "c_night"), box(b, -4.8, 7, -2.8, 4.8, 8, 2.8, "blue"), box(b, -4.4, 12, -3.4, 4.4, 17.4, 4, "c_night"), box(b, -3.6, 12.4, -3.6, 3.6, 15.4, -3, "black")
for x in (-1, 1):
    c, d = sorted((3.8 * x, 6 * x))
    box(b, c, 14.6, -3.6, d, 17, 0.6, "steel"), box(bone(f"glow_lamp{x}"), c + 0.2, 14.9, -3.9, d - 0.2, 16.7, -3.5, "glow_cyan")
save("cave_shell", 0.52, (0, 22, 205), **UPRIGHT)
b = bone("shell")
box(b, -5, 1, -3, 5, 12, 3, "c_foil"), box(b, -5.2, 0.4, -3.2, 5.2, 1.8, 3.2, "red"), box(b, -7.8, 2.6, -2.4, -5, 11.6, 2.4, "c_foil"), box(b, 5, 2.6, -2.4, 7.8, 11.6, 2.4, "c_foil"), box(b, -4.8, 12, -4, 4.8, 18, 4.4, "c_foil"), box(b, -3.4, 13, -4.6, 3.4, 16.4, -3.8, "visor"), box(b, -5.2, 17, -5, 5.2, 18.6, 4.6, "c_foil")
save("lava_shell", 0.52, (0, 22, 205), **UPRIGHT)
b = bone("pack")
box(b, -5, 2, -3, 5, 9, 3, "c_canvas"), box(b, -5.3, 0.6, -3.3, 5.3, 2.2, 3.3, "ember"), box(b, -5.15, 4.6, -3.15, 5.15, 5.8, 3.15, "orange"), box(b, -3.8, 9, -2, 3.8, 10.4, 2, "c_canvas"), box(b, 1.6, 6.4, -3.9, 3.8, 8, -3, "red"), box(b, -3.6, 2.6, -3.7, -2.4, 9.4, -3, "dark"), box(b, -0.4, 10.4, -0.6, 0.4, 11.8, 0.6, "steel")
save("reentry_pack", 0.5, (0, 26, 210))

for k, x in enumerate((-3.6, 3.6)):
    b = bone(f"boot{k}")
    box(b, x - 2.4, 1.6, -1.6, x + 2.4, 10, 3.6, "steel"), box(b, x - 2.5, 1.6, -5, x + 2.5, 5, 3.7, "dark"), box(b, x - 2.8, 0, -5.4, x + 2.8, 1.8, 4, "red"), box(b, x - 2.7, 9.2, -1.9, x + 2.7, 10.8, 3.9, "alu"), box(b, x - 1.4, 5, -2.4, x + 1.4, 8.6, -1.4, "copper")
    box(bone(f"glow_{k}"), x - 2.55, 6.4, -0.4, x + 2.55, 7.6, 2.4, "glow_cyan")
save("magnetic_boots", 0.45, (0, 28, 215))

b = bone("pack")
box(b, -4, 4, -2.4, 4, 13, 2.4, "alu"), box(b, -4.3, 11, -2.7, 4.3, 12.4, 2.7, "steel"), box(b, -2.6, 6, -3.2, 2.6, 10.4, -2.2, "dark"), box(b, -3.4, 13, -1.4, -1.6, 14.4, 1.4, "dark"), box(b, 1.6, 13, -1.4, 3.4, 14.4, 1.4, "dark")
for x in (-4.9, 4.9):
    b = bone(f"jet{x}", pivot=(x, 0, 0), turn=None)
    for y0, y1, w, t in ((5, 11, 1.5, "steel"), (3, 5, 1.1, "dark"), (1, 3.2, 1.7, "nozzle")):
        box(b, x - w, y0, -w, x + w, y1, w, t)
b = bone("glow_core")
box(b, -1.8, 6.8, -3.5, 1.8, 9.6, -3, "glow_violet"), box(b, -6, 0.4, -1.1, -3.8, 1.2, 1.1, "glow_violet"), box(b, 3.8, 0.4, -1.1, 6, 1.2, 1.1, "glow_violet")
save("blink_thruster", 0.5, (0, 24, 205))

b = bone("hand")
box(b, -3.6, 4, -1.8, 3.6, 10, 1.8, "steel"), box(b, -3.9, 0, -2.1, 3.9, 3, 2.1, "yellow"), box(b, -3.4, 2.8, -1.6, 3.4, 4.4, 1.6, "dark")
for k, (x, h) in enumerate(((-2.8, 13), (-0.95, 14.2), (0.95, 14), (2.8, 12.6))):
    box(b, x - 0.8, 10, -1.1, x + 0.8, h, 1.1, "dark"), box(b, x - 0.9, h - 2.6, -1.2, x + 0.9, h - 1.6, 1.2, "brass")
box(b, 3.4, 5, -1, 5.4, 9.4, 1, "dark")
g = bone("glow_tips")
for x, h in ((-2.8, 13), (-0.95, 14.2), (0.95, 14), (2.8, 12.6)):
    box(g, x - 0.6, h - 0.1, -0.8, x + 0.6, h + 0.7, 0.8, "glow_cyan")
box(g, -2, 6, -2.1, 2, 8, -1.7, "glow_cyan")
save("static_gloves", 0.45, (-12, 22, 205), **UPRIGHT)

b = bone("beacon")
box(b, -4, 0, -4, 4, 1.4, 4, "dark"), box(b, -3.2, 1.4, -3.2, 3.2, 7, 3.2, "orange"), box(b, -3.35, 4.4, -3.35, 3.35, 5.6, 3.35, "white"), box(b, -1.8, 2, -3.7, 1.8, 3.8, -3, "screen"), ring(b, 7, 8.2, 2, 2, "t_steel", "steel"), box(b, -0.4, 8, -0.4, 0.4, 13, 0.4, "steel")
box(b, 2.2, 7, 1.4, 2.8, 15, 2, "alu")
b = bone("glow_lamp")
box(b, -1.2, 12, -1.2, 1.2, 14.4, 1.2, "glow_red")
save("rescue_beacon", 0.45, (0, 26, 215))

carrier = json.loads((OUT / "rigs/carrier.json").read_text())
stage = [b for b in carrier["bones"] if b["name"] == "stage"]
save("satellite_carrier", 0.6, (-38, 22, 205), rig={**carrier, "bones": stage}, **HUG)

b = bone("kit", pivot=(0, 0, 0))  # a station, packed
box(b, -5, 2, -3.6, 5, 9.4, 3.6, "white"), box(b, -5.2, 5, -3.8, 5.2, 6.6, 3.8, "orange"), box(b, -2, 2.6, -4.4, 2, 8.6, -3.4, "steel"), box(b, -1.2, 9.4, -1.2, 1.2, 11, 1.2, "dark"), box(b, -3.4, 0.6, -2.6, 3.4, 2.2, 2.6, "dark")
for x in (-7.6, 5.2):
    for k in range(3):
        box(b, x + k * 0.9 - 0.1, 2.4, -3, x + k * 0.9 + 0.5, 9, 3, "solar")
box(bone("glow_port"), -1, 5.8, -4.6, 1, 7.8, -4.2, "glow_cyan")
save("station_kit", 0.5, (0, 28, 210))

b = bone("bearing", pivot=(0, 0, 0), turn=(90, 0, 0))
for k in range(12):
    box(b, 4.7, -1.6, -1.75, 6.4, 1.6, 1.75, "shell", (0, 30 * k, 0))
    if k % 2 == 0:
        box(b, 3.4, -1.1, -0.8, 4.8, 1.1, 0.8, "gold", (0, 30 * k, 0))
ring(b, -1.5, 1.5, 3.5, 3.5, "t_dark", "dark", "dark", 12)
b = bone("glow_heart", pivot=(0, 0, 0), turn=(90, 0, 0))
ring(b, -1.9, 1.9, 1.5, 1.5, "glow_red", "glow_red", "glow_red")
save("crab_bearing", 0.42, (0, 18, 205))

b = bone("case")
box(b, -6, 0, -4, 6, 5.6, 4, "gold"), box(b, -6.2, 5.6, -4.2, 6.2, 9, 4.2, "shell"), box(b, -6.3, 4.9, -4.3, 6.3, 5.9, 4.3, "dark"), box(b, -4.6, -0.1, -4.35, -3.2, 9.15, 4.35, "steel"), box(b, 3.2, -0.1, -4.35, 4.6, 9.15, 4.35, "steel"), box(b, -1.6, 9, -0.6, 1.6, 10.4, 0.6, "dark"), box(b, -1.5, 4, -4.8, 1.5, 7, -4, "brass")
box(b, -7.4, 3, -3, -6, 8, -1.4, "red"), box(b, 6, 3, -3, 7.4, 8, -1.4, "red")  # two claws hold it shut
box(bone("glow_lock"), -0.7, 4.8, -5, 0.7, 6.2, -4.6, "glow_red")
save("crab_relic_case", 0.5, (0, 28, 215))

s.save(OUT / "textures/entity/items.png")
for made in MADE:  # no flat picture is left of them
    (OUT / f"textures/item/{made[0]}.png").unlink(missing_ok=True)


def draw(name, rig, V, slot, off, mid, unit, size):
    """One slot, drawn with size pixels to its side."""
    tex = np.asarray(Image.open(OUT / rig["texture"].split(":")[1]).convert("RGBA")).astype(float)
    img, depth = np.zeros((size, size, 4)), np.full((size, size), -1e9)
    k = slot * size / unit
    for c, uv, glow in solve(rig):
        S = [V @ (np.array(p) - mid) * k for p in c]
        n = np.cross(S[2] - S[0], S[3] - S[1])
        if n[2] <= 0:
            continue
        n = n / np.linalg.norm(n)
        light = 1 if glow else min(1, 0.45 + 0.65 * max(0, n @ np.array([-0.35, 0.75, 0.55])))
        S = [(size / 2 + p[0] + off[0] * size / 16, size / 2 - p[1] - off[1] * size / 16, p[2]) for p in S]
        for tri in ((0, 1, 2), (0, 2, 3)):
            q, t = [S[i] for i in tri], [uv[i] for i in tri]
            d = (q[1][1] - q[2][1]) * (q[0][0] - q[2][0]) + (q[2][0] - q[1][0]) * (q[0][1] - q[2][1])
            if abs(d) < 1e-9:
                continue
            xs, ys = np.meshgrid(np.arange(size), np.arange(size))
            a = ((q[1][1] - q[2][1]) * (xs + .5 - q[2][0]) + (q[2][0] - q[1][0]) * (ys + .5 - q[2][1])) / d
            b = ((q[2][1] - q[0][1]) * (xs + .5 - q[2][0]) + (q[0][0] - q[2][0]) * (ys + .5 - q[2][1])) / d
            e = 1 - a - b
            z = a * q[0][2] + b * q[1][2] + e * q[2][2]
            ok = (a >= -1e-6) & (b >= -1e-6) & (e >= -1e-6) & (z > depth)
            u, v = (np.clip((a * t[0][i] + b * t[1][i] + e * t[2][i]).astype(int), 0, tex.shape[1 - i] - 1) for i in (0, 1))
            col = tex[v, u]
            ok &= col[..., 3] > 25
            img[ok] = np.concatenate([col[ok][:, :3] * light, np.full((ok.sum(), 1), 255)], 1)
            depth[ok] = z[ok]
    return Image.fromarray(img.clip(0, 255).astype(np.uint8))


if len(sys.argv) > 1:
    sheet = Image.new("RGB", (8 * 200, 5 * 250), (72, 74, 84))
    for i, (name, rig, V, slot, off, mid, unit, n) in enumerate(MADE):
        x, y = i % 8 * 200, i // 8 * 250
        big, small = draw(name, rig, V, slot, off, mid, unit, 190), draw(name, rig, V, slot, off, mid, unit, 32)
        sheet.paste(big, (x + 5, y), big), sheet.paste(small, (x + 5, y + 200), small)
        print(name, n)
    sheet.save(pathlib.Path(sys.argv[1]) / "items3d.png")
