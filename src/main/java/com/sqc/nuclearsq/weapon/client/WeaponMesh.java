package com.sqc.nuclearsq.weapon.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.weapon.Extra;
import com.sqc.nuclearsq.weapon.Handle;
import com.sqc.nuclearsq.weapon.Head;
import com.sqc.nuclearsq.weapon.WeaponPart;
import com.sqc.nuclearsq.weapon.WeaponParts;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class WeaponMesh {
    private WeaponMesh() {}

    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/weapon/parts.png");
    public static final RenderType SOLID = RenderType.entityCutoutNoCull(TEXTURE), GLASS = RenderType.entityTranslucent(TEXTURE);
    public static final float LINK = 2.45f, BALL = 5.3f, RING = 3.2f;
    private static final int QUAD = 23, WHITE = -1;
    private static final int[] FLAMES = {0xFFE2571C, 0xFFF08A24, 0xFFFFD35A};
    private static final float[][] SIDES = {{0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}};

    private static float[] data;
    private static final Map<String, int[]> INDEX = new HashMap<>();

    private static void load() {
        try (var list = WeaponMesh.class.getResourceAsStream("/assets/nuclearsq/weapon/parts.json"); var in = WeaponMesh.class.getResourceAsStream("/assets/nuclearsq/weapon/parts.bin")) {
            for (var e : JsonParser.parseString(new String(list.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                var a = e.getValue().getAsJsonArray();
                INDEX.put(e.getKey(), new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()});
            }
            ByteBuffer b = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
            float[] out = new float[b.capacity() / 43 * QUAD];
            for (int i = 0; i < out.length;) {
                for (int k = 0; k < 3; k++) out[i++] = b.get() / 127f;
                for (int v = 0; v < 4; v++) {
                    for (int k = 0; k < 3; k++) out[i++] = b.getShort() / 256f;
                    out[i++] = (b.getShort() & 0xFFFF) / (32f * 1024);
                    out[i++] = (b.getShort() & 0xFFFF) / (32f * 256);
                }
            }
            data = out;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    static void draw(String key, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (data == null) load();
        int[] at = INDEX.get(key);
        if (at == null) return;
        if (at[2] > 0) emit(ps.last(), buf.getBuffer(SOLID), at[0], at[2], light, overlay);
        if (at[1] > at[2]) emit(ps.last(), buf.getBuffer(GLASS), at[0] + at[2], at[1] - at[2], light, overlay);
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer vc, int from, int count, int light, int overlay) {
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (int q = from * QUAD, end = q + count * QUAD; q < end; q += QUAD) {
            pose.transformNormal(data[q], data[q + 1], data[q + 2], n);
            for (int v = q + 3; v < q + QUAD; v += 5) {
                pose.pose().transformPosition(data[v], data[v + 1], data[v + 2], p);
                vc.addVertex(p.x, p.y, p.z, WHITE, data[v + 3], data[v + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    static void rigid(WeaponParts w, PoseStack ps, MultiBufferSource buf, int light, int overlay, float seconds) {
        draw("handle/" + w.handle().mesh, ps, buf, light, overlay);
        draw("binding/" + w.handle().mesh + "/" + w.head().mesh + "/" + w.binding().mesh, ps, buf, light, overlay);
        ps.pushPose();
        ps.translate(0, w.handle().length, 0);
        draw("head/" + w.head().mesh, ps, buf, light, overlay);
        if (w.head() != Head.CHAIN) onHead(w, ps, buf, light, overlay);
        ps.popPose();
        if (w.extra() == Extra.WEIGHT) draw("extra/gewicht", ps, buf, light, overlay);
        if (w.extra() == Extra.FIRE) {
            boolean club = w.head() == Head.CLUB;
            draw("extra/feuer/" + (club ? "keule/" : "") + w.handle().mesh, ps, buf, light, overlay);
            Handle h = w.handle();
            if (club) fire(ps, buf, h.length + 6, h.length + 15.5f, 3.1f, seconds);
            else fire(ps, buf, h.zoneLow, h.zoneHigh, h.radius, seconds);
        }
    }

    private static void onHead(WeaponParts w, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (w.extra() == Extra.NAILS || w.extra() == Extra.BARBED) draw("extra/" + w.extra().mesh + "/" + w.head().mesh, ps, buf, light, overlay);
    }

    static void link(int i, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        draw("link/" + (i & 1), ps, buf, light, overlay);
    }

    static void ball(WeaponParts w, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        draw("ball", ps, buf, light, overlay);
        onHead(w, ps, buf, light, overlay);
    }

    static int links(WeaponParts w) {
        return w.handle() == Handle.SHORT ? 2 : 4;
    }

    static void hanging(WeaponParts w, PoseStack ps, MultiBufferSource buf, int light, int overlay, Vector3f down) {
        ps.pushPose();
        ps.translate(0, w.handle().length + RING, 0);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), down));
        int n = links(w);
        for (int i = 0; i < n; i++) {
            ps.pushPose();
            ps.translate(0, -(i + 0.5f) * LINK, 0);
            link(i, ps, buf, light, overlay);
            ps.popPose();
        }
        ps.translate(0, -n * LINK - BALL, 0);
        ball(w, ps, buf, light, overlay);
        ps.popPose();
    }

    static float below(WeaponParts w) {
        return links(w) * LINK + BALL + 5;
    }

    private static String key(WeaponPart part) {
        return part instanceof Handle h ? "handle/" + h.mesh : part == Head.CHAIN ? "ball" : "head/" + ((Head) part).mesh;
    }

    static void part(WeaponPart part, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        draw(key(part), ps, buf, light, overlay);
    }

    static float[] bounds(WeaponPart part, Quaternionf turn) {
        if (data == null) load();
        int[] at = INDEX.get(key(part));
        float[] out = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        Vector3f p = new Vector3f();
        for (int q = at[0] * QUAD, end = q + at[1] * QUAD; q < end; q += QUAD) {
            for (int v = q + 3; v < q + QUAD; v += 5) {
                turn.transform(p.set(data[v], data[v + 1], data[v + 2]));
                out[0] = Math.min(out[0], p.x);
                out[1] = Math.min(out[1], p.y);
                out[2] = Math.max(out[2], p.x);
                out[3] = Math.max(out[3], p.y);
            }
        }
        return out;
    }

    private static void fire(PoseStack ps, MultiBufferSource buf, float a, float b, float radius, float seconds) {
        VertexConsumer vc = buf.getBuffer(SOLID);
        for (int i = 0; i < 15; i++) {
            float w = i / 15f * Mth.TWO_PI + seconds, q = Mth.frac(seconds * 0.9f + i * 0.618f), size = (2.7f - i % 3 * 0.7f) * (1.15f - q) / 2, r = (radius + 1.1f) * (1 - q * 0.5f);
            ps.pushPose();
            ps.translate(Mth.cos(w) * r, a + (b - a) * 0.4f + q * 8, Mth.sin(w) * r);
            ps.mulPose(com.mojang.math.Axis.YP.rotation(seconds * 2 + w));
            for (float[] s : SIDES) {
                float ux = s[1], uy = s[2], uz = s[0], vx = s[1] * uz - s[2] * uy, vy = s[2] * ux - s[0] * uz, vz = s[0] * uy - s[1] * ux;
                for (int c = 0; c < 4; c++) {
                    float u = c == 0 || c == 3 ? -1 : 1, v = c < 2 ? -1 : 1;
                    vc.addVertex(ps.last(), (s[0] + ux * u + vx * v) * size, (s[1] + uy * u + vy * v) * size * 1.5f, (s[2] + uz * u + vz * v) * size)
                            .setColor(FLAMES[i % 3]).setUv(4 / 1024f, 252 / 256f).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                            .setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 1, 0);
                }
            }
            ps.popPose();
        }
    }
}
