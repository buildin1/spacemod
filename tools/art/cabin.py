#!/usr/bin/env python3
"""Draws the inside of the basic rocket, as one sees it from the seat. The eye is at (0, 0, 0). Run from anywhere: tools/art/cabin.py

The rings are given with the higher end first, so that their faces look inwards. The top row of their texture is then the lower edge.
"""
import json
import pathlib

from pixels import Sheet, mix, rgb, shade

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
W, H, F = 128, 128, 16
WALL, DARK, STEEL, ORANGE = rgb("5b636b"), rgb("24282e"), rgb("8b949c"), rgb("d9622b")
GLASS, GREEN, AMBER, RED = rgb("123446"), rgb("6fe08a"), rgb("f0b440"), rgb("e4503c")
s = Sheet(W, H, 5)

# console: 8 panels of 16 by 12, upright here, turned over at the end
for f in range(8):
    x = f * F
    s.fill(x, 0, F, 12, shade(DARK, 1.25), 0.03)
    s.line(x, 0, F, 1, 1.35), s.line(x, 11, F, 1, 0.7), s.line(x, 0, 1, 12, 0.75), s.line(x + 15, 0, 1, 12, 0.75)
    if f % 2 == 0:  # a screen with a curve on it
        s.fill(x + 2, 2, 9, 6, GLASS)
        for i in range(8):
            s.set(x + 2 + i, 6 - round([0, 0.4, 1.3, 2.4, 3.1, 3.4, 3.2, 2.4][(i + f) % 8]), GREEN)
        s.fill(x + 2, 7, 9, 1, shade(GLASS, 1.6))
        for i, c in enumerate((AMBER, GREEN, RED)):
            s.set(x + 13, 2 + 2 * i, c)
    else:  # switches
        for i in range(6):
            s.fill(x + 2 + 2 * i, 2, 1, 2, STEEL)
            s.set(x + 2 + 2 * i, 2 + i % 2, rgb("e8edf0"))
        s.fill(x + 2, 6, 4, 2, ORANGE), s.fill(x + 8, 6, 5, 2, shade(GREEN, 0.55))
    s.fill(x + 2, 9, 12, 1, shade(DARK, 0.8))
# lower wall, 13 high from row 12
s.fill(0, 12, 128, 13, WALL, 0.03)
for f in range(8):
    s.line(f * F, 12, 1, 13, 0.7), s.line(f * F + 1, 12, 1, 13, 1.12)
    s.fill(f * F + 4, 16, 8, 5, shade(WALL, 0.82)), s.line(f * F + 4, 16, 8, 1, 0.7)
s.fill(0, 23, 128, 1, ORANGE, 0.05)
# ceiling, 12 high from row 25; rim of the skylight, 2 high from row 37
s.fill(0, 25, 128, 12, shade(WALL, 1.12), 0.03)
for f in range(8):
    s.line(f * F, 25, 1, 12, 0.7)
    s.fill(f * F + 5, 30, 6, 1, rgb("fff2cf")), s.fill(f * F + 5, 31, 6, 1, rgb("e9d9ad"))
    for x in (2, 13):
        s.set(f * F + x, 35, STEEL)
s.fill(0, 37, 128, 2, ORANGE, 0.05)
band = s.im.crop((0, 0, 128, 12)), s.im.crop((0, 12, 128, 25)), s.im.crop((0, 25, 128, 37)), s.im.crop((0, 37, 128, 39))
from PIL import Image
for im, y in zip(band, (0, 12, 25, 37)):
    s.im.paste(im.transpose(Image.Transpose.FLIP_TOP_BOTTOM), (0, y))
# floor and pillars
s.fill(0, 40, 32, 32, shade(DARK, 1.35), 0.04)
for i in range(0, 32, 4):
    s.line(i, 40, 1, 32, 0.75), s.line(0, 40 + i, 32, 1, 0.75)
s.fill(32, 40, 4, 24, STEEL, 0.03), s.line(32, 40, 1, 24, 1.15), s.line(35, 40, 1, 24, 0.75)
for y in (44, 52, 59):
    s.fill(33, y, 2, 1, DARK)
s.fill(40, 40, 16, 2, STEEL, 0.03), s.line(40, 41, 16, 1, 0.7)

shapes = [
    {"ring": 8, "y": [-8.5, -13], "radius": [20.4, 12.5], "uv": [0, 0, 128, 12]},
    {"ring": 8, "y": [-13, -26], "radius": [12.5, 12.5], "uv": [0, 12, 128, 13]},
    {"ring": 8, "y": [22, 13], "radius": [11, 20.4], "uv": [0, 25, 128, 12]},
    {"ring": 8, "y": [23.6, 22], "radius": [11, 11], "uv": [0, 37, 128, 2]},
    {"from": [-15, -27, -15], "to": [15, -26, 15], "uv": [0, 40, 32, 32]},
]
for i in range(8):
    shapes.append({"from": [-1.2, -9, 21], "to": [1.2, 14, 23.4], "uv": [32, 40, 4, 24], "turn": [0, 22.5 + 45 * i, 0]})
    shapes.append({"from": [-8.6, -9.2, 20.2], "to": [8.6, -8.4, 21.4], "uv": [40, 40, 16, 2], "turn": [0, 45 * i, 0]})
rig = {"format_version": 1, "texture": "stellar_industries:textures/entity/cabin_t1.png", "texture_size": [W, H], "bones": [{"name": "cabin", "pivot": [0, 0, 0], "shapes": shapes}]}
s.save(OUT / "textures/entity/cabin_t1.png")
(OUT / "rigs/cabin_t1.json").write_text(json.dumps(rig, indent=1) + "\n")
