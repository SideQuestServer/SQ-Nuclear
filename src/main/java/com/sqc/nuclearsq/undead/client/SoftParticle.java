package com.sqc.nuclearsq.undead.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

final class SoftParticle extends TextureSheetParticle {
    enum Look { GAS, ACID, GLOW }

    private final Look look;
    private final float size, strength;

    private SoftParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, Look look) {
        super(level, x, y, z);
        this.look = look;
        boolean small = look == Look.GAS && vz <= -0.9;
        xd = vx + random.nextGaussian() * 0.006;
        yd = vy;
        zd = (small ? 0 : vz) + random.nextGaussian() * 0.006;
        friction = look == Look.ACID ? 0.98f : 0.93f;
        gravity = look == Look.ACID ? 0.6f : 0;
        hasPhysics = look != Look.GLOW;
        lifetime = look == Look.ACID ? 14 + random.nextInt(16) : look == Look.GLOW ? 16 + random.nextInt(12) : small ? 20 + random.nextInt(12) : 45 + random.nextInt(30);
        size = look == Look.ACID ? 0.03f + random.nextFloat() * 0.04f : look == Look.GLOW ? 0.03f + random.nextFloat() * 0.03f : small ? 0.12f : 0.55f + random.nextFloat() * 0.45f;
        strength = look == Look.GAS ? small ? 0.5f : 0.6f : 0.95f;
        roll = oRoll = random.nextFloat() * Mth.TWO_PI;
        quadSize = size;
        alpha = look == Look.GAS ? 0 : strength;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float u = age / (float) lifetime;
        if (look == Look.GAS) {
            alpha = strength * Math.min(1, u * 6) * (1 - u);
            quadSize = size * (0.6f + u * 0.7f);
            oRoll = roll;
            roll += 0.006f;
        } else if (look == Look.GLOW) {
            alpha = strength * (1 - u);
            quadSize = size * (1 - 0.5f * u);
        } else if (onGround) quadSize = size * (1 - u);
    }

    @Override
    protected int getLightColor(float pt) {
        return look == Look.GLOW ? LightTexture.FULL_BRIGHT : super.getLightColor(pt);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    record Provider(SpriteSet sprites, Look look) implements ParticleProvider<SimpleParticleType> {
        @Override
        public SoftParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new SoftParticle(level, x, y, z, vx, vy, vz, sprites, look);
        }
    }
}
