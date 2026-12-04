package com.sqc.nuclearsq.explosion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sqc.nuclearsq.registry.ModParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

public final class SteamVentJob implements BlastJob {
    public static final int DURATION = 3600;
    private static final float RATE = 1.4f;
    private static final double RANGE = 256;

    public static final MapCodec<SteamVentJob> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockPos.CODEC.fieldOf("center").forGetter(j -> j.center),
            Codec.INT.fieldOf("radius").forGetter(j -> j.radius),
            Codec.INT.fieldOf("age").forGetter(j -> j.age)
    ).apply(i, SteamVentJob::new));
    public static final Type<SteamVentJob> TYPE = new Type<>("steam_vent", CODEC);

    private final BlockPos center;
    private final int radius;
    private int age;

    public SteamVentJob(BlockPos center, int radius, int age) {
        this.center = center;
        this.radius = Math.max(1, radius);
        this.age = age;
    }

    public static void start(ServerLevel lv, BlockPos center, int radius) {
        BlastJobs.add(lv, new SteamVentJob(center, radius, 0));
    }

    @Override
    public Type<?> type() {
        return TYPE;
    }

    @Override
    public boolean changesBlocks() {
        return false;
    }

    @Override
    public boolean tick(ServerLevel lv, BlastJobs.Budget budget) {
        if (++age > DURATION) return true;
        if (!lv.isLoaded(center)) return false;
        RandomSource rnd = lv.random;
        float left = 1f - age / (float) DURATION;
        float rate = RATE * (0.15f + 0.85f * left * left);
        int n = (int) rate + (rnd.nextFloat() < rate - (int) rate ? 1 : 0);
        for (int k = 0; k < n; k++) {
            boolean core = rnd.nextFloat() < 0.45f;
            double a = rnd.nextDouble() * Math.PI * 2, d = core ? rnd.nextDouble() * 1.2 : radius * Math.sqrt(rnd.nextDouble());
            int x = center.getX() + (int) Math.round(Math.cos(a) * d), z = center.getZ() + (int) Math.round(Math.sin(a) * d);
            BlockPos col = new BlockPos(x, center.getY(), z);
            if (!lv.isLoaded(col)) continue;
            int top = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (top > center.getY() + radius + 8 || top < center.getY() - radius - 4) continue;
            double px = x + rnd.nextDouble(), py = top + 0.2, pz = z + rnd.nextDouble();
            double vy = (core ? 0.06 : 0.035) + rnd.nextDouble() * 0.04;
            double vx = (rnd.nextDouble() - 0.5) * 0.03, vz = (rnd.nextDouble() - 0.5) * 0.03;
            for (ServerPlayer p : lv.players())
                if (p.distanceToSqr(px, py, pz) <= RANGE * RANGE)
                    lv.sendParticles(p, ModParticles.BLAST_STEAM.get(), true, px, py, pz, 0, vx, vy, vz, 1.0);
        }
        return false;
    }
}
