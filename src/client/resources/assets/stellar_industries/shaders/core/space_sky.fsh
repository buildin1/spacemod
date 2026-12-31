#version 330
#extension GL_ARB_separate_shader_objects : require

// The whole sky of space in one pass: stars, the Sun, and two bodies as true spheres.
// Written once; the game compiles it for Vulkan and for OpenGL. LITE is the variant for weak computers.

layout(std140) uniform SpaceSky {
    vec4 BodyA;      // direction to its centre, radius / distance
    vec4 BodyAInfo;  // 1 - (radius / distance)^2, atmosphere, 0 Earth or 1 Moon, kilometres above its ground
    vec4 BodyATurn;  // quaternion from the world to the body
    vec4 BodyB;
    vec4 BodyBInfo;  // the same, but last: how far the real ground reaches, in kilometres; 0 when none is drawn
    vec4 BodyBTurn;
    vec4 Sun;        // direction, brightness
    vec4 StarTurn;   // quaternion from the world to the stars
    vec4 Air;        // colour of the sky overhead, density of the air here
    vec4 Haze;       // colour near the horizon, how much of the ground the clouds or the dust hide
    vec4 Look;       // opacity over the game's own sky, seconds, angle of one pixel, size of the Sun
};

layout(location = 0) in vec3 worldRay;
layout(location = 0) out vec4 fragColor;

#ifdef LITE
const int OCTAVES = 4;
#else
const int OCTAVES = 6;
#endif

vec3 turn(vec4 q, vec3 v) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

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

// Snaps a point on the sphere to the middle of a square texel, so that a planet looks like a block texture at every distance.
vec3 texel(vec3 n, float perFace) {
    vec3 a = abs(n);
    float m = max(a.x, max(a.y, a.z));
    vec3 c = n / m;
    vec3 snapped = (floor(c * perFace * 0.5) + 0.5) / (perFace * 0.5);
    if (a.x == m) snapped.x = c.x;
    else if (a.y == m) snapped.y = c.y;
    else snapped.z = c.z;
    return normalize(snapped);
}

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
        if (h.x > 0.11) continue;
        vec3 at = normalize(cell + 0.25 + 0.5 * hash3(cell + 5.7));
        float size = max(Look.z * (0.45 + 0.75 * h.z * h.z), 0.0004);
        vec3 off = abs(dir - at);
        float inside = 1.0 - smoothstep(size * 0.8, size * 1.2, max(off.x, max(off.y, off.z)));
        float bright = (0.16 + 1.0 * h.z * h.z * h.z) / (1.0 + 0.6 * float(layer));
        vec3 tint = mix(vec3(1.0, 0.82, 0.62), vec3(0.68, 0.82, 1.0), h.y);
        sum += inside * bright * tint;
    }
#ifndef LITE
    // the band of the Milky Way
    float band = exp(-7.0 * abs(dot(dir, normalize(vec3(0.42, 0.62, -0.66)))));
    if (band > 0.03) {
        float dust = fbm(dir * 5.0 + 3.0, 4);
        sum += band * vec3(0.075, 0.08, 0.115) * smoothstep(0.25, 0.75, dust);
    }
#endif
    return sum;
}

vec3 earth(vec3 n, float detail) {
    float near = smoothstep(100.0, 500.0, detail);
    float fine = near > 0.0 ? (fbm(n * 34.0 + 1.7, 4) - 0.47) * near : 0.0;
    float land = fbm(n * 2.1 + 4.2, OCTAVES) + 0.10 * fine;
    float dry = fbm(n * 3.3 + 11.0, 3) + 0.35 * fine;
    float cold = abs(n.y) + 0.16 * (land - 0.45);
    vec3 c;
    if (cold > 0.86) c = vec3(0.90, 0.94, 0.98);
    else if (land < 0.485) c = mix(vec3(0.03, 0.10, 0.27), vec3(0.07, 0.26, 0.42), smoothstep(0.36, 0.485, land));
    else if (land < 0.497) c = vec3(0.74, 0.68, 0.46);
    else if (land > 0.66) c = vec3(0.45, 0.43, 0.42);
    else if (dry > 0.55 && cold < 0.5) c = vec3(0.70, 0.57, 0.33);
    else c = mix(vec3(0.20, 0.40, 0.13), vec3(0.12, 0.27, 0.12), smoothstep(0.35, 0.6, dry));
    float grain = hash1(floor(n * detail)) - 0.5;
    return c * (1.0 + (land < 0.485 ? 0.10 : 0.26) * grain * near + (land < 0.485 ? 0.25 : 0.9) * fine);
}

// Craters of one size. x: light and dark by the direction to the Sun, y: dust thrown out around them.
vec2 craters(vec3 n, float scale, vec3 sun) {
    vec3 p = n * scale, cell = floor(p);
    vec2 result = vec2(0.0);
#ifdef LITE
    const int FROM = 0;
#else
    const int FROM = -1;
#endif
    for (int x = FROM; x <= 1; x++) for (int y = FROM; y <= 1; y++) for (int z = FROM; z <= 1; z++) {
        vec3 c = cell + vec3(x, y, z);
        vec3 h = hash3(c);
        if (h.x < 0.55) continue;
        vec3 centre = c + 0.3 + 0.4 * h.zxy;
        float radius = 0.16 + 0.30 * h.y;
        vec3 off = p - centre;
        off -= n * dot(off, n);
        float d = length(off) / radius;
        if (d > 1.7) continue;
        float slope = d < 1.0 ? d * d : -(1.7 - d) * 1.1;
        result.x += slope * dot(off / (radius * max(d, 0.001)), sun) * (d < 1.0 ? -1.0 : -0.6);
        result.y += smoothstep(1.7, 1.0, d) * (h.z > 0.8 ? 0.6 : 0.1);
    }
    return result;
}

vec3 moon(vec3 n, vec3 sun, float detail, out float relief) {
    float sea = smoothstep(0.50, 0.60, fbm(n * 1.7 + 8.0, 4));
    float grain = fbm(n * 40.0, 3) - 0.45;
    float fine = hash1(floor(n * detail)) - 0.5;
    vec3 c = mix(vec3(0.56, 0.555, 0.545), vec3(0.30, 0.305, 0.325), sea);
    c *= 1.0 + 0.35 * grain + 0.10 * fine;
    vec2 k = craters(n, 5.0, sun) + 0.8 * craters(n, 17.0, sun);
#ifndef LITE
    if (detail > 300.0) k += 0.7 * craters(n, 71.0, sun) * smoothstep(300.0, 700.0, detail);
    if (detail > 1800.0) k += 0.6 * craters(n, 390.0, sun) * smoothstep(1800.0, 4000.0, detail);
#endif
    relief = clamp(0.30 * k.x * (1.0 - 0.5 * sea), -0.5, 0.5);
    return c * (1.0 + 0.35 * k.y);
}

// Draws one body over what is behind it.
vec3 body(vec3 behind, vec3 ray, vec4 place, vec4 info, vec4 turned, bool nearest) {
    float along = dot(ray, place.xyz);
    float r = place.w;
    float cut = along * along - info.x;
    bool moonLike = info.z > 0.5;
    float air = info.y;
    // light of the air around the edge, seen against space
    if (air > 0.0) {
        float miss = (along > 0.0 ? sqrt(max(1.0 - along * along, 0.0)) : 1.0) - r;
        if (miss > 0.0) {
            float day = smoothstep(-0.25, 0.35, dot(normalize(ray * max(along, 0.0) - place.xyz), Sun.xyz));
            behind += vec3(0.28, 0.55, 1.0) * exp(-miss / r * 42.0) * day * 0.75 * air * smoothstep(0.002, 0.02, r) * (1.0 - Air.w);
        }
    }
    if (cut <= 0.0 || along <= 0.0) return behind;
    float t = along - sqrt(cut);
    vec3 normal = normalize((ray * t - place.xyz) / r);
    float facing = max(dot(normal, -ray), 0.02);
    float footprint = t * Look.z / (r * sqrt(facing));
    float level = clamp(log2(0.42 / footprint), 3.0, 17.0);
    float perFace = exp2(floor(level));
    vec3 local = turn(turned, normal);
    vec3 n = texel(local, perFace);
    vec3 sun = turn(turned, Sun.xyz);
    float lit = dot(n, sun);
    vec3 c;
    float light;
    if (moonLike) {
        float relief;
        c = moon(n, sun, perFace, relief);
        light = smoothstep(-0.03, 0.30, lit + relief * 0.35);
        c *= mix(0.016, 1.0 + relief * 0.9, light);
    } else {
        light = smoothstep(-0.10, 0.28, lit);
        c = earth(n, perFace);
        float wet = step(c.r + 0.02, c.b) * step(c.g, c.b);
        float glint = pow(max(dot(reflect(-Sun.xyz, normal), -ray), 0.0), 26.0);
        c += wet * glint * vec3(0.9, 0.85, 0.7) * 0.5;
        float turning = Look.y * 0.0035;
        vec3 drift = vec3(n.x * cos(turning) - n.z * sin(turning), n.y, n.x * sin(turning) + n.z * cos(turning));
        float cloud = smoothstep(0.47, 0.66, fbm(drift * vec3(3.6, 6.4, 3.6) + 2.0, OCTAVES));
        c = mix(c, vec3(0.95, 0.97, 1.0), cloud * 0.92);
        c *= mix(0.025, 1.0, light);
#ifndef LITE
        float town = step(0.86, hash1(floor(n * 220.0))) * step(0.52, fbm(n * 9.0, 3)) * step(0.49, fbm(n * 2.1 + 4.2, 4));
        c += town * (1.0 - light) * (1.0 - cloud) * vec3(1.0, 0.72, 0.34) * 0.55 * smoothstep(30.0, 200.0, perFace);
#endif
        float rim = pow(1.0 - facing, 3.0);
        c = mix(c, vec3(0.45, 0.66, 1.0) * light, rim * 0.75 * air);
    }
    if (nearest) {
        // low down, clouds or dust hide the ground, and air lies between it and the eye
        float far = 1.0 - exp(-t / max(1.0 - r, 1e-7) * 0.35 * Air.w);
        // Around the real ground the colour is even, so that no seam shows. Further out there is something to see.
        float away = info.w * length(ray - place.xyz * along) / max(along, 0.02);
        float even = BodyBInfo.w > 0.0 ? 1.0 - smoothstep(1.1, 3.2, away / BodyBInfo.w) : 0.0;
        if (moonLike) {
            c = mix(c, Haze.rgb, Haze.w * even);
        } else {
            vec3 side = normalize(cross(place.xyz, vec3(0.0, 0.0, 1.0)));
            vec2 at = vec2(dot(ray, side), dot(ray, cross(place.xyz, side))) / max(along, 0.02) * info.w;
            float puff = fbm(vec3(at * 1.3, Look.y * 0.004), OCTAVES);
            float small = 1.0 - smoothstep(12.0, 60.0, away);
            vec3 deck = Haze.rgb * mix(0.80, 1.16, smoothstep(0.30, 0.68, mix(0.5, puff, small)));
            c = mix(c, mix(deck, Haze.rgb, even), clamp(max(Haze.w, far * Air.w), 0.0, 1.0));
        }
    }
    // one soft pixel at the edge
    float edge = smoothstep(0.0, 2.5 * Look.z * sqrt(max(cut, 1e-12)) + 1e-9, cut);
    return mix(behind, c, edge);
}

void main() {
    vec3 ray = normalize(worldRay);
    float day = max(Air.r, max(Air.g, Air.b)) * Air.w; // stars show in thin air, and at night
    vec3 c = stars(turn(StarTurn, ray)) * (1.0 - smoothstep(0.0, 0.12, day));
    // the Sun: a square like the game's own, with a wide glow
    float toSun = dot(ray, Sun.xyz);
    if (toSun > 0.0) {
        vec3 side = normalize(cross(Sun.xyz, abs(Sun.y) > 0.98 ? vec3(1, 0, 0) : vec3(0, 1, 0)));
        vec3 top = cross(side, Sun.xyz);
        vec2 at = vec2(dot(ray, side), dot(ray, top)) / toSun;
        float reach = max(abs(at.x), abs(at.y));
        float glow = 0.00035 / (dot(at, at) + 0.0012);
        c += vec3(1.0, 0.86, 0.62) * glow * Sun.w * (1.0 - 0.7 * Air.w);
        c = mix(c, vec3(1.0, 0.97, 0.88), Sun.w * (1.0 - smoothstep(Look.w - Look.z, Look.w + Look.z, reach)));
    }
    float up = clamp(-dot(ray, BodyA.xyz), 0.0, 1.0);
    c = mix(c, mix(Haze.rgb, Air.rgb, smoothstep(0.0, 0.42, up)), Air.w * 0.98);
    if (BodyB.w > 0.00005) c = body(c, ray, BodyB, BodyBInfo, BodyBTurn, false);
    c = body(c, ray, BodyA, BodyAInfo, BodyATurn, true);
    // a little noise against bands in the dark
    c += (hash1(vec3(gl_FragCoord.xy, 1.0)) - 0.5) / 255.0;
    fragColor = vec4(clamp(c, 0.0, 1.0), Look.x);
}
