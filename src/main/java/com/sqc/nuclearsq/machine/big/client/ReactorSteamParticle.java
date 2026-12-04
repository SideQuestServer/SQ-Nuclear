package com.sqc.nuclearsq.machine.big.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.explosion.client.NukeDustParticle;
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

public class ReactorSteamParticle extends TextureSheetParticle {
    private static final int MAX_LIVE = 160;
    private static int live = 0;

    private final boolean plume;
    private final float startSize, endSize;
    private final float maxAlpha;
    private final float spin;
    private final float lift, sideFriction;

    protected ReactorSteamParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, boolean plume) {
        super(level, x, y, z);
        this.plume = plume;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        float r = 0.85f + random.nextFloat() * 0.3f;
        if (plume) {
            startSize = 1.6f * r;
            endSize = 6.5f * r;
            lifetime = 110 + random.nextInt(50);
            float g = 0.74f + random.nextFloat() * 0.1f;
            rCol = g; gCol = g; bCol = g + 0.02f;
            maxAlpha = 0.5f + random.nextFloat() * 0.12f;
            lift = 0.0015f;
            sideFriction = 0.96f;
        } else {
            startSize = 0.6f * r;
            endSize = 3.4f * r;
            lifetime = 45 + random.nextInt(35);
            float g = 0.92f + random.nextFloat() * 0.08f;
            rCol = g; gCol = g; bCol = Math.min(1f, g + 0.02f);
            maxAlpha = 0.55f + random.nextFloat() * 0.15f;
            lift = 0.004f;
            sideFriction = 0.86f;
        }
        quadSize = startSize;
        alpha = 0f;
        gravity = 0f;
        hasPhysics = false;
        roll = random.nextFloat() * (float) (Math.PI * 2);
        oRoll = roll;
        spin = (random.nextFloat() - 0.5f) * 0.03f;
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
        xd *= sideFriction;
        zd *= sideFriction;
        yd = yd * 0.96 + lift;
        float p = age / (float) lifetime;
        float grow = 1f - (1f - p) * (1f - p);
        quadSize = startSize + (endSize - startSize) * grow;
        float in = Math.min(1f, p / (plume ? 0.04f : 0.1f));
        float out = p < 0.4f ? 1f : (1f - p) / 0.6f;
        alpha = maxAlpha * in * (plume ? out : out * out);
        roll += spin * (1f - p);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return NukeDustParticle.SOFT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final boolean plume;

        public Provider(SpriteSet sprites, boolean plume) { this.sprites = sprites; this.plume = plume; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            if (live >= MAX_LIVE) return null;
            ParticleStatus s = Minecraft.getInstance().options.particles().get();
            if (s == ParticleStatus.MINIMAL && level.random.nextInt(3) != 0) return null;
            if (s == ParticleStatus.DECREASED && level.random.nextInt(3) == 0) return null;
            return new ReactorSteamParticle(level, x, y, z, vx, vy, vz, sprites, plume);
        }
    }

    @EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void onRegister(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(ModParticles.REACTOR_STEAM.get(), s -> new Provider(s, false));
            event.registerSpriteSet(ModParticles.REACTOR_PLUME.get(), s -> new Provider(s, true));
        }
    }
}
