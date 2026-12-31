#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:fullscreen_triangle.glsl>

layout(location = 0) out vec3 worldRay;

vec3 unproject(mat4 inverseProjection, vec4 position) {
    vec4 u = inverseProjection * position;
    return u.xyz / u.w;
}

void main() {
    vec2 position = fullscreen_triangle_position();
    gl_Position = vec4(position, 1.0, 1.0);
    mat4 inverseProjection = inverse(ProjMat);
    // Two depths and their difference, so that the camera's bobbing does not shift the stars.
    vec3 view = unproject(inverseProjection, vec4(position, 0.0, 1.0)) - unproject(inverseProjection, vec4(position, 1.0, 1.0));
    worldRay = transpose(mat3(ModelViewMat)) * view;
}
