#version 330
#extension GL_ARB_separate_shader_objects : require

// The whole sky of space in one pass: stars, the Sun, Earth and the Moon as true spheres, from an orbit down to the ground.
// Written once; the game compiles it for Vulkan and for OpenGL. LITE is the variant for weak computers.
// Index 0 is always Earth and 1 the Moon. "East" is the way the flights go, along the game's x axis.

layout(std140) uniform SpaceSky {
    vec4 Up[2];       // away from the centre, height of the eye above the ground as a share of the radius
    vec4 East[2];     // along the ground at a right angle to it; metres between the eye and the landing place, along z
    vec4 Place[2];    // where the eye is on the map: cosine and sine in the plane of the flights
    vec4 OffEarth[6]; // for each size of pixel: where the grid begins, so that it stays put while one flies
    vec4 OffMoon[6];
    vec4 Sun;         // direction, strength of its glow
    vec4 Air;         // colour of the sky overhead, density of the air here
    vec4 Haze;        // colour near the horizon, how much of the ground near the landing place is covered by it
    vec4 Look;        // opacity over the game's own sky, seconds, angle of one pixel, which body is near
    vec4 Near;        // haze for each metre of sight, metres from the landing place along x, clouds 0..1, flat ground around the landing place 0..1
    vec4 Stars;       // cosine and sine from the game's axes to the stars, their strength, metres that the real ground reaches
    vec4 Land;        // colour of the real ground at the landing place, how much of the land there is woods
    vec4 Chart;       // 1 when there is a picture of the real land, how many powers of two one level is coarser than the last, from its middle to the landing place
};

uniform sampler2D EarthMap;
uniform sampler2D MoonMap;
uniform sampler2D GroundMap;

layout(location = 0) in vec3 worldRay;
layout(location = 0) out vec4 fragColor;

const float EARTH = 6371000.0, MOON = 1737400.0;

float hash1(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 hash3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash1(i), hash1(i + vec3(1, 0, 0)), f.x), mix(hash1(i + vec3(0, 1, 0)), hash1(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash1(i + vec3(0, 0, 1)), hash1(i + vec3(1, 0, 1)), f.x), mix(hash1(i + vec3(0, 1, 1)), hash1(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float fbm(vec3 p, int octaves) {
    float sum = 0.0, weight = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += weight * noise(p);
        p = p * 2.03 + 17.1;
        weight *= 0.5;
    }
    return sum;
}

// ---- stars ---------------------------------------------------------------------------------------------------

vec3 stars(vec3 dir) {
    vec3 sum = vec3(0.0);
#ifdef LITE
    const int LAYERS = 1;
#else
    const int LAYERS = 3;
#endif
    for (int layer = 0; layer < LAYERS; layer++) {
        float cells = 26.0 + 30.0 * float(layer);
        vec3 p = dir * cells;
        vec3 cell = floor(p);
        vec3 h = hash3(cell + 71.0 * float(layer));
        if (h.x > 0.048) continue;
        vec3 at = normalize(cell + 0.25 + 0.5 * hash3(cell + 5.7));
        float size = max(Look.z * (0.5 + 0.75 * h.z * h.z), 0.0006);
        vec3 off = abs(dir - at);
        float inside = 1.0 - smoothstep(size * 0.8, size * 1.2, max(off.x, max(off.y, off.z)));
        sum += inside * (0.18 + 1.1 * h.z * h.z * h.z) / (1.0 + 0.6 * float(layer)) * mix(vec3(1.0, 0.82, 0.62), vec3(0.68, 0.82, 1.0), h.y);
    }
#ifndef LITE
    float band = exp(-7.0 * abs(dot(dir, normalize(vec3(0.42, -0.66, 0.62))))); // the Milky Way
    if (band > 0.03) {
        sum += band * vec3(0.085, 0.09, 0.13) * smoothstep(0.25, 0.75, fbm(dir * 5.0 + 3.0, 4));
    }
#endif
    return sum;
}

// ---- the maps ------------------------------------------------------------------------------------------------

// Six sides of a cube, three in a row, each with a border of one pixel; see tools/art/planets.py.
vec4 side(vec3 n, sampler2D map, out vec3 u, out vec3 v) {
    vec3 a = abs(n);
    float m = max(a.x, max(a.y, a.z));
    ivec2 at;
    if (a.x == m) {
        u = vec3(0.0, 0.0, n.x > 0.0 ? -1.0 : 1.0);
        v = vec3(0.0, -1.0, 0.0);
        at = ivec2(n.x > 0.0 ? 0 : 1, 0);
    } else if (a.y == m) {
        u = vec3(1.0, 0.0, 0.0);
        v = vec3(0.0, 0.0, n.y > 0.0 ? 1.0 : -1.0);
        at = n.y > 0.0 ? ivec2(2, 0) : ivec2(0, 1);
    } else {
        u = vec3(n.z > 0.0 ? 1.0 : -1.0, 0.0, 0.0);
        v = vec3(0.0, -1.0, 0.0);
        at = ivec2(n.z > 0.0 ? 1 : 2, 1);
    }
    int full = textureSize(map, 0).y / 2;
    vec2 q = (vec2(dot(n, u), dot(n, v)) / m * 0.5 + 0.5) * float(full - 2) + 0.5;
    vec2 i = clamp(floor(q), vec2(0.0), vec2(float(full - 2))), f = clamp(q - i, 0.0, 1.0);
    ivec2 o = at * full + ivec2(i);
    return mix(mix(texelFetch(map, o, 0), texelFetch(map, o + ivec2(1, 0), 0), f.x), mix(texelFetch(map, o + ivec2(0, 1), 0), texelFetch(map, o + ivec2(1, 1), 0), f.x), f.y);
}

// Snaps a point on the ball to the middle of a square, so that a planet looks like a block texture at every distance.
vec3 texel(vec3 n, float perSide) {
    vec3 a = abs(n);
    float m = max(a.x, max(a.y, a.z));
    vec3 c = n / m;
    vec3 snapped = (floor(c * perSide * 0.5) + 0.5) / (perSide * 0.5);
    if (a.x == m) snapped.x = c.x;
    else if (a.y == m) snapped.y = c.y;
    else snapped.z = c.z;
    return normalize(snapped);
}

// Close to the ground a flat grid is finer than any direction could be. Level j has pixels of 2^j metres.
float offset(int body, int j) {
    j = clamp(j, 0, 23);
    return body == 0 ? OffEarth[j / 4][j % 4] : OffMoon[j / 4][j % 4];
}

vec2 grid(int body, int j, vec2 metres) {
    return metres / exp2(float(j)) + vec2(offset(body, j), 64.0);
}

float hash2(vec2 i, float s) {
    return hash1(vec3(mod(i, 4096.0) * 1.317 + 37.1, s * 17.31 + 53.7));
}

float noise2(vec2 p, float s) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i, s), hash2(i + vec2(1, 0), s), f.x), mix(hash2(i + vec2(0, 1), s), hash2(i + vec2(1, 1), s), f.x), f.y);
}

// Small craters on the flat grid.
float pit(vec2 p, float s, vec2 sun, inout float ring) {
    float r = 0.0;
    for (int k = 0; k < 2; k++) {
        vec2 u = p + float(k) * vec2(0.5, 0.47), i = floor(u), f = fract(u);
        vec3 h = hash3(vec3(mod(i, 4096.0), s + float(k) * 7.0));
        if (h.x < 0.35) continue;
        float size = 0.09 + 0.17 * h.y * h.y;
        vec2 w = f - (0.42 + 0.16 * h.yz);
        float d = length(w) / size;
        if (d > 1.6) continue;
        r += (d < 1.0 ? -d * d : 0.66 * (1.6 - d)) * dot(w / (size * max(d, 0.01)), sun);
        ring += (1.0 - smoothstep(1.0, 1.6, d)) * 0.1;
    }
    return r;
}

vec3 earthColour(vec4 m, float lat, float grain, float fine, out float wet) {
    float land = m.r * 0.5 + 0.25 + fine * 0.05, dry = m.g + 0.3 * fine, cold = abs(lat) + 0.16 * (land - 0.45);
    vec3 c;
    wet = 0.0;
    if (cold > 0.88) c = vec3(0.90, 0.94, 0.98);
    else if (land < 0.485) {
        c = mix(vec3(0.03, 0.10, 0.27), vec3(0.07, 0.28, 0.44), smoothstep(0.36, 0.485, land));
        wet = 1.0;
    } else if (land < 0.497) c = vec3(0.74, 0.68, 0.46);
    else if (land > 0.66) c = vec3(0.45, 0.43, 0.42);
    else if (dry > 0.56 && cold < 0.5) c = vec3(0.70, 0.57, 0.33);
    else c = mix(vec3(0.27, 0.47, 0.16), vec3(0.14, 0.31, 0.13), smoothstep(0.35, 0.6, dry));
    return c * (1.0 + (wet > 0.5 ? 0.10 : 0.24) * (grain - 0.5) + (wet > 0.5 ? 0.15 : 0.5) * fine);
}

// The real land around the landing place, see ChartPlan.java: four squares, each coarser and wider than the last. Its own cells are
// never seen as squares, because every pixel looks a little to one side. Nothing where the last of them ends.
bool chart(vec2 metres, float foot, float grain, vec2 wobble, out vec4 land) {
    land = vec4(0.0);
    if (Chart.x < 0.5) return false;
    vec2 m = metres + Chart.zw;
    int first = clamp(int(ceil((log2(max(foot, 1.0)) - 1.5) / Chart.y)), 0, 3);
    for (int l = first; l < 4; l++) {
        float cell = exp2(1.0 + Chart.y * float(l));
        vec2 q = m / cell + (l == 0 ? vec2(0.0) : wobble);
        if (max(abs(q.x), abs(q.y)) < 125.0 - 26.0 * grain) {
            land = texelFetch(GroundMap, ivec2(floor(q)) + ivec2(128 + 256 * l, 128), 0);
            return true;
        }
    }
    return false;
}

// ---- bodies --------------------------------------------------------------------------------------------------

float thick(float up) {
    return 1.0 - pow(1.0 - min(Air.w, 0.9999), 1.0 + 7.0 * exp(-up * 9.0));
}

vec3 body(int b, vec3 back, vec3 ray) {
    float R = b == 0 ? EARTH : MOON, h = Up[b].w;
    vec3 N = Up[b].xyz, E = East[b].xyz, Z = vec3(0.0, 0.0, 1.0);
    bool near = (Look.w < 0.5) == (b == 0);
    float cu = dot(ray, N) * (1.0 + h), cc = h * (2.0 + h), ds = cu * cu - cc;
    if (b == 0) { // light of the air around the edge, seen against space
        float t0 = max(-cu, 0.0);
        vec3 p = N * (1.0 + h) + ray * t0;
        float miss = (t0 > 0.0 ? length(p) : 1.0 + h) - 1.0;
        if (h > 3.0) miss = sqrt(max((1.0 + h) * (1.0 + h) - cu * cu, 0.0)) - 1.0;
        if (miss > 0.0) {
            float day = smoothstep(-0.25, 0.35, dot(normalize(p), Sun.xyz)), seen = smoothstep(0.002, 0.02, 1.0 / (1.0 + h));
            back += exp(-max(cu, 0.0) * 7.0) * (vec3(0.20, 0.46, 1.0) * exp(-miss * 85.0) * 0.85 + vec3(0.5, 0.78, 1.0) * exp(-miss * 330.0) * 0.6) * day * seen
                    * (near ? pow(1.0 - min(Air.w, 0.9999), 1.0 + 7.0 * exp(-max(dot(ray, N), 0.0) * 9.0)) : 1.0);
        }
    }
    if (ds <= 0.0 || cu >= 0.0) return back;
    float t = cc / (-cu + sqrt(ds));
    vec3 P = ray * t;
    float e = dot(P, E), up = dot(P, N), z = dot(P, Z);
    vec3 n = normalize(N * (1.0 + h + up) + E * e + Z * z);
    // from here on in the axes of the map
    vec3 mapN = vec3(Place[b].xy, 0.0), mapE = vec3(-Place[b].y, Place[b].x, 0.0), mapZ = vec3(0.0, 0.0, -1.0);
    vec3 sun = mapN * dot(Sun.xyz, N) + mapE * dot(Sun.xyz, E) + mapZ * dot(Sun.xyz, Z);
    float face = max(dot(n, -ray), 0.02), foot = t * Look.z * mix(4.2, 2.3, smoothstep(1.0, 12.0, h));
    vec3 at;
    float grain;
    vec2 loc = vec2(0.0);
    bool fineGrid = foot < 1.0 / 500.0;
    if (fineGrid) {
        int j = int(clamp(ceil(log2(foot * R)), 0.0, 20.0));
        vec2 m = vec2(atan(e, 1.0 + h + up), asin(clamp(z, -1.0, 1.0))) * R + vec2(0.0, East[b].w);
        vec2 g = floor(grid(b, j, m));
        grain = hash2(g, float(j));
        loc = (g + 0.5 - vec2(offset(b, j), 64.0)) * exp2(float(j));
        vec2 a = loc / R;
        at = (mapN * cos(a.x) + mapE * sin(a.x)) * cos(a.y) + mapZ * sin(a.y);
    } else {
        float per = exp2(floor(log2(2.0 / foot)));
        at = texel(mapN * dot(n, N) + mapE * dot(n, E) + mapZ * dot(n, Z), per);
        grain = hash1(floor(at * per * 0.5) * 1.37 + 171.3);
    }
    float lit = dot(at, sun);
    vec3 c, u, v;
    float beside = length(vec2(loc.x + Near.y, loc.y)); // metres from the landing place
    if (b == 0) {
        vec4 map = side(at, EarthMap, u, v);
        float fine = 0.0;
#ifndef LITE
        if (fineGrid) {
            float lf = log2(foot * R) + 2.0, J = ceil(lf * 0.5) * 2.0, fr = (J - lf) * 0.5;
            int q = int(J);
            fine = (noise2(grid(b, q, loc), 1.0 + J) - 0.5) * 0.5 * fr + (noise2(grid(b, q + 2, loc), 3.0 + J) - 0.5) * 0.6 + (noise2(grid(b, q + 4, loc), 5.0 + J) - 0.5) * 0.6 * (1.0 - fr);
            fine *= clamp(log2(0.002 / foot) * 0.6, 0.0, 1.0);
        }
#endif
        float wet;
        c = earthColour(map, at.z, grain, fine, wet);
        vec4 real;
        vec2 from = vec2(loc.x + Near.y, loc.y);
        vec2 wobble = fineGrid && near ? 1.3 * vec2(noise2(from / 9.0 / max(foot * R * 0.25, 1.0) + 500.0, 31.0) - 0.5, noise2(from / 9.0 / max(foot * R * 0.25, 1.0) + 500.0, 32.0) - 0.5) : vec2(0.0);
        if (near && fineGrid && Near.w > 0.0 && chart(from, foot * R, grain, wobble, real)) { // the very land one started from
            bool water = real.a < 0.1;
            float woods = clamp((real.a - 0.2) / 0.8, 0.0, 1.0), from1 = mix(0.86, 0.26, woods);
            float tree = woods < 0.01 ? 0.0 : smoothstep(from1, from1 + 0.08, noise2(grid(b, 4, loc), 9.0) * 0.55 + noise2(grid(b, 6, loc), 10.0) * 0.45);
            float far = smoothstep(8.0, 60.0, foot * R); // from high up single trees are only a shade
            vec3 ground = real.rgb * (water ? 0.96 + 0.08 * grain : 0.92 + 0.16 * grain);
            ground = mix(ground, real.rgb * vec3(0.50, 0.66, 0.58) * (0.74 + 0.52 * grain), mix(tree, woods * 0.8, far));
            c = mix(c, ground, Near.w);
            wet = mix(wet, water ? 1.0 : 0.0, Near.w);
        } else if (near && wet < 0.5 && Near.w > 0.0) { // no picture of it, so only its colours
            float wood = fineGrid ? smoothstep(0.47, 0.60, noise2(grid(b, 7, loc), 8.0) * 0.6 + noise2(grid(b, 5, loc), 9.0) * 0.25 + noise2(grid(b, 3, loc), 10.0) * 0.15) * Land.w : 0.0;
            float meadow = fineGrid ? noise2(grid(b, 8, loc), 13.0) : 0.5;
            vec3 ground = Land.rgb * (0.88 + 0.26 * smoothstep(0.45, 0.75, meadow)) * (0.92 + 0.16 * grain);
            ground = mix(ground, Land.rgb * vec3(0.48, 0.62, 0.55) * (0.72 + 0.56 * grain), wood * 0.95);
            c = mix(c, ground, Near.w * (1.0 - smoothstep(90000.0, 260000.0, beside)));
        }
        float light = smoothstep(-0.10, 0.28, lit);
        float cloud = smoothstep(0.15, 0.85, clamp(map.b + (fineGrid ? fine * 0.45 * smoothstep(0.05, 0.4, map.b) : 0.0), 0.0, 1.0)) * 0.94 * Near.z;
        c += wet * pow(max(dot(reflect(-Sun.xyz, n), -ray), 0.0), 30.0) * vec3(0.9, 0.8, 0.6) * 0.6;
        c = mix(c, vec3(0.95, 0.97, 1.0) * (0.93 + 0.14 * grain), cloud);
        vec3 dusk = mix(vec3(1.0), vec3(1.1, 0.72, 0.5), (1.0 - smoothstep(0.05, 0.34, lit)) * 0.7);
        c *= mix(vec3(0.20, 0.26, 0.40), dusk, light);
        float town = step(0.58, hash1(floor(at * 330.0) * 1.3 + 91.0)) * map.a * step(0.5, grain);
        c += town * (1.0 - light) * (1.0 - cloud) * vec3(1.0, 0.74, 0.38) * mix(1.5, 0.5, smoothstep(0.3, 3.0, h));
        c = mix(c, vec3(0.45, 0.66, 1.0) * light, pow(1.0 - face, 3.0) * 0.75 * smoothstep(0.0, 0.005, h));
        if (near) {
            float far = 1.0 - exp(-t * R * Near.x);
            c = mix(c, Haze.rgb * thick(0.0) + vec3(0.28, 0.50, 0.95) * 0.38 * (1.0 - thick(0.0)) * light, clamp(far, 0.0, 1.0));
        }
    } else {
        vec4 map = side(at, MoonMap, u, v);
        float sea = map.r, ring = map.g * 2.0;
        vec2 a = (map.ba - 0.5) * 2.0;
        vec3 w = cross(u, v);
        float flatten = near ? Near.w : 0.0;
        vec4 real;
        float known = near && fineGrid && flatten > 0.0 && chart(vec2(loc.x + Near.y, loc.y), foot * R, grain, vec2(0.0), real) ? flatten : 0.0;
        // the slope is a direction along the ground, so the third part of it follows from the other two
        vec3 slope = u * a.x + v * a.y;
        slope -= w * dot(slope, at) / dot(w, at);
        float relief = 0.55 * dot(slope, sun) * (1.0 - 0.45 * sea);
        float large = relief;
        sea *= 1.0 - flatten;
        relief *= 1.0 - 0.5 * flatten;
        vec2 st = vec2(dot(Sun.xyz, E), dot(Sun.xyz, Z));
        if (fineGrid && known < 1.0) {
            float lf = log2(foot * R) + 3.0, J = ceil(lf * 0.5) * 2.0, fr = (J - lf) * 0.5;
            int q = int(J);
            float k = clamp(log2(0.002 / foot) * 0.6, 0.0, 1.0) * 0.36;
            relief += pit(grid(b, q, loc), J, st, ring) * k * fr + pit(grid(b, q + 2, loc), J + 2.0, st, ring) * k;
#ifndef LITE
            relief += pit(grid(b, q + 4, loc), J + 4.0, st, ring) * k + pit(grid(b, q + 6, loc), J + 6.0, st, ring) * k * (1.0 - fr);
#endif
        }
#ifdef LITE
        float dust = fbm(at * 40.0, 2) - 0.36;
#else
        float dust = fbm(at * 40.0, 4) - 0.45;
#endif
        c = mix(vec3(0.58, 0.575, 0.565), vec3(0.34, 0.343, 0.36), sea) * (1.0 + 0.35 * dust + 0.12 * (grain - 0.5)) * (1.0 + 0.35 * ring);
        if (near) c = mix(c, Land.rgb * (1.0 + 0.3 * dust + 0.14 * (grain - 0.5)) * (1.0 + 0.3 * ring), flatten);
        if (known > 0.0) { // the craters one will walk through, where they really are
            float around = 0.0;
            vec2 tilt = (real.rg * 255.0 - 128.0) / 127.0 * 1.5;
            float own = fineGrid ? 0.25 * pit(grid(b, int(ceil(log2(foot * R))) + 3, loc), 40.0, st, around) * 0.36 : 0.0;
            relief = mix(relief, -dot(tilt, st) * mix(1.5, 4.0, smoothstep(1.5, 40.0, foot * R)) + own + large * 0.8 * smoothstep(6.0, 50.0, foot * R), known);
            c = mix(c, Land.rgb * mix(0.83, 1.0, real.b) * (1.0 + 0.12 * (grain - 0.5)) * (1.0 - 0.35 * smoothstep(0.5, 1.4, length(tilt))), known);
        }
        relief = clamp(relief, -0.6, 0.6);
        float light = smoothstep(-0.03, 0.30, lit + relief * 0.3);
        c *= mix(vec3(0.19, 0.225, 0.31) * (1.0 + relief * 1.5), vec3(1.0 + relief * 0.95), light);
        vec3 over = max(c - 0.62, 0.0);
        c = min(c, vec3(0.62)) + 0.26 * (1.0 - exp(-over / 0.3));
    }
    if (near && Haze.w > 0.0) { // where the real ground lies and fades into its haze, this one has the same colour
        c = mix(c, Haze.rgb, Haze.w * (1.0 - smoothstep(0.9, 1.6, length(vec2(e, z)) * R / max(Stars.w, 1.0))));
    }
    float edge = h < 0.02 ? 1.0 : smoothstep(0.0, 2.5 * Look.z * (1.0 + h) * sqrt(max(ds, 1e-12)) + 1e-9, ds); // one soft pixel
    return mix(back, c, edge);
}

void main() {
    vec3 ray = normalize(worldRay);
    float day = max(Air.r, max(Air.g, Air.b)) * Air.w; // stars show in thin air, and at night
    vec3 fixedStars = vec3(ray.x * Stars.x - ray.y * Stars.y, ray.x * Stars.y + ray.y * Stars.x, ray.z);
    vec3 c = stars(fixedStars) * (1.0 - smoothstep(0.0, 0.12, day)) * Stars.z;
    float toSun = dot(ray, Sun.xyz);
    if (toSun > 0.0) { // a square like the game's own, with a wide glow
        vec3 s = vec3(Sun.y, -Sun.x, 0.0);
        vec2 a = vec2(dot(ray, s), ray.z) / toSun;
        float r = max(abs(a.x), abs(a.y));
        c += vec3(1.0, 0.86, 0.62) * (0.0006 / (dot(a, a) + 0.0016)) * Sun.w * (1.0 - 0.5 * Air.w);
        c = mix(c, vec3(1.0, 0.97, 0.88) * 1.2, 1.0 - smoothstep(0.045 - Look.z, 0.045 + Look.z, r));
    }
    int near = Look.w < 0.5 ? 0 : 1;
    float up = clamp(dot(ray, Up[near].xyz), 0.0, 1.0);
    vec3 sky = mix(Haze.rgb, Air.rgb, smoothstep(0.0, 0.42, up));
    if (toSun > 0.0) sky += vec3(1.0, 0.8, 0.5) * (pow(toSun, 60.0) * 0.35 + pow(toSun, 8.0) * 0.10) * Air.w;
    c = mix(c, sky, thick(up) * 0.985);
    c = body(1 - near, c, ray);
    c = body(near, c, ray);
    c += (hash1(vec3(gl_FragCoord.xy, 1.0)) - 0.5) / 255.0; // a little noise against bands in the dark
    fragColor = vec4(clamp(c, 0.0, 1.0), Look.x);
}
