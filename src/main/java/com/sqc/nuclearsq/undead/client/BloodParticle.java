package com.sqc.nuclearsq.undead.client;

import java.util.ArrayDeque;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.undead.UndeadEntity;
import com.sqc.nuclearsq.undead.UndeadRegistry;
import com.sqc.nuclearsq.undead.UndeadType;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class BloodParticle extends TextureSheetParticle {
    private static final int BURST = 55, DRIP_TICKS = 80, LIE_TICKS = 600, FADE_TICKS = 30, MAX_SPOTS = 900, RANGE = 48;
    private static final float DROP = 0.0125f, SPOT_MAX = 0.13f;
    private static final ArrayDeque<BloodParticle> SPOTS = new ArrayDeque<>();

    private final SpriteSet sprites;
    private boolean lying;
    private float size, goal, turn;
    private int lie;

    BloodParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        xd = vx;
        yd = vy;
        zd = vz;
        gravity = 0.55f;
        friction = 0.99f;
        lifetime = 80;
        size = DROP * (0.7f + random.nextFloat() * 1.1f);
        quadSize = size * 1.5f;
        setSize(0.02f, 0.02f);
        setSprite(sprites.get(0, 3));
    }

    public static void hit(UndeadEntity e, @Nullable Vec3 from) {
        RandomSource r = e.level().random;
        double nx = from == null ? r.nextGaussian() : from.x - e.getX(), nz = from == null ? r.nextGaussian() : from.z - e.getZ(), l = Math.max(0.01, Math.hypot(nx, nz));
        nx /= l;
        nz /= l;
        float a = -e.yBodyRot * Mth.DEG_TO_RAD, c = Mth.cos(-a), s = Mth.sin(-a);
        e.woundTicks = DRIP_TICKS;
        e.woundX = (float) (nx * c + nz * s);
        e.woundZ = (float) (-nx * s + nz * c);
        e.woundY = e.getBbHeight() * (0.35f + r.nextFloat() * 0.45f);
        if (far(e)) return;
        for (int i = 0; i < BURST; i++) {
            double k = 0.6 + r.nextDouble() * 1.8;
            drop(e, nx, nz, nx * k, 0.5 + r.nextDouble() * 1.5, nz * k, 0.7);
        }
    }

    public static void drip(UndeadEntity e) {
        boolean fountain = (e.kind == UndeadType.HEADLESS || !e.has(com.sqc.nuclearsq.undead.UndeadBody.HEAD) && !e.crawling()) && e.isAlive();
        if (e.kind == UndeadType.RADIANT && e.isAlive() && e.tickCount % 3 == 0 && !far(e)) glow(e);
        if (e.woundTicks <= 0 && !fountain || far(e)) return;
        RandomSource r = e.level().random;
        if (fountain && e.tickCount % 2 == 0) {
            double k = Math.max(0, Math.sin(e.tickCount * 0.375));
            if (k > 0.2 && r.nextFloat() < 0.6f) add(e.level(), e.getX(), e.getY() + e.getBbHeight() - 0.05, e.getZ(), r.nextGaussian() * 0.25, 0.6 + k * 1.4, r.nextGaussian() * 0.25);
        }
        if (e.woundTicks <= 0) return;
        float u = (DRIP_TICKS - e.woundTicks--) / 20f, k = (float) Math.exp(-u * 0.9f) * (0.35f + 0.65f * Math.max(0, Mth.sin(u * 7.5f)));
        float a = e.yBodyRot * Mth.DEG_TO_RAD, c = Mth.cos(a), s = Mth.sin(a);
        double nx = e.woundX * c - e.woundZ * s, nz = e.woundX * s + e.woundZ * c;
        for (float n = 4.75f * k; n > r.nextFloat(); n--) drop(e, nx, nz, nx * 1.5 * k, 0.35 * k, nz * 1.5 * k, 0.16);
    }

    private static void glow(UndeadEntity e) {
        RandomSource r = e.level().random;
        double a = r.nextDouble() * Math.PI * 2, w = 0.25 + r.nextDouble() * 0.5;
        e.level().addParticle(UndeadRegistry.GLOW.get(), e.getX() + Math.cos(a) * w, e.getY() + r.nextDouble() * e.getBbHeight(), e.getZ() + Math.sin(a) * w, 0, 0.015 + r.nextDouble() * 0.02, 0);
    }

    private static boolean far(UndeadEntity e) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position()) > RANGE * RANGE;
    }

    private static void drop(UndeadEntity e, double nx, double nz, double vx, double vy, double vz, double spread) {
        RandomSource r = e.level().random;
        double w = e.getBbWidth() * 0.4;
        add(e.level(), e.getX() + nx * w, e.getY() + e.woundY, e.getZ() + nz * w, vx + (r.nextDouble() + r.nextDouble() - 1) * spread, vy + (r.nextDouble() + r.nextDouble() - 1) * spread,
                vz + (r.nextDouble() + r.nextDouble() - 1) * spread);
    }

    private static void add(Level level, double x, double y, double z, double vx, double vy, double vz) {
        level.addParticle(UndeadRegistry.BLOOD.get(), x, y, z, vx / 20, vy / 20, vz / 20);
    }

    @Override
    public void tick() {
        if (!lying) {
            super.tick();
            if (onGround && isAlive()) land();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        if (++lie > LIE_TICKS || lie % 20 == 0 && level.getBlockState(BlockPos.containing(x, y - 0.05, z)).getCollisionShape(level, BlockPos.containing(x, y - 0.05, z)).isEmpty()) {
            remove();
            return;
        }
        size += (goal - size) * 0.36f;
        quadSize = size * Math.min(1f, (LIE_TICKS - lie) / (float) FADE_TICKS);
    }

    private void land() {
        for (BloodParticle o : SPOTS) {
            if (o.level == level && o.lie < LIE_TICKS * 2 / 3 && Math.abs(o.y - y) < 0.1 && Mth.square(o.x - x) + Mth.square(o.z - z) < Mth.square(o.size * 0.7)) {
                o.goal = Math.min(SPOT_MAX, o.goal + size * 0.35f);
                remove();
                return;
            }
        }
        lying = true;
        SPOTS.add(this);
        if (SPOTS.size() > MAX_SPOTS) SPOTS.peek().remove();
        goal = size * (2 + random.nextFloat() * 2);
        turn = random.nextFloat() * Mth.TWO_PI;
        y += 0.004 + random.nextFloat() * 0.006;
        xo = x;
        yo = y;
        zo = z;
        setSprite(sprites.get(1 + random.nextInt(3), 3));
    }

    @Override
    public void remove() {
        super.remove();
        if (lying) SPOTS.remove(this);
    }

    @Override
    public void render(VertexConsumer vc, Camera cam, float pt) {
        if (!lying) {
            super.render(vc, cam, pt);
            return;
        }
        Vec3 c = cam.getPosition();
        float px = (float) (x - c.x), py = (float) (y - c.y), pz = (float) (z - c.z), r = quadSize * 1.35f, a = Mth.cos(turn) * r, b = Mth.sin(turn) * r;
        int light = getLightColor(pt);
        vc.addVertex(px - a - b, py, pz - b + a).setUv(getU0(), getV1()).setColor(rCol, gCol, bCol, 1f).setLight(light);
        vc.addVertex(px + a - b, py, pz + b + a).setUv(getU1(), getV1()).setColor(rCol, gCol, bCol, 1f).setLight(light);
        vc.addVertex(px + a + b, py, pz + b - a).setUv(getU1(), getV0()).setColor(rCol, gCol, bCol, 1f).setLight(light);
        vc.addVertex(px - a + b, py, pz - b - a).setUv(getU0(), getV0()).setColor(rCol, gCol, bCol, 1f).setLight(light);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public BloodParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new BloodParticle(level, x, y, z, vx, vy, vz, sprites);
        }
    }

    static void clear() {
        SPOTS.clear();
    }
}
