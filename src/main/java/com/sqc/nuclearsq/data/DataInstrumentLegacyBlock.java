package com.sqc.nuclearsq.data;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class DataInstrumentLegacyBlock extends DataPanelBlock implements EntityBlock {
    public final int mode;

    public DataInstrumentLegacyBlock(Properties props, int mode) {
        super(props, true, 0, 0, 0, 16, 16, 3);
        this.mode = mode;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DataInstrumentBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.INSTRUMENT_BE.get()) return null;
        return (lvl, pos, st, be) -> LegacyInstrument.add((ServerLevel) lvl, pos);
    }
}
