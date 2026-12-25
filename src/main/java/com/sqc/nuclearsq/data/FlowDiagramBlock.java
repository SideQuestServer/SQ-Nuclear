package com.sqc.nuclearsq.data;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class FlowDiagramBlock extends ScreenPanelBlock {
    public static final int MAX_W = 8, MAX_H = 5;

    public FlowDiagramBlock(Properties props, boolean panel) {
        super(props, panel, MAX_W, MAX_H);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (level.getBlockEntity(layout(level, pos).origin()) instanceof FlowDiagramBlockEntity be) {
            be.refresh();
            sp.displayClientMessage(be.nodes().isEmpty() ? Component.translatable("data.nuclearsq.flow_diagram.none")
                    : Component.translatable("data.nuclearsq.flow_diagram.summary", be.nodes().size(), be.edges().size()), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FlowDiagramBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.FLOW_DIAGRAM_BE.get()) return null;
        return (lvl, pos, st, be) -> ((FlowDiagramBlockEntity) be).serverTick();
    }
}
