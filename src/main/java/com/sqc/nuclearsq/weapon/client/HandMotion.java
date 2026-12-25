package com.sqc.nuclearsq.weapon.client;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

final class HandMotion {
    private HandMotion() {}

    record Strike(float[] times, float[][] hand, float[][] body, int hit, boolean smooth, float next, int from, int to) {}

    record Style(float[] rest, boolean flip, float[] body, float stop, float back, float pause, Strike[] strikes) {}

    private static Map<String, Style> styles;

    static Style style(String id) {
        if (styles == null) styles = load();
        return styles.get(id);
    }

    private static float[] row(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    private static float[][] rows(JsonObject o, String key) {
        if (!o.has(key)) return null;
        JsonArray a = o.getAsJsonArray(key);
        float[][] out = new float[a.size()][];
        for (int i = 0; i < out.length; i++) out[i] = row(a.get(i).getAsJsonArray());
        return out;
    }

    private static float number(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsFloat() : 0;
    }

    private static int side(JsonObject o, String key) {
        return !o.has(key) ? 0 : o.get(key).getAsBoolean() ? -1 : 1;
    }

    private static Map<String, Style> load() {
        try (var in = HandMotion.class.getResourceAsStream("/assets/nuclearsq/weapon/hands.json")) {
            JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, Style> out = new HashMap<>();
            for (String id : all.keySet()) {
                JsonObject o = all.getAsJsonObject(id);
                JsonArray s = o.getAsJsonArray("swings");
                Strike[] strikes = new Strike[s.size()];
                for (int i = 0; i < strikes.length; i++) {
                    JsonObject k = s.get(i).getAsJsonObject();
                    strikes[i] = new Strike(row(k.getAsJsonArray("t")), rows(k, "hand"), rows(k, "body"), k.get("hit").getAsInt(), k.get("smooth").getAsBoolean(), number(k, "next"), side(k, "from"), side(k, "to"));
                }
                out.put(id, new Style(row(o.getAsJsonArray("rest")), o.get("flip").getAsBoolean(), o.has("body") ? row(o.getAsJsonArray("body")) : null,
                        number(o, "stop"), number(o, "back"), number(o, "pause"), strikes));
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void flip(float[][] rows, float[] start) {
        float[] last = start;
        for (float[] r : rows) {
            if (r[6] * last[6] + r[7] * last[7] + r[8] * last[8] < 0) for (int j = 6; j < 9; j++) r[j] = -r[j];
            last = r;
        }
    }

    static float[][] copy(float[][] rows) {
        float[][] out = new float[rows.length][];
        for (int i = 0; i < out.length; i++) out[i] = rows[i].clone();
        return out;
    }

    static final class Track {
        final float[] now;
        private final float[] rest, speed, from, goal;
        private float[] t;
        private float[][] p, in, out;
        private float back = 1;

        Track(float[] rest) {
            this.rest = rest;
            now = rest.clone();
            speed = new float[rest.length];
            from = rest.clone();
            goal = rest.clone();
        }

        boolean moving() {
            return t != null;
        }

        boolean resting() {
            return t == null && back >= 1;
        }

        float left() {
            return 1 - back * back * (3 - 2 * back);
        }

        void reset() {
            System.arraycopy(rest, 0, now, 0, now.length);
            java.util.Arrays.fill(speed, 0);
            t = null;
            back = 1;
        }

        void start(float[] times, float[][] rows, int hard, float rebound) {
            int n = times.length + 1, m = now.length;
            float[] nt = new float[n];
            float[][] np = new float[n][], a = new float[n][m], b = new float[n][m];
            np[0] = now.clone();
            for (int i = 1; i < n; i++) {
                nt[i] = times[i - 1];
                np[i] = rows[i - 1];
            }
            for (int j = 0; j < m; j++) {
                float most = Math.abs(np[1][j] - np[0][j]) * 3 / nt[1] + 0.5f;
                b[0][j] = Mth.clamp(speed[j], -most, most);
                for (int i = 1; i < n - 1; i++) {
                    float x = nt[i] - nt[i - 1], y = nt[i + 1] - nt[i], u = (np[i][j] - np[i - 1][j]) / x, v = (np[i + 1][j] - np[i][j]) / y;
                    if (i == hard) {
                        a[i][j] = u * 1.7f;
                        b[i][j] = u * rebound;
                    } else if (u * v > 0) {
                        float w1 = 2 * y + x, w2 = y + 2 * x;
                        a[i][j] = b[i][j] = (w1 + w2) / (w1 / u + w2 / v);
                    }
                }
            }
            t = nt;
            p = np;
            in = a;
            out = b;
        }

        void at(float time, float dt) {
            float x = Mth.clamp(time, 0, t[t.length - 1]);
            int i = 0;
            while (i < t.length - 2 && x > t[i + 1]) i++;
            float h = t[i + 1] - t[i], s = (x - t[i]) / h, s2 = s * s, s3 = s2 * s;
            for (int j = 0; j < now.length; j++) {
                float to = (2 * s3 - 3 * s2 + 1) * p[i][j] + (s3 - 2 * s2 + s) * h * out[i][j] + (3 * s2 - 2 * s3) * p[i + 1][j] + (s3 - s2) * h * in[i + 1][j];
                if (dt > 1e-5f) speed[j] = (to - now[j]) / dt;
                now[j] = to;
            }
        }

        void release(boolean flip) {
            t = null;
            back = 0;
            System.arraycopy(now, 0, from, 0, now.length);
            System.arraycopy(rest, 0, goal, 0, now.length);
            java.util.Arrays.fill(speed, 0);
            if (flip) flip(new float[][] {goal}, from);
        }

        void settle(float dt, float time) {
            if (back >= 1) return;
            back = Math.min(1, back + dt / time);
            float q = back * back * (3 - 2 * back);
            for (int j = 0; j < now.length; j++) now[j] = from[j] + (goal[j] - from[j]) * q;
            if (back >= 1) System.arraycopy(rest, 0, now, 0, now.length);
        }
    }

    static final class Grip {
        final Vector3f at = new Vector3f(), shaft = new Vector3f(), edge = new Vector3f();
        Vector3f forearm;

        Grip(float[] p) {
            at.set(p[0], p[1], p[2]);
            if (p.length < 10) {
                shaft.set(p[3], p[4], p[5]).normalize();
                edge.set(p[6], p[7], p[8]);
                edge.sub(new Vector3f(shaft).mul(edge.dot(shaft))).normalize();
                return;
            }
            forearm = new Vector3f(p[3], p[4], p[5]).normalize();
            Vector3f u = new Vector3f(p[6], p[7], p[8]);
            u.sub(new Vector3f(forearm).mul(u.dot(forearm))).normalize();
            float q = p[9] * Mth.DEG_TO_RAD, c = Mth.cos(q), s = Mth.sin(q);
            shaft.set(forearm).mul(c).add(new Vector3f(u).mul(s));
            edge.set(forearm).mul(s).sub(new Vector3f(u).mul(c));
        }

        Matrix4f frame(float scale) {
            return new Matrix4f().translation(at).mul(new Matrix4f(new Matrix3f(edge, shaft, new Vector3f(edge).cross(shaft)))).scale(scale);
        }
    }

    private static final float THICK = 0.672f, LONG = 1.344f;

    static void arms(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, Grip g, float along, float second, float shown) {
        if (p.isInvisible() || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r)) return;
        boolean left = p.getMainArm() == HumanoidArm.LEFT;
        var m = r.getModel();
        Vector3f h = new Vector3f(g.shaft).mul(along).add(g.at), elbow = new Vector3f(0.72f, -1.35f, 0.15f);
        if (g.forearm != null) {
            elbow.set(g.forearm).mul(-0.9f).add(h);
            elbow.y = Math.min(elbow.y, -0.62f);
            elbow.x = Math.max(elbow.x, 0.42f);
        }
        arm(ps, buf, light, p, left ? m.leftArm : m.rightArm, left ? m.leftSleeve : m.rightSleeve, left, h, elbow);
        if (second == 0 || shown <= 0.02f) return;
        h.add(new Vector3f(g.shaft).mul(second)).sub(0.3f * (1 - shown), 0.8f * (1 - shown), 0);
        arm(ps, buf, light, p, left ? m.rightArm : m.leftArm, left ? m.rightSleeve : m.leftSleeve, !left, h, new Vector3f(-0.5f, -1.25f, 0.1f));
    }

    private static void arm(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve, boolean left, Vector3f at, Vector3f elbow) {
        ps.pushPose();
        ps.translate(at.x, at.y, at.z);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), new Vector3f(elbow).sub(at).normalize()));
        ps.scale(THICK, LONG, THICK);
        ps.translate((left ? -1 : 1) / 16f, -9.3f / 16, 0);
        var vc = buf.getBuffer(RenderType.entityTranslucent(p.getSkin().texture()));
        boolean worn = p.isModelPartShown(left ? net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE);
        for (ModelPart part : new ModelPart[] {arm, sleeve}) {
            if (part == sleeve && !worn) continue;
            boolean seen = part.visible;
            part.visible = true;
            part.setPos(0, 0, 0);
            part.setRotation(0, 0, 0);
            part.xScale = part.yScale = part.zScale = 1;
            part.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
            part.visible = seen;
        }
        ps.popPose();
    }
}
