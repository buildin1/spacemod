#version 330
#extension GL_ARB_separate_shader_objects : require

// Made by tools/gen/star_map.py, do not change it here.
#include <minecraft:dynamictransforms.glsl>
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
