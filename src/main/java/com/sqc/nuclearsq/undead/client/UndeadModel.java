package com.sqc.nuclearsq.undead.client;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;

final class UndeadModel {
    static final int STRIDE = 23, LEVELS = 3, TRS = 10;
    private static final Map<String, UndeadModel> MODELS = new HashMap<>();
    private static final Map<String, Rig> RIGS = new HashMap<>();
    private static Map<String, float[]> voices;
    private static final Vector3f N = new Vector3f();

    final float scale;
    final String[] names;
    final int[] parent;
    final float[][] boxes;
    final int[] boxLevel, boxNode;
    final float[][][] quads, glow;
    final boolean overlaid;

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, path);
    }

    static void clear() {
        MODELS.clear();
        RIGS.clear();
        voices = null;
        CorpseRenderer.clear();
    }

    static JsonElement json(String path) {
        try (var in = new InputStreamReader(Minecraft.getInstance().getResourceManager().open(id(path)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static UndeadModel model(String name) {
        return MODELS.computeIfAbsent(name, n -> new UndeadModel(json("undead/" + n + ".json").getAsJsonObject()));
    }

    static float[] voice(String name) {
        if (voices == null) {
            voices = new HashMap<>();
            for (var e : json("undead/voices.json").getAsJsonObject().entrySet()) voices.put(e.getKey(), floats(e.getValue().getAsJsonArray()));
        }
        return voices.get(name);
    }

    static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    private UndeadModel(JsonObject j) {
        scale = 1f / j.get("scale").getAsFloat();
        float size = j.get("size").getAsFloat(), high = j.has("high") ? j.get("high").getAsFloat() : size;
        overlaid = high > size;
        JsonArray nodes = j.getAsJsonArray("nodes");
        int n = nodes.size();
        names = new String[n];
        parent = new int[n];
        quads = new float[LEVELS][n][];
        glow = new float[LEVELS][n][];
        List<float[]> all = new ArrayList<>();
        List<int[]> info = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            JsonObject o = nodes.get(i).getAsJsonObject();
            names[i] = o.get("n").getAsString();
            parent[i] = o.get("p").getAsInt();
            List<List<float[]>> plain = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()), lit = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            for (JsonElement b : o.getAsJsonArray("b")) {
                float[] f = floats(b.getAsJsonArray()), q = box(f, size, high);
                int lod = (int) f[10];
                all.add(q);
                info.add(new int[] {lod, i});
                for (int l = 0; l <= lod; l++) {
                    if (f[11] == 0 || overlaid) plain.get(l).add(q);
                    if (f[11] > 0) lit.get(l).add(overlaid ? lower(q) : q);
                }
            }
            for (int l = 0; l < LEVELS; l++) {
                quads[l][i] = join(plain.get(l));
                glow[l][i] = join(lit.get(l));
            }
        }
        boxes = all.toArray(new float[0][]);
        boxLevel = info.stream().mapToInt(a -> a[0]).toArray();
        boxNode = info.stream().mapToInt(a -> a[1]).toArray();
    }

    int node(String name) {
        for (int i = 0; i < names.length; i++) if (names[i].equals(name)) return i;
        return -1;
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

    private static float[] lower(float[] q) {
        float[] o = q.clone();
        for (int i = 0; i < o.length; i += STRIDE) for (int j = i + 7; j < i + STRIDE; j += 5) o[j] += 0.5f;
        return o;
    }

    private static float[] box(float[] b, float size, float high) {
        float g = b[6], x = b[0] - g, y = b[1] - g, z = b[2] - g, X = b[0] + b[3] + g, Y = b[1] + b[4] + g, Z = b[2] + b[5] + g;
        if (b.length > 12) {
            y *= b[12];
            Y *= b[12];
        }
        float w = b[3], h = b[4], d = b[5], u = b[7], v = b[8], a = u + d, c = a + w, e = v + d, f = e + h, q = c + w, r = c + d, k = r + w;
        float[][] faces = {
                {0, -1, 0, X, y, Z, x, y, Z, x, y, z, X, y, z, a, v, c, e},
                {0, 1, 0, X, Y, z, x, Y, z, x, Y, Z, X, Y, Z, c, e, q, v},
                {-1, 0, 0, x, y, z, x, y, Z, x, Y, Z, x, Y, z, u, e, a, f},
                {0, 0, -1, X, y, z, x, y, z, x, Y, z, X, Y, z, a, e, c, f},
                {1, 0, 0, X, y, Z, X, y, z, X, Y, z, X, Y, Z, c, e, r, f},
                {0, 0, 1, x, y, Z, X, y, Z, X, Y, Z, x, Y, Z, r, e, k, f}};
        int mask = (int) b[9], n = 0;
        float[] out = new float[Integer.bitCount(mask) * STRIDE];
        for (int i = 0; i < 6; i++) {
            if ((mask >> i & 1) == 0) continue;
            float[] s = faces[i];
            float u1 = s[15] / size, v1 = s[16] / high, u2 = s[17] / size, v2 = s[18] / high;
            float[] us = {u2, u1, u1, u2}, vs = {v1, v1, v2, v2};
            for (int j = 0; j < 3; j++) out[n++] = s[j];
            for (int j = 0; j < 4; j++) {
                for (int m = 0; m < 3; m++) out[n++] = s[3 + j * 3 + m];
                out[n++] = us[j];
                out[n++] = vs[j];
            }
        }
        return out;
    }

    static void emit(VertexConsumer vc, Matrix4f m, float[] q, int color, int light, int overlay) {
        for (int i = 0; i < q.length; i += STRIDE) {
            m.transformDirection(N.set(q[i], q[i + 1], q[i + 2])).normalize();
            for (int j = i + 3; j < i + STRIDE; j += 5) {
                float x = q[j], y = q[j + 1], z = q[j + 2];
                vc.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
                        color, q[j + 3], q[j + 4], overlay, light, N.x, N.y, N.z);
            }
        }
    }

    void draw(VertexConsumer vc, Matrix4f base, Matrix4f[] world, boolean[] hidden, int lod, boolean eyes, int light, int overlay) {
        Matrix4f m = new Matrix4f();
        for (int i = 0; i < names.length; i++) {
            float[] q = quads[lod][i], g = glow[lod][i];
            if (hidden[i] || q.length + g.length == 0) continue;
            base.mul(world[i], m);
            emit(vc, m, q, -1, light, overlay);
            if (g.length > 0 && (eyes || !overlaid)) emit(vc, m, g, -1, eyes ? LightTexture.FULL_BRIGHT : light, overlay);
        }
    }

    static void root(PoseStack ps, float scale) {
        ps.scale(-scale, -scale, scale);
        ps.translate(0, -24, 0);
    }

    static final class Clip {
        String name;
        float dur, dist;
        boolean loop, eyes, whole;
        int frames;
        boolean[] hidden, nodes;
        short[][] tracks;

        void sample(float t, float[] out) {
            float f = t / dur * (loop ? frames : frames - 1);
            int a = (int) Math.floor(f), b;
            f -= a;
            if (loop) {
                a = Math.floorMod(a, frames);
                b = (a + 1) % frames;
            } else {
                if (a < 0) f = 0;
                a = Math.max(0, Math.min(frames - 1, a));
                b = Math.min(frames - 1, a + 1);
            }
            for (int i = 0; i < tracks.length; i++) {
                short[] tr = tracks[i];
                int part = i % 3, len = part == 1 ? 4 : 3, o = i / 3 * TRS + (part == 0 ? 0 : part == 1 ? 3 : 7);
                float k = part == 0 ? 0.01f : part == 1 ? 1f / 8191 : 1f / 2048;
                boolean still = tr.length == len;
                float l = 0;
                for (int c = 0; c < len; c++) {
                    float v = still ? tr[c] * k : (tr[a * len + c] * (1 - f) + tr[b * len + c] * f) * k;
                    out[o + c] = v;
                    l += v * v;
                }
                if (part != 1) continue;
                l = 1f / (float) Math.sqrt(l);
                for (int c = 0; c < 4; c++) out[o + c] *= l;
            }
        }
    }

    static void flip(float[] pose, Clip k, int[] partner) {
        for (int n = 0; n < partner.length; n++) {
            int p = partner[n];
            if (p < n) continue;
            for (int part = 0; part < 3; part++) {
                int len = part == 1 ? 4 : 3, a = n * TRS + (part == 0 ? 0 : part == 1 ? 3 : 7), b = p * TRS + a - n * TRS;
                if (k.tracks[n * 3 + part].length == len && k.tracks[p * 3 + part].length == len) continue;
                for (int c = 0; c < len; c++) {
                    float s = part == 0 && c == 0 || part == 1 && (c == 1 || c == 2) ? -1 : 1, t = pose[a + c];
                    pose[a + c] = pose[b + c] * s;
                    if (p != n) pose[b + c] = t * s;
                }
            }
        }
    }

    int[] partners() {
        int[] out = new int[names.length + 1];
        for (int n = 1; n < out.length; n++) {
            String s = names[n - 1], stem = s.substring(0, Math.max(0, s.length() - 1));
            int o = s.endsWith("_l") ? node(stem + "r") : s.endsWith("_r") ? node(stem + "l") : -1;
            out[n] = o >= 0 ? o + 1 : n;
        }
        return out;
    }

    private static void blend(float[] a, int ai, float[] b, int bi, float f, float[] out, int o, int len) {
        float s = 1;
        if (len == 4 && a[ai] * b[bi] + a[ai + 1] * b[bi + 1] + a[ai + 2] * b[bi + 2] + a[ai + 3] * b[bi + 3] < 0) s = -1;
        float l = 0;
        for (int i = 0; i < len; i++) {
            float v = a[ai + i] * (1 - f) + b[bi + i] * f * s;
            out[o + i] = v;
            l += v * v;
        }
        if (len == 4) {
            l = 1f / (float) Math.sqrt(l);
            for (int i = 0; i < 4; i++) out[o + i] *= l;
        }
    }

    static void mix(float[] into, float[] other, float f, boolean[] only) {
        for (int n = 0; n < into.length / TRS; n++) {
            if (only != null && (n == 0 || !only[n - 1])) continue;
            int o = n * TRS;
            blend(into, o, other, o, f, into, o, 3);
            blend(into, o + 3, other, o + 3, f, into, o + 3, 4);
            blend(into, o + 7, other, o + 7, f, into, o + 7, 3);
        }
    }

    static final class Rig {
        final UndeadModel model;
        final boolean[][] hidden = new boolean[4][];
        final int[] headParent = new int[4];
        final List<Map<String, Clip>> clips = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());

        static Rig of(String id, String model) {
            return RIGS.computeIfAbsent(id, k -> new Rig(k, UndeadModel.model(model)));
        }

        Clip clip(int variant, String name) {
            return clips.get(variant).get(name);
        }

        private Rig(String id, UndeadModel model) {
            this.model = model;
            int n = model.names.length;
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Minecraft.getInstance().getResourceManager().open(UndeadModel.id("undead/" + id + ".anim")))))) {
                for (int v = 0; v < 4; v++) {
                    hidden[v] = set(in, n);
                    headParent[v] = in.readByte();
                }
                int count = in.readShort();
                for (int c = 0; c < count; c++) {
                    Clip k = new Clip();
                    k.name = in.readUTF();
                    int mask = in.readByte();
                    k.dur = in.readFloat();
                    k.dist = in.readFloat();
                    int flags = in.readByte();
                    k.loop = (flags & 1) != 0;
                    k.eyes = (flags & 2) != 0;
                    k.frames = in.readShort();
                    k.hidden = set(in, n);
                    k.nodes = set(in, n);
                    k.whole = true;
                    for (boolean b : k.nodes) if (b) k.whole = false;
                    k.tracks = new short[(n + 1) * 3][];
                    for (int i = 0; i < k.tracks.length; i++) k.tracks[i] = track(in, i % 3 == 1 ? 4 : 3, k.frames);
                    for (int v = 0; v < 4; v++) if ((mask >> v & 1) != 0) clips.get(v).put(k.name, k);
                    if (k.name.equals("lauer") && id.equals("whistler") || k.name.equals("versteckt")) {
                        Clip m = mirror(k);
                        for (int v = 0; v < 4; v++) clips.get(v).put(m.name, m);
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private static int next(DataInputStream in) throws IOException {
            int v = 0;
            for (int shift = 0;; shift += 7) {
                int b = in.readUnsignedByte();
                v |= (b & 127) << shift;
                if (b < 128) return v >>> 1 ^ -(v & 1);
            }
        }

        private static short[] track(DataInputStream in, int len, int frames) throws IOException {
            boolean still = in.readByte() == 0;
            short[] out = new short[still ? len : len * frames];
            for (int c = 0; c < len; c++) {
                int last = 0, step = 0;
                for (int i = 0; i < out.length / len; i++) {
                    step += next(in);
                    last += step;
                    out[i * len + c] = (short) last;
                }
            }
            return out;
        }

        private static boolean[] set(DataInputStream in, int n) throws IOException {
            boolean[] out = new boolean[n];
            for (int k = in.readShort(); k > 0; k--) out[in.readUnsignedByte()] = true;
            return out;
        }

        private Clip mirror(Clip k) {
            Clip m = new Clip();
            m.name = k.name + "_l";
            m.dur = k.dur;
            m.dist = k.dist;
            m.loop = k.loop;
            m.eyes = k.eyes;
            m.whole = k.whole;
            m.frames = k.frames;
            m.hidden = k.hidden;
            m.nodes = k.nodes;
            m.tracks = new short[k.tracks.length][];
            for (int n = 0; n <= model.names.length; n++) {
                int from = n;
                if (n > 0) {
                    String s = model.names[n - 1];
                    int o = s.endsWith("_l") ? model.node(s.substring(0, s.length() - 1) + "r") : s.endsWith("_r") ? model.node(s.substring(0, s.length() - 1) + "l") : -1;
                    if (o >= 0) from = o + 1;
                }
                for (int p = 0; p < 3; p++) {
                    short[] t = k.tracks[from * 3 + p].clone();
                    if (p == 0) for (int i = 0; i < t.length; i += 3) t[i] = (short) -t[i];
                    if (p == 1) for (int i = 0; i < t.length; i += 4) {
                        t[i + 1] = (short) -t[i + 1];
                        t[i + 2] = (short) -t[i + 2];
                    }
                    m.tracks[n * 3 + p] = t;
                }
            }
            return m;
        }
    }
}
