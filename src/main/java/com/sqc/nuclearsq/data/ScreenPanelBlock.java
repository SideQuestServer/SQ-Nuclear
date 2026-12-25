package com.sqc.nuclearsq.data;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public abstract class ScreenPanelBlock extends DataPanelBlock implements EntityBlock, ScreenBlock {
    public final boolean panel;
    private final int maxW, maxH;

    protected ScreenPanelBlock(Properties props, boolean panel, int maxW, int maxH) {
        super(props, panel, 0, 0, 0, 16, 16, panel ? 3 : 16);
        this.panel = panel;
        this.maxW = maxW;
        this.maxH = maxH;
        registerDefaultState(ScreenGrid.defaults(defaultBlockState()));
    }

    public static ScreenGrid.Layout layout(BlockGetter level, BlockPos pos) {
        return ScreenGrid.find(level, pos);
    }

    @Override
    public int screenW() {
        return maxW;
    }

    @Override
    public int screenH() {
        return maxH;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ScreenGrid.SINGLE, ScreenGrid.RES);
    }
}
