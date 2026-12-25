package com.sqc.nuclearsq.lift;

import java.util.Map;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LiftTerminalBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<LiftTerminalBlock> CODEC = simpleCodec(p -> new LiftTerminalBlock(p, false));
    private static final Map<Direction, VoxelShape> PANEL = Map.of(
            Direction.NORTH, Block.box(2, 2, 14, 14, 14, 16),
            Direction.SOUTH, Block.box(2, 2, 0, 14, 14, 2),
            Direction.WEST, Block.box(14, 2, 2, 16, 14, 14),
            Direction.EAST, Block.box(0, 2, 2, 2, 14, 14));
    private final boolean panel;

    public LiftTerminalBlock(Properties properties, boolean panel) {
        super(properties);
        this.panel = panel;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction f = panel && ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, f);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return panel ? PANEL.get(state.getValue(FACING)) : Shapes.block();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            LiftDriveBlockEntity be = LiftStructure.driveFor(level, pos);
            if (be == null) be = LiftStructure.nearest(level, pos, 24);
            if (be == null) sp.displayClientMessage(Component.translatable("message.nuclearsq.lift.no_platform"), true);
            else be.openTerminal(sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
