package com.sqc.nuclearsq.explosion;

import com.sqc.nuclearsq.radiation.FalloutBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class FallLine {
    private FallLine() {}

    public static Vec3 source(Vec3 center, int range, ServerLevel lv) {
        double lift = Mth.clamp(range * 0.15, 12, 96);
        return new Vec3(center.x, Math.min(lv.getMaxBuildHeight() - 1, center.y + lift), center.z);
    }

    public static boolean open(ServerLevel lv, Vec3 from, BlockPos target, int skip) {
        Vec3 to = Vec3.atCenterOf(target);
        BlockPos below = target.below();
        double skip2 = (double) skip * skip;
        Boolean hit = BlockGetter.traverseBlocks(from, to, lv, (l, p) -> {
            if (p.equals(target) || p.equals(below)) return null;
            double dx = p.getX() + 0.5 - from.x, dz = p.getZ() + 0.5 - from.z;
            if (dx * dx + dz * dz < skip2) return null;
            if (!l.hasChunk(p.getX() >> 4, p.getZ() >> 4)) return Boolean.TRUE;
            BlockState st = l.getBlockState(p);
            if (st.isAir() || st.is(BlockTags.LEAVES) || st.getBlock() instanceof FalloutBlock || st.getBlock() instanceof AshLayerBlock) return null;
            return st.getCollisionShape(l, p).isEmpty() ? null : Boolean.TRUE;
        }, l -> Boolean.FALSE);
        return !hit;
    }
}
