package com.sqc.nuclearsq.camera;

import java.util.List;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.sqc.nuclearsq.data.DataDevice;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CameraBlock extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock, DataDevice {
    public static final MapCodec<CameraBlock> CODEC = simpleCodec(CameraBlock::new);
    private static final VoxelShape FLOOR = Block.box(4, 0, 4, 12, 8, 12);
    private static final VoxelShape CEILING = Block.box(4, 8, 4, 12, 16, 12);
    private static final VoxelShape NORTH = Block.box(4.5, 3, 4, 11.5, 12, 16);
    private static final VoxelShape SOUTH = Block.box(4.5, 3, 0, 11.5, 12, 12);
    private static final VoxelShape WEST = Block.box(4, 3, 4.5, 16, 12, 11.5);
    private static final VoxelShape EAST = Block.box(0, 3, 4.5, 12, 12, 11.5);

    public CameraBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR;
            case CEILING -> CEILING;
            default -> switch (state.getValue(FACING)) {
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                case EAST -> EAST;
                default -> NORTH;
            };
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        Direction to = switch (state.getValue(FACE)) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            default -> state.getValue(FACING).getOpposite();
        };
        return level.getBlockState(pos.relative(to)).getBlock() instanceof com.sqc.nuclearsq.data.DataCableBlock || super.canSurvive(state, level, pos);
    }

    public static float baseYaw(BlockState state) {
        return state.getValue(FACING).toYRot();
    }

    public static float basePitch(BlockState state) {
        return switch (state.getValue(FACE)) {
            case CEILING -> -35f;
            case FLOOR -> 0f;
            default -> -15f;
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CameraBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof CameraBlockEntity)
            CameraOpenPayload.send(sp, pos, CameraOpenPayload.CAMERA, List.of(), -1);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
