package com.sqc.nuclearsq.data;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class AlarmBoardBlock extends ScreenPanelBlock {
    public static final BooleanProperty RING = BooleanProperty.create("ring");
    public static final int MAX_W = 8, MAX_H = 5;

    public AlarmBoardBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
        registerDefaultState(defaultBlockState().setValue(RING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (!(level.getBlockEntity(layout(level, pos).origin()) instanceof AlarmBoardBlockEntity master)) return InteractionResult.SUCCESS;
        int n = master.acknowledge();
        sp.displayClientMessage(n > 0 ? Component.translatable("data.nuclearsq.alarm.acked", n)
                : Component.translatable("data.nuclearsq.alarm.nothing"), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(RING) ? 15 : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AlarmBoardBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.ALARM_BE.get()) return null;
        return (lvl, pos, st, be) -> ((AlarmBoardBlockEntity) be).serverTick();
    }
}
