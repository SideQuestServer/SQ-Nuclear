package com.sqc.nuclearsq.data;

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

public class TextDisplayBlock extends ScreenPanelBlock {
    public static final int MAX_W = 8, MAX_H = 5;

    public TextDisplayBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        BlockPos o = layout(level, pos).origin();
        if (level.getBlockEntity(o) instanceof TextDisplayBlockEntity be) {
            be.refresh();
            TextDisplayMenu.open(sp, o);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TextDisplayBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.TEXT_DISPLAY_BE.get()) return null;
        return (lvl, pos, st, be) -> ((TextDisplayBlockEntity) be).serverTick();
    }
}
