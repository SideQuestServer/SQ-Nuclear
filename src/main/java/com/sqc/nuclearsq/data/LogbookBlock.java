package com.sqc.nuclearsq.data;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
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

public class LogbookBlock extends ScreenPanelBlock {
    public static final int MAX_W = 4, MAX_H = 4;

    public LogbookBlock(Properties props) {
        this(props, true);
    }

    public LogbookBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
    }

    @Nullable
    public static LogbookBlockEntity book(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(layout(level, pos).origin()) instanceof LogbookBlockEntity be ? be : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) {
                if (book(level, pos) instanceof LogbookBlockEntity be) {
                    int size = be.nextTextSize();
                    sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("logbook.nuclearsq.text_size", size + 1,
                            LogbookBlockEntity.TEXT_SIZES), true);
                }
            } else {
                LogbookMenu.open(sp, layout(level, pos).origin());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogbookBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.LOGBOOK_BE.get()) return null;
        return (lvl, pos, st, be) -> ((LogbookBlockEntity) be).serverTick();
    }
}
