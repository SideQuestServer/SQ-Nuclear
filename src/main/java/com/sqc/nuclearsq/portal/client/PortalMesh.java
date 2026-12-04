package com.sqc.nuclearsq.portal.client;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class PortalMesh {
    public static final int GX = 5, GY = 7, GZ = 3;
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "geometry/portal_sqc.json");
    private static final float CELL = 1 / 8f;
    private static PortalMesh instance;

    public record Quad(float[] v, float nx, float ny, float nz, int cell) {}

    public record Lamp(List<Quad> off, List<Quad> on, int index) {}

    public record Window(float x0, float y0, float x1, float y1, float z, int index) {}

    public final List<Quad> quads = new ArrayList<>();
    public final List<Lamp> lamps = new ArrayList<>();
    public final List<Window> windows = new ArrayList<>();
    public float hx0 = 0.5f, hy0 = 1, hx1 = 2.5f, hy1 = 4, hz = 0.5f;

    public static PortalMesh get() {
        if (instance == null) {
            instance = new PortalMesh();
            try (Reader r = new InputStreamReader(Minecraft.getInstance().getResourceManager().open(GEO), StandardCharsets.UTF_8)) {
                instance.load(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) {
                LogUtils.getLogger().warn("portal geometry: {}", e.toString());
            }
        }
        return instance;
    }

    public static void reset() {
        instance = null;
    }

    private static float[] vec(JsonArray a) {
        return new float[] {a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    private void load(JsonObject g) {
        for (JsonElement e : g.getAsJsonArray("boxes")) box(e.getAsJsonObject(), quads, false);
        for (JsonElement e : g.getAsJsonArray("lamps")) {
            JsonObject o = e.getAsJsonObject();
            List<Quad> off = new ArrayList<>(), on = new ArrayList<>();
            box(o, off, false);
            box(o, on, true);
            lamps.add(new Lamp(off, on, o.get("i").getAsInt()));
        }
        for (JsonElement e : g.getAsJsonArray("windows")) {
            JsonArray a = e.getAsJsonArray();
            windows.add(new Window(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat(), a.get(4).getAsFloat(), a.get(5).getAsInt()));
        }
        for (JsonElement e : g.getAsJsonArray("cables")) cable(e.getAsJsonObject());
        JsonArray h = g.getAsJsonArray("horizon");
        hx0 = h.get(0).getAsFloat();
        hy0 = h.get(1).getAsFloat();
        hx1 = h.get(2).getAsFloat();
        hy1 = h.get(3).getAsFloat();
        hz = h.get(4).getAsFloat();
    }

    static int cell(float x, float y, float z) {
        int gx = Mth.clamp(Mth.floor(x) + 1, 0, GX - 1), gy = Mth.clamp(Mth.floor(y) + 1, 0, GY - 1), gz = Mth.clamp(Mth.floor(z) + 1, 0, GZ - 1);
        return (gx * GY + gy) * GZ + gz;
    }

    private static Quad quad(float[][] p, float[][] uv, float nx, float ny, float nz) {
        float[] v = new float[20];
        float cx = 0, cy = 0, cz = 0;
        for (int i = 0; i < 4; i++) {
            v[i * 5] = p[i][0];
            v[i * 5 + 1] = p[i][1];
            v[i * 5 + 2] = p[i][2];
            v[i * 5 + 3] = uv[i][0];
            v[i * 5 + 4] = uv[i][1];
            cx += p[i][0] / 4;
            cy += p[i][1] / 4;
            cz += p[i][2] / 4;
        }
        return new Quad(v, nx, ny, nz, cell(cx + nx * 0.3f, cy + ny * 0.3f, cz + nz * 0.3f));
    }

    private static void box(JsonObject o, List<Quad> out, boolean lit) {
        float[] a = vec(o.getAsJsonArray("a")), b = vec(o.getAsJsonArray("b"));
        JsonObject f = o.getAsJsonObject("f");
        for (String name : f.keySet()) {
            JsonArray t = f.getAsJsonArray(name);
            int tile = t.get(0).getAsInt();
            if (lit && tile == 4) tile = 5;
            int w = t.get(1).getAsInt();
            face(name, a, b, tile, w, out);
        }
    }

    private static void face(String name, float[] a, float[] b, int tile, int w, List<Quad> out) {
        float x0 = a[0], y0 = a[1], z0 = a[2], x1 = b[0], y1 = b[1], z1 = b[2];
        float[][] p;
        float a0, a1, b0, b1, nx = 0, ny = 0, nz = 0;
        boolean flat = false;
        switch (name) {
            case "front" -> {
                p = new float[][] {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
                a0 = x0;
                a1 = x1;
                b0 = y0;
                b1 = y1;
                nz = 1;
            }
            case "back" -> {
                p = new float[][] {{x1, y0, z0}, {x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}};
                a0 = -x1;
                a1 = -x0;
                b0 = y0;
                b1 = y1;
                nz = -1;
            }
            case "left" -> {
                p = new float[][] {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}};
                a0 = z0;
                a1 = z1;
                b0 = y0;
                b1 = y1;
                nx = -1;
            }
            case "right" -> {
                p = new float[][] {{x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}};
                a0 = -z1;
                a1 = -z0;
                b0 = y0;
                b1 = y1;
                nx = 1;
            }
            case "top" -> {
                p = new float[][] {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
                a0 = x0;
                a1 = x1;
                b0 = z0;
                b1 = z1;
                ny = 1;
                flat = true;
            }
            case "bottom" -> {
                p = new float[][] {{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}};
                a0 = x0;
                a1 = x1;
                b0 = z1;
                b1 = z0;
                ny = -1;
                flat = true;
            }
            default -> {
                return;
            }
        }
        float tu = (tile % 8) * CELL, tv = (tile / 8) * CELL;
        float base = (float) Math.floor(Math.min(a0, a1) + 1e-4f);
        float ua0 = Mth.clamp(a0 - base, 0, w), ua1 = Mth.clamp(a1 - base, 0, w);
        float bb = (float) Math.floor(Math.min(b0, b1) + 1e-4f);
        float vb0 = Mth.clamp(b0 - bb, 0, 1), vb1 = Mth.clamp(b1 - bb, 0, 1);
        float u0 = tu + ua0 * CELL, u1 = tu + ua1 * CELL;
        float v0 = flat ? tv + vb0 * CELL : tv + (1 - vb0) * CELL, v1 = flat ? tv + vb1 * CELL : tv + (1 - vb1) * CELL;
        float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
        out.add(quad(p, uv, nx, ny, nz));
    }

    private static float[] sub(float[] a, float[] b) {
        return new float[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] norm(float[] a) {
        float l = (float) Math.sqrt(dot(a, a));
        return l < 1e-6f ? new float[] {0, 0, 0} : new float[] {a[0] / l, a[1] / l, a[2] / l};
    }

    private static float[] add(float[] a, float[] b, float k) {
        return new float[] {a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k};
    }

    private void cable(JsonObject o) {
        float r = o.get("r").getAsFloat();
        int tile = o.get("t").getAsInt();
        JsonArray pa = o.getAsJsonArray("p");
        int n = pa.size();
        if (n < 2) return;
        float[][] pts = new float[n][];
        for (int i = 0; i < n; i++) pts[i] = vec(pa.get(i).getAsJsonArray());
        float[][] dirs = new float[n - 1][];
        for (int i = 0; i < n - 1; i++) dirs[i] = norm(sub(pts[i + 1], pts[i]));
        float[] t0 = dirs[0];
        float[] ref = Math.abs(t0[1]) > 0.9f ? new float[] {0, 0, 1} : new float[] {0, 1, 0};
        float[] nrm = norm(cross(ref, t0));
        float rc = r / (float) Math.cos(Math.PI / 8);
        float[][][] rings = new float[n][8][];
        float[][][] ringN = new float[n][8][];
        float[] len = new float[n];
        for (int i = 0; i < n; i++) {
            float[] din = i > 0 ? dirs[i - 1] : dirs[0], dout = i < n - 1 ? dirs[i] : dirs[n - 2];
            float[] t = norm(add(din, dout, 1));
            if (dot(t, t) < 0.5f) t = dout;
            nrm = norm(add(nrm, t, -dot(nrm, t)));
            float[] bin = cross(t, nrm);
            float c = dot(t, din);
            float[] bend = norm(sub(din, dout));
            float k = c > 0.2f ? 1 / c - 1 : 0;
            if (i > 0) len[i] = len[i - 1] + (float) Math.sqrt(dot(sub(pts[i], pts[i - 1]), sub(pts[i], pts[i - 1])));
            for (int j = 0; j < 8; j++) {
                double ang = Math.PI / 8 + j * Math.PI / 4;
                float[] off = add(new float[] {nrm[0] * (float) Math.cos(ang), nrm[1] * (float) Math.cos(ang), nrm[2] * (float) Math.cos(ang)}, bin, (float) Math.sin(ang));
                off = add(off, bend, dot(off, bend) * k);
                rings[i][j] = add(pts[i], off, rc);
                double am = j * Math.PI / 4 + Math.PI / 4;
                ringN[i][j] = add(new float[] {nrm[0] * (float) Math.cos(am), nrm[1] * (float) Math.cos(am), nrm[2] * (float) Math.cos(am)}, bin, (float) Math.sin(am));
            }
        }
        float tu = (tile % 8) * CELL, tv = (tile / 8) * CELL;
        for (int i = 0; i < n - 1; i++) {
            float va = tv + (len[i] % 1f) * CELL, vb = va + (len[i + 1] - len[i]) * CELL;
            float[] mid = norm(add(dirs[i], dirs[i], 0));
            for (int j = 0; j < 8; j++) {
                int j1 = (j + 1) % 8;
                float[] fn = norm(add(ringN[i][j], ringN[i + 1][j], 1));
                float[] fnp = norm(add(fn, mid, -dot(fn, mid)));
                float u0 = tu + j * 2 / 128f, u1 = u0 + 2 / 128f;
                float[][] p = {rings[i][j], rings[i][j1], rings[i + 1][j1], rings[i + 1][j]};
                float[][] uv = {{u0, va}, {u1, va}, {u1, vb}, {u0, vb}};
                splitV(p, uv, fnp, tv);
            }
        }
        JsonArray caps = o.getAsJsonArray("caps");
        for (int e = 0; e < 2; e++) {
            if (caps == null || !caps.get(e).getAsBoolean()) continue;
            int i = e == 0 ? 0 : n - 1;
            float[] d = e == 0 ? new float[] {-dirs[0][0], -dirs[0][1], -dirs[0][2]} : dirs[n - 2];
            float[][] rg = rings[i];
            int[][] idx = {{0, 1, 2, 3}, {0, 3, 4, 7}, {4, 5, 6, 7}};
            for (int[] q : idx) {
                float[][] p = {rg[q[0]], rg[q[1]], rg[q[2]], rg[q[3]]};
                float[][] uv = new float[4][];
                for (int m = 0; m < 4; m++) uv[m] = new float[] {tu + (q[m] + 0.5f) * 2 / 128f, tv + 0.5f * CELL};
                quads.add(quad(p, uv, d[0], d[1], d[2]));
            }
        }
    }

    private void splitV(float[][] p, float[][] uv, float[] n, float tv) {
        float va = uv[0][1], vb = uv[2][1];
        float lim = tv + CELL;
        if (vb <= lim + 1e-5f) {
            quads.add(quad(p, uv, n[0], n[1], n[2]));
            return;
        }
        float s = (lim - va) / (vb - va);
        float[] m0 = lerp(p[0], p[3], s), m1 = lerp(p[1], p[2], s);
        quads.add(quad(new float[][] {p[0], p[1], m1, m0}, new float[][] {uv[0], uv[1], {uv[1][0], lim}, {uv[0][0], lim}}, n[0], n[1], n[2]));
        float rest = vb - lim;
        splitV(new float[][] {m0, m1, p[2], p[3]}, new float[][] {{uv[0][0], tv}, {uv[1][0], tv}, {uv[2][0], tv + rest}, {uv[3][0], tv + rest}}, n, tv);
    }

    private static float[] lerp(float[] a, float[] b, float s) {
        return new float[] {a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s, a[2] + (b[2] - a[2]) * s};
    }
}
