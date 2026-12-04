package com.sqc.nuclearsq.explosion.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.registry.ModParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public class BlastSteamParticle extends TextureSheetParticle {
    private static final int MAX_LIVE = 700;
    private static int live = 0;

    private final float startSize, endSize, maxAlpha, spin, lift;

    protected BlastSteamParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        boolean given = vx != 0 || vy != 0 || vz != 0;
        float big = random.nextFloat();
        big *= big;
        if (given) {
            xd = vx; yd = vy; zd = vz;
            startSize = 0.8f + big * 2.2f;
            endSize = startSize * (2.4f + random.nextFloat());
            lifetime = 120 + random.nextInt(140);
        } else {
            xd = random.nextGaussian() * 0.06;
            yd = random.nextGaussian() * 0.03;
            zd = random.nextGaussian() * 0.06;
            startSize = 1.5f + big * 5.5f;
            endSize = startSize * (1.8f + random.nextFloat() * 0.8f);
            lifetime = 260 + random.nextInt(360);
        }
        float g = 0.78f + random.nextFloat() * 0.18f;
        rCol = g; gCol = g; bCol = Math.min(1f, g + 0.02f);
        maxAlpha = 0.35f + random.nextFloat() * 0.3f;
        lift = 0.0012f + random.nextFloat() * 0.0016f;
        quadSize = startSize;
        alpha = 0f;
        gravity = 0f;
        hasPhysics = false;
        roll = random.nextFloat() * (float) (Math.PI * 2);
        oRoll = roll;
        spin = (random.nextFloat() - 0.5f) * 0.012f;
        pickSprite(sprites);
        live++;
    }

    @Override
    public void remove() {
        if (isAlive() && live > 0) live--;
        super.remove();
    }

    @Override
    public void tick() {
        xo = x; yo = y; zo = z;
        oRoll = roll;
        if (age++ >= lifetime) { remove(); return; }
        move(xd, yd, zd);
        xd *= 0.97;
        zd *= 0.97;
        yd = yd * 0.96 + lift;
        float p = age / (float) lifetime;
        float grow = 1f - (1f - p) * (1f - p);
        quadSize = startSize + (endSize - startSize) * grow;
        float in = Math.min(1f, p / 0.05f);
        float out = p < 0.3f ? 1f : (1f - p) / 0.7f;
        alpha = maxAlpha * in * out;
        roll += spin;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return NukeDustParticle.SOFT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            if (live >= MAX_LIVE) return null;
            ParticleStatus s = Minecraft.getInstance().options.particles().get();
            if (s == ParticleStatus.MINIMAL && level.random.nextInt(3) != 0) return null;
            if (s == ParticleStatus.DECREASED && level.random.nextInt(3) == 0) return null;
            return new BlastSteamParticle(level, x, y, z, vx, vy, vz, sprites);
        }
    }

    @EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void onRegister(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(ModParticles.BLAST_STEAM.get(), Provider::new);
        }
    }
}
