package com.sqc.nuclearsq.door.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.door.DoorBlockEntity;
import com.sqc.nuclearsq.door.DoorPaint;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

final class VaultRenderer {
    private static final double P = 1 / 16.0, E = P / 4, DEG = Math.PI / 180;
    private static final int AU = 0, AV = 1, AN = 2;
    private static final ResourceLocation VAULT_STEEL = tex("vault_steel"), VAULT_BRASS = tex("vault_brass"), VAULT_ARMOR = tex("vault_armor"),
            VAULT_DIAL = tex("vault_dial"), VAULT_SEAL = tex("vault_seal"), VAULT_DARK = tex("vault_dark"), VAULT_RED = tex("vault_red"),
            VAULT_AMBER = tex("vault_amber"), VAULT_CHROME = tex("vault_chrome"), VAULT_FRAME = tex("vault_frame"), VAULT_HAZARD = tex("vault_hazard"),
            VAULT = tex("vault"), HULL = tex("hull"), RUBBER = tex("rubber"), PANE = tex("pane"), LOCK_LAMP = tex("lock_lamp");

    private static final class Group {
        final ResourceLocation tex;
        final boolean glass, glow;
        float[] data = new float[4096];
        int size;

        Group(ResourceLocation tex, boolean glass, boolean glow) {
            this.tex = tex;
            this.glass = glass;
            this.glow = glow;
        }
    }

    private static final class Mesh {
        float[] key = new float[0];
        final List<Group> groups = new ArrayList<>();
    }

    private final Map<DoorBlockEntity, Mesh> meshes = new WeakHashMap<>();
    private final double[][] stack = new double[32][12];
    private int depth;
    private Mesh mesh;
    private Group group;
    private ResourceLocation tex = VAULT_FRAME;
    private boolean translucent, glow, floor, horiz;
    private double w, h;
    private final double[] base = new double[3], uDir = new double[3], vDir = new double[3], nDir = new double[3];

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/door/" + name + ".png");
    }

    private static double clamp(double x, double a, double b) {
        return Math.max(a, Math.min(b, x));
    }

    private static double smooth(double x) {
        x = clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    void draw(DoorRenderer r, DoorBlockEntity be, float f, int width, float height) {
        float[] key = {be.kind().ordinal(), f, width, height, r.base[0], r.base[1], r.base[2], r.uDir[0], r.uDir[1], r.uDir[2], r.vDir[0], r.vDir[1], r.vDir[2],
                r.nDir[0], r.nDir[1], r.nDir[2]};
        mesh = meshes.computeIfAbsent(be, k -> new Mesh());
        if (!Arrays.equals(key, mesh.key)) {
            mesh.key = key;
            for (Group g : mesh.groups) g.size = 0;
            for (int i = 0; i < 3; i++) {
                base[i] = r.base[i];
                uDir[i] = r.uDir[i];
                vDir[i] = r.vDir[i];
                nDir[i] = r.nDir[i];
            }
            w = width;
            h = height;
            depth = 0;
            Arrays.fill(stack[0], 0);
            stack[0][0] = stack[0][5] = stack[0][10] = 1;
            floor = false;
            horiz = be.axis() == Direction.Axis.Y;
            glow = false;
            translucent = false;
            switch (be.kind()) {
                case ROUND_VAULT -> round(f);
                case SECURE_VAULT -> secure(f);
                case BUNKER -> bunker(f);
                default -> old(f);
            }
        }
        PoseStack.Pose pose = r.pose;
        for (Group g : mesh.groups) {
            if (g.size == 0) continue;
            VertexConsumer vc = r.buffers.getBuffer(g.glass ? RenderType.entityTranslucent(DoorPaint.tex(g.tex, be.paint())) : RenderType.entityCutoutNoCull(DoorPaint.tex(g.tex, be.paint())));
            float[] d = g.data;
            for (int i = 0; i < g.size; i += 10) {
                vc.addVertex(pose, d[i], d[i + 1], d[i + 2]).setColor(255, 255, 255, 255).setUv(d[i + 3], d[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(g.glow ? LightTexture.FULL_BRIGHT : r.light(d[i + 8], d[i + 9])).setNormal(pose, d[i + 5], d[i + 6], d[i + 7]);
            }
        }
    }

    private void use(ResourceLocation t) {
        tex = t;
        translucent = false;
        group = null;
    }

    private void glass(ResourceLocation t) {
        tex = t;
        translucent = true;
        group = null;
    }

    private Group group() {
        if (group != null && group.tex == tex && group.glass == translucent && group.glow == glow) return group;
        for (Group g : mesh.groups) {
            if (g.tex == tex && g.glass == translucent && g.glow == glow) return group = g;
        }
        group = new Group(tex, translucent, glow);
        mesh.groups.add(group);
        return group;
    }

    private void quad(double[] q, double nu, double nv, double nn) {
        Group g = group();
        if (g.size + 40 > g.data.length) g.data = Arrays.copyOf(g.data, g.data.length * 2);
        double[] m = stack[depth];
        double ru = m[0] * nu + m[1] * nv + m[2] * nn, rv = m[4] * nu + m[5] * nv + m[6] * nn, rn = m[8] * nu + m[9] * nv + m[10] * nn;
        float nx = (float) (ru * uDir[0] + rv * vDir[0] + rn * nDir[0]), ny = (float) (ru * uDir[1] + rv * vDir[1] + rn * nDir[1]),
                nz = (float) (ru * uDir[2] + rv * vDir[2] + rn * nDir[2]);
        float[] d = g.data;
        int o = g.size;
        for (int i = 0; i < 20; i += 5) {
            double u = q[i], v = q[i + 1], n = q[i + 2];
            double lu = m[0] * u + m[1] * v + m[2] * n + m[3], lv = m[4] * u + m[5] * v + m[6] * n + m[7], ln = m[8] * u + m[9] * v + m[10] * n + m[11];
            d[o] = (float) (base[0] + lu * uDir[0] + lv * vDir[0] + ln * nDir[0]);
            d[o + 1] = (float) (base[1] + lu * uDir[1] + lv * vDir[1] + ln * nDir[1]);
            d[o + 2] = (float) (base[2] + lu * uDir[2] + lv * vDir[2] + ln * nDir[2]);
            d[o + 3] = (float) q[i + 3];
            d[o + 4] = (float) q[i + 4];
            d[o + 5] = nx;
            d[o + 6] = ny;
            d[o + 7] = nz;
            d[o + 8] = (float) lu;
            d[o + 9] = (float) lv;
            o += 10;
        }
        g.size = o;
    }

    private void quad(double u0, double v0, double n0, double s0, double t0, double u1, double v1, double n1, double s1, double t1,
                      double u2, double v2, double n2, double s2, double t2, double u3, double v3, double n3, double s3, double t3,
                      double nu, double nv, double nn) {
        quad(new double[] {u0, v0, n0, s0, t0, u1, v1, n1, s1, t1, u2, v2, n2, s2, t2, u3, v3, n3, s3, t3}, nu, nv, nn);
    }

    private void box(double u0, double v0, double n0, double u1, double v1, double n1, double au, double av) {
        if (u1 <= u0 || v1 <= v0) return;
        if (floor) {
            double[] m = stack[depth];
            double top = -1;
            for (double u : new double[] {u0, u1}) for (double v : new double[] {v0, v1}) for (double n : new double[] {n0, n1}) top = Math.max(top, m[4] * u + m[5] * v + m[6] * n + m[7]);
            if (top < 0.001) return;
        }
        for (int k = 0; k < 2; k++) {
            double n = k == 0 ? n0 : n1, u = k == 0 ? u0 : u1, v = k == 0 ? v0 : v1, s = k * 2 - 1;
            quad(u0, v0, n, u0 - au, av - v0, u1, v0, n, u1 - au, av - v0, u1, v1, n, u1 - au, av - v1, u0, v1, n, u0 - au, av - v1, 0, 0, s);
            quad(u, v0, n0, n0, av - v0, u, v0, n1, n1, av - v0, u, v1, n1, n1, av - v1, u, v1, n0, n0, av - v1, s, 0, 0);
            quad(u0, v, n0, u0 - au, n0, u1, v, n0, u1 - au, n0, u1, v, n1, u1 - au, n1, u0, v, n1, u0 - au, n1, 0, s, 0);
        }
    }

    private void span(double o, double d, double x0, double x1, double v0, double v1, double n0, double n1) {
        box(Math.min(o + d * x0, o + d * x1), v0, n0, Math.max(o + d * x0, o + d * x1), v1, n1, 0, 0);
    }

    private void push(double[] a) {
        double[] m = stack[depth], o = stack[++depth];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 4; c++) {
                o[r * 4 + c] = m[r * 4] * a[c] + m[r * 4 + 1] * a[4 + c] + m[r * 4 + 2] * a[8 + c] + (c == 3 ? m[r * 4 + 3] : 0);
            }
        }
    }

    private void turn(double deg, int axis, double u, double v, double n) {
        double c = Math.cos(deg * DEG), s = Math.sin(deg * DEG);
        double[] rot = axis == AU ? new double[] {1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0}
                : axis == AV ? new double[] {c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0} : new double[] {c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0};
        double[] p = {u, v, n};
        for (int r = 0; r < 3; r++) rot[r * 4 + 3] = p[r] - rot[r * 4] * u - rot[r * 4 + 1] * v - rot[r * 4 + 2] * n;
        push(rot);
    }

    private void move(double u, double v, double n) {
        push(new double[] {1, 0, 0, u, 0, 1, 0, v, 0, 0, 1, n});
    }

    private void back() {
        depth--;
    }

    private void face(double cu, double cv, double r, double n) {
        quad(cu - r, cv - r, n, 0, 1, cu + r, cv - r, n, 1, 1, cu + r, cv + r, n, 1, 0, cu - r, cv + r, n, 0, 0, 0, 0, -1);
    }

    private void hoop(double cu, double cv, double ri, double ro, double n0, double n1, double spin) {
        hoop(cu, cv, ri, ro, n0, n1, spin, 0);
    }

    private void hoop(double cu, double cv, double ri, double ro, double n0, double n1, double spin, int k) {
        if (k == 0) k = ro > 1.5 ? 48 : ro > 0.6 ? 32 : 16;
        if (ri < 0) ri = 0;
        double c = 1 / Math.cos(Math.PI / k), a0 = (spin + 90) * DEG - Math.PI / k, st = 2 * Math.PI / k;
        double au = cu - 0.5, av = cv + 0.5, side = 2 * ro * Math.tan(Math.PI / k), sidei = 2 * ri * Math.tan(Math.PI / k);
        for (int j = 0; j < k; j++) {
            double ca = Math.cos(a0 + st * j), sa = Math.sin(a0 + st * j), cb = Math.cos(a0 + st * (j + 1)), sb = Math.sin(a0 + st * (j + 1));
            double iu0 = cu + ri * c * ca, iv0 = cv + ri * c * sa, iu1 = cu + ri * c * cb, iv1 = cv + ri * c * sb;
            double ou0 = cu + ro * c * ca, ov0 = cv + ro * c * sa, ou1 = cu + ro * c * cb, ov1 = cv + ro * c * sb;
            double mu = Math.cos(a0 + st * (j + 0.5)), mv = Math.sin(a0 + st * (j + 0.5));
            for (int e = 0; e < 2; e++) {
                double n = e == 0 ? n0 : n1;
                quad(iu0, iv0, n, iu0 - au, av - iv0, ou0, ov0, n, ou0 - au, av - ov0, ou1, ov1, n, ou1 - au, av - ov1, iu1, iv1, n, iu1 - au, av - iv1, 0, 0, e * 2 - 1);
            }
            double t0 = j * side, t1 = t0 + side;
            quad(ou0, ov0, n0, t0, n0, ou1, ov1, n0, t1, n0, ou1, ov1, n1, t1, n1, ou0, ov0, n1, t0, n1, mu, mv, 0);
            if (ri > 0) {
                double s0 = j * sidei, s1 = s0 + sidei;
                quad(iu0, iv0, n0, s0, n0, iu1, iv1, n0, s1, n0, iu1, iv1, n1, s1, n1, iu0, iv0, n1, s0, n1, -mu, -mv, 0);
            }
        }
    }

    private void disc(double cu, double cv, double r, double n0, double n1) {
        disc(cu, cv, r, n0, n1, P, false);
    }

    private void cyl(double cu, double cv, double r, double n0, double n1) {
        cyl(cu, cv, r, n0, n1, 16);
    }

    private void cyl(double cu, double cv, double r, double n0, double n1, int k) {
        double rv = r / Math.cos(Math.PI / k), au = cu - 0.19, av = cv + 0.5, g = 0.03 * P, side = 2 * r * Math.tan(Math.PI / k);
        double[] pu = new double[k], pv = new double[k];
        for (int j = 0; j < k; j++) {
            double a = Math.PI / k * (2 * j + 1);
            pu[j] = cu + rv * Math.cos(a);
            pv[j] = cv + rv * Math.sin(a);
        }
        for (int j = 0; j < k; j++) {
            int i = (j + 1) % k;
            double t0 = j * side, t1 = t0 + side, a = Math.PI / k * (2 * j + 2);
            quad(pu[j], pv[j], n0, t0, n0, pu[i], pv[i], n0, t1, n0, pu[i], pv[i], n1, t1, n1, pu[j], pv[j], n1, t0, n1, Math.cos(a), Math.sin(a), 0);
        }
        for (int e = 0; e < 2; e++) {
            double n = e == 0 ? n0 - g : n1 + g;
            for (int j = 1; j + 1 < k; j += 2) {
                int l = Math.min(j + 2, k - 1);
                quad(pu[0], pv[0], n, pu[0] - au, av - pv[0], pu[j], pv[j], n, pu[j] - au, av - pv[j], pu[j + 1], pv[j + 1], n, pu[j + 1] - au, av - pv[j + 1],
                        pu[l], pv[l], n, pu[l] - au, av - pv[l], 0, 0, e * 2 - 1);
            }
        }
    }

    private void bar(double cu, double v0, double v1, double r, double nc) {
        double rv = r / Math.cos(Math.PI / 8), g = 0.03 * P, side = 2 * r * Math.tan(Math.PI / 8);
        double[] pu = new double[8], pn = new double[8];
        for (int j = 0; j < 8; j++) {
            double a = Math.PI / 8 * (2 * j + 1);
            pu[j] = cu + rv * Math.cos(a);
            pn[j] = nc + rv * Math.sin(a);
        }
        for (int j = 0; j < 8; j++) {
            int i = (j + 1) % 8;
            double t0 = j * side, t1 = t0 + side, a = Math.PI / 8 * (2 * j + 2);
            quad(pu[j], v0, pn[j], t0, 0.5, pu[i], v0, pn[i], t1, 0.5, pu[i], v1, pn[i], t1, 0.5 - (v1 - v0), pu[j], v1, pn[j], t0, 0.5 - (v1 - v0), Math.cos(a), 0, Math.sin(a));
        }
        for (int e = 0; e < 2; e++) {
            double v = e == 0 ? v0 - g : v1 + g;
            for (int j = 1; j + 1 < 8; j += 2) {
                int l = Math.min(j + 2, 7);
                quad(pu[0], v, pn[0], pu[0] - cu + 0.19, pn[0], pu[j], v, pn[j], pu[j] - cu + 0.19, pn[j], pu[j + 1], v, pn[j + 1], pu[j + 1] - cu + 0.19, pn[j + 1],
                        pu[l], v, pn[l], pu[l] - cu + 0.19, pn[l], 0, e * 2 - 1, 0);
            }
        }
    }

    private void rodV(double u, double v0, double v1, double rodr) {
        box(u - rodr, v0, 8 * P - rodr * 0.45, u + rodr, v1, 8 * P + rodr * 0.45, 0, 0);
        box(u - rodr * 0.45, v0, 8 * P - rodr, u + rodr * 0.45, v1, 8 * P + rodr, 0, 0);
    }

    private void disc(double cu, double cv, double r, double n0, double n1, double step, boolean ins) {
        double rows = Math.ceil(2 * r / step - 1e-6), v0 = cv - rows * step / 2;
        for (int j = 0; j < rows; j++) {
            double a = v0 + j * step, b = a + step, mid = ins ? Math.max(Math.abs(a - cv), Math.abs(b - cv)) : Math.abs((a + b) / 2 - cv);
            if (mid >= r) continue;
            double hw = ins ? Math.floor(Math.sqrt(r * r - mid * mid) / P * 2) / 2 * P : Math.round(Math.sqrt(r * r - mid * mid) / P * 2) / 2.0 * P;
            if (hw <= 0) continue;
            box(cu - hw, Math.max(a, cv - r), n0, cu + hw, Math.min(b, cv + r), n1, 0, 0);
        }
    }
    private void plate(double u0, double v0, double u1, double v1, double cu, double cv, double r, double n0, double n1, double step, boolean ins) {
        double rows = Math.ceil((v1 - v0) / step - 1e-6);
        for (int j = 0; j < rows; j++) {
            double a = v0 + j * step, b = Math.min(v1, a + step), mid = ins ? (a < cv && b > cv ? 0 : Math.min(Math.abs(a - cv), Math.abs(b - cv))) : Math.abs((a + b) / 2 - cv);
            if (mid >= r) { box(u0, a, n0, u1, b, n1, 0, 0); continue; }
            double hw = ins ? Math.ceil(Math.sqrt(r * r - mid * mid) / P * 2) / 2 * P : Math.round(Math.sqrt(r * r - mid * mid) / P * 2) / 2.0 * P;
            box(u0, a, n0, cu - hw, b, n1, 0, 0);
            box(cu + hw, a, n0, u1, b, n1, 0, 0);
        }
    }
    private void post(double cu, double cn, double r, double v0, double v1) {
        double half = r * 0.19891237;
        for (int i = 0; i < 8; i++) {
            turn(22.5 * i, AV, cu, 0, cn);
            box(cu - r, v0, cn - half, cu + r, v1, cn + half, cu - r, v1);
            back();
        }
    }
    private void rod(double u0, double u1, double cv, double cn, double r) {
        box(u0, cv - r, cn - r * 0.45, u1, cv + r, cn + r * 0.45, 0, 0);
        box(u0 + 0.05 * P, cv - r * 0.45, cn - r, u1 - 0.05 * P, cv + r * 0.45, cn + r, 0, 0);
    }
    private void cross(double cu, double cv, double r, double n0, double n1) {
        box(cu - r, cv - r * 0.45, n0, cu + r, cv + r * 0.45, n1, cu, cv);
        box(cu - r * 0.45, cv - r, n0, cu + r * 0.45, cv + r, n1, cu, cv);
    }
    private void dot(double cu, double cv, double r, double n, double s) {
        double rv = r / Math.cos(Math.PI / 8), au = cu - 0.19, av = cv + 0.5;
        double[] pu = new double[8], pv = new double[8];
        for (int j = 0; j < 8; j++) {
            double a = Math.PI / 8 * (2 * j + 1);
            pu[j] = cu + rv * Math.cos(a);
            pv[j] = cv + rv * Math.sin(a);
        }
        for (int j = 1; j + 1 < 8; j += 2) {
            int l = Math.min(j + 2, 7);
            quad(pu[0], pv[0], n, pu[0] - au, av - pv[0], pu[j], pv[j], n, pu[j] - au, av - pv[j], pu[j + 1], pv[j + 1], n, pu[j + 1] - au, av - pv[j + 1],
                    pu[l], pv[l], n, pu[l] - au, av - pv[l], 0, 0, s);
        }
    }

    private void knob(double cu, double cv, double r, double n0, double n1) {
        cyl(cu, cv, r, n0, n1, 8);
        if (n1 - n0 > r * 0.4) cyl(cu, cv, r * 0.72, n0 - Math.min(0.15 * P, r * 0.3), n0, 8);
    }
    private void screw(double cu, double cv, double r, double n, double out) {
        cyl(cu, cv, r, n - out, n, 8);
        cyl(cu, cv, r * 0.7, n - out - r * 0.25, n - out, 8);
    }
    private void grip(double cu, double cv, double r, double n0, double n1, ResourceLocation mat) {
        double L = n1 - n0;
        use(mat);
        cyl(cu, cv, r * 0.55, n1 - L * 0.35, n1);
        cyl(cu, cv, r * 0.8, n1 - L * 0.55, n1 - L * 0.35);
        cyl(cu, cv, r, n0 + L * 0.15, n1 - L * 0.55);
        cyl(cu, cv, r * 0.8, n0, n0 + L * 0.15);
        use(VAULT_CHROME);
        cyl(cu, cv, r * 0.45, n0 - 0.15 * P, n0);
    }
    private void spoke(double cu, double cv, double v0, double v1, double r, double nc, ResourceLocation mat) {
        use(VAULT_CHROME);
        bar(cu, cv + v0, cv + v1, r, nc);
        bar(cu, cv + v0, cv + v0 + (v1 - v0) * 0.25, r * 1.3, nc);
        use(mat);
        bar(cu, cv + v1 - (v1 - v0) * 0.12, cv + v1 - r * 0.5, r * 1.25, nc);
    }
    private void wheel(double cu, double cv, double rw, double rh, double kn, double sp, double nc, double nFront, ResourceLocation mat) {
        for (int i = 0; i < 3; i++) {
            turn(120 * i + 90, AN, cu, cv, 0);
            spoke(cu, cv, rh * 0.7, rw, sp, nc, mat);
            grip(cu, cv + rw, kn, nFront, nc + sp * 1.2, mat);
            back();
        }
        use(VAULT_CHROME);
        cyl(cu, cv, rh * 0.5, nc, nc + sp * 1.6 + 1.2 * P, 16);
        use(mat);
        cyl(cu, cv, rh, nc - sp * 1.4, nc + sp * 1.6, 24);
        use(VAULT_CHROME);
        hoop(cu, cv, rh, rh + 0.3 * P, nc - sp * 0.6, nc + sp * 0.8, 0, 24);
        use(VAULT_CHROME);
        cyl(cu, cv, rh * 0.7, nc - sp * 1.4 - 0.4 * P, nc - sp * 1.4, 24);
        use(VAULT_DARK);
        cyl(cu, cv, rh * 0.3, nc - sp * 1.4 - 0.5 * P, nc - sp * 1.4 - 0.4 * P, 8);
    }
    private void dial(double cu, double cv, double dr, double n, double rot) {
        use(VAULT_DARK);
        cyl(cu, cv, dr + 0.9 * P, n - 0.1 * P, n + 0.7 * P, 24);
        use(VAULT_CHROME);
        hoop(cu, cv, dr, dr + 0.7 * P, n - 0.6 * P, n + 0.1 * P, 0, 24);
        double nk = clamp(Math.round(2 * Math.PI * dr / (0.5 * P)), 16, 48);
        for (int i = 0; i < nk; i++) {
            turn(360 / nk * i, AN, cu, cv, 0);
            box(cu - 0.12 * P, cv + dr + 0.6 * P, n - 0.55 * P, cu + 0.12 * P, cv + dr + 0.8 * P, n + 0.05 * P, 0, 0);
            back();
        }
        use(VAULT_RED);
        box(cu - 0.3 * P, cv + dr + 0.75 * P, n - 0.75 * P, cu + 0.3 * P, cv + dr + 1.25 * P, n - 0.55 * P, 0, 0);
        box(cu - 0.12 * P, cv + dr + 0.5 * P, n - 0.75 * P, cu + 0.12 * P, cv + dr + 0.75 * P, n - 0.55 * P, 0, 0);
        turn(rot, AN, cu, cv, 0);
        use(VAULT_DIAL);
        face(cu, cv, dr, n - 0.3 * P);
        use(VAULT_CHROME);
        cyl(cu, cv, dr * 0.42, n - 0.9 * P, n - 0.3 * P, 16);
        cyl(cu, cv, dr * 0.3, n - 1.3 * P, n - 0.9 * P, 16);
        for (int i = 0; i < 12; i++) {
            turn(30 * i, AN, cu, cv, 0);
            box(cu - 0.1 * P, cv + dr * 0.42 - 0.05 * P, n - 1.0 * P, cu + 0.1 * P, cv + dr * 0.42 + 0.12 * P, n - 0.35 * P, 0, 0);
            back();
        }
        use(VAULT_RED);
        box(cu - 0.1 * P, cv + dr * 0.05, n - 1.35 * P, cu + 0.1 * P, cv + dr * 0.28, n - 1.25 * P, 0, 0);
        back();
    }
    private void tag(double cu, double cv, double pw, double ph, double n0, double n1) {
        use(VAULT_CHROME);
        box(cu - pw - 0.4 * P, cv - ph - 0.4 * P, n0 + 0.2 * P, cu + pw + 0.4 * P, cv + ph + 0.4 * P, n1, 0, 0);
        use(VAULT_BRASS);
        box(cu - pw, cv - ph, n0, cu + pw, cv + ph, n1, 0, 0);
        use(VAULT_DARK);
        double nl = ph > 1.2 * P ? 2 : 1;
        for (int i = 0; i < nl; i++) {
            double y = nl == 1 ? cv : cv + (i == 0 ? ph * 0.3 : -ph * 0.3);
            box(cu - pw * 0.62, y - 0.2 * P, n0 - 0.05 * P, cu + pw * 0.62, y + 0.2 * P, n0, 0, 0);
        }
        use(VAULT_CHROME);
        for (double x : new double[] {cu - pw + 0.6 * P, cu + pw - 0.6 * P}) for (double y : nl == 1 ? new double[] {cv} : new double[] {cv - ph + 0.6 * P, cv + ph - 0.6 * P}) screw(x, y, 0.35 * P, n0, 0.15 * P);
    }
    private void lamp(double cu, double cv, double f) {
        use(VAULT_FRAME);
        box(cu - 2 * P, cv - 1.5 * P, -0.6 * P, cu + 2 * P, cv + 1.5 * P, 1 * P, 0, 0);
        use(LOCK_LAMP);
        glow = true;
        box(cu - P, cv - 0.75 * P, -1 * P, cu + P, cv + 0.75 * P, 0, 0, cv - 0.75 * P + (f <= 0 ? 2 : f >= 1 ? 12 : 7) * P);
        glow = false;
    }

    private void round(double f) {
        double w = this.w, h = this.h, D = Math.min(w, h), cu = w / 2;
        double fr = horiz ? 0.6 * P : clamp(D * 0.09, 2 * P, 1), Ro = D / 2 - fr, Rd = Ro - 0.3 * P, st = D > 11 ? 3 * P : D > 6 ? 2 * P : P;
        double s1 = P, s2 = 2 * P, cv = horiz ? h / 2 : Ro - s2;
        floor = !horiz;
        double dialT = smooth(f / 0.12), spinT = smooth((f - 0.08) / 0.22), boltT = smooth((f - 0.18) / 0.22), sw = smooth((f - 0.42) / 0.58);
        double boltOut = clamp(fr * 0.55, 1.5 * P, 4 * P), ret = boltT * (boltOut + 1.2 * P);
        use(VAULT_ARMOR);
        double sq = Math.min(st, 2 * P), sf = sq + 0.6 * P;
        plate(0, 0, w, h, cu, cv, Ro + 0.1 * P, 1 * P, 5.5 * P, sq, true);
        plate(0, 0, w, h, cu, cv, Ro - s1 + 0.1 * P, 5.5 * P, 10 * P, sq, true);
        plate(0, 0, w, h, cu, cv, Ro - s2 + 0.1 * P, 10 * P, 15 * P, sq, true);
        hoop(cu, cv, Ro, Ro + sf, 1.1 * P, 5.4 * P, 0);
        hoop(cu, cv, Ro - s1, Ro - s1 + sf, 5.6 * P, 9.9 * P, 0);
        hoop(cu, cv, Ro - s2, Ro - s2 + sf, 10.1 * P, 14.9 * P, 0);
        use(VAULT_FRAME);
        hoop(cu, cv, Ro - 0.6 * P, Ro, 1.1 * P, 5.4 * P, 0);
        hoop(cu, cv, Ro - s1 - 0.6 * P, Ro - s1, 5.6 * P, 9.9 * P, 0);
        hoop(cu, cv, Ro - s2 - 0.6 * P, Ro - s2, 10.1 * P, 14.9 * P, 0);
        use(VAULT_CHROME);
        hoop(cu, cv, Ro, Ro + Math.min(1.5 * P, fr * 0.4), 0.3 * P, 1 * P, 0);
        use(VAULT_DARK);
        hoop(cu, cv, Ro + fr * 0.62, Ro + fr * 0.62 + 0.6 * P, 0.6 * P, 1 * P, 0);
        use(VAULT_CHROME);
        for (int i = 0; i < 8 && fr >= 3 * P; i++) {
            turn(22.5 + 45 * i, AN, cu, cv, 0);
            knob(cu, cv + Ro + fr * 0.62 + 0.3 * P, 0.9 * P, 0.1 * P, 0.9 * P);
            back();
        }
        if (w - h >= 1 || h - w >= 1) {
            use(VAULT_HAZARD);
            if (w > h) for (double x : new double[] {cu - D / 2 - 0.5 * P, cu + D / 2 + 0.5 * P}) box(x - 0.5 * P, 0, 0.5 * P, x + 0.5 * P, h, 1 * P, 0, 0);
            else for (double y : new double[] {cv - D / 2 - 0.5 * P, cv + D / 2 + 0.5 * P}) box(0, y - 0.5 * P, 0.5 * P, w, y + 0.5 * P, 1 * P, 0, 0);
        }
        if (fr >= 3 * P) lamp(cu, cv + Ro + fr * 0.5, f);
        double nb = clamp(Math.round(2 * Math.PI * Rd / 0.45 / 2) * 2, 6, 24);
        use(VAULT_DARK);
        for (int i = 0; i < nb; i++) {
            turn(360 / nb * i, AN, cu, cv, 0);
            double r0 = Ro - s2 + 0.2 * P, r1 = r0 + boltOut + 1.6 * P;
            box(cu - 1.6 * P, cv + r0, 15 * P, cu - 0.9 * P, cv + r1, 16 * P, 0, 0);
            box(cu + 0.9 * P, cv + r0, 15 * P, cu + 1.6 * P, cv + r1, 16 * P, 0, 0);
            box(cu - 1.6 * P, cv + r1 - 0.7 * P, 15.8 * P, cu + 1.6 * P, cv + r1 + 0.05 * P, 16.05 * P, 0, 0);
            back();
        }
        double pk = clamp(D * 0.05, 1.2 * P, 4 * P), pu = cu - Ro - Math.max(fr * 0.45, pk + 0.5 * P), pn = -1.5 * P - pk;
        double ka = cv - Rd * 0.42, kb = cv - Rd * 0.14, kc = cv + Rd * 0.14, kd = cv + Rd * 0.42;
        use(VAULT_FRAME);
        box(pu - pk * 1.3, ka + P, pn, pu + pk * 1.3, kb - P, 1 * P, 0, 0);
        box(pu - pk * 1.3, kc + P, pn, pu + pk * 1.3, kd - P, 1 * P, 0, 0);
        use(VAULT_CHROME);
        post(pu, pn, pk, ka, kb - 0.2 * P);
        post(pu, pn, pk, kc + 0.2 * P, kd);
        use(VAULT_BRASS);
        post(pu, pn, pk * 0.55, ka - 1.2 * P, ka);
        post(pu, pn, pk * 0.55, kd, kd + 1.2 * P);
        turn(165 * sw, AV, pu, 0, pn);
        use(VAULT_CHROME);
        post(pu, pn, pk, kb, kc);
        use(VAULT_FRAME);
        double ax = cu - Rd * 0.76, ah = Rd * 0.1;
        box(pu, cv - ah, pn - pk * 0.7, ax, cv + ah, pn + pk * 0.7, 0, 0);
        box(ax - Rd * 0.12, cv - ah * 1.8, pn - pk * 0.7 - 0.05 * P, ax + Rd * 0.06, cv + ah * 1.8, 0.8 * P, 0, 0);
        use(VAULT_CHROME);
        for (double y : new double[] {cv - ah * 1.3, cv + ah * 1.3}) for (double x : new double[] {ax - Rd * 0.08, ax + Rd * 0.02}) knob(x, y, 0.7 * P, pn - pk * 0.7 - 0.5 * P, pn);
        use(VAULT_STEEL);
        double sd = sq + 0.8 * P;
        disc(cu, cv, Rd - 0.1 * P, 1.6 * P, 5.5 * P, sq, true);
        disc(cu, cv, Rd - s1 - 0.1 * P, 5.5 * P, 10 * P, sq, true);
        disc(cu, cv, Rd - s2 - 0.1 * P, 10 * P, 14.5 * P, sq, true);
        hoop(cu, cv, Rd - sd, Rd - 0.8 * P, 1.7 * P, 5.4 * P, 0);
        hoop(cu, cv, Rd - s1 - sd, Rd - s1 - 0.8 * P, 5.6 * P, 9.9 * P, 0);
        hoop(cu, cv, Rd - s2 - sd, Rd - s2 - 0.8 * P, 10.1 * P, 14.4 * P, 0);
        use(VAULT_CHROME);
        hoop(cu, cv, Rd - 0.8 * P, Rd, 1.6 * P, 5.5 * P, 0);
        hoop(cu, cv, Rd - s1 - 0.8 * P, Rd - s1, 5.5 * P, 10 * P, 0);
        hoop(cu, cv, Rd - s2 - 0.8 * P, Rd - s2, 10 * P, 14.5 * P, 0);
        use(VAULT_SEAL);
        hoop(cu, cv, Rd - s1 - 0.4 * P, Rd - s1 + 0.15 * P, 7 * P, 8.5 * P, 0);
        use(VAULT_CHROME);
        hoop(cu, cv, Rd - Math.min(2 * P, Rd * 0.12), Rd, 0.8 * P, 1.6 * P, 0);
        double ri = Rd * 0.72;
        hoop(cu, cv, ri - 0.7 * P, ri, 1.0 * P, 1.6 * P, 0);
        if (Rd > 1.5) {
            use(VAULT_DARK);
            hoop(cu, cv, Rd * 0.8 - 0.5 * P, Rd * 0.8, 1.3 * P, 1.6 * P, 0);
            hoop(cu, cv, Rd * 0.26 - 0.5 * P, Rd * 0.26, 1.3 * P, 1.6 * P, 0);
            use(VAULT_CHROME);
            double nr2 = clamp(Math.round(2 * Math.PI * ri / 0.35), 12, 48);
            for (int i = 0; i < nr2; i++) {
                turn(360 / nr2 * i, AN, cu, cv, 0);
                knob(cu, cv + ri + 1.2 * P, 0.5 * P, 1.1 * P, 1.6 * P);
                back();
            }
        }
        if (Rd >= 0.5) {
            double nr = clamp(Math.round(2 * Math.PI * Rd / 0.25), 12, 48);
            for (int i = 0; i < nr; i++) {
                turn(360 / nr * (i + 0.5), AN, cu, cv, 0);
                knob(cu, cv + Rd - Math.min(2 * P, Rd * 0.12) - 1.1 * P, 0.55 * P, 1.0 * P, 1.6 * P);
                back();
            }
        }
        double rw = Rd * 0.3, rh = Math.max(0.8 * P, Rd * 0.11), sp = Math.max(0.4 * P, Rd * 0.03), kn = clamp(Rd * 0.06, 0.6 * P, 3 * P);
        use(VAULT_DARK);
        hoop(cu, cv, rh * 0.9, rh * 1.5, 0.6 * P, 1.6 * P, 0, 24);
        double spin = -300 * spinT;
        turn(spin, AN, cu, cv, 0);
        wheel(cu, cv, rw, rh, kn, sp, -0.5 * P, -2.2 * P - kn * 0.9, VAULT_BRASS);
        back();
        if (Rd >= 0.45) {
            double dr = clamp(Rd * 0.11, 1.6 * P, 5 * P), dv = cv + rw + kn * 2.2 + dr + 1.4 * P;
            dial(cu, dv, dr, 0.9 * P, 200 * Math.sin(dialT * Math.PI) + 35 * dialT);
            double ph = Math.max(1.5 * P, Rd * 0.06), pv = cv - rw - kn * 2.2 - ph - 1 * P, pw = Rd * 0.17;
            tag(cu, pv, pw, ph, 0.9 * P, 1.6 * P);
        }
        double Rb = Rd - s2, r0 = Ro - s2 + 0.2 * P, gb = Math.max(2.2 * P, Rd * 0.2);
        use(VAULT_CHROME);
        hoop(cu, cv, Rb - Math.min(1.5 * P, Rd * 0.1), Rb, 14.5 * P, 15.0 * P, 0);
        use(VAULT_DARK);
        hoop(cu, cv, Rb - Math.min(1.5 * P, Rd * 0.1) - 0.6 * P, Rb - Math.min(1.5 * P, Rd * 0.1), 14.5 * P, 14.7 * P, 0);
        for (int i = 0; i < nb; i++) {
            turn(360 / nb * i, AN, cu, cv, 0);
            use(VAULT_CHROME);
            for (double x : new double[] {-1.25, 1.25}) box(cu + x * P - 0.35 * P, cv + Rb - 3.4 * P, 14.5 * P, cu + x * P + 0.35 * P, cv + Rb - 0.8 * P, 16.0 * P, 0, 0);
            box(cu - 1.65 * P, cv + Rb - 3.4 * P, 15.7 * P, cu + 1.65 * P, cv + Rb - 2.6 * P, 16.05 * P, 0, 0);
            box(cu - 0.85 * P, cv + r0 - 3 * P - ret, 15.25 * P - 0.4 * P, cu + 0.85 * P, cv + r0 + boltOut - ret, 15.25 * P + 0.4 * P, 0, 0);
            box(cu - 0.4 * P, cv + r0 - 2.95 * P - ret, 15.25 * P - 0.78 * P, cu + 0.4 * P, cv + r0 + boltOut - ret - 0.05 * P, 15.25 * P + 0.78 * P, 0, 0);
            use(VAULT_BRASS);
            box(cu - 0.95 * P, cv + r0 + boltOut - ret - 0.5 * P, 15.25 * P - 0.95 * P, cu + 0.95 * P, cv + r0 + boltOut - ret + 0.05 * P, 15.25 * P + 0.95 * P, 0, 0);
            back();
        }
        {
            double rc = Rb - 3.8 * P;
            use(VAULT_STEEL);
            disc(cu, cv, rc + 0.2 * P, 14.5 * P, 15.8 * P, Math.min(st, 2 * P), true);
            use(VAULT_CHROME);
            hoop(cu, cv, rc - 0.9 * P, rc + 0.3 * P, 15.8 * P, 16.1 * P, 0);
            hoop(cu, cv, rc * 0.55 - 0.6 * P, rc * 0.55, 15.8 * P, 16.0 * P, 0);
            double nr = clamp(Math.round(2 * Math.PI * rc / 0.28), 8, 40);
            for (int i = 0; i < nr; i++) { turn(360 / nr * (i + 0.5), AN, cu, cv, 0); dot(cu, cv + rc - 1.7 * P, 0.4 * P, 15.85 * P, 1); back(); }
            if (rc > 0.5) {
                double wv = cv + rc * 0.72, ww = rc * 0.2;
                use(VAULT_CHROME);
                box(cu - ww - 0.6 * P, wv - 2 * P, 15.8 * P, cu + ww + 0.6 * P, wv + 2 * P, 16.1 * P, 0, 0);
                use(VAULT_DARK);
                box(cu - ww, wv - 1.4 * P, 16.05 * P, cu + ww, wv + 1.4 * P, 16.12 * P, 0, 0);
                glass(PANE);
                box(cu - ww, wv - 1.4 * P, 16.13 * P, cu + ww, wv + 1.4 * P, 16.2 * P, 0, 0);
            }
            use(VAULT_DARK);
            hoop(cu, cv, gb * 0.7, gb, 15.8 * P, 16.3 * P, 0, 24);
        }
        turn(spin, AN, cu, cv, 0);
        turn(180, AU, cu, cv, 16.2 * P);
        wheel(cu, cv, gb * 1.7, gb * 0.5, 0.75 * P, 0.4 * P, 15.7 * P, 14.7 * P, VAULT_BRASS);
        back();
        back();
        back();
    }

    private void secure(double f) {
        double w = this.w, h = this.h, t = 3 * P;
        double dialT = smooth(f / 0.12), spinT = smooth((f - 0.08) / 0.2), boltT = smooth((f - 0.16) / 0.2), sw = smooth((f - 0.36) / 0.64);
        use(VAULT_ARMOR);
        box(0, 0, 1 * P, t, h - t, 15 * P, 0, 0);
        box(w - t, 0, 1 * P, w, h - t, 15 * P, 0, 0);
        box(0, h - t, 1 * P, w, h, 15 * P, 0, 0);
        use(VAULT_CHROME);
        box(t - 0.8 * P, 0, 0.3 * P, t, h - t + 0.8 * P, 1 * P, 0, 0);
        box(w - t, 0, 0.3 * P, w - t + 0.8 * P, h - t + 0.8 * P, 1 * P, 0, 0);
        box(t - 0.8 * P, h - t, 0.3 * P, w - t + 0.8 * P, h - t + 0.8 * P, 1 * P, 0, 0);
        box(t, 0, 1 * P, w - t, 0.6 * P, 15 * P, 0, 0);
        use(VAULT_HAZARD);
        box(t, 0, 0.4 * P, w - t, 0.6 * P, 1 * P, 0, 0);
        use(VAULT_DARK);
        for (double y : new double[] {P * 1.5, h - t - 1.5 * P}) box(t - 0.1 * P, y - 0.5 * P, 0.9 * P, t + 0.01, y + 0.5 * P, 15 * P, 0, 0);
        lamp(w / 2, h - t / 2, f);
        boolean two = w >= 4;
        double len = two ? w / 2 - t : w - 2 * t, top = h - t - 0.2 * P;
        double ret = boltT * 2 * P;
        for (double d : two ? new double[] {1, -1} : new double[] {1}) {
            double hinge = d > 0 ? t : w - t;
            double nh = h >= 3 ? 3 : 2, seg = (top - P) / (nh * 2 + 1);
            use(VAULT_FRAME);
            for (int i = 0; i < nh; i++) {
                double a = P + seg * (2 * i + 0.5), b = a + seg * 2;
                span(hinge, -d, 0.2 * P, 1.6 * P, a + 0.6 * P, b - 0.6 * P, 0.4 * P, 1.6 * P);
            }
            use(VAULT_CHROME);
            for (int i = 0; i < nh; i++) {
                double a = P + seg * (2 * i + 0.5);
                post(hinge - d * 0.2 * P, 0.4 * P, 1.2 * P, a, a + seg * 0.92);
                use(VAULT_BRASS);
                post(hinge - d * 0.2 * P, 0.4 * P, 0.6 * P, a - 0.6 * P, a);
                use(VAULT_CHROME);
            }
            turn(d * 170 * sw, AV, hinge - d * 0.2 * P, 0, 0.4 * P);
            for (int i = 0; i < nh; i++) {
                double a = P + seg * (2 * i + 0.5);
                post(hinge - d * 0.2 * P, 0.4 * P, 1.2 * P, a + seg * 0.96, a + seg * 2);
                use(VAULT_FRAME);
                span(hinge, d, -0.2 * P, 2.5 * P, a + seg * 1.1, a + seg * 1.9, 0.6 * P, 2.2 * P);
                use(VAULT_CHROME);
            }
            use(VAULT_STEEL);
            span(hinge, d, E, len - E, P, top, 2.5 * P, 13.5 * P);
            double bw = Math.min(2.5 * P, len * 0.12);
            span(hinge, d, E, len - E, P, P + bw, 1.8 * P, 2.5 * P);
            span(hinge, d, E, len - E, top - bw, top, 1.8 * P, 2.5 * P);
            span(hinge, d, E, E + bw, P + bw, top - bw, 1.8 * P, 2.5 * P);
            span(hinge, d, len - E - bw, len - E, P + bw, top - bw, 1.8 * P, 2.5 * P);
            use(VAULT_CHROME);
            span(hinge, d, E + bw, len - E - bw, P + bw, P + bw + 0.4 * P, 2.1 * P, 2.5 * P);
            span(hinge, d, E + bw, len - E - bw, top - bw - 0.4 * P, top - bw, 2.1 * P, 2.5 * P);
            use(VAULT_DARK);
            double ins = bw + Math.min(2 * P, len * 0.08);
            span(hinge, d, ins, len - ins, P + ins, top - ins, 2.3 * P, 2.5 * P);
            use(VAULT_STEEL);
            double rows = Math.max(1, Math.round((top - 2 * ins) / 0.75));
            for (int r = 1; r < rows; r++) {
                double y = P + ins + (top - P - 2 * ins) * r / rows;
                span(hinge, d, ins, len - ins, y - 0.5 * P, y + 0.5 * P, 2.0 * P, 2.3 * P);
            }
            double hx = two ? len - Math.max(3.5 * P, len * 0.25) : len / 2 + len * 0.18, hv = clamp(h * 0.46, 0.5, 1.15);
            double rw = clamp(len * 0.22, 2.5 * P, 7 * P), cu = hinge + d * hx, kb = clamp(len * 0.07, 0.7 * P, 1.1 * P);
            use(VAULT_DARK);
            cyl(cu, hv, 2.0 * P, 1.4 * P, 2.3 * P, 24);
            use(VAULT_CHROME);
            hoop(cu, hv, 2.0 * P, 2.5 * P, 1.6 * P, 2.3 * P, 0, 24);
            turn(-d * 280 * spinT, AN, cu, hv, 0);
            wheel(cu, hv, rw, 1.3 * P, kb, 0.45 * P, 0.3 * P, -1.4 * P, VAULT_BRASS);
            back();
            double dv = hv + rw + 4 * P, dr = 2.2 * P;
            if (dv + dr + P < top - ins) {
                dial(cu, dv, dr, 1.6 * P, d * (220 * Math.sin(dialT * Math.PI) + 40 * dialT));
            }
            double kv = hv - rw - 3 * P;
            if (kv - 2 * P > P + ins) {
                use(VAULT_CHROME);
                cyl(cu, kv, 1.9 * P, 1.9 * P, 2.3 * P, 16);
                use(VAULT_BRASS);
                cyl(cu, kv, 1.5 * P, 1.5 * P, 1.9 * P, 16);
                use(VAULT_DARK);
                cyl(cu, kv + 0.35 * P, 0.45 * P, 1.45 * P, 1.5 * P, 8);
                box(cu - 0.2 * P, kv - 0.9 * P, 1.45 * P, cu + 0.2 * P, kv + 0.35 * P, 1.5 * P, 0, 0);
                use(VAULT_BRASS);
                turn(-20, AN, cu, kv + 1.1 * P, 0);
                box(cu - 0.5 * P, kv + 0.9 * P, 1.2 * P, cu + 0.5 * P, kv + 2.3 * P, 1.5 * P, cu, kv + 1.1 * P);
                back();
            }
            if (h >= 2 && len >= 1) {
                double pv = top - ins - 2.5 * P, mid = hinge + d * len / 2;
                tag(mid, pv, Math.min(5 * P, len * 0.3), 1.4 * P, 1.6 * P, 2.3 * P);
            }
            use(VAULT_CHROME);
            double nbolt = Math.max(2, Math.floor((top - P - 4 * P) / 0.42));
            if (!two) {
                for (int i = 0; i < nbolt; i++) {
                    double y = P + 2 * P + (top - P - 4 * P) * (i + 0.5) / nbolt;
                    double x0 = hinge + d * (len - 3 * P), x1 = hinge + d * (len + 2.6 * P - ret);
                    rod(Math.min(x0, x1), Math.max(x0, x1), y, 8 * P, 1.1 * P);
                }
            }
            for (double fx : two ? new double[] {len * 0.3, len * 0.75} : new double[] {len * 0.25, len * 0.75}) {
                double x = hinge + d * fx;
                box(x - 1.1 * P, top - 2 * P, 7.5 * P, x + 1.1 * P, top + 2.6 * P - ret, 8.5 * P, 0, 0);
                box(x - 0.6 * P, top - 2 * P, 7 * P, x + 0.6 * P, top + 2.6 * P - ret, 9 * P, 0, 0);
                box(x - 1.1 * P, P - 2.4 * P + ret, 7.5 * P, x + 1.1 * P, P + 2 * P, 8.5 * P, 0, 0);
                box(x - 0.6 * P, P - 2.4 * P + ret, 7 * P, x + 0.6 * P, P + 2 * P, 9 * P, 0, 0);
            }
            if (two && d < 0) {
                use(VAULT_STEEL);
                span(hinge, d, len - E, len + 2 * P, P, top, 2.2 * P, 4.2 * P);
            }
            use(VAULT_SEAL);
            span(hinge, d, E - 0.2 * P, E, P + P, top - P, 7.5 * P, 9 * P);
            double bx = hinge + d * (len - 2.5 * P);
            double dx = len - 3.4 * P - ret, yb0 = P + 2.5 * P, yb1 = top - 2.5 * P;
            use(VAULT_FRAME);
            for (double y : new double[] {yb0, yb1, (yb0 + yb1) / 2}) {
                span(hinge, d, len - 4.4 * P, len - 2.4 * P, y - 0.9 * P, y + 0.9 * P, 13.4 * P, 13.9 * P);
            }
            use(VAULT_CHROME);
            bar((hinge + d * (dx)), yb0 - 0.6 * P, yb1 + 0.6 * P, 0.45 * P, 14.4 * P);
            use(VAULT_BRASS);
            for (double y : new double[] {yb0 - 0.6 * P, yb1 + 0.6 * P}) cyl((hinge + d * (dx)), y, 0.55 * P, 13.9 * P, 14.9 * P, 8);
            use(VAULT_FRAME);
            turn(90, AN, (cu + (hinge + d * (dx))) / 2, hv, 0);
            bar((cu + (hinge + d * (dx))) / 2, hv - Math.abs((hinge + d * (dx)) - cu) / 2, hv + Math.abs((hinge + d * (dx)) - cu) / 2, 0.4 * P, 14.4 * P);
            back();
            use(VAULT_BRASS);
            cyl((hinge + d * (dx)), hv, 0.7 * P, 13.9 * P, 15.0 * P, 8);
            use(VAULT_DARK);
            cyl(cu, hv, 3 * P, 13.4 * P, 15 * P, 24);
            use(VAULT_CHROME);
            hoop(cu, hv, 3 * P, 3.6 * P, 13.4 * P, 15.2 * P, 0, 24);
            for (int i = 0; i < 8; i++) { turn(45 * i + 22.5, AN, cu, hv, 0); knob(cu, hv + 3.3 * P, 0.3 * P, 15.2 * P, 15.4 * P); back(); }
            for (int i = 0; i < (two ? 0 : nbolt); i++) {
                double y = P + 2 * P + (top - P - 4 * P) * (i + 0.5) / nbolt;
                double a = (hinge + d * (dx)), b = (hinge + d * (len - 1.6 * P - ret));
                use(VAULT_CHROME);
                turn(90, AN, (a + b) / 2, y, 0);
                bar((a + b) / 2, y - Math.abs(b - a) / 2, y + Math.abs(b - a) / 2, 0.38 * P, 14.4 * P);
                back();
                use(VAULT_FRAME);
                span(hinge, d, len - 2.6 * P, len - 1.6 * P, y - 0.8 * P, y + 0.8 * P, 13.4 * P, 15.0 * P);
                use(VAULT_CHROME);
                for (double yy : new double[] {y - 0.55 * P, y + 0.55 * P}) cyl((hinge + d * (len - 2.1 * P)), yy, 0.2 * P, 15.0 * P, 15.1 * P, 8);
                use(VAULT_BRASS);
                cyl(a, y, 0.5 * P, 14.0 * P, 14.8 * P, 8);
            }
            turn(-d * 280 * spinT, AN, cu, hv, 0);
            turn(180, AU, cu, hv, 15.0 * P);
            wheel(cu, hv, 4 * P, 1.1 * P, 0.75 * P, 0.4 * P, 14.4 * P, 13.0 * P, VAULT_BRASS);
            back();
            back();
            double gx0 = Math.max(2.2 * P, hx - 5 * P), gx1 = len - 1.5 * P, gv0 = P + 2.5 * P, gv1 = top - 2.5 * P;
            use(VAULT_CHROME);
            span(hinge, d, gx0 - 0.7 * P, gx1, gv0 - 0.7 * P, gv0, 13.5 * P, 15.6 * P);
            span(hinge, d, gx0 - 0.7 * P, gx1, gv1, gv1 + 0.7 * P, 13.5 * P, 15.6 * P);
            span(hinge, d, gx0 - 0.7 * P, gx0, gv0, gv1, 13.5 * P, 15.6 * P);
            span(hinge, d, gx1 - 0.7 * P, gx1, gv0, gv1, 13.5 * P, 15.6 * P);
            for (double y : new double[] {gv0 - 0.35 * P, gv1 + 0.35 * P}) for (double x : new double[] {gx0 - 0.35 * P, gx1 - 0.35 * P}) knob(hinge + d * x, y, 0.45 * P, 15.6 * P, 15.9 * P);
            double px0 = 2 * P, px1 = gx0 - 1.5 * P;
            if (px1 - px0 > 4 * P) {
                for (double[] ab : new double[][] {{gv0, hv - 2.2 * P}, {hv + 2.2 * P, gv1}}) {
                    double a = ab[0], b = ab[1];
                    if (b - a < 4 * P) continue;
                    use(VAULT_FRAME);
                    span(hinge, d, px0, px1, a, a + 0.7 * P, 13.4 * P, 14.3 * P);
                    span(hinge, d, px0, px1, b - 0.7 * P, b, 13.4 * P, 14.3 * P);
                    span(hinge, d, px0, px0 + 0.7 * P, a + 0.7 * P, b - 0.7 * P, 13.4 * P, 14.3 * P);
                    span(hinge, d, px1 - 0.7 * P, px1, a + 0.7 * P, b - 0.7 * P, 13.4 * P, 14.3 * P);
                    use(VAULT_STEEL);
                    span(hinge, d, px0 + 0.7 * P, px1 - 0.7 * P, a + 0.7 * P, b - 0.7 * P, 13.4 * P, 13.9 * P);
                    use(VAULT_CHROME);
                    for (double x : new double[] {px0 + 0.35 * P, px1 - 0.35 * P}) for (double y : new double[] {a + 0.35 * P, b - 0.35 * P}) knob(hinge + d * x, y, 0.3 * P, 14.3 * P, 14.5 * P);
                }
                if (gv1 - hv > 9 * P) {
                    double tu = hinge + d * (px0 + px1) / 2, tv = (hv + 2.2 * P + gv1) / 2;
                    turn(180, AU, tu, tv, 14.05 * P);
                    tag(tu, tv, Math.min(3 * P, (px1 - px0) * 0.3), 1.2 * P, 13.9 * P, 14.2 * P);
                    back();
                }
            }
            back();
        }
    }

    private void bunker(double f) {
        double w = this.w, h = this.h, t = 3 * P;
        double pushT = smooth((f - 0.14) / 0.14), sl = smooth((f - 0.28) / 0.72);
        double u0 = t, u1 = w - t, top = h - t;
        use(VAULT_ARMOR);
        box(0, 0, 1 * P, t, top, 15 * P, 0, 0);
        box(w - t, 0, 1 * P, w, top, 1.3 * P, 0, 0);
        box(w - t, 0, 15.2 * P, w, top, 15.6 * P, 0, 0);
        box(0, top, 1 * P, w, h, 15 * P, 0, 0);
        use(VAULT_DARK);
        box(w - t + 0.6 * P, 0.01, 1.3 * P, w, top, 1.4 * P, 0, 0);
        box(w - t + 0.6 * P, 0.01, 15.1 * P, w, top, 15.2 * P, 0, 0);
        box(w - t + 0.6 * P, top - 0.6 * P, 1.3 * P, w, top, 15.2 * P, 0, 0);
        use(VAULT_CHROME);
        box(w - t, 0, 1.3 * P, w - t + 0.6 * P, top, 1.6 * P, 0, 0);
        box(w - t, 0, 14.9 * P, w - t + 0.6 * P, top, 15.2 * P, 0, 0);
        use(RUBBER);
        for (double q : new double[] {0.3, 0.5, 0.7}) box(w - t, q * top - 0.3 * P, 1.6 * P, w - t + 0.4 * P, q * top + 0.3 * P, 1.8 * P, 0, 0);
        for (double q : new double[] {0.3, 0.5, 0.7}) box(w - t, q * top - 0.3 * P, 14.7 * P, w - t + 0.4 * P, q * top + 0.3 * P, 14.9 * P, 0, 0);
        use(VAULT_ARMOR);
        use(VAULT_HAZARD);
        box(0, top - 0.01, 0.4 * P, w, top + 1 * P, 1 * P, 0, 0);
        box(0, 0, 0.4 * P, 1 * P, top, 1 * P, 0, 0);
        box(w - 1 * P, 0, 0.4 * P, w, top, 1 * P, 0, 0);
        use(VAULT_FRAME);
        box(t, 0, 1 * P, u1, 0.5 * P, 15 * P, 0, 0);
        use(VAULT_DARK);
        box(t, 0.45 * P, 7.4 * P, u1, 0.6 * P, 8.6 * P, 0, 0);
        lamp(w / 2, top + t / 2, f);
        use(VAULT_FRAME);
        box(w / 2 + 3 * P, top + 0.8 * P, -1 * P, w / 2 + 6 * P, top + 2.2 * P, 1 * P, 0, 0);
        turn((f > 0 && f < 1 ? f * 3600 : 0), AV, w / 2 + 4.5 * P, 0, -0.6 * P);
        glow = f > 0 && f < 1;
        use(VAULT_AMBER);
        box(w / 2 + 3.7 * P, top + 2.2 * P, -1.4 * P, w / 2 + 5.3 * P, top + 3.6 * P, 0.2 * P, 0, 0);
        glow = false;
        back();
        move(sl * (u1 - u0 + 3.5 * P), 0, 0);
        move(0, 0, pushT * 0.3 * P);
        double L = u0, R = u1, B = 0.6 * P, T = top - 0.2 * P;
        use(VAULT_ARMOR);
        box(L, B, 3 * P, R, T, 13 * P, L, T);
        use(VAULT_FRAME);
        double ribs = Math.max(2, Math.round(h * 1.5));
        for (int i = 0; i <= ribs; i++) {
            double y = B + (T - B - 2 * P) * i / ribs;
            box(L, y, 2.2 * P, R, y + 2 * P, 3 * P, 0, 0);
            box(L, y, 13 * P, R, y + 2 * P, 13.8 * P, 0, 0);
        }
        use(VAULT_CHROME);
        double nbr = Math.max(3, Math.round((R - L - 5 * P) / (4 * P)));
        for (int i = 0; i <= ribs; i++) {
            double y = B + (T - B - 2 * P) * i / ribs + P;
            for (int k = 0; k <= nbr; k++) {
                double x = L + 3.5 * P + (R - L - 5 * P) * k / nbr;
                dot(x, y, 0.45 * P, 2.15 * P, -1);
                dot(x, y, 0.45 * P, 13.85 * P, 1);
            }
        }
        for (double side : new double[] {0, 1}) {
            double f0 = side == 0 ? 1.65 * P : 13.8 * P, f1 = side == 0 ? 2.2 * P : 14.35 * P, fs = side == 0 ? f0 : f1;
            use(VAULT_CHROME);
            box(L, B, f0, L + 3 * P, T, f1, 0, 0);
        }
        use(VAULT_HAZARD);
        box(L + 0.05 * P, B, 2.4 * P, L + 2.5 * P, T, 3 * P, 0, 0);
        box(L + 0.05 * P, B, 13 * P, L + 2.5 * P, T, 13.6 * P, 0, 0);
        use(VAULT_SEAL);
        box(L - 0.6 * P, B + P, 6 * P, L, T - P, 10 * P, 0, 0);
        box(R, B + P, 6 * P, R + 0.6 * P, T - P, 10 * P, 0, 0);
        double gu = L + Math.min(5 * P, (R - L) * 0.3), gv = clamp(h * 0.45, 0.4, 1.1);
        for (double sd : new double[] {0, 1}) {
            double nb = sd == 0 ? 2.2 * P : 13.8 * P, sg = sd == 0 ? -1 : 1, gc = nb + sg * 0.6 * P;
            use(VAULT_FRAME);
            for (double yy : new double[] {gv - 3 * P, gv + 3 * P}) {
                box(gu - 1.2 * P, yy - 1.2 * P, Math.min(nb, nb + sg * 0.4 * P), gu + 1.2 * P, yy + 1.2 * P, Math.max(nb, nb + sg * 0.4 * P), 0, 0);
                use(VAULT_CHROME);
                for (double xx : new double[] {gu - 0.8 * P, gu + 0.8 * P}) screw(xx, yy + (xx < gu ? 0.8 : -0.8) * P, 0.2 * P, sd == 0 ? nb - 0.4 * P : nb + 0.4 * P + 0.1 * P, 0.1 * P);
                cyl(gu, yy, 0.5 * P, Math.min(nb, gc), Math.max(nb, gc), 8);
                use(VAULT_FRAME);
            }
            use(VAULT_CHROME);
            bar(gu, gv - 3.5 * P, gv + 3.5 * P, 0.35 * P, gc);
            use(RUBBER);
            bar(gu, gv - 2 * P, gv + 2 * P, 0.45 * P, gc);
        }
        use(VAULT_FRAME);
        box(R - 2 * P, T - 0.01, 5 * P, R - 0.5 * P, T + 2.2 * P, 11 * P, 0, 0);
        box(L + 0.5 * P, T - 0.01, 5 * P, L + 2 * P, T + 2.2 * P, 11 * P, 0, 0);
        use(VAULT_CHROME);
        for (double x : new double[] {L + 1.25 * P, R - 1.25 * P}) {
            turn(-sl * 720, AN, x, T + 1.2 * P, 0);
            knob(x, T + 1.2 * P, 1 * P, 6 * P, 10 * P);
            back();
        }
        back();
        back();
    }

    private void old(double f) {
        double w = this.w, h = this.h, t = 2 * P;
        use(VAULT_FRAME);
        box(0, 0, 3 * P, t, h - t, 13 * P, 0, 0);
        box(w - t, 0, 3 * P, w, h - t, 13 * P, 0, 0);
        box(t, 0, 3 * P, w - t, P, 13 * P, 0, 0);
        use(VAULT_CHROME);
        box(t - 0.6 * P, P, 2.4 * P, t, h - t, 3 * P, 0, 0);
        box(w - t, P, 2.4 * P, w - t + 0.6 * P, h - t, 3 * P, 0, 0);
        for (double x : new double[] {t / 2, w - t / 2}) {
            double n = Math.max(2, Math.round((h - t) / 0.5));
            for (int i = 0; i < n; i++) cross(x, (h - t) * (i + 0.5) / n, 0.45 * P, 2.6 * P, 3 * P);
        }
        use(VAULT_HAZARD);
        box(0, h - t, 2.5 * P, w, h, 13.5 * P, 0, 0);
        if (w >= 2 && h >= 2) lamp(w / 2, h - t / 2, f);
        if (w >= 4) { leafOld(f, t, w / 2); leafOld(f, w - t, w / 2); } else leafOld(f, t, w - t);
    }
    private void leafOld(double f, double hinge, double edge) {
        double h = this.h, dir = Math.signum(edge - hinge), len = Math.abs(edge - hinge), top = h - 2 * P, cx = len / 2, cv = (P + top) / 2;
        double r = Math.min(1.2, Math.min(len, h) * 0.3), inn = clamp((f - 0.15) / 0.2, 0, 1) * 3 * P, swing = clamp((f - 0.35) / 0.65, 0, 1);
        double[] hv = {P + (top - P) * 0.18, P + (top - P) * 0.82 - 4 * P};
        for (double v : hv) {
            use(VAULT_FRAME); span(hinge, -dir, 0, 2 * P, v - P, v + 5 * P, 2 * P, 3 * P);
            use(VAULT_CHROME); post(hinge - dir * 0.2 * P, 4.8 * P, 1 * P, v - P, v + 1.4 * P);
            use(VAULT_BRASS); post(hinge - dir * 0.2 * P, 4.8 * P, 0.5 * P, v - 1.6 * P, v - P);
        }
        turn(90 * dir * swing * swing * (3 - 2 * swing), AV, hinge + dir * (P / 2 + E), 0, 5.6 * P);
        use(VAULT_CHROME);
        for (double v : hv) post(hinge - dir * 0.2 * P, 4.8 * P, 1 * P, v + 1.6 * P, v + 4 * P);
        use(VAULT);
        span(hinge, dir, E, len - E, P + E, top - E, 6.2 * P, 9.8 * P);
        use(VAULT_FRAME);
        span(hinge, dir, 0, len, P, 4 * P, 5.6 * P, 10.4 * P);
        span(hinge, dir, 0, len, top - 3 * P, top, 5.6 * P, 10.4 * P);
        span(hinge, dir, 0, 3 * P, 4 * P, top - 3 * P, 5.6 * P, 10.4 * P);
        span(hinge, dir, len - 3 * P, len, 4 * P, top - 3 * P, 5.6 * P, 10.4 * P);
        use(VAULT_CHROME);
        double nr = Math.max(2, Math.round(len / 0.4)), nv = Math.max(2, Math.round((top - P) / 0.4));
        for (int i = 0; i < nr; i++) for (double v : new double[] {P + 1.5 * P, top - 1.5 * P}) cross(hinge + dir * len * (i + 0.5) / nr, v, 0.45 * P, 5.2 * P, 5.6 * P);
        for (int i = 1; i < nv - 1; i++) for (double x : new double[] {1.5 * P, len - 1.5 * P}) cross(hinge + dir * x, P + (top - P) * (i + 0.5) / nv, 0.45 * P, 5.2 * P, 5.6 * P);
        double wu = hinge + dir * cx, rr = r * 0.85;
        use(VAULT_FRAME);
        disc(wu, cv, r, 5.6 * P, 10.4 * P);
        use(VAULT_CHROME);
        hoop(wu, cv, r - Math.max(0.8 * P, r * 0.08), r, 5.2 * P, 5.6 * P, 0);
        hoop(wu, cv, r - Math.max(0.8 * P, r * 0.08), r, 10.4 * P, 10.8 * P, 0);
        use(VAULT_DARK);
        hoop(wu, cv, r * 0.62, r * 0.62 + 0.5 * P, 5.4 * P, 5.6 * P, 0);
        use(VAULT_CHROME);
        double nk = clamp(Math.round(2 * Math.PI * r / 0.22), 8, 32);
        for (int i = 0; i < nk; i++) {
            turn(360 / nk * (i + 0.5), AN, wu, cv, 0);
            cross(wu, cv + r - Math.max(0.8 * P, r * 0.08) - 0.9 * P, 0.4 * P, 5.2 * P, 5.6 * P);
            back();
        }
        if (h >= 2) for (double v : hv) {
            use(VAULT_FRAME); span(hinge, dir, E, Math.min(len * 0.45, cx - 2 * P), v, v + 4 * P, 5.3 * P, 10.7 * P);
            use(VAULT_CHROME); span(hinge, dir, E, Math.min(len * 0.45, cx - 2 * P), v + 1.75 * P, v + 2.25 * P, 5.1 * P, 5.3 * P);
        }
        double rodr = 0.9 * P;
        use(HULL);
        {
            double n0 = 5.0 * P, n1 = 11.0 * P;
            span(hinge, dir, E + inn, cx - r + E, cv - rodr, cv + rodr, n0, n1);
            span(hinge, dir, cx + r - E, len - E - inn, cv - rodr, cv + rodr, n0, n1);
            span(hinge, dir, cx - rodr, cx + rodr, cv + r - E, top - E - inn, n0, n1);
            span(hinge, dir, cx - rodr, cx + rodr, P + E + inn, cv - r + E, n0, n1);
        }
        use(VAULT_CHROME);
        for (double n : new double[] {4.7 * P, 11.3 * P}) {
            span(hinge, dir, E + inn, cx - r + E, cv - 0.35 * P, cv + 0.35 * P, n - 0.3 * P, n);
            span(hinge, dir, cx + r - E, len - E - inn, cv - 0.35 * P, cv + 0.35 * P, n - 0.3 * P, n);
            span(hinge, dir, cx - 0.35 * P, cx + 0.35 * P, cv + r - E, top - E - inn, n - 0.3 * P, n);
            span(hinge, dir, cx - 0.35 * P, cx + 0.35 * P, P + E + inn, cv - r + E, n - 0.3 * P, n);
        }
        double ra = hinge + dir * (len - E - inn), rb = hinge + dir * (len + 1.6 * P - inn);
        rod(Math.min(ra, rb), Math.max(ra, rb), cv, 8 * P, rodr);
        rodV(hinge + dir * cx, top - E - inn, top + 1.6 * P - inn, rodr);
        rodV(hinge + dir * cx, P - 1.6 * P + inn, P + E + inn, rodr);
        use(VAULT_FRAME);
        for (double x : new double[] {(cx - r) * 0.5, cx + r + (len - cx - r) * 0.5}) span(hinge, dir, x - 1.2 * P, x + 1.2 * P, cv - 1.6 * P, cv + 1.6 * P, 4.6 * P, 11.4 * P);
        for (double y : new double[] {cv + r + (top - cv - r) * 0.5, P + (cv - r - P) * 0.5}) span(hinge, dir, cx - 1.6 * P, cx + 1.6 * P, y - 1.2 * P, y + 1.2 * P, 4.6 * P, 11.4 * P);
        use(VAULT_CHROME);
        if (h >= 2) { use(VAULT_HAZARD); span(hinge, dir, 3 * P, len - 3 * P, 4 * P, 7 * P, 5.9 * P, 10.1 * P); }
        turn(360 * clamp(f / 0.3, 0, 1), AN, wu, cv, 0);
        use(VAULT_RED);
        for (double[] nn : new double[][] {{3.6 * P, 4.8 * P}, {11.2 * P, 12.4 * P}}) {
            double n0 = nn[0], n1 = nn[1];
            hoop(wu, cv, rr - Math.max(0.8 * P, rr * 0.12), rr, n0, n1, 0, 24);
            for (int i = 0; i < 4; i++) {
                turn(45 + 90 * i, AN, wu, cv, 0);
                box(wu - 0.5 * P, cv + 1.2 * P, n0 + 0.2 * P, wu + 0.5 * P, cv + rr - 0.5 * P, n1 - 0.2 * P, wu, cv);
                back();
            }
            use(VAULT_CHROME);
            disc(wu, cv, 1.4 * P, n0 - 0.3 * P, n1 + 0.3 * P);
            use(VAULT_RED);
        }
        use(VAULT_FRAME);
        box(wu - 0.6 * P, cv - 0.6 * P, 4.6 * P, wu + 0.6 * P, cv + 0.6 * P, 11.4 * P, 0, 0);
        back();
        back();
    }
}
