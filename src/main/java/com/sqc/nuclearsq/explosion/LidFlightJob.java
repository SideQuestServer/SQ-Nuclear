package com.sqc.nuclearsq.explosion;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.explosion.wreck.ReactorRubbleBlock;
import com.sqc.nuclearsq.explosion.wreck.ReactorWreck;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.network.LidFlightPayload;
import com.sqc.nuclearsq.registry.BombRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LidFlightJob implements BlastJob {
    public static final double GRAVITY = 0.045;
    public static final int MAX_AGE = 400;
    private static final float CRUSH = 60f;

    public static final MapCodec<LidFlightJob> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Vec3.CODEC.fieldOf("start").forGetter(j -> j.start),
            Vec3.CODEC.fieldOf("speed").forGetter(j -> j.speed),
            Codec.FLOAT.fieldOf("radius").forGetter(j -> j.radius),
            Codec.INT.fieldOf("age").forGetter(j -> j.age)
    ).apply(i, LidFlightJob::new));
    public static final Type<LidFlightJob> TYPE = new Type<>("lid_flight", CODEC);

    private final Vec3 start, speed;
    private final float radius;
    private int age;

    private LidFlightJob(Vec3 start, Vec3 speed, float radius, int age) {
        this.start = start;
        this.speed = speed;
        this.radius = radius;
        this.age = age;
    }

    public static void launch(ServerLevel lv, Vec3 top, RbmkCore.Layout l, byte[] inserts, int blast) {
        Vec3 at = com.sqc.nuclearsq.compat.sable.SableCompat.toWorld(lv, top);
        double up = Math.sqrt(2 * GRAVITY * (22 + blast)), far = blast * 2.6 * GRAVITY / (2 * up), a = lv.random.nextDouble() * Math.PI * 2;
        Vec3 speed = new Vec3(Math.cos(a) * far, up, Math.sin(a) * far);
        PacketDistributor.sendToPlayersNear(lv, null, at.x, at.y, at.z, 512, new LidFlightPayload(at, speed, inserts.clone()));
        BlastJobs.add(lv, new LidFlightJob(at, speed, (float) l.RADIUS + 1f, 0));
    }

    public static Vec3 at(Vec3 start, Vec3 speed, double t) {
        return new Vec3(start.x + speed.x * t, start.y + speed.y * t - GRAVITY * t * t / 2, start.z + speed.z * t);
    }

    public static boolean lands(Level lv, Vec3 speed, Vec3 p, double t) {
        if (speed.y > GRAVITY * t) return false;
        BlockPos at = BlockPos.containing(p);
        return !lv.getBlockState(at).getCollisionShape(lv, at).isEmpty();
    }

    @Override
    public Type<?> type() {
        return TYPE;
    }

    @Override
    public boolean tick(ServerLevel lv, BlastJobs.Budget budget) {
        Vec3 p = at(start, speed, ++age);
        if (age > MAX_AGE || p.y < lv.getMinBuildHeight() || !lv.isLoaded(BlockPos.containing(p))) return true;
        if (!lands(lv, speed, p, age)) return false;
        crash(lv, p);
        return true;
    }

    private void crash(ServerLevel lv, Vec3 p) {
        lv.playSound(null, p.x, p.y, p.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 6f, 0.5f);
        lv.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 5f, 0.5f);
        for (LivingEntity e : lv.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(radius, 4, radius)))
            if (e.position().subtract(p).horizontalDistance() <= radius) e.hurt(lv.damageSources().explosion(null, null), CRUSH);
        if (!NuclearConfig.DESTROY_BLOCKS.get()) return;
        var rnd = lv.random;
        List<DebrisFlightJob.Piece> out = new ArrayList<>();
        for (int i = 0, n = Math.round(radius * 5f); i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = radius * Math.sqrt(rnd.nextDouble()), v = 0.05 + rnd.nextDouble() * 0.15;
            out.add(new DebrisFlightJob.Piece(BombRegistry.REACTOR_RUBBLE.get().defaultBlockState()
                    .setValue(ReactorRubbleBlock.VARIANT, rnd.nextInt(ReactorRubbleBlock.VARIANTS)).setValue(ReactorRubbleBlock.FULL, i % 2 == 0),
                    p.x + Math.cos(a) * d, p.y + 2.5 + rnd.nextDouble() * 2, p.z + Math.sin(a) * d,
                    Math.cos(a) * v, 0.2 + rnd.nextDouble() * 0.4, Math.sin(a) * v, 0.6f + rnd.nextFloat() * 0.4f, true, ReactorWreck.RUBBLE_SV_H));
        }
        DebrisFlightJob.launch(lv, BlockPos.containing(p), out);
    }
}
