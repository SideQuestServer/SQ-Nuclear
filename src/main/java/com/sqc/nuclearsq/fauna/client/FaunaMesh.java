package com.sqc.nuclearsq.fauna.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.compat.iris.IrisCompat;

final class FaunaMesh {
    static final int STRIDE = 23, PLAIN = 0, WOOL = 1, MUSHROOM = 2, GLOW = 3, GLASS = 4, GROUPS = 5;
    private static final float SMALL = 1.6f, SLACK = 0.12f;
    private static final Vector3f N = new Vector3f();
    private static boolean perspective;

    final String[] names;
    final int[] parent;
    final float[][] at;
    final Quaternionf[] turn;
    final float[][][] near = new float[GROUPS][][], far = new float[GROUPS][][];
    final boolean[] filled = new boolean[GROUPS];
    private final Map<String, Integer> index = new HashMap<>();
    private float[][] swollen;

    FaunaMesh(DataInputStream in) throws IOException {
        float tw = in.readUnsignedShort(), th = in.readUnsignedShort();
        int n = in.readUnsignedShort();
        names = new String[n];
        parent = new int[n];
        at = new float[n][];
        turn = new Quaternionf[n];
        for (int g = 0; g < GROUPS; g++) {
            near[g] = new float[n][];
            far[g] = new float[n][];
        }
        for (int i = 0; i < n; i++) {
            names[i] = FaunaMotion.word(in);
            index.put(names[i], i);
            parent[i] = in.readShort();
            at[i] = new float[] {in.readFloat(), in.readFloat(), in.readFloat()};
            float x = in.readFloat(), y = in.readFloat(), z = in.readFloat();
            turn[i] = new Quaternionf().rotationZYX(z, y, x);
            List<List<float[]>> a = lists(), b = lists();
            for (int k = in.readUnsignedShort(); k > 0; k--) {
                int u = in.readUnsignedShort(), v = in.readUnsignedShort();
                float[] o = new float[6];
                for (int j = 0; j < 6; j++) o[j] = in.readFloat();
                int w = in.readUnsignedShort(), h = in.readUnsignedShort(), d = in.readUnsignedShort(), flags = in.readUnsignedByte();
                float[] q = box(o, 0, u, v, w, h, d, tw, th, false, 63);
                int group = (flags & 2) != 0 ? WOOL : (flags & 4) != 0 ? MUSHROOM : (flags & 8) != 0 ? GLASS : PLAIN;
                boolean big = Math.max(o[3], Math.max(o[4], o[5])) > SMALL;
                a.get(group).add(q);
                if (big) b.get(group).add(q);
                filled[group] = true;
                if ((flags & 1) == 0) continue;
                a.get(GLOW).add(q);
                b.get(GLOW).add(q);
                filled[GLOW] = true;
            }
            for (int g = 0; g < GROUPS; g++) {
                near[g][i] = join(a.get(g));
                far[g][i] = join(b.get(g));
            }
        }
    }

    private static List<List<float[]>> lists() {
        List<List<float[]>> out = new ArrayList<>();
        for (int g = 0; g < GROUPS; g++) out.add(new ArrayList<>());
        return out;
    }

    int node(String name) {
        return index.getOrDefault(name, -1);
    }

    boolean[] below(String... roots) {
        boolean[] out = new boolean[names.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = parent[i] >= 0 && out[parent[i]];
            for (String r : roots) out[i] |= names[i].equals(r);
        }
        return out;
    }

    float[][] swollen() {
        if (swollen != null) return swollen;
        float[][] out = new float[names.length][];
        for (int i = 0; i < out.length; i++) {
            List<float[]> all = new ArrayList<>();
            for (int g = 0; g < 3; g++) {
                float[] q = far[g][i].clone();
                for (int b = 0; b < q.length; b += STRIDE * 6) {
                    float cx = 0, cy = 0, cz = 0;
                    for (int f = 0; f < 2; f++) for (int j = b + f * STRIDE + 3; j < b + f * STRIDE + STRIDE; j += 5) {
                        cx += q[j] / 8;
                        cy += q[j + 1] / 8;
                        cz += q[j + 2] / 8;
                    }
                    for (int f = 0; f < 6; f++) for (int j = b + f * STRIDE + 3; j < b + f * STRIDE + STRIDE; j += 5) {
                        q[j] += Math.signum(q[j] - cx) * 0.8f;
                        q[j + 1] += Math.signum(q[j + 1] - cy) * 0.8f;
                        q[j + 2] += Math.signum(q[j + 2] - cz) * 0.8f;
                    }
                }
                all.add(q);
            }
            out[i] = join(all);
        }
        return swollen = out;
    }

    static float[] join(List<float[]> parts) {
        int n = 0;
        for (float[] p : parts) n += p.length;
        float[] out = new float[n];
        n = 0;
        for (float[] p : parts) {
            System.arraycopy(p, 0, out, n, p.length);
            n += p.length;
        }
        return out;
    }

    static float[] box(float[] o, float grow, float u, float v, float w, float h, float d, float tw, float th, boolean mirror, int mask) {
        float x = o[0] - grow, y = o[1] - grow, z = o[2] - grow, X = o[0] + o[3] + grow, Y = o[1] + o[4] + grow, Z = o[2] + o[5] + grow;
        float a = u + d, c = a + w, e = v + d, f = e + h, q = c + w, r = c + d, k = r + w;
        float[][] faces = {
                {0, -1, 0, x, y, Z, X, y, Z, X, y, z, x, y, z, a, v, c, e},
                {0, 1, 0, x, Y, Z, X, Y, Z, X, Y, z, x, Y, z, c, v, q, e},
                {-1, 0, 0, x, y, Z, x, y, z, x, Y, z, x, Y, Z, u, e, a, f},
                {0, 0, -1, x, y, z, X, y, z, X, Y, z, x, Y, z, a, e, c, f},
                {1, 0, 0, X, y, z, X, y, Z, X, Y, Z, X, Y, z, c, e, r, f},
                {0, 0, 1, X, y, Z, x, y, Z, x, Y, Z, X, Y, Z, r, e, k, f}};
        int n = 0;
        float[] out = new float[Integer.bitCount(mask) * STRIDE];
        for (int i = 0; i < 6; i++) {
            if ((mask >> i & 1) == 0) continue;
            float[] s = faces[i], t = mirror && (i == 2 || i == 4) ? faces[6 - i] : s;
            float u1 = t[15] / tw, v1 = t[16] / th, u2 = t[17] / tw, v2 = t[18] / th;
            if (mirror) {
                float swap = u1;
                u1 = u2;
                u2 = swap;
            }
            float[] us = {u1, u2, u2, u1}, vs = {v1, v1, v2, v2};
            for (int j = 0; j < 3; j++) out[n++] = s[j];
            for (int j = 0; j < 4; j++) {
                for (int m = 0; m < 3; m++) out[n++] = s[3 + j * 3 + m];
                out[n++] = us[j];
                out[n++] = vs[j];
            }
        }
        return out;
    }

    static void view() {
        perspective = Math.abs(RenderSystem.getProjectionMatrix().m33()) < 1e-3f && !IrisCompat.shadowPass();
    }

    static void emit(VertexConsumer vc, Matrix4f m, float[] q, int color, int light, int overlay) {
        boolean solid = perspective && (color >>> 24) == 255;
        for (int i = 0; i < q.length; i += STRIDE) {
            m.transformDirection(N.set(q[i], q[i + 1], q[i + 2]));
            if (solid) {
                float x = q[i + 3], y = q[i + 4], z = q[i + 5];
                if (N.x * (m.m00() * x + m.m10() * y + m.m20() * z + m.m30()) + N.y * (m.m01() * x + m.m11() * y + m.m21() * z + m.m31()) + N.z * (m.m02() * x + m.m12() * y + m.m22() * z + m.m32()) > SLACK * N.length()) continue;
            }
            N.normalize();
            for (int j = i + 3; j < i + STRIDE; j += 5) {
                float x = q[j], y = q[j + 1], z = q[j + 2];
                vc.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
                        color, q[j + 3], q[j + 4], overlay, light, N.x, N.y, N.z);
            }
        }
    }
}
