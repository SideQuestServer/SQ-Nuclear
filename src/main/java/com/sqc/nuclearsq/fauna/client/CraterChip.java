package com.sqc.nuclearsq.fauna.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

class CraterChip extends Particle {
    private static final int FADE = 14;
    private static final float[][] CORNERS = {{-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1}, {-1, 1, 1, 1, 1, 1, 1, 1, -1, -1, 1, -1}, {-1, 1, -1, 1, 1, -1, 1, -1, -1, -1, -1, -1}, {1, 1, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1},
            {-1, 1, 1, -1, 1, -1, -1, -1, -1, -1, -1, 1}, {1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, -1}};
    private static final float[] SHADE = {0.55f, 1, 0.8f, 0.8f, 0.65f, 0.65f}, U = {0, 1, 1, 0}, V = {0, 0, 1, 1};

    final Vector3f half, axis;
    final Quaternionf at = new Quaternionf(), before = new Quaternionf(), rest = new Quaternionf();
    private final TextureAtlasSprite sprite;
    private final float u, v;
    float spin, grow = 1, growBefore = 1;
    int hover = -1, lies = -1, flies;
    double lift;
    boolean stays, glows, puff;

    CraterChip(ClientLevel level, TextureAtlasSprite sprite, Vec3 p, Vec3 push, float w, float h, float d) {
        super(level, p.x, p.y, p.z);
        this.sprite = sprite;
        half = new Vector3f(w / 2, h / 2, d / 2);
        axis = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize(new Vector3f());
        if (!axis.isFinite()) axis.set(0, 1, 0);
        spin = (4 + 8 * random.nextFloat()) / 20;
        rest.rotationY(random.nextFloat() * Mth.TWO_PI);
        u = random.nextInt(3) / 4f;
        v = random.nextInt(3) / 4f;
        xd = push.x / 20;
        yd = push.y / 20;
        zd = push.z / 20;
        gravity = 0.81f;
        friction = 1;
        setSize(Math.max(0.05f, Math.min(w, d)), Math.max(0.03f, h));
        setPos(p.x, p.y - h / 2, p.z);
        xo = x;
        yo = y;
        zo = z;
        lifetime = 200;
    }

    CraterChip tint(int rgb) {
        setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        return this;
    }

    @Override
    public void tick() {
        before.set(at);
        growBefore = grow;
        if (hover > 0) {
            xo = x;
            yo = y;
            zo = z;
            age++;
            move(xd * 0.02, lift * 0.16 + Mth.sin(age * 0.085f) * 0.004, zd * 0.02);
            lift *= 0.84;
            at.premul(new Quaternionf().rotationAxis(spin * 0.12f, axis));
            if (--hover == 0) xd = yd = zd = 0;
            return;
        }
        if (flies > 0) {
            xd = CraterSmoke.wave(age * 0.12f, flies) * 0.09;
            yd = CraterSmoke.wave(age * 0.15f, flies + 40) * 0.05;
            zd = CraterSmoke.wave(age * 0.13f, flies + 80) * 0.09;
        }
        super.tick();
        if (puff) grow = Math.min(1, 0.3f + age / 2f) * (1 - CraterSmoke.smooth(age / (float) lifetime));
        else if (age > lifetime - FADE) grow = Math.max(0, (lifetime - age) / (float) FADE);
        if (!onGround) at.premul(new Quaternionf().rotationAxis(spin, axis));
        else {
            at.slerp(rest, 0.5f);
            xd *= 0.5;
            zd *= 0.5;
            if (lies < 0) {
                lies = age;
                if (!stays) lifetime = Math.min(lifetime, age + 12 + FADE);
            }
        }
    }

    @Override
    protected int getLightColor(float pt) {
        return glows ? LightTexture.FULL_BRIGHT : super.getLightColor(pt);
    }

    @Override
    public void render(VertexConsumer vc, Camera camera, float pt) {
        Vec3 c = camera.getPosition();
        float cx = (float) (Mth.lerp(pt, xo, x) - c.x), cy = (float) (Mth.lerp(pt, yo, y) - c.y) + bbHeight / 2, cz = (float) (Mth.lerp(pt, zo, z) - c.z), s = Mth.lerp(pt, growBefore, grow);
        if (s <= 0) return;
        int light = getLightColor(pt);
        Quaternionf q = before.slerp(at, pt, new Quaternionf());
        Vector3f p = new Vector3f();
        for (int f = 0; f < 6; f++) {
            float[] k = CORNERS[f];
            float shade = glows ? 1 : SHADE[f];
            for (int i = 0; i < 4; i++) {
                q.transform(p.set(k[i * 3] * half.x * s, k[i * 3 + 1] * half.y * s, k[i * 3 + 2] * half.z * s));
                vc.addVertex(cx + p.x, cy + p.y, cz + p.z).setUv(sprite.getU(u + U[i] / 4), sprite.getV(v + V[i] / 4)).setColor(rCol * shade, gCol * shade, bCol * shade, alpha).setLight(light);
            }
        }
    }

    void soft() {
        puff = true;
        gravity = 0;
        hasPhysics = false;
    }

    void light(float pull) {
        gravity = pull;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.TERRAIN_SHEET;
    }
}
