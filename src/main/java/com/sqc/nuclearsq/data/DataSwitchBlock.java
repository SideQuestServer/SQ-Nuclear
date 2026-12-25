package com.sqc.nuclearsq.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class DataSwitchBlock extends DataControlBlock {
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;

    private final VoxelShape floorX, floorZ, ceilingX, ceilingZ;

    public DataSwitchBlock(Properties props, int kind) {
        super(props, kind);
        int side = kind == LEVER ? 4 : 3, end = kind == LEVER ? 2 : 3, depth = kind == LEVER ? 6 : 5;
        floorZ = Block.box(side, 0, end, 16 - side, depth, 16 - end);
        floorX = Block.box(end, 0, side, 16 - end, depth, 16 - side);
        ceilingZ = Block.box(side, 16 - depth, end, 16 - side, 16, 16 - end);
        ceilingX = Block.box(end, 16 - depth, side, 16 - end, 16, 16 - side);
        registerDefaultState(defaultBlockState().setValue(FACE, AttachFace.WALL).setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, ON, STYLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction side = ctx.getClickedFace();
        if (side.getAxis().isHorizontal()) return super.getStateForPlacement(ctx);
        return defaultBlockState().setValue(FACE, side == Direction.UP ? AttachFace.FLOOR : AttachFace.CEILING)
                .setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        boolean x = state.getValue(FACING).getAxis() == Direction.Axis.X;
        return switch (state.getValue(FACE)) {
            case FLOOR -> x ? floorX : floorZ;
            case CEILING -> x ? ceilingX : ceilingZ;
            default -> super.getShape(state, level, pos, ctx);
        };
    }

    @Override
    protected Direction front(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
            default -> super.front(state);
        };
    }
}
