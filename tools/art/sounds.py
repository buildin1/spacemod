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
    (OUT / f"sounds/{name}.ogg").parent.mkdir(parents=True, exist_ok=True)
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

# ---- the rocket ----------------------------------------------------------------------------------------------
# Loops are made from noise that repeats exactly after its own length, so there is no seam. Each layer has two of different length that
# play together, and so the two never meet in the same way again. Thrust only makes the layers louder, never faster.


def loop(seconds):
    n = int(R * seconds)
    return n, np.arange(n) / n


def between(n, lo, hi, tilt=0.0, soft=0.25):
    """Noise with everything outside lo and hi cut off; tilt takes away so many dB each octave."""
    hz = np.fft.rfftfreq(n, 1 / R)
    hz[0] = 1
    k = 1 / (1 + (lo / hz) ** (1 / soft * 2)) * 1 / (1 + (hz / hi) ** (1 / soft * 2)) * (hz / lo) ** (-tilt / 6.02)
    x = np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) * k, n)
    return x / np.std(x)


def slow(n, hz, depth):
    """A volume that wanders, as often as hz times a second."""
    x = between(n, hz * 0.3, hz, soft=0.5)
    return np.clip(1 + depth * x, 0.05, None)


def strike(n, at, sound, x):
    """Adds a short sound to a loop; what goes over the end comes in again at the start."""
    i = (int(at) + np.arange(len(sound))) % n
    np.add.at(x, i, sound)


def ring(seconds, modes, decay):
    t = np.arange(int(R * seconds)) / R
    return sum(a * np.sin(2 * np.pi * f * t + p) * np.exp(-t * decay * d) for f, a, d, p in modes)


for name, seconds in (("a", 8.3), ("b", 11.7)):
    n, u = loop(seconds)
    x = np.tanh(between(n, 32, 105, 3) * 0.8 * slow(n, 2.2, 0.25)) + 0.35 * between(n, 90, 190, 6) * slow(n, 5, 0.3)
    f = np.fft.rfft(x)
    f *= 1 / (1 + (np.fft.rfftfreq(n, 1 / R) / 260) ** 8)
    save("rocket/rumble_" + name, np.fft.irfft(f, n), 0.85)
    x = between(n, 110, 620, 3.5) * slow(n, 7, 0.28) + 0.55 * between(n, 500, 1500, 5) * slow(n, 13, 0.4)
    save("rocket/roar_" + name, np.tanh(x * 0.75), 0.8)
    x = np.zeros(n)
    hits = int(seconds * 46)
    for at, loud in zip(rng.uniform(0, n, hits), rng.pareto(2.2, hits) + 0.25):  # many small cracks and a few large ones
        m = int(R * rng.uniform(0.006, 0.022))
        q = np.arange(m) / m
        strike(n, at, min(loud, 4) * (np.exp(-q * 7) - 0.45 * np.exp(-((q - 0.45) / 0.2) ** 2)) * (1 + 0.5 * rng.standard_normal(m) * np.exp(-q * 5)), x)
    save("rocket/crackle_" + name, np.tanh(x * 0.6) + 0.05 * between(n, 300, 3000, 4) * slow(n, 20, 0.6), 0.8)
    x = between(n, 220, 1700, 4) * slow(n, 1.3, 0.35) * slow(n, 9, 0.25) + 0.3 * between(n, 60, 150)
    save("rocket/wind_" + name, x, 0.75)

n, u = loop(8.9)
save("rocket/jet_a", between(n, 2100, 7600, 2.5) * slow(n, 16, 0.2), 0.6)

n, u = loop(9.1)  # panels, buckles and a mug that shake in the cabin
x = 0.25 * between(n, 180, 700, 4) * slow(n, 24, 0.9)
for k in range(5):
    f0, rate, start = rng.uniform(260, 1100), rng.integers(19, 31), rng.uniform(0, 1)
    modes = [(f0, 1, 1, 0), (f0 * 2.31, 0.5, 1.6, 1), (f0 * 3.9, 0.25, 2.4, 2)]
    hum = np.clip(np.sin(2 * np.pi * (u * rng.integers(3, 7) + start)), 0, 1) ** 2  # it comes and goes
    for j in range(int(rate * 9.1)):
        at = (j + rng.uniform(-0.12, 0.12)) / (rate * 9.1) * n
        strike(n, at, ring(0.05, modes, 95) * hum[int(at) % n] * rng.uniform(0.4, 1), x)
save("rocket/rattle_a", np.tanh(x), 0.7)

n, u = loop(10)  # fans, a pump, and a clock
x = 0.16 * sum(np.sin(2 * np.pi * f * 10 * u + f) * a for f, a in ((58, 1), (116, 0.8), (174, 0.35), (233, 0.4), (349, 0.12))) * (1 + 0.1 * np.sin(2 * np.pi * 3 * u)) + 0.05 * between(n, 250, 1400, 4)
for j in range(10):
    strike(n, (j + 0.5) / 10 * n, 0.05 * ring(0.03, [(2100, 1, 1, 0), (3400, 0.5, 1, 1)], 160), x)
    if j % 2 == 0:
        strike(n, (j + 0.1) / 10 * n, 0.12 * ring(0.35, [(74, 1, 1, 0)], 9), x)
save("rocket/cabin_a", x, 0.5)

t = np.arange(int(R * 2.3)) / R  # water and valves before anything burns
x = 0.5 * between(len(t), 500, 5200, 3) * np.clip(t / 1.4, 0, 1) ** 1.5 * np.clip((2.3 - t) / 0.5, 0, 1)
for at, f0 in ((0.05, 610), (0.52, 540), (0.95, 700), (1.35, 430)):
    strike(len(t), at * R, 2.2 * ring(0.28, [(f0, 1, 1, 0), (f0 * 2.7, 0.6, 1.5, 1), (f0 * 5.1, 0.3, 2.2, 2), (130, 1.1, 0.8, 0)], 24), x)
save("rocket/valves", x, 0.6)
t = np.arange(int(R * 2.6)) / R  # and then it does
sweep = np.sin(2 * np.pi * (34 * t + 46 / 5 * (1 - np.exp(-5 * t))))
x = 1.5 * sweep * np.exp(-t * 1.9) * np.minimum(1, t * 25) + between(len(t), 70, 1500, 4) * np.exp(-t * 2.4) * np.minimum(1, t * 14) * 0.9 + 0.5 * between(len(t), 1500, 6000, 3) * np.exp(-t * 7) * np.minimum(1, t * 50)
save("rocket/light", np.tanh(x * 1.1), 0.9)
t = np.arange(int(R * 0.62)) / R  # cold gas
x = between(len(t), 1000, 5200, 2) * np.minimum(1, t * 70) * np.exp(-np.maximum(0, t - 0.28) * 16)
save("rocket/puff", x, 0.5)
t = np.arange(int(R * 0.5)) / R  # the same through the hull
save("rocket/puff_hull", np.sin(2 * np.pi * 62 * t) * np.exp(-t * 11) * np.minimum(1, t * 60) + 0.35 * between(len(t), 80, 330, 4) * np.exp(-t * 9) * np.minimum(1, t * 40), 0.6)
save("rocket/leg", 1.0 * ring(0.45, [(820, 1, 1, 0), (1370, 0.7, 1.3, 1), (2240, 0.5, 1.7, 2), (3900, 0.2, 2.5, 0), (150, 1.6, 0.7, 0)], 21), 0.7)
t = np.arange(int(R * 1.1)) / R
x = 1.3 * np.sin(2 * np.pi * (38 * t + 2.2 * (1 - np.exp(-t * 14)))) * np.exp(-t * 6.5) + 0.5 * between(len(t), 60, 700, 5) * np.exp(-t * 11)
strike(len(t), 0.12 * R, 0.35 * ring(0.4, [(410, 1, 1, 0), (690, 0.6, 1.4, 1)], 15), x)
save("rocket/thud", np.tanh(x), 0.85)
save("rocket/tick", ring(0.16, [(2900, 1, 1, 0), (4700, 0.5, 1.4, 1), (1250, 0.5, 1.1, 0)], 48), 0.4)
t = np.arange(int(R * 1.5)) / R  # a long plate that bends
g = np.cumsum(55 + 26 * np.sin(2 * np.pi * 0.8 * t) + 6 * slow(len(t), 6, 0.6)) / R
x = np.zeros(len(t))
for i in np.flatnonzero(np.diff(np.floor(g))):
    strike(len(t), i, ring(0.03, [(470, 1, 1, 0), (940, 0.5, 1.2, 1), (1600, 0.25, 1.6, 0)], 75), x)
save("rocket/creak", x * np.sin(np.pi * t / 1.5) ** 0.7, 0.4)

t = np.arange(int(R * 1.9)) / R  # a parachute fills: cloth runs out, and then one blow that one feels more than hears
run = between(len(t), 300, 3800, 3) * np.clip(t / 0.30, 0, 1) ** 2 * (t < 0.34) * 0.7
blow = 1.5 * np.sin(2 * np.pi * (44 * (t - 0.32) + 3 * (1 - np.exp(-np.maximum(0, t - 0.32) * 16)))) * np.exp(-np.maximum(0, t - 0.32) * 7) * (t >= 0.32)
crack = between(len(t), 220, 5200, 4) * np.exp(-np.maximum(0, t - 0.32) * 15) * (t >= 0.32) * 1.3
after = between(len(t), 200, 1700, 4) * np.exp(-np.maximum(0, t - 0.4) * 3) * (t >= 0.4) * 0.3 * (1 + 0.8 * np.sin(2 * np.pi * 13 * t))
save("fall/canopy", np.tanh(run + blow + crack + after), 0.9)
t = np.arange(int(R * 0.8)) / R
save("fall/cloth", between(len(t), 260, 2600, 4) * np.sin(np.pi * t / 0.8) ** 1.4 * (0.55 + 0.45 * np.sin(2 * np.pi * (17 * t + 3 * t * t))), 0.6)

LOOPS = {n: [f"rocket/{n}_a", f"rocket/{n}_b"] for n in ("rumble", "roar", "crackle", "wind")}
events = {n: {"sounds": ["stellar_industries:" + n], "subtitle": "subtitles.stellar_industries." + n} for n in ("breath", "warning", "hiss")}
for n, files in LOOPS.items():
    for f in files:
        events[f.replace("/", ".")] = {"sounds": ["stellar_industries:" + f], "subtitle": f"subtitles.stellar_industries.rocket.{n}"}
for n in ("jet_a", "rattle_a", "cabin_a", "valves", "light", "puff", "puff_hull", "leg", "thud", "tick", "creak"):
    events["rocket." + n] = {"sounds": ["stellar_industries:rocket/" + n], "subtitle": "subtitles.stellar_industries.rocket." + n.replace("_a", "").replace("_hull", "")}
for n in ("canopy", "cloth"):
    events["fall." + n] = {"sounds": ["stellar_industries:fall/" + n], "subtitle": "subtitles.stellar_industries.fall." + n}
(OUT / "sounds.json").write_text(json.dumps(events, indent=2) + "\n")
