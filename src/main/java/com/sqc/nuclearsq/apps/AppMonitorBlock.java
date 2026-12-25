package com.sqc.nuclearsq.apps;

import java.util.EnumMap;
import java.util.Map;

import com.sqc.nuclearsq.data.ScreenBlock;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class AppMonitorBlock extends Block implements EntityBlock, ScreenBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final float DEPTH = 3 / 16f;
    public static final int MAX_W = 4, MAX_H = 4;

    public final boolean panel;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    protected AppMonitorBlock(Properties props, boolean panel) {
        super(props);
        this.panel = panel;
        float d = panel ? DEPTH : 1;
        shapes.put(Direction.SOUTH, Shapes.box(0, 0, 0, 1, 1, d));
        shapes.put(Direction.NORTH, Shapes.box(0, 0, 1 - d, 1, 1, 1));
        shapes.put(Direction.EAST, Shapes.box(0, 0, 0, d, 1, 1));
        shapes.put(Direction.WEST, Shapes.box(1 - d, 0, 0, 1, 1, 1));
        registerDefaultState(ScreenGrid.defaults(stateDefinition.any().setValue(FACING, Direction.NORTH)));
    }

    public static float depth(BlockState state) {
        return state.getBlock() instanceof AppMonitorBlock b && !b.panel ? 1f : DEPTH;
    }

    public static BlockPos origin(BlockGetter level, BlockPos pos) {
        return ScreenGrid.find(level, pos).origin();
    }

    @Override
    public int screenW() {
        return MAX_W;
    }

    @Override
    public int screenH() {
        return MAX_H;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ScreenGrid.SINGLE, ScreenGrid.RES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
