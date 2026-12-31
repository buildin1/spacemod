"""Small helpers for drawing pixel textures from code, so that every picture in the mod is our own and can be redrawn."""
import random

from PIL import Image


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def shade(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c[:3]) + (c[3],)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


class Sheet:
    def __init__(self, w, h, seed=1):
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.px = self.im.load()
        self.r = random.Random(seed)
        self.w, self.h = w, h

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = c

    def mul(self, x, y, k):
        if 0 <= x < self.w and 0 <= y < self.h and self.px[x, y][3]:
            self.px[x, y] = shade(self.px[x, y], k)

    def fill(self, x, y, w, h, c, grain=0.0):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.set(i, j, shade(c, 1 + self.r.uniform(-grain, grain)) if grain else c)

    def line(self, x, y, w, h, k):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.mul(i, j, k)

    def save(self, path):
        self.im.save(path, optimize=True)
