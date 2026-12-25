package com.sqc.nuclearsq.crane;

import com.sqc.nuclearsq.data.ScreenPanelBlock;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class CraneMonitorBlock extends ScreenPanelBlock {
    public static final int MAX_W = 4, MAX_H = 4;

    public CraneMonitorBlock(Properties props) {
        this(props, true);
    }

    public CraneMonitorBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
    }

    @Override
    public boolean resolution() {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(layout(level, pos).origin()) instanceof CraneMonitorBlockEntity be) || be.crane() == null) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.crane.monitor_no_net"), true);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraneMonitorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != CraneRegistry.MONITOR_BE.get()) return null;
        return (lvl, pos, st, be) -> ((CraneMonitorBlockEntity) be).serverTick();
    }
}
