#!/usr/bin/env python3
"""Draws the machines. Run from anywhere: tools/art/machines.py [folder for pictures to look at]

All of them share one sheet of 8 by 8 tiles. What stands still becomes a block model, what moves becomes a skeleton that the game draws
into it. Lengths are pixels, 16 to a block, counted from the lower north-west corner; the front looks north, that is to z = 0.
"""
import json
import math
import pathlib
import sys

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
NS = "stellar_industries:"
SIZE = 128
s = Sheet(SIZE, SIZE, 41)
ALU, STEEL, DARK, BLACK, ORANGE, YELLOW = rgb("c3cad0"), rgb("747d86"), rgb("3a4047"), rgb("191b1f"), rgb("d9622b"), rgb("e7b43a")
COPPER, BRASS, IRON, STONE, GREEN, CYAN, RED = rgb("c9734a"), rgb("c9a24b"), rgb("aeb5bb"), rgb("83817d"), rgb("6fe08a"), rgb("58c9ec"), rgb("e4503c")
TILES = {}


def tile(name):
    n = len(TILES)
    TILES[name] = (n % 8 * 16, n // 8 * 16)
    return TILES[name]


def plain(name, c, grain=0.03, seams=(), edge=True, rivets=False):
    x, y = tile(name)
    s.fill(x, y, 16, 16, c, grain)
    if edge:
        s.line(x, y, 16, 1, 1.12), s.line(x, y, 1, 16, 1.06), s.line(x, y + 15, 16, 1, 0.76), s.line(x + 15, y, 1, 16, 0.84)
    if edge:  # used: dirt gathers at the bottom, tools have slipped, paint is gone at the corners
        for k in range(4):
            s.line(x, y + 11 + k, 16, 1, 0.985 - 0.022 * k)
        for _ in range(3):
            a, b, n = s.r.randrange(2, 11), s.r.randrange(2, 13), s.r.randrange(2, 5)
            for i in range(n):
                s.mul(x + a + i, y + b + i // 2, 1.07), s.mul(x + a + i, y + b + i // 2 + 1, 0.94)
        for a, b in ((0, 1), (1, 0), (15, 14), (14, 15), (0, s.r.randrange(4, 12)), (s.r.randrange(4, 12), 0)):
            s.set(x + a, y + b, mix(s.px[x + a, y + b], rgb("6a4f3c"), 0.25))
    for k in seams:
        s.line(x, y + k, 16, 1, 0.78), s.line(x, y + k + 1, 16, 1, 1.08)
    if rivets:
        for a, b in ((2, 2), (13, 2), (2, 13), (13, 13)):
            s.set(x + a, y + b, shade(c, 0.6)), s.set(x + a, y + b - 1, shade(c, 1.24)), s.mul(x + a, y + b + 1, 0.86), s.mul(x + a, y + b + 2, 0.94)
    return x, y


plain("alu", ALU, rivets=True)
plain("alu_seam", ALU, seams=(7,), rivets=True)
plain("steel", STEEL, 0.04, rivets=True)
plain("dark", DARK, 0.05)
x, y = plain("hazard", YELLOW, 0.03, edge=False)
for j in range(16):
    for i in range(16):
        if (i + j) // 3 % 2:
            s.set(x + i, y + j, shade(BLACK, s.r.uniform(0.95, 1.2)))
x, y = plain("vent", shade(ALU, 0.94), rivets=False)
for j in range(3, 13, 2):
    s.fill(x + 2, y + j, 12, 1, BLACK), s.line(x + 2, y + j + 1, 12, 1, 1.1)
x, y = plain("inside", rgb("24272c"), 0.08, edge=False)
for i in range(0, 16, 4):
    s.line(x + i, y, 1, 16, 0.75)
x, y = plain("orange", ORANGE, 0.04)

x, y = tile("glass")  # only a frame and a glint
for i in range(16):
    for a, b in ((i, 0), (i, 15), (0, i), (15, i)):
        s.set(x + a, y + b, shade(STEEL, 1.1 if a == 0 or b == 0 else 0.8))
for i in range(4):
    s.set(x + 3 + i, y + 7 - i, rgb("e8f6fb")), s.set(x + 9 + i, y + 12 - i, rgb("cfe9f2"))
x, y = plain("coil", COPPER, 0.04, edge=False)
for j in range(16):
    s.line(x, y + j, 16, 1, (1.18, 1.0, 0.62)[j % 3])
x, y = plain("rubber", rgb("26282c"), 0.12, edge=False)
for j in range(0, 16, 4):
    s.line(x, y + j, 16, 1, 0.7)
plain("iron", IRON, 0.05)
plain("brass", BRASS, 0.05)
x, y = plain("shaft", IRON, 0.02, edge=False)
for i, k in enumerate((0.6, 0.8, 1.05, 1.22, 1.1, 0.95, 0.8, 0.62) * 2):
    s.line(x + i, y, 1, 16, k)
x, y = plain("teeth", shade(STEEL, 0.9), 0.05, edge=False)
for j in range(16):
    for i in range(16):
        if (i + 2 * (j // 4 % 2)) % 4 < 2 and j % 4 in (1, 2):
            s.set(x + i, y + j, shade(IRON, 1.05 if j % 4 == 1 else 0.8))
x, y = plain("cobble", STONE, 0.08, edge=False)
for _ in range(13):
    a, b = s.r.randrange(16), s.r.randrange(16)
    for i in range(4):
        s.mul(x + (a + i) % 16, y + b, 0.7), s.mul(x + a, y + (b + i) % 16, 0.74)

for name, c in (("glow_hot", rgb("ffb14a")), ("glow_white", rgb("fff3d6")), ("glow_cyan", rgb("8fe6ff")), ("glow_green", GREEN), ("glow_red", rgb("ff5a42")), ("glow_amber", rgb("ffc247"))):
    x, y = tile(name)
    for j in range(16):
        for i in range(16):
            d = math.hypot(i % 8 - 3.5, j % 8 - 3.5) / 5
            s.set(x + i, y + j, shade(mix(rgb("ffffff"), c, min(1, 0.35 + d)), s.r.uniform(0.95, 1.03)))
x, y = tile("fire")
for i in range(16):
    top = 3 + round(5 * abs(math.sin(i * 0.9)) + s.r.random() * 3)
    for j in range(16):
        if j >= top:
            t = (j - top) / (15 - top + 0.01)
            s.set(x + i, y + j, mix(rgb("ff6a1e"), rgb("ffe48a"), t))
x, y = plain("solar", rgb("15274f"), 0.05, edge=False)
for j in range(16):
    for i in range(16):
        if i % 8 in (0,) or j % 8 in (0,):
            s.set(x + i, y + j, rgb("9fb0c6"))
        elif (i - j) % 8 in (2, 3):
            s.mul(x + i, y + j, 1.5)
        elif j % 2 == 0:
            s.mul(x + i, y + j, 1.15)

x, y = plain("screen", DARK, 0.03)  # a display with a curve and three lamps
s.fill(x + 2, y + 2, 12, 8, rgb("0e2a36"))
for i in range(12):
    s.set(x + 2 + i, y + 6 - round(2.4 * math.sin(i * 0.75)), CYAN)
s.fill(x + 2, y + 9, 12, 1, rgb("1d4a5c"))
for i, c in enumerate((GREEN, YELLOW, RED)):
    s.fill(x + 3 + 4 * i, y + 12, 2, 2, c)
x, y = plain("gauge", ALU, 0.02)
for j in range(16):
    for i in range(16):
        d = math.hypot(i - 7.5, j - 7.5)
        if d < 7:
            s.set(x + i, y + j, shade(BLACK, 1.4) if d > 5.8 else rgb("f1ead8"))
            a = math.degrees(math.atan2(j - 7.5, i - 7.5))
            if 4.4 < d <= 5.8 and not 45 < a < 135:
                s.set(x + i, y + j, RED if -50 < a <= 45 else rgb("4a4f55"))
x, y = plain("leafy", rgb("3f7d3a"), 0.12, edge=False)
for _ in range(40):
    s.set(x + s.r.randrange(16), y + s.r.randrange(16), rgb("76b85a"))
x, y = plain("filter", rgb("d9d3c2"), 0.03, edge=False)
for i in range(16):
    s.line(x + i, y, 1, 16, (1.05, 0.92, 0.8, 0.95)[i % 4])
x, y = tile("bubble")  # round and hollow
for j in range(16):
    for i in range(16):
        d = math.hypot(i - 7.5, j - 7.5)
        if 5.6 < d < 7.4:
            s.set(x + i, y + j, rgb("d8f5ff"))
s.fill(x + 4, y + 4, 2, 2, rgb("ffffff"))
x, y = plain("liquid", rgb("ffffff"), 0.05, edge=False)  # takes the colour of what is in the tank
for j in range(16):
    for i in range(16):
        s.mul(x + i, y + j, 0.9 + 0.1 * math.sin(i * 0.8 + math.sin(j * 0.9) * 1.6))
x, y = plain("belt", rgb("2d3035"), 0.06, edge=False)
for i in range(0, 16, 4):
    s.line(x + i, y, 1, 16, 1.5)
x, y = plain("board", rgb("1f6b4a"), 0.05)
for a, b, w, h in ((2, 3, 9, 1), (10, 3, 1, 6), (4, 7, 1, 6), (4, 12, 8, 1), (6, 6, 3, 3)):
    s.fill(x + a, y + b, w, h, rgb("d8b45a"))
s.fill(x + 7, y + 7, 2, 2, BLACK)
x, y = plain("truss", rgb("b04a2c"), 0.05, edge=False)
for j in range(16):
    for i in range(16):
        if not (i % 8 in (0, 7) or j % 8 in (0,) or i % 8 == j % 8 or i % 8 == 7 - j % 8):
            s.px[x + i, y + j] = (0, 0, 0, 0)
x, y = tile("beam")  # light, for lasers and sparks
s.fill(x, y, 16, 16, rgb("bff6ff"))
assert len(TILES) <= 64

SIDES = ("south", "north", "east", "west", "up", "down")  # as in Rig.java


def uv_on(side, a, b, m):
    """The piece of the tile that lies there, so that seams run on from one box to the next."""
    x0, y0, z0, x1, y1, z1 = *a, *b
    h = {"south": (x0, x1), "north": (16 - x1, 16 - x0), "east": (16 - z1, 16 - z0), "west": (z0, z1), "up": (x0, x1), "down": (x0, x1)}[side]
    v = (16 - y1, 16 - y0) if side in ("south", "north", "east", "west") else (z0, z1) if side == "up" else (16 - z1, 16 - z0)

    def fit(p):
        lo, hi = p
        n = min(16, hi - lo)
        lo = max(0, min(16 - n, lo % 16 if lo % 16 + n <= 16 else 16 - n))
        return lo, lo + n
    (u0, u1), (v0, v1) = fit(h), fit(v)
    tx, ty = TILES[m]
    return tx + u0, ty + v0, u1 - u0, v1 - v0


class Machine:
    def __init__(self, name):
        self.name, self.still, self.bones = name, [], []

    def box(self, a, b, m, **other):
        """other: another tile for one side, or None for no side at all."""
        self.still.append((a, b, {side: other.get(side, m) for side in SIDES}))
        return self

    def bone(self, name, pivot, parent=None):
        self.bones.append({"name": name, "pivot": [pivot[0] - 8, pivot[1], pivot[2] - 8], "shapes": [], "boxes": [], **({"parent": parent} if parent else {})})
        return self

    def add(self, a, b, m, turn=None):
        """A box of the last bone. With a turn it is turned around its own middle."""
        bone = self.bones[-1]
        w, h = max(b[0] - a[0], b[2] - a[2]), b[1] - a[1]
        tx, ty = TILES[m]
        d = {"from": [a[0] - 8, a[1], a[2] - 8], "to": [b[0] - 8, b[1], b[2] - 8], "uv": [tx, ty, min(16, max(1, w)), min(16, max(1, h if h >= 1 else 1))]}
        bone["shapes"].append(d)
        bone["boxes"].append((a, b, m))
        return self

    def cabinet(self, window=(2, 14, 3, 14), body="alu", floor="dark", depth=14, stripe=True):
        """A housing with a window at the front. Behind it is room for whatever moves."""
        x0, x1, y0, y1 = window
        self.box((0, 0, 0), (16, y0 - 1, 16), floor)
        self.box((0, y0 - 1, 1), (16, y0, 16), "steel")
        self.box((0, y0, 1), (x0, y1, 16), body, east="inside")
        self.box((x1, y0, 1), (16, y1, 16), body, west="inside")
        self.box((0, y1, 1), (16, 16, 16), body, down="inside")
        self.box((x0, y0, depth), (x1, y1, 16), body, north="inside")
        if stripe:
            self.box((0, y1 + 0.5, 0.6), (16, min(15.5, y1 + 1.5), 1), "orange")
        return self

    def lamp(self, x, y, z=0.5, size=1.6):
        """Four lamps in one place, of which the game shows one."""
        self.box((x - 0.3, y - 0.3, z), (x + size + 0.3, y + size + 0.3, z + 0.6), "dark")
        for k, m in (("run", "glow_green"), ("halt", "glow_red"), ("wait", "glow_amber")):
            self.bone("glow_lamp_" + k, (x + size / 2, y + size / 2, z)).add((x, y, z - 0.4), (x + size, y + size, z + 0.1), m)
        return self

    def save(self):
        def model(boxes):
            els = []
            for a, b, sides in boxes:
                faces = {}
                for side, m in sides.items():
                    if m:
                        u, v, w, h = uv_on(side, a, b, m)
                        k = 16 / SIZE
                        faces[side] = {"uv": [round(u * k, 4), round(v * k, 4), round((u + w) * k, 4), round((v + h) * k, 4)], "texture": "#t"}
                        edge = {"south": b[2] == 16, "north": a[2] == 0, "east": b[0] == 16, "west": a[0] == 0, "up": b[1] == 16, "down": a[1] == 0}[side]
                        if edge:
                            faces[side]["cullface"] = side
                els.append({"from": list(a), "to": list(b), "faces": faces})
            return {"parent": "minecraft:block/block", "textures": {"particle": NS + "block/machine_particle", "t": NS + "block/machines"}, "elements": els}
        moving = [(a, b, {side: m for side in SIDES}) for bone in self.bones for a, b, m in bone["boxes"] if min(a) >= -16 and max(b) <= 32 and not bone["name"].startswith("glow_lamp") and not bone.get("hidden")]
        for path, boxes in (("models/block/", self.still), ("models/item/", self.still + moving)):
            (OUT / path).mkdir(parents=True, exist_ok=True)
            (OUT / path / (self.name + ".json")).write_text(json.dumps(model(boxes)) + "\n")
        bones = [{k: v for k, v in b.items() if k not in ("boxes", "hidden")} for b in self.bones]
        (OUT / "rigs/machine").mkdir(parents=True, exist_ok=True)
        (OUT / f"rigs/machine/{self.name}.json").write_text(json.dumps({"format_version": 1, "texture": NS + "textures/block/machines.png", "texture_size": [SIZE, SIZE], "bones": bones}) + "\n")
        ALL.append(self)


ALL = []

# ---- the machines ---------------------------------------------------------------------------------------------
m = Machine("hand_press")
m.box((0, 0, 0), (16, 3, 16), "cobble").box((3, 3, 4), (13, 4, 12), "iron").box((1, 3, 6), (3, 11, 10), "steel").box((13, 3, 6), (15, 11, 10), "steel").box((1, 11, 5), (15, 12, 11), "steel")
m.bone("work", (8, 4.2, 8))
m.bone("head", (8, 9, 8)).add((4, 8, 5), (12, 10, 11), "iron").add((7, 10, 7), (9, 15, 9), "shaft")
m.bone("crank", (8, 14, 8), "head").add((7.4, 14, 7.4), (8.6, 15.4, 8.6), "dark").add((2, 14.2, 7.4), (14, 15.2, 8.6), "iron").add((2, 15.2, 7.3), (3.4, 17.6, 8.7), "orange").add((12.6, 15.2, 7.3), (14, 17.6, 8.7), "orange")
m.save()

m = Machine("coal_generator").cabinet((3, 13, 3, 9), "alu_seam")
for x in (4, 6, 8, 10, 11.4):
    m.box((x, 3, 1), (x + 0.6, 9, 1.6), "dark")
m.box((3, 3, 3), (13, 4, 13), "cobble").box((11, 16, 11), (14, 20, 14), "dark").box((10.6, 20, 10.6), (14.4, 21, 14.4), "steel").box((2, 10.4, 0.4), (7, 13.6, 1), "screen").lamp(12.6, 11.6)
m.bone("work", (8, 4.4, 7))
m.bone("glow_fire", (8, 4, 6)).add((3.4, 4, 5), (12.6, 9, 5.1), "fire").add((3.4, 4, 9), (12.6, 8.4, 9.1), "fire")
m.bone("wheel", (0, 8, 8)).add((-1.2, 3.4, 7.2), (-0.2, 12.6, 8.8), "steel").add((-1.2, 7.2, 3.4), (-0.2, 8.8, 12.6), "steel").add((-1.3, 6.8, 6.8), (0, 9.2, 9.2), "brass")
for a in range(4):
    dy, dz = (4.6, 0) if a == 0 else (-4.6, 0) if a == 1 else (0, 4.6) if a == 2 else (0, -4.6)
    m.add((-1.4, 7 + dy, 7 + dz), (-0.1, 9 + dy, 9 + dz), "dark")
m.save()

m = Machine("solar_panel")
m.box((5, 0, 5), (11, 1, 11), "dark").box((7, 1, 7), (9, 3.6, 9), "steel").box((0, 3.6, 0), (16, 4.4, 16), "alu", up="solar", down="vent")
m.save()

m = Machine("battery_box")
m.box((0, 0, 0), (16, 2, 16), "dark").box((1, 2, 1), (15, 14, 15), "alu_seam", north="inside").box((0, 14, 0), (16, 16, 16), "steel").box((0, 2, 0), (2, 14, 2), "steel").box((14, 2, 0), (16, 14, 2), "steel").box((0, 2, 14), (2, 14, 16), "steel").box((14, 2, 14), (16, 14, 16), "steel")
m.box((4, 16, 6), (6, 17, 10), "brass").box((10, 16, 6), (12, 17, 10), "brass")
for i in range(4):
    x = 3 + i * 2.7
    m.box((x, 3, 0.8), (x + 1.9, 13, 1), "dark")
    m.bone(f"glow_bar_{i + 1}", (x + 1, 3.2, 0.7)).add((x + 0.2, 3.2, 0.3), (x + 1.7, 12.8, 0.8), "glow_cyan")
m.save()

m = Machine("electric_press").cabinet((2, 14, 4, 12)).lamp(12.8, 13.2, 0.2)
m.box((2, 13.1, 0.4), (7, 15.6, 1), "hazard").box((4, 4, 3), (12, 5.4, 12), "iron").box((1.6, 4, 3), (2.6, 12, 4), "shaft").box((13.4, 4, 3), (14.4, 12, 4), "shaft")
m.bone("work", (8, 5.6, 7.5))
m.bone("head", (8, 11, 7.5)).add((3.4, 9.6, 3.4), (12.6, 11.4, 11.6), "steel").add((4, 9, 4), (12, 9.6, 11), "iron").add((6, 11.4, 6), (10, 16, 10), "shaft")
m.save()

m = Machine("crusher").cabinet((2, 14, 3, 10), "alu_seam").lamp(12.8, 11.4, 0.2)
m.box((2, 11.2, 0.4), (8, 13.4, 1), "hazard").box((2, 16, 2), (14, 18, 3), "steel").box((2, 16, 13), (14, 18, 14), "steel").box((2, 16, 3), (3, 18, 13), "steel").box((13, 16, 3), (14, 18, 13), "steel").box((3, 16, 3), (13, 16.2, 13), "inside")
m.bone("work", (8, 9.5, 7.5))
for side, x in (("l", 5.2), ("r", 10.8)):
    m.bone("drum_" + side, (x, 7, 7.5)).add((x - 2, 5, 2.4), (x + 2, 9, 13), "teeth").add((x - 2.5, 6.3, 2.6), (x + 2.5, 7.7, 12.8), "steel").add((x - 0.7, 4.5, 2.6), (x + 0.7, 9.5, 12.8), "steel").add((x - 0.8, 6.2, 1.6), (x + 0.8, 7.8, 2.4), "brass")
m.save()

m = Machine("electric_furnace").cabinet((3, 13, 4, 11)).lamp(12.8, 12.8, 0.2)
m.box((3, 4, 3), (13, 4.6, 13), "dark").box((2.4, 12.6, 0.4), (8.4, 15.4, 1), "screen").box((4, 16, 4), (12, 16.6, 12), "vent")
m.bone("work", (8, 5.2, 7.5))
m.bone("glow_coil", (8, 10, 8)).add((3.6, 9.4, 4), (12.4, 10.2, 4.8), "glow_hot").add((3.6, 9.4, 7), (12.4, 10.2, 7.8), "glow_hot").add((3.6, 9.4, 10), (12.4, 10.2, 10.8), "glow_hot").add((3.2, 5, 12.6), (12.8, 9, 13.2), "glow_hot")
m.bone("coil", (8, 10, 8)).add((3.4, 9.2, 4.2), (12.6, 10.4, 4.6), "coil").add((3.4, 9.2, 7.2), (12.6, 10.4, 7.6), "coil").add((3.4, 9.2, 10.2), (12.6, 10.4, 10.6), "coil")
m.save()

m = Machine("arc_furnace").cabinet((2, 14, 3, 12), "steel").lamp(12.8, 13.2, 0.2)
m.box((2, 13, 0.4), (9, 15.6, 1), "hazard").box((3, 3, 3), (13, 4, 13), "cobble").box((3, 4, 3), (4.4, 7, 13), "cobble").box((11.6, 4, 3), (13, 7, 13), "cobble").box((4.4, 4, 11.6), (11.6, 7, 13), "cobble").box((4.4, 4, 3), (11.6, 5.4, 4), "cobble")
m.bone("work", (8, 5, 7.5))
m.bone("glow_melt", (8, 4, 7.5)).add((4.4, 4, 4), (11.6, 5.6, 11.6), "glow_hot")
for i, (x, z) in enumerate(((6, 6), (10, 6), (8, 9.6))):
    m.bone(f"rod_{i + 1}", (x, 16, z)).add((x - 0.8, 8, z - 0.8), (x + 0.8, 19, z + 0.8), "dark").add((x - 1.2, 16, z - 1.2), (x + 1.2, 17, z + 1.2), "coil")
    m.bone(f"glow_arc_{i + 1}", (x, 8, z)).add((x - 0.35, 5.4, z - 0.35), (x + 0.35, 8, z + 0.35), "glow_white")
m.save()

m = Machine("circuit_fabricator").cabinet((1.5, 14.5, 4, 13)).lamp(13, 13.8, 0.2, 1.3)
m.box((2, 4, 3), (14, 5.4, 13), "belt").box((2, 14, 0.4), (7, 15.6, 1), "orange")
m.bone("work", (8, 5.6, 7.5))
m.bone("bridge", (8, 11, 8)).add((7, 10.6, 2.6), (9, 12, 13.4), "steel")
m.bone("arm", (8, 11, 7.5), "bridge").add((7.2, 7.4, 6.7), (8.8, 11.2, 8.3), "alu").add((7.6, 6.6, 7.1), (8.4, 7.4, 7.9), "brass")
m.bone("glow_beam", (8, 6.6, 7.5), "arm").add((7.85, 5.5, 7.35), (8.15, 6.7, 7.65), "beam")
m.save()

m = Machine("fluid_tank")
m.box((0, 0, 0), (16, 2, 16), "steel").box((0, 14, 0), (16, 16, 16), "steel").box((5, 0, 5), (11, 0.1, 11), "orange")
for x, z in ((0, 0), (14, 0), (0, 14), (14, 14)):
    m.box((x, 2, z), (x + 2, 14, z + 2), "alu")
m.box((2, 2, 0.8), (14, 14, 1), "glass").box((2, 2, 15), (14, 14, 15.2), "glass").box((0.8, 2, 2), (1, 14, 14), "glass").box((15, 2, 2), (15.2, 14, 14), "glass")
m.save()

m = Machine("refinery")
m.box((0, 0, 0), (16, 3, 16), "dark").box((0, 3, 8), (16, 5, 16), "steel").box((1, 5, 9), (7, 21, 15), "alu_seam").box((0.6, 9, 8.6), (7.4, 10, 15.4), "orange").box((0.6, 16, 8.6), (7.4, 17, 15.4), "steel").box((2, 21, 10), (6, 23, 14), "steel")
m.box((9, 5, 9), (15, 13, 15), "alu").box((8.6, 8, 8.6), (15.4, 9, 15.4), "steel").box((7, 11, 11), (9, 13, 13), "brass").box((4, 18, 6), (5, 19, 9), "brass").box((4, 3, 6), (5, 19, 7), "brass")
m.box((8, 3, 1), (15, 10, 7), "alu", north="screen").box((1, 3, 1), (7, 4, 7), "cobble").box((1, 4, 1), (1.6, 7, 7), "steel").box((6.4, 4, 1), (7, 7, 7), "steel").lamp(13, 10.6, 3)
m.bone("work", (4, 24, 12))
m.bone("glow_fire", (4, 4, 4)).add((1.8, 4, 3.6), (6.2, 8, 3.7), "fire").add((3.9, 4, 1.8), (4, 8, 6.2), "fire")
m.bone("wheel", (12, 14.6, 12)).add((9.6, 14.2, 11.5), (14.4, 15, 12.5), "orange").add((11.5, 14.2, 9.6), (12.5, 15, 14.4), "orange").add((11.6, 13, 11.6), (12.4, 14.4, 12.4), "iron")
m.bone("glow_flare", (4, 23, 12)).add((3, 23, 11.95), (5, 27, 12.05), "fire").add((3.95, 23, 11), (4.05, 27, 13), "fire")
m.save()

m = Machine("electrolyzer")
m.box((0, 0, 0), (16, 3, 16), "dark").box((0, 3, 13), (16, 16, 16), "alu_seam", north="inside").box((0, 14, 2), (16, 16, 13), "alu").box((0, 3, 1), (16, 4, 13), "steel").box((6.6, 4, 2.6), (9.4, 14, 4), "alu", north="vent").box((0, 14.4, 1.6), (16, 15.4, 2), "orange").lamp(7.2, 8, 2.1)
for x in (1.4, 9.6):
    m.box((x, 4, 3), (x + 5, 14, 3.2), "glass").box((x, 4, 7.8), (x + 5, 14, 8), "glass").box((x, 4, 3.2), (x + 0.2, 14, 7.8), "glass").box((x + 4.8, 4, 3.2), (x + 5, 14, 7.8), "glass").box((x + 2.2, 4, 5.2), (x + 2.8, 11, 5.8), "coil")
m.bone("work", (8, 17, 8))
for i in range(6):
    x = (2.6, 4.6, 3.4, 10.8, 12.8, 11.6)[i]
    m.bone(f"glow_bubble_{i + 1}", (x + 0.6, 5, 5.5)).add((x, 4.4, 4.2), (x + 1.2, 5.6, 4.3), "bubble")
m.save()

m = Machine("oxygen_collector")
m.box((0, 0, 0), (16, 2, 16), "dark").box((0, 2, 2), (16, 16, 16), "alu", north="filter").box((0, 2, 0), (16, 4, 2), "alu").box((0, 14, 0), (16, 16, 2), "alu", north="orange").box((0, 4, 0), (2, 14, 2), "alu").box((14, 4, 0), (16, 14, 2), "alu").lamp(13.4, 14.4, -0.2, 1.2)
m.box((3, 16, 3), (13, 17, 13), "vent")
m.bone("work", (8, 18, 8))
m.bone("fan", (8, 9, 1.2)).add((7, 8, 0.4), (9, 10, 1.8), "brass").add((7.4, 4.4, 0.9), (8.6, 13.6, 1.3), "steel").add((3.4, 8.4, 0.9), (12.6, 9.6, 1.3), "steel")
m.save()

m = Machine("oxygen_compressor")
m.box((0, 0, 0), (16, 3, 16), "dark").box((0, 3, 9), (16, 14, 16), "alu_seam").box((0, 3, 1), (3, 5, 9), "steel").box((0, 12, 8.6), (16, 13, 9), "orange").box((11, 3, 2), (15.4, 9, 9), "alu", north="gauge").lamp(12.4, 9.6, 6)
m.box((3, 3, 1.4), (10, 4, 8.4), "steel").box((3, 4, 7.8), (10, 12, 9), "alu", north="hazard")
m.bone("work", (6.5, 4.2, 5))
for i, x in enumerate((3, 9)):
    m.box((x, 14, 10), (x + 4, 15, 15), "steel")
    m.bone(f"piston_{i + 1}", (x + 2, 15, 12.5)).add((x + 1, 14, 11.5), (x + 3, 18, 13.5), "shaft").add((x + 0.4, 18, 10.9), (x + 3.6, 19, 14.1), "orange")
m.bone("needle", (13.2, 6, 1.8)).add((12.95, 5.8, 1.6), (13.45, 8.2, 1.8), "dark")
m.save()

m = Machine("oxygen_sealer").cabinet((3, 13, 4, 12), "alu").lamp(13.2, 13.2, 0.2)
m.box((3, 13.1, 0.4), (10, 15.5, 1), "screen").box((1, 16, 1), (15, 17, 2), "steel").box((1, 16, 14), (15, 17, 15), "steel").box((1, 16, 2), (2, 17, 14), "steel").box((14, 16, 2), (15, 17, 14), "steel").box((2, 16, 2), (14, 16.1, 14), "inside")
m.bone("work", (8, 5, 8))
m.bone("fan", (8, 16.6, 8)).add((7, 16.1, 7), (9, 17.4, 9), "brass").add((2.4, 16.4, 7.2), (13.6, 16.8, 8.8), "alu").add((7.2, 16.4, 2.4), (8.8, 16.8, 13.6), "alu")
m.bone("drum", (8, 8, 8)).add((5, 5, 5), (11, 11, 11), "filter").add((4.6, 7.4, 4.6), (11.4, 8.6, 11.4), "brass")
m.save()

m = Machine("oxygen_bubbler")
m.box((1, 0, 1), (15, 2, 15), "dark").box((2, 2, 2), (14, 6, 14), "alu", north="vent").box((1.6, 4.4, 1.6), (14.4, 5.4, 14.4), "orange").box((5, 6, 5), (11, 7, 11), "steel").lamp(12, 2.4, 1.6, 1.4)
m.bone("work", (8, 15, 8))
m.bone("ring", (8, 10.4, 8)).add((3, 9.9, 2.6), (13, 10.9, 3.6), "brass").add((3, 9.9, 12.4), (13, 10.9, 13.4), "brass").add((2.6, 9.9, 3), (3.6, 10.9, 13), "brass").add((12.4, 9.9, 3), (13.4, 10.9, 13), "brass")
m.bone("glow_orb", (8, 10.4, 8)).add((6, 8.4, 6), (10, 12.4, 10), "glow_cyan")
m.save()

m = Machine("fuel_pump")
m.box((0, 0, 0), (16, 2, 16), "hazard", up="dark").box((2, 2, 4), (14, 16, 14), "orange", up="steel", down="dark").box((3, 8, 3.4), (13, 15, 4), "alu", north="screen").box((1, 4, 6), (2, 14, 12), "steel").lamp(11.6, 5, 3.4)
m.bone("work", (8, 17, 8))
m.bone("reel", (15, 8, 9)).add((14, 4, 8), (16, 12, 10), "rubber").add((14, 7, 5), (16, 9, 13), "rubber").add((13.9, 5.4, 6.4), (16.1, 10.6, 11.6), "rubber").add((14, 7.2, 8.2), (16.4, 8.8, 9.8), "brass")
m.bone("needle", (5, 4.8, 3.6)).add((4.75, 4.6, 3.3), (5.25, 7, 3.6), "iron")
m.box((3, 2.8, 3.6), (7, 7, 4), "gauge")
m.save()

m = Machine("assembly_gantry")
m.box((0, 0, 0), (16, 3, 16), "hazard", up="dark").box((2, 3, 2), (14, 9, 14), "steel").box((3, 4, 1.4), (13, 8.4, 2), "screen").box((4, 9, 4), (12, 12, 12), "orange").lamp(12.4, 9.6, 3)
m.bone("work", (8, 13, 8))
for k in range(11):
    m.bone(f"mast_{k + 1}", (8, 12, 8)).add((5.5, 12 + 16 * k, 5.5), (10.5, 28 + 16 * k, 10.5), "truss")
m.bone("jib", (8, 188, 8)).add((6, 188, -26), (10, 192, 6), "truss").add((6, 188, 6), (10, 192, 18), "truss").add((5, 185, 14), (11, 191, 20), "dark").add((5, 186, 5), (11, 189, 11), "orange")
m.bone("cable", (8, 188, -24), "jib").add((7.7, 172, -24.3), (8.3, 188, -23.7), "rubber")
m.bone("hook", (8, 188, -24), "jib").add((6, 168, -26), (10, 172, -22), "orange").add((7.4, 165, -24.6), (8.6, 168, -23.4), "iron")
m.save()

m = Machine("suit_bench")
m.box((0, 0, 2), (2, 11, 4), "steel").box((14, 0, 2), (16, 11, 4), "steel").box((0, 0, 13), (2, 11, 15), "steel").box((14, 0, 13), (16, 11, 15), "steel").box((0, 11, 1), (16, 13, 16), "alu").box((0, 11.6, 0.6), (16, 12.6, 1), "orange").box((1, 3, 4), (15, 4, 14), "belt")
m.box((0.5, 13, 14.5), (15.5, 16, 15.5), "board").box((2, 4, 6), (6, 8, 11), "leafy").box((9, 4, 6), (14, 7, 12), "filter").lamp(13, 13.2, 13.4, 1.4)
m.bone("work", (6, 13.6, 7))
m.bone("spool", (12, 14.8, 5)).add((10.6, 13.2, 3.6), (13.4, 16.4, 6.4), "orange").add((11.4, 13, 4.4), (12.6, 17, 5.6), "brass")
m.bone("needle", (6, 14, 7)).add((3.4, 17.6, 6), (8.6, 19.6, 8), "steel").add((5.7, 14.2, 6.7), (6.3, 17.6, 7.3), "iron").add((3.4, 13, 13), (4.6, 19.6, 14), "steel").add((3.4, 18.6, 8), (4.6, 19.6, 13), "steel")
m.save()

(OUT / "textures/block").mkdir(parents=True, exist_ok=True)
s.save(OUT / "textures/block/machines.png")
s.im.crop((*TILES["alu"], TILES["alu"][0] + 16, TILES["alu"][1] + 16)).save(OUT / "textures/block/machine_particle.png")
print(len(ALL), "machines,", len(TILES), "tiles")

if len(sys.argv) > 1:  # everything on one picture, still parts and moving ones
    import subprocess
    from PIL import Image
    here, folder = pathlib.Path(__file__).parent, pathlib.Path(sys.argv[1])
    folder.mkdir(parents=True, exist_ok=True)
    cells = []
    for m in ALL:
        rig = json.loads((OUT / f"rigs/machine/{m.name}.json").read_text())
        for b in rig["bones"]:
            if b["name"] in ("glow_lamp_halt", "glow_lamp_wait"):
                b["shapes"] = []
        still = [{"from": [a[0] - 8, a[1], a[2] - 8], "to": [b[0] - 8, b[1], b[2] - 8], "faces": [list(uv_on(side, a, b, sides[side])) if sides[side] else None for side in SIDES]} for a, b, sides in m.still]
        rig["bones"].insert(0, {"name": "still", "pivot": [0, 0, 0], "shapes": still})
        (OUT / "rigs/preview_tmp.json").write_text(json.dumps(rig))
        subprocess.run([sys.executable, here / "preview.py", "preview_tmp", folder / (m.name + ".png"), "155", "--machine"], check=True)
        cells.append(Image.open(folder / (m.name + ".png")))
    (OUT / "rigs/preview_tmp.json").unlink()
    w, h = cells[0].size
    page = Image.new("RGB", (w * 6, h * 4))
    for i, c in enumerate(cells):
        page.paste(c, (i % 6 * w, i // 6 * h))
    page.save(folder / "all.png")
