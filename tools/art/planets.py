"""Maps of Earth and the Moon for the sky shader: six sides of a cube each, three in a row, every side with a border of one pixel.

Earth: land, how dry it is, clouds, towns.  Moon: dark seas, bright rings, and the slope of the craters along the two axes of the side,
so that the light can come from anywhere. The noise is the same as in space_sky.fsh.

python3 tools/art/planets.py [pixels of a side]
"""
import os, sys
import numpy as np
from PIL import Image

F = np.float32
OUT = os.path.join(os.path.dirname(__file__), '../../src/client/resources/assets/stellar_industries/textures/environment')
# the axes of each side: to the right, downwards in the picture, out of it
SIDES = [((0, 0, -1), (0, -1, 0), (1, 0, 0)), ((0, 0, 1), (0, -1, 0), (-1, 0, 0)), ((1, 0, 0), (0, 0, 1), (0, 1, 0)),
         ((1, 0, 0), (0, 0, -1), (0, -1, 0)), ((1, 0, 0), (0, -1, 0), (0, 0, 1)), ((-1, 0, 0), (0, -1, 0), (0, 0, -1))]


def fract(x):
    return x - np.floor(x)


def hash1(p):
    p = fract(p * np.array([.1031, .1030, .0973], F))
    p = p + np.sum(p * (p[..., [1, 0, 2]] + F(33.33)), -1, keepdims=True)
    return fract((p[..., 0] + p[..., 1]) * p[..., 2])


def hash3(p):
    p = fract(p * np.array([.1031, .1030, .0973], F))
    p = p + np.sum(p * (p[..., [1, 0, 2]] + F(33.33)), -1, keepdims=True)
    return fract((p[..., [0, 0, 1]] + p[..., [1, 0, 0]]) * p[..., [2, 1, 0]])


def noise(p):
    i = np.floor(p)
    f = p - i
    f = f * f * (F(3) - F(2) * f)
    r = 0
    for x in (0, 1):
        for y in (0, 1):
            for z in (0, 1):
                w = (f[..., 0] if x else 1 - f[..., 0]) * (f[..., 1] if y else 1 - f[..., 1]) * (f[..., 2] if z else 1 - f[..., 2])
                r = r + w * hash1(i + np.array([x, y, z], F))
    return r


def fbm(p, octaves):
    s, w = 0, F(.5)
    for _ in range(octaves):
        s = s + w * noise(p)
        p = p * F(2.03) + F(17.1)
        w *= F(.5)
    return s


def step(a, b, x):
    t = np.clip((x - F(a)) / F(b - a), 0, 1)
    return t * t * (F(3) - F(2) * t)


def mix(a, b, k):
    return a + (b - a) * k


def craters(n, scale):
    """The slope as a vector, and the dust thrown out."""
    p = n * F(scale)
    c0 = np.floor(p)
    slope, ring = np.zeros_like(n), np.zeros(n.shape[:-1], F)
    for x in (-1, 0, 1):
        for y in (-1, 0, 1):
            for z in (-1, 0, 1):
                c = c0 + np.array([x, y, z], F)
                h = hash3(c)
                m = c + F(.3) + F(.4) * h[..., [2, 0, 1]]
                r = F(.14) + F(.30) * h[..., 1] * h[..., 1]
                f = p - m
                f = f - n * np.sum(f * n, -1, keepdims=True)
                d = np.sqrt(np.sum(f * f, -1)) / r
                on = (h[..., 0] >= .40) & (d <= 1.7) & (np.abs(np.sqrt(np.sum(m * m, -1)) - F(scale)) < .5) # only those that lie on the ball
                s = np.where(d < 1, -d * d, (F(1.7) - d) * F(.66)) * on
                slope += (s / (r * np.maximum(d, F(.001))))[..., None] * f
                ring += (1 - step(1, 1.7, d)) * np.where(h[..., 2] > .8, F(.6), F(.1)) * on
    return slope, ring


def site(degrees):
    a = np.radians(degrees)
    return np.array([np.cos(a), np.sin(a), 0], F)


def earth(n, axes):
    s = n @ site(155)
    land = fbm(n * F(2.1) + F(.5), 8) + F(.03) * (fbm(n * F(34) + F(1.7), 5) - F(.47))
    land = mix(land, F(.56), step(.985, .9985, s) * F(.9))
    dry = mix(fbm(n * F(3.3) + F(11), 6), F(.40), step(.95, .99, s))
    warp = fbm(n * F(4) + F(9), 3)
    cloud = step(.49, .69, fbm(n * np.array([3.4, 3.4, 6.2], F) + F(2) + (warp * F(1.2))[..., None], 8))
    town = step(.44, .60, fbm(n * F(9), 4)) * (land >= .497)
    return (land - F(.25)) * 2, dry, cloud, town


def moon(n, axes):
    sea = step(.50, .60, fbm(n * F(1.7) + F(8), 6))
    slope, ring = craters(n, 5)
    for scale, k in ((17, .8), (61, .7)):
        a, b = craters(n, scale)
        slope, ring = slope + F(k) * a, ring + F(k) * b
    return sea, ring * F(.5), F(.5) + F(.28) * (slope @ axes[0]), F(.5) + F(.28) * (slope @ axes[1])


def bake(name, what, size, steps):
    full = np.zeros((2 * (size + 2), 3 * (size + 2), 4), np.uint8)
    at = ((np.arange(size + 2, dtype=F) - F(.5)) / F(size)) * 2 - 1
    for i, axes in enumerate(SIDES):
        u, v, w = (np.array(a, F) for a in axes)
        x, y = np.meshgrid(at, at)
        n = x[..., None] * u + y[..., None] * v + w
        n = (n / np.sqrt(np.sum(n * n, -1, keepdims=True))).astype(F)
        for k, c in enumerate(what(n, (u, v, w))):
            q = steps[k] # fewer steps make a smaller file, and nobody sees them under the pixels
            full[(i // 3) * (size + 2):(i // 3 + 1) * (size + 2), (i % 3) * (size + 2):(i % 3 + 1) * (size + 2), k] = np.round(np.round(np.clip(c, 0, 1) * q) / q * 255)
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name + '.png')
    Image.fromarray(full, 'RGBA').save(path, optimize=True)
    print(name, full.shape, os.path.getsize(path) // 1024, 'KB')


if __name__ == '__main__':
    size = int(sys.argv[1]) if len(sys.argv) > 1 else 640
    bake('earth_map', earth, size, (127, 31, 31, 15))
    bake('moon_map', moon, size * 4 // 5, (15, 15, 41, 41))
