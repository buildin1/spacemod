"""Skins for creatures in the way the game's own are drawn: 16 pixels to a block, every side of every box with its own place on the
sheet, a few flat steps of colour and no noise. Steps go from shadow to light and change their hue on the way."""
import json
import random

from PIL import Image

from pixels import rgb

STEPS = {  # shadow, low, middle, light, edge
    "paint": ("6b3f12", "96601a", "c08a26", "d9a83a", "f0c95c"),
    "metal": ("343a44", "525a66", "737d89", "959fa8", "bcc5ca"),
    "dark": ("15171d", "23272f", "353b45", "4a525e", "66707c"),
    "rust": ("3f1d16", "5f2f1c", "824426", "a25c31", "c27f47"),
    "drill": ("4a505a", "6d7680", "969fa7", "bfc7cb", "eef2f2"),
    "rubber": ("101114", "1a1b20", "26282e", "34373e", "464a52"),
    "stone": ("4c4b50", "626167", "7b7a7f", "939297", "aeadb0"),
    "ore": ("2a2f3a", "3d4a5c", "5a7690", "86aec6", "c9eaf2"),
    "glow": ("a83412", "d9571a", "f58a2c", "ffc04f", "fff0b8"),
    "lamp": ("e08a30", "f6b04a", "ffd67a", "ffefb4", "ffffff"),
    "black": ("121318", "191a20", "22242b", "2d3038", "3b3f48"),
}
STEPS = {k: [rgb(c) for c in v] for k, v in STEPS.items()}


class Face:
    """One side of a box. Every cell has a material and a step from 0 to 4."""

    def __init__(self, w, h, mat, seed):
        self.w, self.h, self.r = w, h, random.Random(seed)
        self.m = [[mat] * w for _ in range(h)]
        self.s = [[2] * w for _ in range(h)]

    def put(self, x, y, mat=None, step=None, add=0):
        if 0 <= x < self.w and 0 <= y < self.h:
            if mat:
                self.m[y][x] = mat
            if step is not None:
                self.s[y][x] = step
            self.s[y][x] = max(0, min(4, self.s[y][x] + add))

    def area(self, x, y, w, h, mat=None, step=None, add=0):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.put(i, j, mat, step, add)

    def rim(self, x, y, w, h):
        """A raised plate: light falls on its upper and left edge."""
        self.area(x, y, w, 1, add=1), self.area(x, y + 1, 1, h - 2, add=1)
        self.area(x, y + h - 1, w, 1, add=-1), self.area(x + w - 1, y + 1, 1, h - 2, add=-1)
        if w > 3 and h > 3:
            self.put(x + w - 1, y, add=-1), self.put(x, y + h - 1, add=1)

    def sunk(self, x, y, w, h, mat, step=1):
        self.area(x, y, w, h, mat, step)
        self.area(x, y, w, 1, step=0), self.area(x, y, 1, h, step=0)
        self.area(x, y + h, w, 1, add=1)

    def streaks(self, x, y, w, h, often=0.05):
        """Short level marks, one step up or down, as on the game's own iron."""
        for _ in range(int(w * h * often)):
            i, j, n, d = x + self.r.randrange(max(1, w - 2)), y + self.r.randrange(h), self.r.choice((2, 2, 3, 4)), self.r.choice((1, -1))
            for k in range(n):
                if i + k < x + w and self.s[j][i + k] == 2:
                    self.put(i + k, j, add=d)

    def rivet(self, x, y):
        self.put(x, y, step=4), self.put(x + 1, y + 1, step=0)

    def rust(self, x, y, n):
        """A patch of it that grows from a place and runs down."""
        cells = {(x, y)}
        for _ in range(n * 6):
            a, b = self.r.choice(sorted(cells))
            i, j = self.r.choice(((1, 0), (-1, 0), (0, 1), (1, 0), (-1, 0), (0, -1)))
            if 0 <= a + i < self.w and 0 <= b + j < self.h:
                cells.add((a + i, b + j))
            if len(cells) >= n:
                break
        for a, b in sorted(cells):
            inner = all((a + i, b + j) in cells for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            self.put(a, b, "rust", 1 if inner else 3 if (a, b - 1) not in cells else 2)
        for a in sorted({c[0] for c in cells})[::3]:
            b = max(c[1] for c in cells if c[0] == a)
            for k in range(1, self.r.randrange(2, 5)):
                self.put(a, b + k, "rust", 2)

    def hazard(self, x, y, w, h, wide=5):
        for j in range(h):
            for i in range(w):
                on = (i + x - j - y) // wide % 2
                self.put(x + i, y + j, "black" if on else "paint", 2 if on else 3)
        self.area(x, y, w, 1, add=1), self.area(x, y + h - 1, w, 1, add=-1)

    def text(self, x, y, rows, mat="black", step=1):
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c != " ":
                    self.put(x + i, y + j, mat, step)


def cuts(n, size=16):
    """Plates of about 16 pixels that fill n, whole pixels each, the same from both ends."""
    k = max(1, round(n / size))
    a = [round(i * n / k) for i in range(k + 1)]
    return list(zip(a, (q - p for p, q in zip(a, a[1:]))))


def plates(f, wx=16, hy=16, rivets=True, worn=0.5):
    for y, h in cuts(f.h, hy):
        for x, w in cuts(f.w, wx):
            f.streaks(x + 1, y + 1, max(1, w - 2), max(1, h - 2))
            f.rim(x, y, w, h)
            if rivets and w >= 9 and h >= 9:
                for a, b in ((2, 2), (w - 4, 2), (2, h - 4), (w - 4, h - 4)):
                    f.rivet(x + a, y + b)
            if f.r.random() < worn and w * h > 60:
                f.rust(x + f.r.choice((0, w - 1, w // 2)), y + h - 1 - f.r.randrange(3), f.r.randrange(6, 15))


class Skin:
    """A rig and the sheet that goes with it."""

    def __init__(self, size):
        self.size, self.im = size, Image.new("RGBA", (size, size), (0, 0, 0, 0))
        self.x = self.y = self.row = 0
        self.seen, self.bones, self.want = {}, [], []

    def bone(self, name, pivot=(0, 0, 0), parent=None, turn=None):
        self.bones.append({"name": name, "pivot": list(pivot), "shapes": [], **({"parent": parent} if parent else {}), **({"turn": list(turn)} if turn else {})})
        return self

    def box(self, a, b, look, sides=None, key=None):
        """{@code look} is a material or a function that draws on a Face and is told which side it is: south north east west up down."""
        a, b = [min(p, q) for p, q in zip(a, b)], [max(p, q) for p, q in zip(a, b)]
        dx, dy, dz = (max(1, round(q - p)) for p, q in zip(a, b))
        shape = {"from": a, "to": b, "uv": None}
        self.bones[-1]["shapes"].append(shape)
        self.want.append((shape, look, sides or {}, key, (dx, dy, dz)))
        return self

    def _place(self, w, h):
        if self.x + w > self.size:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        at = self.x, self.y
        self.x += w
        self.row = max(self.row, h)
        assert self.y + h <= self.size, "the sheet is full"
        return at

    def pack(self):
        names, todo = ("south", "north", "east", "west", "up", "down"), {}
        for shape, look, sides, key, (dx, dy, dz) in self.want:
            shape["uv"] = []
            for n, (w, h) in zip(names, ((dx, dy), (dx, dy), (dz, dy), (dz, dy), (dx, dz), (dx, dz))):
                how = sides.get(n, look)
                label = how if isinstance(how, str) else how.__name__
                one = "side" if n in ("south", "north", "east", "west") and how is look and not getattr(how, "turns", False) else n
                todo.setdefault((label, key, w, h, one), (how, n, []))[2].append(shape["uv"])
                shape["uv"].append(None)
                todo[(label, key, w, h, one)][2][-1] = (shape["uv"], len(shape["uv"]) - 1)
        for i, ((label, key, w, h, one), (how, n, where)) in enumerate(sorted(todo.items(), key=lambda q: (-q[0][3], -q[0][2], str(q[0])))):
            f = Face(w, h, how if isinstance(how, str) else "metal", i * 7919 + 5)
            if isinstance(how, str):
                plates(f, rivets=min(w, h) >= 12)
            else:
                how(f, n)
            x, y = self._place(w, h)
            for j in range(h):
                for k in range(w):
                    self.im.putpixel((x + k, y + j), STEPS[f.m[j][k]][f.s[j][k]])
            for uv, k in where:
                uv[k] = (x, y, w, h)
        for shape, *_ in self.want:
            shape["uv"] = [v for q in shape["uv"] for v in q]
        return self

    def save(self, rig, texture, name):
        self.pack()
        self.im.save(texture, optimize=True)
        rig.write_text(json.dumps({"format_version": 1, "texture": name, "texture_size": [self.size, self.size], "bones": self.bones}, indent=1) + "\n")
        return sum(1 for p in self.im.getdata() if p[3]) / self.size ** 2
