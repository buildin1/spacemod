#!/usr/bin/env python3
"""Draws a rig to a picture with plain projection, to look at a model without starting the game.
usage: preview.py rocket_t1 out.png [yaw] [bone=rx,ry,rz ...]"""
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

A = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"


def rot(x, y, z):
    x, y, z = (math.radians(v) for v in (x, y, z))
    X = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    Y = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    Z = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return Z @ Y @ X


def quads(shape):
    """Yields (four corners, uv rectangle corners). Same order of corners as Rig.java."""
    if "ring" in shape:
        n = shape["ring"]
        (y0, y1), (r0, r1), (u, v, w, h) = shape["y"], shape["radius"], shape["uv"]
        p = lambda r, y, k: (r / math.cos(math.pi / n) * math.sin((k - .5) * 2 * math.pi / n), y, r / math.cos(math.pi / n) * math.cos((k - .5) * 2 * math.pi / n))
        f = w / n
        for k in range(n):
            yield [p(r1, y1, k), p(r0, y0, k), p(r0, y0, k + 1), p(r1, y1, k + 1)], [(u + f * k, v), (u + f * k, v + h), (u + f * (k + 1), v + h), (u + f * (k + 1), v)]
        for key, r, y, up in (("top", r1, y1, 1), ("bottom", r0, y0, -1)):
            if key in shape:
                cu, cv, cw, ch = shape[key]
                t = lambda q: (cu + cw * (.5 + q[0] / (2.2 * r)), cv + ch * (.5 + q[2] / (2.2 * r)))
                for k in range(0, n, 2):
                    c = [(0, y, 0), p(r, y, k), p(r, y, k + 1), p(r, y, k + 2)]
                    c = c if up > 0 else [c[0], c[3], c[2], c[1]]
                    yield c, [t(q) for q in c]
    else:
        a, b, (u, v, w, h) = np.array(shape["from"], float), np.array(shape["to"], float), shape["uv"] if len(shape.get("uv", ())) == 4 else (0, 0, 1, 1)
        c = lambda x, y, z: (b[0] if x else a[0], b[1] if y else a[1], b[2] if z else a[2])
        uv = [(u, v), (u, v + h), (u + w, v + h), (u + w, v)]
        m, R = (a + b) / 2, rot(*shape.get("turn", (0, 0, 0)))
        for k, f in enumerate(([(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)], [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)], [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
                  [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)], [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)], [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)])):
            if len(shape.get("uv", ())) == 2:  # cut from there in the size of each side
                (u, v), d = shape["uv"], b - a
                w, h = ((d[0], d[1]), (d[2], d[1]), (d[0], d[2]))[k // 2]
                uv = [(u, v), (u, v + h), (u + w, v + h), (u + w, v)]
            if len(shape.get("uv", ())) == 24:
                u, v, w, h = shape["uv"][k * 4:k * 4 + 4]
                uv = [(u, v), (u, v + h), (u + w, v + h), (u + w, v)]
            if "faces" in shape:
                if not shape["faces"][k]:
                    continue
                u, v, w, h = shape["faces"][k]
                uv = [(u, v), (u, v + h), (u + w, v + h), (u + w, v)]
            yield [tuple(R @ np.array(c(*q))) for q in f], uv  # a cube turns around the middle axis of the model


def main():
    rig = json.loads((A / f"rigs/{sys.argv[1]}.json").read_text())
    tex = np.asarray(Image.open(A / rig["texture"].split(":")[1])).astype(float)
    yaw = float(sys.argv[3]) if len(sys.argv) > 3 else 30
    pose = {k: [float(x) for x in v.split(",")] for k, v in (x.split("=") for x in sys.argv[4:] if "=" in x)}
    size, scale = ((300, 330), 9.5) if "--machine" in sys.argv else ((420, 760), 4.4)
    img, depth = np.zeros((size[1], size[0], 3)) + (18, 20, 30), np.full((size[1], size[0]), -1e9)
    view = rot(24 if "--machine" in sys.argv else 14, 0, 0) @ rot(0, yaw, 0)
    mats = {}
    for b in rig["bones"]:
        p = np.array(b["pivot"], float)
        base = rot(*b.get("turn", (0, 0, 0)))
        R = rot(*pose.get(b["name"], (0, 0, 0)))
        M, T = base @ R, base @ (p - R @ p)
        if "parent" in b:
            PM, PT = mats[b["parent"]]
            M, T = PM @ M, PM @ T + PT
        mats[b["name"]] = (M, T)
        for shape in b["shapes"]:
            for corners, uvs in quads(shape):
                P = [view @ (M @ np.array(q, float) + T) for q in corners]
                n = np.cross(P[1] - P[0], P[2] - P[0])
                if np.linalg.norm(n) < 1e-9:
                    n = np.cross(P[2] - P[0], P[3] - P[0])
                n = n / np.linalg.norm(n)
                if n[2] <= 0:
                    continue
                light = 0.55 + 0.45 * max(0, n @ np.array([-.45, .55, .7]))
                S = [(size[0] / 2 + q[0] * scale, size[1] - 40 - q[1] * scale, q[2]) for q in P]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    q, t = [S[i] for i in tri], [uvs[i] for i in tri]
                    d = (q[1][1] - q[2][1]) * (q[0][0] - q[2][0]) + (q[2][0] - q[1][0]) * (q[0][1] - q[2][1])
                    if abs(d) < 1e-9:
                        continue
                    xs, ys = np.meshgrid(np.arange(max(0, int(min(c[0] for c in q))), min(size[0], int(max(c[0] for c in q)) + 2)), np.arange(max(0, int(min(c[1] for c in q))), min(size[1], int(max(c[1] for c in q)) + 2)))
                    l0 = ((q[1][1] - q[2][1]) * (xs - q[2][0]) + (q[2][0] - q[1][0]) * (ys - q[2][1])) / d
                    l1 = ((q[2][1] - q[0][1]) * (xs - q[2][0]) + (q[0][0] - q[2][0]) * (ys - q[2][1])) / d
                    l2 = 1 - l0 - l1
                    z = l0 * q[0][2] + l1 * q[1][2] + l2 * q[2][2]
                    ok = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6) & (z > depth[ys, xs])
                    uu = np.clip((l0 * t[0][0] + l1 * t[1][0] + l2 * t[2][0]).astype(int), 0, tex.shape[1] - 1)
                    vv = np.clip((l0 * t[0][1] + l1 * t[1][1] + l2 * t[2][1]).astype(int), 0, tex.shape[0] - 1)
                    col = tex[vv, uu]
                    ok &= col[..., 3] > 25
                    img[ys[ok], xs[ok]] = col[ok][:, :3] * light
                    depth[ys[ok], xs[ok]] = z[ok]
    Image.fromarray(img.clip(0, 255).astype(np.uint8)).save(sys.argv[2])


if __name__ == "__main__":
    main()
