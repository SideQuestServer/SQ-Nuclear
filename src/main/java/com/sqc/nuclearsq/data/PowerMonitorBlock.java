package com.sqc.nuclearsq.data;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class PowerMonitorBlock extends ScreenPanelBlock {
    public static final int MAX_W = 4, MAX_H = 4;

    public PowerMonitorBlock(Properties props) {
        this(props, true);
    }

    public PowerMonitorBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
    }

    @Nullable
    public static PowerMonitorBlockEntity head(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(layout(level, pos).origin()) instanceof PowerMonitorBlockEntity be ? be : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) {
                if (head(level, pos) instanceof PowerMonitorBlockEntity be) {
                    boolean slow = be.toggleRange();
                    sp.displayClientMessage(Component.translatable(slow ? "power.nuclearsq.range.slow" : "power.nuclearsq.range.fast"), true);
                }
            } else {
                PowerMonitorMenu.open(sp, layout(level, pos).origin());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerMonitorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.POWER_BE.get()) return null;
        return (lvl, pos, st, be) -> ((PowerMonitorBlockEntity) be).serverTick();
    }
}
