package com.sqc.nuclearsq.explosion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.registry.CatalogRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class AshFall {
    private AshFall() {}

    private static final int DELAY = 420, DURATION = 1000;
    private static final int STEAM_DELAY = 30, STEAM_DURATION = 260;
    static final int PER_TICK = 160;

    static final class Job implements BlastJob {
        static final MapCodec<Job> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Vec3.CODEC.fieldOf("center").forGetter(j -> j.center),
                Codec.INT.fieldOf("inner").forGetter(j -> j.inner),
                Codec.INT.fieldOf("range").forGetter(j -> j.range),
                Codec.INT.fieldOf("age").forGetter(j -> j.age),
                Codec.INT.optionalFieldOf("delay", DELAY).forGetter(j -> j.delay),
                Codec.INT.optionalFieldOf("duration", DURATION).forGetter(j -> j.duration),
                Codec.BOOL.optionalFieldOf("soft", false).forGetter(j -> j.soft)
        ).apply(i, Job::new));
        static final Type<Job> TYPE = new Type<>("ash", CODEC);

        final Vec3 center;
        final int inner, range, delay, duration;
        final boolean soft;
        int age;

        Job(Vec3 center, int inner, int range, int age) {
            this(center, inner, range, age, DELAY, DURATION, false);
        }

        Job(Vec3 center, int inner, int range, int age, int delay, int duration, boolean soft) {
            this.center = center; this.inner = inner; this.range = range; this.age = age;
            this.delay = delay; this.duration = duration; this.soft = soft;
        }

        @Override
        public Type<?> type() { return TYPE; }

        @Override
        public boolean changesBlocks() { return false; }

        @Override
        public boolean tick(ServerLevel level, BlastJobs.Budget budget) {
            if (++age > delay + duration) return true;
            if (age < delay || budget.ash <= 0) return false;
            float ramp = Math.min(1f, (age - delay) / (soft ? 40f : 200f));
            int n = Math.max(1, Math.round(budget.ash * ramp));
            budget.ash -= n;
            Vec3 src = FallLine.source(center, range, level);
            for (int k = 0; k < n; k++) drop(level, this, src);
            return false;
        }
    }

    public static void start(ServerLevel level, Vec3 center, int craterRadius) {
        start(level, center, craterRadius, false);
    }

    public static void start(ServerLevel level, Vec3 center, int craterRadius, boolean steam) {
        if (!NuclearConfig.ASH_LAYER.get()) return;
        int inner = (int) Math.round(craterRadius * NuclearExplosion.RIM_WIDTH) + 2;
        if (steam)
            BlastJobs.add(level, new Job(center, inner, Math.max(inner + 60, craterRadius * 8), 0, STEAM_DELAY, STEAM_DURATION, true));
        else
            BlastJobs.add(level, new Job(center, inner, Math.max(inner + 40, (int) Math.round(craterRadius * 3.4)), 0));
    }

    private static void drop(ServerLevel lv, Job job, Vec3 src) {
        RandomSource r = lv.random;
        double a = r.nextDouble() * Math.PI * 2;
        double f;
        int maxLayers;
        if (job.soft) {
            double front = Math.min(1.0, (job.age - job.delay) / (job.duration * 0.6));
            f = (1 - Math.sqrt(1 - r.nextDouble())) * front;
            maxLayers = f < 0.12 ? 2 : 1;
        } else {
            f = Math.pow(r.nextDouble(), 1.3);
            maxLayers = f < 0.3 ? 3 : (f < 0.65 ? 2 : 1);
        }
        double d = job.inner + f * (job.range - job.inner);
        int x = Mth.floor(job.center.x + Math.cos(a) * d), z = Mth.floor(job.center.z + Math.sin(a) * d);
        if (!lv.isLoaded(new BlockPos(x, lv.getMinBuildHeight(), z))) return;
        BlockPos p = new BlockPos(x, lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        if (!FallLine.open(lv, src, p, job.inner)) return;
        Block ash = CatalogRegistry.ASH.get();
        BlockState here = lv.getBlockState(p);
        if (here.is(ash)) {
            int layers = here.getValue(AshLayerBlock.LAYERS);
            if (layers < maxLayers) lv.setBlock(p, here.setValue(AshLayerBlock.LAYERS, layers + 1), Block.UPDATE_CLIENTS);
            return;
        }
        if (!here.canBeReplaced() || !lv.getFluidState(p).isEmpty() || !here.getFluidState().isEmpty()) return;
        BlockState state = ash.defaultBlockState();
        if (!state.canSurvive(lv, p)) return;
        lv.setBlock(p, state, Block.UPDATE_CLIENTS);
    }
}
