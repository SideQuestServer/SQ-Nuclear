package com.sqc.nuclearsq.fauna.client;

import com.sqc.nuclearsq.explosion.client.NukeDustParticle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class CraterSmoke extends TextureSheetParticle {
    private static final int SHAPES = 4, STEPS = 12;
    private static final float FIRST = 0.03f, SPAN = 0.42f;

    record Style(int count, float time, float spread, float height, float wind, float from, float to, float strength, float[] light, float[] dark, float radius, int burst, float speed, float burstStrength, float lift, float[] glow, float rest) {}

    static final Style[] STYLES = {
            new Style(64, 6, 3.5f, 2.7f, 1.5f, 0.5f, 1.9f, 0.3f, new float[] {0.66f, 0.74f, 0.42f}, new float[] {0.52f, 0.62f, 0.32f}, 3.6f, 30, 5, 0.55f, 0.45f, null, 0.35f),
            new Style(92, 6.5f, 3, 9.5f, 3.4f, 0.42f, 2.3f, 0.82f, new float[] {0.27f, 0.255f, 0.245f}, new float[] {0.16f, 0.152f, 0.15f}, 0.9f, 34, 5, 0.85f, 1.1f, new float[] {1, 0.36f, 0.07f}, 0.3f),
            new Style(56, 6.5f, 3.5f, 2.6f, 1.7f, 0.45f, 1.7f, 0.3f, new float[] {0.6f, 0.56f, 0.36f}, new float[] {0.48f, 0.4f, 0.27f}, 2.6f, 26, 4.6f, 0.5f, 0.45f, null, 0.35f),
            new Style(80, 5.5f, 3, 6.5f, 2.4f, 0.45f, 2.1f, 0.36f, new float[] {0.8f, 0.89f, 0.97f}, new float[] {0.62f, 0.74f, 0.88f}, 3.2f, 30, 7, 0.5f, 0.45f, new float[] {0.1f, 0.42f, 1}, 0.4f)};

    static final Style[] CLOUDS = {
            new Style(0, 0, 0, 0, 0.8f, 0, 0, 0, new float[] {0.72f, 0.9f, 0.4f}, new float[] {0.4f, 0.6f, 0.2f}, 0, 60, 0, 0.6f, 0, null, 0),
            new Style(0, 0, 0, 0, 0.8f, 0, 0, 0, new float[] {1, 0.62f, 0.2f}, new float[] {0.5f, 0.2f, 0.06f}, 0, 40, 0, 0.95f, 0, new float[] {1, 0.66f, 0.2f}, 0),
            new Style(0, 0, 0, 0, 0.8f, 0, 0, 0, new float[] {0.7f, 0.12f, 0.12f}, new float[] {0.38f, 0.05f, 0.06f}, 0, 44, 0, 0.75f, 0, null, 0),
            new Style(0, 0, 0, 0, 0.8f, 0, 0, 0, new float[] {0.75f, 0.92f, 1}, new float[] {0.25f, 0.55f, 1}, 0, 56, 0, 0.8f, 0, new float[] {0.45f, 0.8f, 1}, 0)};

    private final SpriteSet sprites;
    private final Style style;
    private final Vec3 from, push;
    private final int shape, seed, lightAbove;
    private final float seconds, size, mix, still, turn;

    CraterSmoke(ClientLevel level, SpriteSet sprites, Style style, Vec3 from, Vec3 push, int seed, float seconds, float size, float mix, float still, int lightAbove) {
        super(level, from.x, from.y, from.z);
        this.sprites = sprites;
        this.style = style;
        this.from = from;
        this.push = push;
        this.seed = seed;
        this.seconds = seconds;
        this.size = size;
        this.mix = mix;
        this.still = still;
        this.lightAbove = lightAbove;
        shape = Math.floorMod(seed, SHAPES);
        lifetime = Math.max(2, Math.round(seconds * 20));
        turn = (random.nextFloat() - 0.5f) * 0.5f;
        roll = oRoll = (random.nextFloat() - 0.5f) * 0.9f;
        hasPhysics = false;
        shape(0);
    }

    static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    static float wave(float t, int seed) {
        float s = seed * 1.618f;
        return 0.6f * Mth.sin(t * 1.7f + s * 5) + 0.4f * Mth.sin(t * 2.9f + s * 11);
    }

    private void shape(float a) {
        float q = Mth.clamp(a / seconds, 0, 1), wear;
        double nx, ny, nz;
        if (push != null) {
            double w = (1 - Math.exp(-2.2 * a)) / 2.2;
            nx = push.x * w + style.wind * 0.175 * q * q * a + wave(a * 0.5f, seed) * 0.35 * q;
            ny = push.y * w + a * (style.height > 5 ? 0.6 : 0.12);
            nz = push.z * w + wave(a * 0.5f, seed + 50) * 0.35 * q;
            quadSize = (0.5f + 1.5f * (1 - (float) Math.exp(-1.6 * a))) * size;
            alpha = style.burstStrength * smooth(a / 0.12f) * (1 - smooth((q - 0.25f) / 0.75f));
            wear = 0.04f + 0.5f * q * q;
        } else {
            double up = 1 - Math.pow(1 - q, 1.55), wander = 0.25 + q * 0.9, wind = Math.pow(q, 1.6) * style.wind;
            nx = wind + wave(a * 0.55f, seed) * wander;
            ny = up * style.height * (0.8 + 0.4 * mix) * (0.55 + 0.45 * still);
            nz = wind * 0.35 + wave(a * 0.5f, seed + 90) * wander;
            quadSize = (style.from + (style.to - style.from) * (float) Math.pow(q, 0.7)) * size * (0.65f + 0.35f * still);
            alpha = style.strength * smooth(q / 0.1f) * (1 - smooth((q - 0.35f) / 0.65f)) * (0.45f + 0.55f * still);
            wear = 0.03f + 0.52f * q * q;
        }
        float heat = style.glow == null || push != null && a > 0.6f ? 0 : push != null ? 1 - a / 0.6f : Math.max(0, 1 - q / 0.3f) * still * 0.8f;
        float[] l = style.light, d = style.dark;
        float bright = 1 + 0.25f * q;
        rCol = Math.min(1, (l[0] * mix + d[0] * (1 - mix)) * bright);
        gCol = Math.min(1, (l[1] * mix + d[1] * (1 - mix)) * bright);
        bCol = Math.min(1, (l[2] * mix + d[2] * (1 - mix)) * bright);
        if (heat > 0) {
            rCol = Mth.lerp(heat, rCol, style.glow[0]);
            gCol = Mth.lerp(heat, gCol, style.glow[1]);
            bCol = Mth.lerp(heat, bCol, style.glow[2]);
        }
        hot = heat;
        int step = Mth.clamp(Math.round((wear - FIRST) / SPAN * (STEPS - 1)), 0, STEPS - 1);
        setSprite(sprites.get(shape * STEPS + step, SHAPES * STEPS - 1));
        setPos(from.x + nx, from.y + ny, from.z + nz);
    }

    private float hot;

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        roll += turn / lifetime;
        shape(age / 20f);
    }

    @Override
    protected int getLightColor(float pt) {
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(x, Math.max(y, lightAbove), z));
        return hot <= 0 ? light : LightTexture.pack(Math.max(LightTexture.block(light), (int) (15 * hot)), LightTexture.sky(light));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return NukeDustParticle.SOFT;
    }
}
