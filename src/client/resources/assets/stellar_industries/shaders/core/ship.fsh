#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 light;
layout(location = 1) in vec2 texCoord0;
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 t = texture(Sampler0, texCoord0);
    if (t.a < 0.5) discard;
    if (light.a < 0.99) { // it opens up pixel by pixel when the camera goes through
        vec2 p = floor(texCoord0 * vec2(textureSize(Sampler0, 0)) * 0.5);
        if (fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453) > light.a) discard;
    }
    vec3 c = t.rgb * light.rgb;
    vec3 over = max(c - 0.72, 0.0); // what is too bright does not end at a hard white
    fragColor = vec4(min(c, vec3(0.72)) + 0.28 * (1.0 - exp(-over / 0.45)), 1.0) * ColorModulator;
}
