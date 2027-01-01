#!/usr/bin/env python3
"""The faint pictures in empty slots for the suit and its bottles."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries/textures/gui/sprites/container/slot"
SHAPES = {"suit": [' ###### ', '########', '#  ##  #', '########', ' ###### ', '########', '########', '# #### #', '  ####  ', '  #  #  '],
          "shell": ['##    ##', '########', '#### ###', ' ###### ', ' ## ### ', ' ###### ', ' ###### ', ' ## ### ', ' ###### '],
          "pack": ['  ####  ', ' ###### ', '########', ' #    # ', ' #    # ', '  #  #  ', '  #  #  ', '   ##   ', '  ####  ', '  ####  '],
          "bottle": ['   ##   ', '  ####  ', ' ###### ', ' #    # ', ' #    # ', ' ###### ', ' #    # ', ' #    # ', ' ###### ']}
OUT.mkdir(parents=True, exist_ok=True)
for name, rows in SHAPES.items():
    im = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "#":
                im.putpixel((x + 4, y + 3), (85, 85, 85, 255))
    im.save(OUT / f"{name}.png", optimize=True)
