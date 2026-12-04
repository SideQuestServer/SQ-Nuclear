package com.sqc.nuclearsq.crane;

import com.mojang.serialization.MapCodec;
import com.sqc.nuclearsq.data.DataDevice;
import com.sqc.nuclearsq.data.DataNet;
import com.sqc.nuclearsq.data.DataSource;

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

public class CranePanelBlock extends HorizontalDirectionalBlock implements DataDevice {
    public static final MapCodec<CranePanelBlock> CODEC = simpleCodec(CranePanelBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 9, 14), Block.box(0, 9, 0, 16, 13, 16));

    public CranePanelBlock(Properties props) {
        super(props);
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

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            for (DataSource s : DataNet.scan(level, pos)) {
                if (s instanceof CraneDataSource c && c.crane() != null && c.crane().id() != null) {
                    CraneControlPayload.openFor(sp, c.crane().id(), pos, true);
                    return InteractionResult.SUCCESS;
                }
            }
            sp.displayClientMessage(Component.translatable("message.nuclearsq.crane.no_net"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
