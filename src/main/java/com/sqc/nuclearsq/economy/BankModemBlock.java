package com.sqc.nuclearsq.economy;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BankModemBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.NORTH, Shapes.or(box(0.5, 0, 2.5, 15.5, 10.5, 15.5), box(2.5, 10.5, 11.5, 4.5, 16, 13.5), box(11.5, 10.5, 11.5, 13.5, 16, 13.5)));
        SHAPES.put(Direction.SOUTH, Shapes.or(box(0.5, 0, 0.5, 15.5, 10.5, 13.5), box(2.5, 10.5, 2.5, 4.5, 16, 4.5), box(11.5, 10.5, 2.5, 13.5, 16, 4.5)));
        SHAPES.put(Direction.EAST, Shapes.or(box(0.5, 0, 0.5, 13.5, 10.5, 15.5), box(2.5, 10.5, 2.5, 4.5, 16, 4.5), box(2.5, 10.5, 11.5, 4.5, 16, 13.5)));
        SHAPES.put(Direction.WEST, Shapes.or(box(2.5, 0, 0.5, 15.5, 10.5, 15.5), box(11.5, 10.5, 2.5, 13.5, 16, 4.5), box(11.5, 10.5, 11.5, 13.5, 16, 13.5)));
    }

    public BankModemBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BankModemBlockEntity(pos, state);
    }
}
