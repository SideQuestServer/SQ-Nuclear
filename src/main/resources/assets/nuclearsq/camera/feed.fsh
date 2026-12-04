#version 150

uniform usampler3D Vox;
uniform sampler3D Tint;
uniform sampler2D Atlas;
uniform sampler2D Sprites;
uniform sampler3D Bricks;
uniform vec3 CamPos;
uniform vec3 Fwd;
uniform vec3 Right;
uniform vec3 Up;
uniform float TanHalf;
uniform float Aspect;
uniform ivec3 SkipCell;
uniform float Daylight;
uniform vec3 SkyColor;
uniform vec3 FogColor;
uniform float FarDist;
uniform float Near;
uniform float Seed;
uniform int EntCount;
uniform vec4 EntMin[48];
uniform vec4 EntMax[48];
uniform vec4 EntCol[48];

in vec2 uv;
out vec4 fragColor;

const ivec3 SIZE = ivec3(128, 64, 128);

vec4 sprite(uint id, vec2 st) {
    int i = int(id & 0x7FFFu);
    vec4 r = texelFetch(Sprites, ivec2(i % 1024, i / 1024), 0);
    return textureLod(Atlas, mix(r.xy, r.zw, clamp(st, 0.001, 0.999)), 0.0);
}

bool inVolume(ivec3 c) {
    return all(greaterThanEqual(c, ivec3(0))) && all(lessThan(c, SIZE));
}

float lightAt(ivec3 c) {
    if (!inVolume(c)) return Daylight;
    float l = floor(texelFetch(Tint, c, 0).a * 255.0 + 0.5);
    float bl = floor(l / 16.0) / 15.0;
    float sl = mod(l, 16.0) / 15.0;
    return max(bl, sl * Daylight);
}

float shadeOf(int axis, vec3 n) {
    if (axis == 1) return n.y > 0.0 ? 1.0 : 0.5;
    return axis == 2 ? 0.8 : 0.6;
}

vec3 lit(vec3 c, float light, float shade, bool emissive) {
    float b = emissive ? 1.0 : light;
    return c * shade * (0.1 + 0.9 * b * b);
}

vec4 face(uvec4 v, uint flags, vec3 tint, vec3 p, int axis, vec3 n) {
    vec2 st;
    uint id;
    uint tintBit;
    if (axis == 1) {
        st = vec2(p.x, p.z);
        id = n.y > 0.0 ? v.r : v.b;
        tintBit = n.y > 0.0 ? 0x800u : 0x2000u;
    } else if (axis == 0) {
        st = vec2(n.x > 0.0 ? 1.0 - p.z : p.z, 1.0 - p.y);
        id = v.g;
        tintBit = 0x1000u;
    } else {
        st = vec2(n.z > 0.0 ? p.x : 1.0 - p.x, 1.0 - p.y);
        id = v.g;
        tintBit = 0x1000u;
    }
    if ((id & 0x7FFFu) == 0u) return vec4(tint, 1.0);
    vec4 c = sprite(id, st);
    if ((flags & tintBit) != 0u) c.rgb *= tint;
    return c;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec2 ndc = uv * 2.0 - 1.0;
    vec3 rd = normalize(Fwd + ndc.x * TanHalf * Aspect * Right + ndc.y * TanHalf * Up);
    vec3 ro = CamPos;
    vec3 rdS = mix(rd, vec3(1e-6), lessThan(abs(rd), vec3(1e-6)));
    vec3 invS = 1.0 / rdS;

    float entT = 1e9;
    vec3 entC = vec3(0.0);
    vec3 entN = vec3(0.0, 1.0, 0.0);
    int entAxis = 1;
    for (int i = 0; i < EntCount; i++) {
        vec3 t0 = (EntMin[i].xyz - ro) * invS;
        vec3 t1 = (EntMax[i].xyz - ro) * invS;
        vec3 tn = min(t0, t1);
        vec3 tf = max(t0, t1);
        float a = max(max(tn.x, tn.y), tn.z);
        float b = min(min(tf.x, tf.y), tf.z);
        if (a > 0.0 && b >= a && a < entT) {
            entT = a;
            entC = EntCol[i].rgb;
            if (a == tn.x) { entN = vec3(-sign(rd.x), 0.0, 0.0); entAxis = 0; }
            else if (a == tn.y) { entN = vec3(0.0, -sign(rd.y), 0.0); entAxis = 1; }
            else { entN = vec3(0.0, 0.0, -sign(rd.z)); entAxis = 2; }
        }
    }

    ivec3 cell = ivec3(floor(ro));
    ivec3 stp = ivec3(sign(rd));
    vec3 inv = 1.0 / max(abs(rd), vec3(1e-6));
    vec3 tMax = mix(vec3(1e9), (vec3(stp) * (vec3(cell) - ro) + max(vec3(stp), vec3(0.0))) * inv, notEqual(stp, ivec3(0)));
    vec3 tDelta = inv;
    float t = 0.0;
    int axis = 1;
    vec3 acc = vec3(0.0);
    float trans = 1.0;
    uint prevKind = 0u;
    ivec3 prev = cell;
    bool hit = false;
    vec3 color = vec3(0.0);
    float hitT = FarDist;

    for (int i = 0; i < 320; i++) {
        if (t > FarDist || t > entT || !inVolume(cell)) break;
        ivec3 bc = cell / 4;
        if (texelFetch(Bricks, bc, 0).r < 0.5) {
            vec3 bmin = vec3(bc * 4);
            vec3 bmax = bmin + 4.0;
            vec3 tb = mix(vec3(1e9), (mix(bmin, bmax, greaterThan(vec3(stp), vec3(0.0))) - ro) * invS, notEqual(stp, ivec3(0)));
            float te = min(min(tb.x, tb.y), tb.z);
            axis = te == tb.x ? 0 : te == tb.y ? 1 : 2;
            t = te;
            cell = ivec3(floor(ro + rd * te));
            cell = clamp(cell, ivec3(bmin) - 1, ivec3(bmax));
            cell[axis] = stp[axis] > 0 ? int(bmax[axis]) : int(bmin[axis]) - 1;
            tMax = mix(vec3(1e9), (vec3(stp) * (vec3(cell) - ro) + max(vec3(stp), vec3(0.0))) * inv, notEqual(stp, ivec3(0)));
            prev = cell;
            prev[axis] -= stp[axis];
            prevKind = 0u;
            continue;
        }
        float tExit = min(min(tMax.x, tMax.y), tMax.z);
        uint kind = 0u;
        if (cell != SkipCell) {
            uvec4 v = texelFetch(Vox, cell, 0);
            uint flags = v.a;
            kind = flags & 7u;
            if (kind != 0u) {
                vec3 tint = texelFetch(Tint, cell, 0).rgb;
                bool em = (flags & 0x4000u) != 0u;
                vec3 o = ro - vec3(cell);
                vec3 n = vec3(0.0);
                n[axis] = -float(stp[axis]);
                if (kind == 1u || kind == 2u) {
                    vec3 p = o + rd * t;
                    vec4 c = face(v, flags, tint, p, axis, n);
                    if (kind == 1u || c.a > 0.1) {
                        color = lit(c.rgb, lightAt(prev), shadeOf(axis, n), em);
                        hitT = t;
                        hit = true;
                        break;
                    }
                } else if (kind == 3u) {
                    if (prevKind != 3u) {
                        vec3 p = o + rd * t;
                        vec4 c = face(v, flags, tint, p, axis, n);
                        float a = (flags & 0x8000u) != 0u ? 0.55 : clamp(c.a, 0.25, 0.8);
                        acc += trans * a * lit(c.rgb, lightAt(prev), shadeOf(axis, n), em);
                        trans *= 1.0 - a;
                    }
                } else if (kind == 4u) {
                    float best = 1e9;
                    vec4 bc = vec4(0.0);
                    float d1 = rd.x - rd.z;
                    float d2 = rd.x + rd.z;
                    if (abs(d1) > 1e-5) {
                        float tc = (o.z - o.x) / d1;
                        vec3 p = o + rd * tc;
                        if (tc >= t && tc <= tExit && p.y >= 0.0 && p.y <= 1.0) {
                            vec4 c = face(v, flags, tint, vec3(p.x, p.y, 0.0), 2, vec3(0.0, 0.0, -1.0));
                            if (c.a > 0.1) { best = tc; bc = c; }
                        }
                    }
                    if (abs(d2) > 1e-5) {
                        float tc = (1.0 - o.x - o.z) / d2;
                        vec3 p = o + rd * tc;
                        if (tc >= t && tc <= tExit && tc < best && p.y >= 0.0 && p.y <= 1.0) {
                            vec4 c = face(v, flags, tint, vec3(p.x, p.y, 0.0), 2, vec3(0.0, 0.0, -1.0));
                            if (c.a > 0.1) { best = tc; bc = c; }
                        }
                    }
                    if (best < 1e8) {
                        color = lit(bc.rgb, lightAt(cell), 0.85, em);
                        hitT = best;
                        hit = true;
                        break;
                    }
                } else {
                    float lo = float((flags >> 3u) & 15u) / 16.0;
                    float hi = float(((flags >> 7u) & 15u) + 1u) / 16.0;
                    float ins = float(((v.r >> 15u) & 1u) | (((v.g >> 15u) & 1u) << 1u)) * 2.0 / 16.0;
                    vec3 bmin = vec3(ins, lo, ins);
                    vec3 bmax = vec3(1.0 - ins, hi, 1.0 - ins);
                    vec3 t0 = (bmin - o) * invS;
                    vec3 t1 = (bmax - o) * invS;
                    vec3 tn = min(t0, t1);
                    vec3 tf = max(t0, t1);
                    float a = max(max(tn.x, tn.y), tn.z);
                    float b = min(min(tf.x, tf.y), tf.z);
                    if (b >= a && b >= t && a <= tExit) {
                        float ht = max(a, t);
                        int ha = axis;
                        vec3 hn = n;
                        if (a >= t) {
                            if (a == tn.x) { ha = 0; hn = vec3(-sign(rd.x), 0.0, 0.0); }
                            else if (a == tn.y) { ha = 1; hn = vec3(0.0, -sign(rd.y), 0.0); }
                            else { ha = 2; hn = vec3(0.0, 0.0, -sign(rd.z)); }
                        }
                        vec3 p = o + rd * ht;
                        vec4 c = face(v, flags, tint, p, ha, hn);
                        if (c.a > 0.1) {
                            color = lit(c.rgb, lightAt(cell), shadeOf(ha, hn), em);
                            hitT = ht;
                            hit = true;
                            break;
                        }
                    }
                }
            }
        }
        prev = cell;
        prevKind = kind;
        if (tMax.x < tMax.y && tMax.x < tMax.z) {
            t = tMax.x;
            tMax.x += tDelta.x;
            cell.x += stp.x;
            axis = 0;
        } else if (tMax.y < tMax.z) {
            t = tMax.y;
            tMax.y += tDelta.y;
            cell.y += stp.y;
            axis = 1;
        } else {
            t = tMax.z;
            tMax.z += tDelta.z;
            cell.z += stp.z;
            axis = 2;
        }
    }

    if (entT < hitT && entT < FarDist) {
        ivec3 ec = ivec3(floor(ro + rd * entT + entN * 0.05));
        color = lit(entC, lightAt(ec), shadeOf(entAxis, entN), false);
        hitT = entT;
        hit = true;
    }
    if (!hit) {
        color = mix(FogColor, SkyColor, clamp(rd.y * 2.5 + 0.2, 0.0, 1.0));
        hitT = FarDist;
    }
    float fog = clamp((hitT - FarDist * 0.55) / (FarDist * 0.45), 0.0, 1.0);
    color = mix(color, FogColor, fog);
    vec3 outc = acc + trans * color;
    float vig = 1.0 - 0.22 * dot(ndc, ndc) * 0.5;
    float grain = (hash(uv * 517.0 + Seed) - 0.5) * 0.035;
    fragColor = vec4(clamp(outc * vig + grain, 0.0, 1.0), 1.0);
    float dv = max(hitT * dot(rd, Fwd), Near);
    gl_FragDepth = hit ? clamp(((FarDist + Near) / (FarDist - Near) - 2.0 * FarDist * Near / ((FarDist - Near) * dv)) * 0.5 + 0.5, 0.0, 1.0) : 1.0;
}
