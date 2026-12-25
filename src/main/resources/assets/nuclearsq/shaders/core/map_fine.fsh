#version 150

in vec2 uv;
in vec3 tint;
in float dist;

uniform sampler2D Sampler0;
uniform float Far;
uniform float Cut;
uniform vec3 Sky;

out vec4 fragColor;

const float PLAIN = 65534.5 / 65536.0;

void main() {
    vec4 color = texture(Sampler0, uv);
    if (uv.x > PLAIN && uv.y > PLAIN) color = vec4(1.0, 1.0, 1.0, Cut < 0.1 ? 0.22 : 1.0);
    if (color.a < Cut) discard;
    fragColor = vec4(mix(color.rgb * tint, Sky, smoothstep(Far * 0.55, Far, dist)), color.a);
}
