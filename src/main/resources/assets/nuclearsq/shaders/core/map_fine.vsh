#version 150

in ivec2 Ground;
in ivec2 Rise;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform float Unit;

out vec2 uv;
out vec3 tint;
out float dist;

void main() {
    vec3 rel = vec3(Ground.x, Rise.x, Ground.y) / Unit + ChunkOffset;
    ivec4 c = ivec4(Color * 255.0 + 0.5);
    int rgb = c.b | c.a << 8;
    uv = vec2(Rise.y & 65535, c.r | c.g << 8) / 65536.0;
    tint = vec3(rgb >> 11 & 31, rgb >> 5 & 63, rgb & 31) / vec3(31.0, 63.0, 31.0);
    dist = length(rel);
    gl_Position = ProjMat * ModelViewMat * vec4(rel, 1.0);
}
