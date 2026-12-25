package com.sqc.nuclearsq.gametest;

import java.util.List;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

final class ShipRig {
    private ShipRig() {}

    static void move(ServerLevel level, List<BlockPos> blocks, BlockPos from, BlockPos to, Rotation rot) {
        SubLevelAssemblyHelper.moveBlocks(level, transform(level, from, to, rot), blocks);
    }

    static BlockPos at(ServerLevel level, BlockPos p, BlockPos from, BlockPos to, Rotation rot) {
        return transform(level, from, to, rot).apply(p);
    }

    private static AssemblyTransform transform(ServerLevel level, BlockPos from, BlockPos to, Rotation rot) {
        return new AssemblyTransform(from, to, (4 - rot.ordinal()) % 4, rot, level);
    }

    static BlockPos assemble(ServerLevel level, BlockPos anchor, List<BlockPos> blocks, BlockPos lo, BlockPos hi) {
        return SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks, new BoundingBox3i(lo, hi)).getPlot().getCenterBlock();
    }

    static void scrap(ServerLevel level, BlockPos at) {
        if (dev.ryanhcode.sable.Sable.HELPER.getContaining(level, at) instanceof ServerSubLevel s) {
            SubLevelContainer.getContainer(level).removeSubLevel(s, SubLevelRemovalReason.REMOVED);
        }
    }
}
