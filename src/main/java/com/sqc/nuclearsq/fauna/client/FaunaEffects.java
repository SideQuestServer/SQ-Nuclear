package com.sqc.nuclearsq.fauna.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class FaunaEffects {
    private static final int SPRITE = 0, PLATE = 1, FLAME = 2, BOX = 3, WHIRL = 4, FIRE = 10, BUBBLE = 14;
    private static final int[] SIZE = {6, 9, 8, 10, 15, 16};
    private static final float SHEET_W = 512, SHEET_H = 256, UNIT = 1f / 16;
    private static final int[][] SPOTS = {{0, 0, 4, 4}, {5, 0, 14, 14}, {20, 0, 10, 10}, {31, 0, 64, 64}, {96, 0, 64, 64}, {161, 0, 28, 28}, {190, 0, 14, 14}, {205, 0, 14, 14}, {220, 0, 14, 14}, {235, 0, 14, 14}, {250, 0, 10, 10}};
    private static final int[][][] FLAMES = {
            {{0, 65, 64, 6}, {65, 65, 96, 9}, {162, 65, 128, 12}, {291, 65, 176, 17}, {0, 83, 256, 24}},
            {{257, 83, 64, 6}, {322, 83, 96, 9}, {0, 108, 128, 12}, {129, 108, 176, 17}, {0, 126, 256, 24}},
            {{257, 126, 64, 6}, {322, 126, 96, 9}, {0, 151, 128, 12}, {129, 151, 176, 17}, {0, 169, 256, 24}},
            {{257, 169, 64, 6}, {322, 169, 96, 9}, {0, 194, 128, 12}, {129, 194, 176, 17}, {0, 212, 256, 24}}};
    private static final float[] GRIDS = {5, 7, 9.5f, 13.5f};
    private static final int SIDES = 12, RINGS = 7;
    private static final RenderType GLOW = RenderType.eyes(FaunaLibrary.texture("fx_glow")), SOFT = soft("fx"), WIND = soft("fx_wind");

    static final class Clip {
        final float length;
        private final int frames;
        private final int[][] first;
        private final short[][] kinds, data;
        private final int[][] at, colors;

        private Clip(DataInputStream in) throws IOException {
            length = in.readFloat();
            frames = in.readUnsignedShort();
            int looks = in.readUnsignedByte();
            first = new int[looks][frames + 1];
            kinds = new short[looks][];
            data = new short[looks][];
            at = new int[looks][];
            colors = new int[looks][];
            for (int l = 0; l < looks; l++) {
                for (int i = 0; i < frames; i++) first[l][i + 1] = first[l][i] + in.readUnsignedShort();
                int n = in.readInt();
                short[] k = new short[n];
                int[] a = new int[n], c = new int[n];
                for (int i = 0, sum = 0; i < n; i++) {
                    k[i] = in.readShort();
                    a[i] = sum;
                    sum += SIZE[k[i] >>> 13 & 7];
                }
                byte[] raw = new byte[in.readInt() * 2];
                in.readFully(raw);
                short[] d = new short[raw.length / 2];
                for (int i = 0; i < d.length; i++) d[i] = (short) (raw[i] << 8 | raw[i + d.length] & 255);
                for (int shift : new int[] {16, 8, 0, 24}) {
                    byte[] b = in.readNBytes(n);
                    for (int i = 0; i < n; i++) c[i] |= (b[i] & 255) << shift;
                }
                kinds[l] = k;
                data[l] = d;
                at[l] = a;
                colors[l] = c;
            }
        }
    }

    final Map<String, Clip> clips = new HashMap<>();

    FaunaEffects(DataInputStream in) throws IOException {
        for (int n = in.readUnsignedByte(); n > 0; n--) {
            String name = FaunaMotion.word(in);
            clips.put(name, new Clip(in));
        }
    }

    private static RenderType soft(String name) {
        ResourceLocation id = FaunaLibrary.texture(name);
        return RenderType.create("nuclearsq_mob_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(id, false, false))
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setLightmapState(RenderStateShard.LIGHTMAP)
                        .setOverlayState(RenderStateShard.OVERLAY)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static final Matrix4f BASE = new Matrix4f(), PART = new Matrix4f();
    private static final Vector3f RIGHT = new Vector3f(), UP = new Vector3f(), P = new Vector3f(), A = new Vector3f(), B = new Vector3f();
    private static final Quaternionf Q = new Quaternionf();
    private static float scale, strength;
    private static int light;

    static void draw(PoseStack ps, MultiBufferSource buf, Clip c, int look, float time, int world, float weight, boolean far) {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        if (look >= c.first.length) return;
        int frame = Mth.clamp((int) ((time / c.length - Mth.floor(time / c.length)) * c.frames), 0, c.frames - 1);
        int from = c.first[look][frame], to = c.first[look][frame + 1];
        if (from == to) return;
        BASE.set(ps.last().pose()).scale(UNIT);
        scale = BASE.getScale(P).x;
        strength = weight;
        light = world;
        Q.set(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        Q.transform(RIGHT.set(1, 0, 0));
        Q.transform(UP.set(0, 1, 0));
        int skip = status == ParticleStatus.MINIMAL ? 4 : status == ParticleStatus.DECREASED || far ? 2 : 1;
        short[] kinds = c.kinds[look], d = c.data[look];
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = buf.getBuffer(pass == 0 ? SOFT : GLOW);
            for (int i = from; i < to; i++) {
                int k = kinds[i], kind = k >>> 13 & 7, o = c.at[look][i], color = c.colors[look][i];
                boolean glows = kind > WHIRL || kind < FLAME && (k & 32) == 0;
                if (glows != (pass == 1) || kind == WHIRL || kind != FLAME && skip > 1 && i % skip != 0) continue;
                switch (kind) {
                    case SPRITE -> sprite(vc, d, o, k & 31, color, glows);
                    case PLATE -> plate(vc, d, o, k & 31, color, glows);
                    case FLAME -> flame(vc, d, o, (k & 31) - FIRE, color);
                    case BOX -> box(vc, d, o, color);
                    default -> trail(vc, d, o, color);
                }
            }
        }
        for (int i = from; i < to; i++) if ((kinds[i] >>> 13 & 7) == WHIRL) whirl(buf.getBuffer(WIND), d, c.at[look][i], c.colors[look][i], far);
    }

    private static int tint(int color, float alpha, boolean glows) {
        float a = (color >>> 24) * alpha * strength;
        if (!glows) return (int) a << 24 | color & 0xFFFFFF;
        a /= 255;
        return 0xFF000000 | (int) ((color >> 16 & 255) * a) << 16 | (int) ((color >> 8 & 255) * a) << 8 | (int) ((color & 255) * a);
    }

    private static int[] spot(int texture) {
        return SPOTS[texture == BUBBLE ? 10 : texture + 1];
    }

    private static void put(VertexConsumer vc, float x, float y, float z, int color, float u, float v, int bright) {
        vc.addVertex(x, y, z, color, u, v, OverlayTexture.NO_OVERLAY, bright, 0, 1, 0);
    }

    private static void sprite(VertexConsumer vc, short[] d, int o, int texture, int color, boolean glows) {
        BASE.transformPosition(P.set(d[o] / 16f, d[o + 1] / 16f, d[o + 2] / 16f));
        float w = d[o + 3] / 32f * scale, h = d[o + 4] / 32f * scale, r = d[o + 5] / 1000f, s = Mth.sin(r), c = Mth.cos(r);
        A.set(RIGHT).mul(c).add(UP.x * s, UP.y * s, UP.z * s).mul(w);
        B.set(UP).mul(c).sub(RIGHT.x * s, RIGHT.y * s, RIGHT.z * s).mul(h);
        int[] t = spot(texture);
        float u = t[0] / SHEET_W, v = t[1] / SHEET_H, u2 = (t[0] + t[2]) / SHEET_W, v2 = (t[1] + t[3]) / SHEET_H;
        int k = tint(color, 1, glows), l = glows ? LightTexture.FULL_BRIGHT : light;
        put(vc, P.x - A.x - B.x, P.y - A.y - B.y, P.z - A.z - B.z, k, u, v2, l);
        put(vc, P.x + A.x - B.x, P.y + A.y - B.y, P.z + A.z - B.z, k, u2, v2, l);
        put(vc, P.x + A.x + B.x, P.y + A.y + B.y, P.z + A.z + B.z, k, u2, v, l);
        put(vc, P.x - A.x + B.x, P.y - A.y + B.y, P.z - A.z + B.z, k, u, v, l);
    }

    private static Matrix4f part(short[] d, int o, int q) {
        return BASE.translate(d[o] / 16f, d[o + 1] / 16f, d[o + 2] / 16f, PART).rotate(Q.set(d[q] / 32000f, d[q + 1] / 32000f, d[q + 2] / 32000f, d[q + 3] / 32000f).normalize());
    }

    private static void corner(VertexConsumer vc, float x, float y, float z, int color, float u, float v, int bright) {
        PART.transformPosition(P.set(x, y, z));
        put(vc, P.x, P.y, P.z, color, u, v, bright);
    }

    private static void plate(VertexConsumer vc, short[] d, int o, int texture, int color, boolean glows) {
        part(d, o, o + 5);
        float w = d[o + 3] / 32f, h = d[o + 4] / 32f;
        int[] t = spot(texture);
        float u = t[0] / SHEET_W, v = t[1] / SHEET_H, u2 = (t[0] + t[2]) / SHEET_W, v2 = (t[1] + t[3]) / SHEET_H;
        int k = tint(color, 1, glows), l = glows ? LightTexture.FULL_BRIGHT : light;
        corner(vc, -w, -h, 0, k, u, v2, l);
        corner(vc, w, -h, 0, k, u2, v2, l);
        corner(vc, w, h, 0, k, u2, v, l);
        corner(vc, -w, h, 0, k, u, v, l);
    }

    private static void flame(VertexConsumer vc, short[] d, int o, int palette, int color) {
        BASE.transformPosition(P.set(d[o] / 16f, d[o + 1] / 16f, d[o + 2] / 16f));
        float w = d[o + 3] / 16f, h = d[o + 4] / 16f;
        BASE.transformDirection(A.set(0, -h, 0));
        BASE.transformDirection(B.set(d[o + 6] / 1000f * h, 0, d[o + 7] / 1000f * h));
        Vector3f side = new Vector3f(A).cross(P);
        if (side.lengthSquared() < 1e-9f) side.set(RIGHT);
        side.normalize(w / 2 * scale);
        int step = 0;
        while (step < GRIDS.length && w * 1.6f > GRIDS[step]) step++;
        int[] t = FLAMES[Mth.clamp(palette, 0, 3)][step];
        float cell = t[2] / 16f, u = (t[0] + cell * d[o + 5]) / SHEET_W, u2 = u + cell / SHEET_W, v = t[1] / SHEET_H, v2 = (t[1] + t[3]) / SHEET_H;
        int k = tint(color, 1, false), l = LightTexture.FULL_BRIGHT;
        put(vc, P.x - side.x, P.y - side.y, P.z - side.z, k, u, v2, l);
        put(vc, P.x + side.x, P.y + side.y, P.z + side.z, k, u2, v2, l);
        put(vc, P.x + side.x + A.x + B.x, P.y + side.y + A.y + B.y, P.z + side.z + A.z + B.z, k, u2, v, l);
        put(vc, P.x - side.x + A.x + B.x, P.y - side.y + A.y + B.y, P.z - side.z + A.z + B.z, k, u, v, l);
    }

    private static void box(VertexConsumer vc, short[] d, int o, int color) {
        part(d, o, o + 6);
        float w = d[o + 3] / 32f, h = d[o + 4] / 32f, t = d[o + 5] / 32f, u = 2 / SHEET_W, v = 2 / SHEET_H;
        int k = tint(color, 1, false), side = shade(k, 0.8f), front = shade(k, 0.9f), under = shade(k, 0.6f);
        float[][] f = {{-w, -h, t, w, -h, t, w, -h, -t, -w, -h, -t}, {-w, h, t, w, h, t, w, h, -t, -w, h, -t}, {-w, -h, t, -w, -h, -t, -w, h, -t, -w, h, t}, {w, -h, -t, w, -h, t, w, h, t, w, h, -t}, {-w, -h, -t, w, -h, -t, w, h, -t, -w, h, -t}, {w, -h, t, -w, -h, t, -w, h, t, w, h, t}};
        for (int i = 0; i < 6; i++) for (int j = 0; j < 12; j += 3) corner(vc, f[i][j], f[i][j + 1], f[i][j + 2], i == 0 ? k : i == 1 ? under : i < 4 ? side : front, u, v, light);
    }

    private static int shade(int color, float f) {
        return color & 0xFF000000 | (int) ((color >> 16 & 255) * f) << 16 | (int) ((color >> 8 & 255) * f) << 8 | (int) ((color & 255) * f);
    }

    private static void trail(VertexConsumer vc, short[] d, int o, int color) {
        for (int j = 0; j < 4; j++) {
            BASE.transformPosition(P.set(d[o + j * 3] / 16f, d[o + j * 3 + 1] / 16f, d[o + j * 3 + 2] / 16f));
            put(vc, P.x, P.y, P.z, tint(color | 0xFF000000, d[o + 12 + j] / 255f, true), 2 / SHEET_W, 2 / SHEET_H, LightTexture.FULL_BRIGHT);
        }
    }

    private static void whirl(VertexConsumer vc, short[] d, int o, int color, boolean far) {
        float r0 = d[o + 6] / 16f, r1 = d[o + 7] / 16f, wob = d[o + 8] / 1000f, t = d[o + 9] / 500f, sp = d[o + 10] / 1000f, rep = d[o + 11];
        int sides = far ? SIDES / 2 : SIDES, light1 = LightTexture.pack(Math.max(8, LightTexture.block(light)), LightTexture.sky(light));
        int mixed = 0;
        for (int shift = 0; shift < 24; shift += 8) mixed |= (int) ((color >> shift & 255) * 0.75f + d[o + 14 - shift / 8] * 0.25f) << shift;
        float[][] last = null;
        for (int i = 0; i <= RINGS; i++) {
            float k = i / (float) RINGS, r = Mth.lerp((float) Math.pow(k, 1.25), r0, r1) * (1 + 0.07f * Mth.sin(k * 11 - t * 7) + 0.05f * Mth.sin(k * 23 - t * 11)), a = k * 5 - t * 4.5f;
            float x = Mth.lerp(k, d[o + 3], d[o]) / 16f + Mth.sin(a) * wob * (1 - k * 0.75f), y = Mth.lerp(k, d[o + 4], d[o + 1]) / 16f, z = Mth.lerp(k, d[o + 5], d[o + 2]) / 16f + Mth.cos(a * 1.1f) * wob * (1 - k * 0.75f);
            float edge = Mth.clamp(k / 0.1f, 0, 1) * Mth.clamp((1 - k) / 0.14f, 0, 1);
            int c = tint(mixed | color & 0xFF000000, i == 0 || i == RINGS ? 0 : edge, false);
            float[][] ring = new float[sides + 1][];
            for (int s = 0; s <= sides; s++) {
                float g = s / (float) sides, w = g * Mth.TWO_PI;
                BASE.transformPosition(P.set(x + Mth.sin(w) * r, y, z + Mth.cos(w) * r));
                ring[s] = new float[] {P.x, P.y, P.z, g * rep - t * sp + k * 0.55f, -k * 1.15f - t * 0.22f, Float.intBitsToFloat(c)};
            }
            if (last != null) for (int s = 0; s < sides; s++) for (float[] q : new float[][] {last[s], last[s + 1], ring[s + 1], ring[s]}) put(vc, q[0], q[1], q[2], Float.floatToRawIntBits(q[5]), q[3], q[4], light1);
            last = ring;
        }
    }
}
