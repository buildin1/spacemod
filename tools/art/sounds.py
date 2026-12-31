#!/usr/bin/env python3
"""Makes our own sounds from noise and sine waves. Needs numpy and ffmpeg. Run from anywhere: tools/art/sounds.py"""
import json
import pathlib
import subprocess

import numpy as np

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/client/resources/assets/stellar_industries"
R = 44100
rng = np.random.default_rng(3)


def band(n, lo, hi):
    """Noise between two pitches."""
    f = np.fft.rfft(rng.standard_normal(n))
    hz = np.fft.rfftfreq(n, 1 / R)
    f *= np.exp(-((np.log(np.maximum(hz, 1)) - np.log(np.sqrt(lo * hi))) / np.log(hi / lo) * 1.6) ** 2)
    x = np.fft.irfft(f, n)
    return x / np.abs(x).max()


def save(name, x, peak=0.8):
    x = x / np.abs(x).max() * peak
    (OUT / "sounds").mkdir(exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "3", "-map_metadata", "-1", "-fflags", "+bitexact", str(OUT / f"sounds/{name}.ogg")], input=x.astype(np.float32).tobytes(), check=True)


def hump(t, a, b, rise=0.35):
    u = np.clip((t - a) / (b - a), 0, 1)
    return np.where(u < rise, np.sin(u / rise * np.pi / 2) ** 2, np.cos((u - rise) / (1 - rise) * np.pi / 2) ** 2) * (u > 0) * (u < 1)


t = np.arange(int(R * 3.1)) / R  # in through the nose, out through the mouth, and a valve that clicks between
breath = band(len(t), 900, 3200) * hump(t, 0.05, 1.25, 0.6) * 0.55 + band(len(t), 350, 1500) * hump(t, 1.5, 3.0, 0.25)
click = np.sin(2 * np.pi * 1900 * t) * np.exp(-np.abs(t - 1.36) * 260) * 0.18
save("breath", breath + click, 0.6)
t = np.arange(int(R * 0.42)) / R
beep = (np.sin(2 * np.pi * 880 * t) + 0.3 * np.sin(2 * np.pi * 1760 * t)) * (((t < 0.09) | ((t > 0.14) & (t < 0.23))) * 1.0)
save("warning", np.convolve(beep, np.hanning(200) / 100, "same"), 0.5)
t = np.arange(int(R * 1.1)) / R
save("hiss", band(len(t), 2500, 9000) * np.exp(-t * 3.2) * np.minimum(1, t * 60) + 0.4 * band(len(t), 60, 200) * np.exp(-t * 14), 0.6)
(OUT / "sounds.json").write_text(json.dumps({n: {"sounds": ["stellar_industries:" + n], "subtitle": "subtitles.stellar_industries." + n} for n in ("breath", "warning", "hiss")}, indent=2) + "\n")
