package com.sqc.nuclearsq.quarry;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class QuarryFrameBlock extends PipeBlock {
    public static final MapCodec<QuarryFrameBlock> CODEC = simpleCodec(QuarryFrameBlock::new);
    public static final DirectionProperty INNER = DirectionProperty.create("inner", Direction.Plane.HORIZONTAL);
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    private static final Direction[] FLAT = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final VoxelShape[] RAILS = {box(0, 0, 0, 16, 16, 2), box(14, 0, 0, 16, 16, 16), box(0, 0, 14, 16, 16, 16), box(0, 0, 0, 2, 16, 16)};
    private static final VoxelShape[] GUIDES = {box(4, 0, 0, 12, 9, 8), box(8, 0, 4, 16, 9, 12), box(4, 0, 8, 12, 9, 16), box(0, 0, 4, 8, 9, 12)};
    private static final VoxelShape DECK = box(0, 0, 0, 16, 2, 16), POST = box(6.5, 0, 6.5, 9.5, 16, 9.5);
    private static final VoxelShape TOWER = Shapes.or(box(0, 0, 0, 2.25, 16, 2.25), box(13.75, 0, 0, 16, 16, 2.25), box(0, 0, 13.75, 2.25, 16, 16), box(13.75, 0, 13.75, 16, 16, 16));
    private static final VoxelShape[] SHAPES = new VoxelShape[512];

    public QuarryFrameBlock(Properties props) {
        super(0.1875f, props);
        BlockState s = stateDefinition.any();
        for (Direction d : Direction.values()) s = s.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        registerDefaultState(s.setValue(INNER, Direction.NORTH).setValue(TOP, false));
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, INNER, TOP);
    }

    public BlockState connected(BlockGetter level, BlockPos pos) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) s = s.setValue(PROPERTY_BY_DIRECTION.get(d), level.getBlockState(pos.relative(d)).getBlock() instanceof QuarryFrameBlock);
        return s;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int key = state.getValue(INNER).get2DDataValue() << 6 | (state.getValue(TOP) ? 256 : 0);
        for (Direction d : Direction.values()) if (state.getValue(PROPERTY_BY_DIRECTION.get(d))) key |= 1 << d.ordinal();
        VoxelShape s = SHAPES[key];
        if (s == null) SHAPES[key] = s = shape(state);
        return s;
    }

    private static VoxelShape shape(BlockState state) {
        boolean flat = false;
        for (Direction d : FLAT) flat |= state.getValue(PROPERTY_BY_DIRECTION.get(d));
        VoxelShape s = Shapes.empty();
        if (state.getValue(TOP)) {
            for (int i = 0; i < 4; i++) if (state.getValue(PROPERTY_BY_DIRECTION.get(FLAT[i]))) s = Shapes.or(s, GUIDES[i]);
        } else if (flat) {
            s = DECK;
            Direction in = state.getValue(INNER);
            if (!state.getValue(PROPERTY_BY_DIRECTION.get(in)) && !state.getValue(PROPERTY_BY_DIRECTION.get(in.getOpposite()))) {
                for (int i = 0; i < 4; i++) if (FLAT[i] == in) s = Shapes.or(s, RAILS[i]);
            }
        }
        if (state.getValue(UP) || state.getValue(DOWN)) s = Shapes.or(s, TOWER);
        return s.isEmpty() ? POST : s;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!QuarryAreas.get(level).holds(level, pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(dir), other.getBlock() instanceof QuarryFrameBlock);
    }
}
