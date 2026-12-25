package com.sqc.nuclearsq.storage;

import com.sqc.nuclearsq.data.ScreenPanelBlock;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class StorageMonitorBlock extends ScreenPanelBlock {
    public static final int MAX_W = 4, MAX_H = 4;

    public StorageMonitorBlock(Properties props) {
        this(props, true);
    }

    public StorageMonitorBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) StorageMonitorMenu.open(sp, layout(level, pos).origin());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageMonitorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != StorageRegistry.MONITOR_BE.get()) return null;
        return (lvl, pos, st, be) -> ((StorageMonitorBlockEntity) be).serverTick();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(layout(level, pos).origin()) instanceof StorageMonitorBlockEntity be ? be.comparator() : 0;
    }
}
