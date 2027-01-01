#version 330
#extension GL_ARB_separate_shader_objects : require

// Made by tools/gen/star_map.py, do not change it here.
layout(location = 0) in vec2 q;
layout(location = 1) flat in vec4 tint;
layout(location = 2) flat in int kind; // 0 a square, 1 a round dot, 2 a glow

layout(location = 0) out vec4 o;

void main() {
    float d = length(q), a = kind == 0 ? 1.0 : kind == 1 ? smoothstep(1.0, 1.0 - fwidth(d) * 1.6, d) : pow(max(0.0, 1.0 - d), 2.2);
    o = vec4(tint.rgb * tint.a * a, kind == 2 ? 0.0 : tint.a * a);
}
