#version 150

in ivec2 Ground;
in ivec2 Side;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;

out vec3 at;
out float dist;
flat out int side;

void main() {
    at = vec3(Ground.x, Side.x, Ground.y);
    side = Side.y;
    vec3 rel = at + ChunkOffset;
    dist = length(rel);
    gl_Position = ProjMat * ModelViewMat * vec4(rel, 1.0);
}
