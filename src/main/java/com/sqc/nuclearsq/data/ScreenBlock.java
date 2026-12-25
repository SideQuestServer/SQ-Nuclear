package com.sqc.nuclearsq.data;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

public interface ScreenBlock {
    int screenW();

    int screenH();

    default boolean resolution() {
        return true;
    }

    default List<BlockPos> screenCells(BlockGetter level, BlockPos pos) {
        return ScreenGrid.find(level, pos).cells();
    }
}
