#!/usr/bin/env python3
"""Writes the clips of the creatures. They are plain files afterwards and may be changed by hand; run this only to start over."""
import json
import pathlib

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries/clips/creature"


def clip(name, length, loop=False, cues=None, **bones):
    """Bones as bone__turn, bone__shift or bone__size, each a list of keys."""
    parts = {}
    for k, keys in bones.items():
        bone, what = k.rsplit("__", 1)
        parts.setdefault(bone, {})[what] = [list(key) for key in keys]
    lines = ",\n".join(f'  {json.dumps(b)}: {json.dumps(v)}' for b, v in parts.items())
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.json").write_text(f'{{\n "length": {length}, "loop": {json.dumps(loop)},\n "bones": {{\n{lines}\n }}' + (f',\n "cues": {json.dumps(cues)}' if cues else "") + "\n}\n")


# ---- the hare breathes, looks about, and washes its ears
clip("hare_idle", 80, True, body__size=[(0, 1, 1, 1), (20, 1.03, 1.05, 1.02), (40, 1, 1, 1), (60, 1.03, 1.05, 1.02), (80, 1, 1, 1)],
     ear_right__turn=[(0, 0, 0, 0), (30, 0, 0, 0), (33, 18, 0, 0, "out"), (38, 0, 0, 0), (80, 0, 0, 0)], ear_left__turn=[(0, 0, 0, 0), (52, 0, 0, 0), (55, 22, 0, 6, "out"), (61, 0, 0, 0), (80, 0, 0, 0)],
     tail__turn=[(0, 0, 0, 0), (64, 0, 0, 0), (66, 0, 16, 0), (68, 0, -16, 0), (70, 0, 0, 0), (80, 0, 0, 0)])
clip("hare_wash", 60, False, body__turn=[(0, 0, 0, 0), (8, 24, 0, 0, "back"), (52, 24, 0, 0), (60, 0, 0, 0)], head__turn=[(0, 0, 0, 0), (10, -26, 0, 0), (52, -26, 0, 0), (60, 0, 0, 0)],
     arm_right__turn=[(0, 0, 0, 0), (10, 118, 0, -18)] + [(14 + 6 * i, 118 + 22 * (i % 2), 0, -18) for i in range(6)] + [(60, 0, 0, 0)],
     arm_left__turn=[(0, 0, 0, 0), (10, 118, 0, 18)] + [(14 + 6 * i, 140 - 22 * (i % 2), 0, 18) for i in range(6)] + [(60, 0, 0, 0)],
     ear_right__turn=[(0, 0, 0, 0), (12, -58, 0, 0), (30, -20, 0, 0), (34, -60, 0, 0), (52, 0, 0, 0), (60, 0, 0, 0)], ear_left__turn=[(0, 0, 0, 0), (22, 0, 0, 0), (28, -62, 0, 0), (44, -24, 0, 0), (54, 0, 0, 0), (60, 0, 0, 0)])
clip("hare_flinch", 10, False, body__turn=[(0, 0, 0, 0), (2, -16, 0, 12, "out"), (10, 0, 0, 0, "back")], head__turn=[(0, 0, 0, 0), (2, 24, 0, -14, "out"), (10, 0, 0, 0)])

# ---- the crab taps, pinches and shakes
clip("crab_idle", 64, True, body__size=[(0, 1, 1, 1), (32, 1.015, 1.03, 1.015), (64, 1, 1, 1)], claw_right__turn=[(0, 0, 0, 0), (18, 0, 0, 0), (21, 10, -8, 0), (25, 0, 0, 0), (64, 0, 0, 0)],
     pincer_right__turn=[(0, 0, -6, 0), (18, 0, -6, 0), (21, 0, -26, 0, "out"), (24, 0, 2, 0), (64, 0, -6, 0)], pincer_left__turn=[(0, 0, 6, 0), (44, 0, 6, 0), (47, 0, 28, 0, "out"), (50, 0, -2, 0), (64, 0, 6, 0)])
clip("crab_pinch", 16, False, arm_right__turn=[(0, 0, 0, 0), (3, 12, -34, 0, "out"), (7, -6, 26, 0, "in"), (16, 0, 0, 0)], arm_left__turn=[(0, 0, 0, 0), (3, 12, 34, 0, "out"), (7, -6, -26, 0, "in"), (16, 0, 0, 0)],
     pincer_right__turn=[(0, 0, -6, 0), (3, 0, -44, 0, "out"), (7, 0, 8, 0, "in"), (16, 0, -6, 0)], pincer_left__turn=[(0, 0, 6, 0), (3, 0, 44, 0, "out"), (7, 0, -8, 0, "in"), (16, 0, 6, 0)],
     body__shift=[(0, 0, 0, 0), (3, 0, -0.8, 2, "out"), (7, 0, 0.4, -4.5, "in"), (16, 0, 0, 0)], cues=[[6, "puff", "crit 3"]])
clip("crab_flinch", 12, False, body__turn=[(0, 0, 0, 0), (2, -14, 0, 10, "out"), (6, 5, 0, -6), (12, 0, 0, 0)], body__shift=[(0, 0, 0, 0), (2, 0, -1.6, 0, "out"), (12, 0, 0, 0, "back")],
     arm_right__turn=[(0, 0, 0, 0), (3, 40, -20, 0, "out"), (12, 0, 0, 0)], arm_left__turn=[(0, 0, 0, 0), (3, 40, 20, 0, "out"), (12, 0, 0, 0)])

# ---- the empty suit: slack, with something in it that still wants to go on
clip("suit_idle", 120, True, body__turn=[(0, 0, 0, 0), (40, 2, 0, 1.5), (80, 0.5, 0, -1.5), (120, 0, 0, 0)], head__turn=[(0, 0, 0, 0), (52, 0, 0, 0), (54, 4, 0, 12, "in"), (60, 2, 0, 9), (88, 0, 0, 0), (120, 0, 0, 0)],
     arm_right__turn=[(0, 0, 0, 0), (60, 4, 0, 2), (120, 0, 0, 0)], arm_left__turn=[(0, 0, 0, 0), (70, -4, 0, -3), (120, 0, 0, 0)])
clip("suit_swing", 18, False, body__turn=[(0, 0, 0, 0), (6, 8, -26, 0, "out"), (10, -14, 30, 0, "in"), (18, 0, 0, 0)], arm_right__turn=[(0, 0, 0, 0), (6, 96, 0, 26, "out"), (10, 18, 0, -22, "in"), (18, 0, 0, 0)],
     hand_right__turn=[(0, 0, 0, 0), (6, 52, 0, 0), (10, 4, 0, 0, "in"), (18, 0, 0, 0)], head__turn=[(0, 0, 0, 0), (6, 0, 22, 0), (10, 0, -26, 0), (18, 0, 0, 0)])
clip("suit_flinch", 12, False, body__turn=[(0, 0, 0, 0), (2, 20, 9, 0, "out"), (12, 0, 0, 0, "back")], head__turn=[(0, 0, 0, 0), (3, -26, 0, 12, "out"), (12, 0, 0, 0)], arm_right__turn=[(0, 0, 0, 0), (3, 30, 0, 24, "out"), (12, 0, 0, 0)], arm_left__turn=[(0, 0, 0, 0), (3, 36, 0, -28, "out"), (12, 0, 0, 0)])
clip("suit_loose", 14, True, arm_right__turn=[(0, 150, 0, 34), (4, 60, 0, 70), (9, 170, 0, 10), (14, 150, 0, 34)], arm_left__turn=[(0, 70, 0, -60), (5, 168, 0, -14), (10, 90, 0, -76), (14, 70, 0, -60)],
     hand_right__turn=[(0, 10, 0, 0), (6, 60, 0, 0), (14, 10, 0, 0)], hand_left__turn=[(0, 50, 0, 0), (7, 0, 0, 0), (14, 50, 0, 0)], leg_right__turn=[(0, 40, 0, 10), (5, -46, 0, 22), (14, 40, 0, 10)], leg_left__turn=[(0, -50, 0, -20), (7, 44, 0, -8), (14, -50, 0, -20)],
     shin_right__turn=[(0, -20, 0, 0), (7, -80, 0, 0), (14, -20, 0, 0)], shin_left__turn=[(0, -84, 0, 0), (7, -10, 0, 0), (14, -84, 0, 0)], head__turn=[(0, 20, -30, 0), (7, -20, 34, 0), (14, 20, -30, 0)])
