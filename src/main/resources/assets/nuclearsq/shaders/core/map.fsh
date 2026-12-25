#version 150

in vec3 at;
in float dist;
flat in int side;

uniform sampler2D Sampler0;
uniform float Far;
uniform vec3 Sky;

out vec4 fragColor;

const vec3 NORMAL[5] = vec3[5](vec3(0.0, 1.0, 0.0), vec3(1.0, 0.0, 0.0), vec3(-1.0, 0.0, 0.0), vec3(0.0, 0.0, 1.0), vec3(0.0, 0.0, -1.0));
const float LIGHT[5] = float[5](1.0, 0.62, 0.72, 0.84, 0.55);

void main() {
    vec3 inner = at - NORMAL[side] * 0.5;
    vec3 block = floor(inner + 0.0001);
    vec3 color = texture(Sampler0, inner.xz / 512.0).rgb;
    float grain = fract(sin(dot(block, vec3(12.99, 78.2, 37.7))) * 43758.5);
    color *= LIGHT[side] * mix(0.95 + 0.1 * grain, 1.0, smoothstep(300.0, 700.0, dist));
    fragColor = vec4(mix(color, Sky, smoothstep(Far * 0.55, Far, dist)), 1.0);
}
