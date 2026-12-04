package com.sqc.nuclearsq.crane;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CraneDataPortBlockEntity extends BlockEntity {
    public CraneDataPortBlockEntity(BlockPos pos, BlockState state) {
        super(CraneRegistry.DATA_PORT_BE.get(), pos, state);
    }

    @Nullable
    public CraneEndBlockEntity crane() {
        if (level == null || !(getBlockState().getBlock() instanceof CraneRailBlock)) return null;
        return CraneRailBlock.findCrane(level, worldPosition, getBlockState().getValue(CraneRailBlock.AXIS));
    }
}
