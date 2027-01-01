#!/usr/bin/env python3
"""Everything the star map knows about the bodies, from star_map.json: numbers for the screen, a table for the shader, names for both languages."""
import json
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parents[1] / "src/client/resources/assets/stellar_industries"
DATA = json.loads((HERE / "star_map.json").read_text(encoding="utf-8"))
KINDS = ["rock", "ice", "gas", "cloud", "earth", "half", "star"]
BUMP = {"rock": .44, "ice": .4, "half": .42, "earth": .9}
IDS = [i for i, b in DATA["bodies"].items() if "look" in b]
FLAGS = ["air", "caps", "pole", "heart", "streak", "crackle", "blot", "spots", "spot", "alien", "huge", "crack", "ghost"]


def colour(c):
    if not c:
        return 0
    if isinstance(c, str):
        return int(c, 16)
    r, g, b = (min(255, int(v)) for v in c)
    return r << 16 | g << 8 | b


def seed(name):
    h = 7
    for c in name:
        h = (h * 31 + ord(c)) & 0xFFFFFFFF
    return h & 0xFFF


whole, parts = [], []
for name in IDS:
    k = DATA["bodies"][name]["look"]
    pal = k["pal"] if len(k["pal"]) >= 2 else ["1f5496", "3a86c8"]
    ring = k.get("ring") or [0, 0, 0]
    spot = k.get("spot")
    flags = sum(1 << i for i, f in enumerate(FLAGS) if k.get(f))
    whole.append([colour(c) for c in (pal + [0] * 6)[:6]] + [colour(k.get("air")), colour(k.get("crack")), colour(spot[0] if spot else k.get("spots")), colour(k.get("caps")), colour(k.get("blot")), colour(k.get("pole")),
                 colour(k.get("heart"))] + [colour(c) for c in ring] + [colour(k.get("glow")), colour(k.get("crackle")), flags, seed(name) | KINDS.index(k["kind"]) << 12 | len(pal) << 16])
    parts.append([k.get("sea", 0), k.get("crater", 0), k.get("bands", 0), 0 if not k.get("ring") else 2 if k.get("thin") else 1, k.get("tip", .28), k.get("egg", 0), k.get("lump", 0), BUMP.get(k["kind"], 0),
                  (.5 - spot[1]) * 1.9 if spot else 0, spot[2] if spot else 0, 0, 0])

HEAD = "#version 330\n#extension GL_ARB_separate_shader_objects : require\n\n"
NOTE = "// Made by tools/gen/star_map.py, do not change it here.\n"
n = len(IDS)
vertex = HEAD + NOTE + f"""#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec2 q;
layout(location = 1) flat out vec4 own; // radius in pixels, turns, how solid
layout(location = 2) flat out vec3 sun;
layout(location = 3) flat out uvec4 a;
layout(location = 4) flat out uvec4 b;
layout(location = 5) flat out uvec4 c;
layout(location = 6) flat out uvec4 d;
layout(location = 7) flat out uvec4 e;
layout(location = 8) flat out vec4 f;
layout(location = 9) flat out vec4 g;
layout(location = 10) flat out vec4 h;

const uvec4 WHOLE[{n * 5}] = uvec4[]({", ".join("uvec4(" + ", ".join(f"{v}u" for v in w[i:i + 4]) + ")" for w in whole for i in range(0, 20, 4))});
const vec4 PARTS[{n * 3}] = vec4[]({", ".join("vec4(" + ", ".join(f"{float(v):g}" if "." in f"{float(v):g}" else f"{float(v):g}.0" for v in w[i:i + 4]) + ")" for w in parts for i in range(0, 12, 4))});

void main() {{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    int id = clamp(UV1.x, 0, {n - 1});
    q = UV0;
    own = vec4(float(UV1.y) / 16.0, float(UV2.y) + float(UV2.x) / 32767.0, Color.a, 0.0);
    sun = normalize(Normal);
    a = WHOLE[id * 5];
    b = WHOLE[id * 5 + 1];
    c = WHOLE[id * 5 + 2];
    d = WHOLE[id * 5 + 3];
    e = WHOLE[id * 5 + 4];
    f = PARTS[id * 3];
    g = PARTS[id * 3 + 1];
    h = PARTS[id * 3 + 2];
}}
"""
ball = (HERE / "star_ball.glsl").read_text(encoding="utf-8")
body = ball[ball.index("uint h3("):]
body = body.replace("void main(){", """void main() {
    uR = own.x; uRot = own.y; uA = own.z; uT = GameTime * 1200.0; uL = sun;
    uP = vec3[6](rgb(a.x), rgb(a.y), rgb(a.z), rgb(a.w), rgb(b.x), rgb(b.y));
    uAirC = rgb(b.z) * 255.0; uCrackC = rgb(b.w); uSpotC = rgb(c.x); uCapC = rgb(c.y); uBlotC = rgb(c.z); uPoleC = rgb(c.w); uHeartC = rgb(d.x);
    uRingC = vec3[3](rgb(d.y), rgb(d.z), rgb(d.w)); uGlow = rgb(e.x) * 255.0; uCrkC = rgb(e.y);
    """ + " ".join(f"u{f[0].upper() + f[1:]} = float(e.z >> {i} & 1u);" for i, f in enumerate(FLAGS)) + """
    uSeed = float(e.w & 4095u); uKind = int(e.w >> 12 & 15u); uN = int(e.w >> 16);
    uSea = f.x; uCrater = f.y; uBands = f.z; uRing = f.w; uTip = g.x; uEgg = g.y; uLump = g.z; uBump = g.w; uSpotAt = h.xy;
""")
fragment = HEAD + NOTE + """#include <minecraft:globals.glsl>

layout(location = 0) in vec2 q;
layout(location = 1) flat in vec4 own;
layout(location = 2) flat in vec3 sun;
layout(location = 3) flat in uvec4 a;
layout(location = 4) flat in uvec4 b;
layout(location = 5) flat in uvec4 c;
layout(location = 6) flat in uvec4 d;
layout(location = 7) flat in uvec4 e;
layout(location = 8) flat in vec4 f;
layout(location = 9) flat in vec4 g;
layout(location = 10) flat in vec4 h;

layout(location = 0) out vec4 o;

""" + "float " + ", ".join("uR uRot uA uT uSeed uSea uCrater uBands uRing uTip uEgg uLump uGhost uAir uCaps uPole uHeart uStreak uCrackle uBlot uSpots uSpot uAlien uHuge uCrack uBump".split()) + """;
vec3 uL, uP[6], uAirC, uCrackC, uSpotC, uCapC, uBlotC, uPoleC, uHeartC, uRingC[3], uGlow, uCrkC;
vec2 uSpotAt;
int uKind, uN;

vec3 rgb(uint v) {
    return vec3(float(v >> 16 & 255u), float(v >> 8 & 255u), float(v & 255u)) / 255.0;
}

""" + body.rstrip("`;\n") + "\n"
# numbers with a dot at the end and names like half_ are fine, a digit before a swizzle is not
OUT = ASSETS / "shaders/core"
(OUT / "star_ball.vsh").write_text(vertex, encoding="utf-8")
(OUT / "star_ball.fsh").write_text(fragment, encoding="utf-8")

sky = (HERE / "star_sky.glsl").read_text(encoding="utf-8")
sky = sky[sky.index("float h(ivec2"):].rstrip("`;\n").replace("void main(){vec2 p=vec2(q.x*uAsp,q.y);", "void main(){vec2 p=q;float uT=GameTime*1200.0,uFlat=0.,uFade=0.;")
(OUT / "star_sky.vsh").write_text(HEAD + NOTE + """#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;

layout(location = 0) out vec2 q;
layout(location = 1) flat out vec2 uCam;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    q = UV0;
    uCam = vec2(UV1) / 64.0;
}
""", encoding="utf-8")
(OUT / "star_sky.fsh").write_text(HEAD + NOTE + "#include <minecraft:globals.glsl>\n\nlayout(location = 0) in vec2 q;\nlayout(location = 1) flat in vec2 uCam;\n\nlayout(location = 0) out vec4 o;\n\n" + sky + "\n", encoding="utf-8")
(OUT / "star_dot.vsh").write_text(HEAD + NOTE + """#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;

layout(location = 0) out vec2 q;
layout(location = 1) flat out vec4 tint;
layout(location = 2) flat out int kind;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    q = UV0;
    tint = Color;
    kind = UV1.x;
}
""", encoding="utf-8")
(OUT / "star_dot.fsh").write_text(HEAD + NOTE + """layout(location = 0) in vec2 q;
layout(location = 1) flat in vec4 tint;
layout(location = 2) flat in int kind; // 0 a square, 1 a round dot, 2 a glow

layout(location = 0) out vec4 o;

void main() {
    float d = length(q), a = kind == 0 ? 1.0 : kind == 1 ? smoothstep(1.0, 1.0 - fwidth(d) * 1.6, d) : pow(max(0.0, 1.0 - d), 2.2);
    o = vec4(tint.rgb * tint.a * a, kind == 2 ? 0.0 : tint.a * a);
}
""", encoding="utf-8")

# ---- for the screen ----
out = {"systems": {}, "bodies": {}}
for name, s in DATA["systems"].items():
    out["systems"][name] = {"star": s["star"], "ring": s["ring"], "orbits": s["orbits"], "belts": [[b[0], b[1], b[2], int(b[3], 16)] for b in s["belts"]]}
for name, b in DATA["bodies"].items():
    k = b.get("look", {})
    e = {"tier": b["tier"], "cost": b["cost"], "gravity": (re.findall(r"[\d.]+", b["gravity"]) or ["0"])[0] if b["gravity"] and "失重" not in b["gravity"] else "0"}
    if b["parent"]:
        e["parent"] = b["parent"]
    if k:
        e.update(number=IDS.index(name), radius=k["r"], big=k["big"], spin=k["spin"], star=k["kind"] == "star", ring=0 if not k.get("ring") else 2 if k.get("thin") else 1, tip=bool(k.get("tip")), swell=max(1.28, k.get("egg", 1) * 1.1, 1.15 + k.get("lump", 0)))
    out["bodies"][name] = e
(ASSETS / "star_map.json").write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8")
ENGLISH = {"leo": "Earth orbit", "asteroid_belt": "Asteroid Belt", "kuiper_belt": "Kuiper Belt", "proxima": "Proxima Centauri", "proxima_b": "Proxima b", "proxima_c": "Proxima c", "proxima_d": "Proxima d"}
for language in ("en_us", "zh_cn"):
    path = ASSETS / f"lang/{language}.json"
    lang = json.loads(path.read_text(encoding="utf-8"))
    for name, b in DATA["bodies"].items():
        lang["body.stellar_industries." + name] = b["zh"] if language == "zh_cn" else ENGLISH.get(name, name.capitalize())
    path.write_text(json.dumps(lang, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(n, "bodies")
