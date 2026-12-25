package com.sqc.nuclearsq.transport;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BigPipeBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final IntegerProperty QUAD = IntegerProperty.create("quad", 0, 3);
    public static final IntegerProperty BEND = IntegerProperty.create("bend", 0, 12);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static boolean noDrop;
    private static boolean cascading;

    public BigPipeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(QUAD, 0).setValue(BEND, 0).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, QUAD, BEND, WATERLOGGED);
    }

    public static Direction.Axis[] plane(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z};
            case Y -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z};
            case Z -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Y};
        };
    }

    private static BlockPos step(BlockPos p, Direction.Axis a, int n) {
        return n == 0 ? p : p.relative(Direction.fromAxisAndDirection(a, Direction.AxisDirection.POSITIVE), n);
    }

    public static BlockPos cell(BlockPos origin, Direction.Axis axis, int quad) {
        Direction.Axis[] pl = plane(axis);
        return step(step(origin, pl[0], quad & 1), pl[1], quad >> 1);
    }

    public static BlockPos origin(BlockPos pos, Direction.Axis axis, int quad) {
        Direction.Axis[] pl = plane(axis);
        return step(step(pos, pl[0], -(quad & 1)), pl[1], -(quad >> 1));
    }

    private static BlockPos[] siblings(BlockPos pos, BlockState state) {
        Direction.Axis axis = state.getValue(AXIS);
        int quad = state.getValue(QUAD);
        BlockPos o = origin(pos, axis, quad);
        BlockPos[] out = new BlockPos[3];
        int k = 0;
        for (int q = 0; q < 4; q++) if (q != quad) out[k++] = cell(o, axis, q);
        return out;
    }

    private static Direction toward(Direction.Axis axis, boolean positive) {
        return Direction.fromAxisAndDirection(axis, positive ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        int quad = state.getValue(QUAD), q = 0;
        Direction up = rot.rotate(toward(state.getValue(AXIS), true));
        Direction.Axis[] from = plane(state.getValue(AXIS)), to = plane(up.getAxis());
        for (int i = 0; i < 2; i++) {
            Direction d = rot.rotate(toward(from[i], (quad >> i & 1) == 1));
            if (d.getAxisDirection() == Direction.AxisDirection.POSITIVE) q |= d.getAxis() == to[0] ? 1 : 2;
        }
        int bend = state.getValue(BEND);
        if (bend != 0) {
            int t = (bend - 1) % 2;
            bend = rot.rotate(bendDir(state)).get3DDataValue() * 2 + (up.getAxisDirection() == Direction.AxisDirection.POSITIVE ? t : 1 - t) + 1;
        }
        return state.setValue(AXIS, up.getAxis()).setValue(QUAD, q).setValue(BEND, bend);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.block();
    }

    @Nullable
    public static Direction bendDir(BlockState state) {
        int b = state.getValue(BEND);
        return b == 0 ? null : Direction.from3DDataValue((b - 1) / 2);
    }

    public static boolean slice(BlockGetter level, BlockPos origin, Direction.Axis axis) {
        for (int q = 0; q < 4; q++) {
            BlockState s = level.getBlockState(cell(origin, axis, q));
            if (!(s.getBlock() instanceof BigPipeBlock) || s.getValue(AXIS) != axis || s.getValue(QUAD) != q) return false;
        }
        return true;
    }

    private static int side(Direction.Axis axis, int quad, Direction d) {
        Direction.Axis[] pl = plane(axis);
        return d.getAxis() == pl[0] ? quad & 1 : quad >> 1;
    }

    private static boolean covered(BlockGetter level, BlockPos lo, Direction.Axis axis, Direction d) {
        Direction up = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        int want = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        BlockPos first = null;
        for (int t = 0; t < 2; t++) {
            for (int q = 0; q < 4; q++) {
                if (side(axis, q, d) != want) continue;
                BlockPos n = cell(lo.relative(up, t), axis, q).relative(d);
                BlockState s = level.getBlockState(n);
                if (!(s.getBlock() instanceof BigPipeBlock) || s.getValue(AXIS) != d.getAxis() || s.getValue(BEND) != 0) return false;
                BlockPos o = origin(n, d.getAxis(), s.getValue(QUAD));
                if (first == null) first = o;
                else if (!first.equals(o)) return false;
            }
        }
        return true;
    }

    @Nullable
    public static BlockPos cubeLow(BlockGetter level, BlockPos o, Direction.Axis axis) {
        Direction up = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        boolean next = slice(level, o.relative(up), axis), prev = slice(level, o.relative(up, -1), axis);
        if (next && !slice(level, o.relative(up, 2), axis)) return o;
        if (!next && prev) return o.relative(up, -1);
        if (prev && !slice(level, o.relative(up, -2), axis)) return o.relative(up, -1);
        if (!prev && next) return o;
        return null;
    }

    private static void refresh(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof BigPipeBlock)) return;
        Direction.Axis axis = st.getValue(AXIS);
        int quad = st.getValue(QUAD), bend = st.getValue(BEND);
        BlockPos o = origin(pos, axis, quad);
        Direction up = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        BlockPos lo = null;
        Direction dir = null;
        for (int t0 = -1; t0 <= 0 && dir == null; t0++) {
            BlockPos l = o.relative(up, t0);
            if (!slice(level, l, axis) || !slice(level, l.relative(up), axis)) continue;
            if (slice(level, l.relative(up, 2), axis) && slice(level, l.relative(up, -1), axis)) continue;
            for (Direction d : Direction.values()) {
                if (d.getAxis() == axis || !covered(level, l, axis, d)) continue;
                lo = l;
                dir = d;
                break;
            }
        }
        int mine = dir == null ? 0 : dir.get3DDataValue() * 2 + (o.equals(lo) ? 0 : 1) + 1;
        if (mine != bend) {
            if (bend != 0) {
                BlockPos old = o.relative(up, (bend - 1) % 2 == 0 ? 0 : -1);
                for (int t = 0; t < 2; t++) setBend(level, old.relative(up, t), axis, 0);
            }
            if (dir != null) {
                for (int t = 0; t < 2; t++) setBend(level, lo.relative(up, t), axis, dir.get3DDataValue() * 2 + t + 1);
            }
        }
        if (level.getBlockEntity(o) instanceof BigPipeBlockEntity be) be.setPost(foot(level, o, level.getBlockState(o)));
    }

    private static void setBend(Level level, BlockPos origin, Direction.Axis axis, int bend) {
        for (int q = 0; q < 4; q++) {
            BlockPos c = cell(origin, axis, q);
            BlockState s = level.getBlockState(c);
            if (s.getBlock() instanceof BigPipeBlock && s.getValue(AXIS) == axis && s.getValue(QUAD) == q && s.getValue(BEND) != bend) {
                level.setBlock(c, s.setValue(BEND, bend), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static int foot(Level level, BlockPos pos, BlockState st) {
        if (!(st.getBlock() instanceof BigPipeBlock)) return 0;
        Direction.Axis axis = st.getValue(AXIS);
        if (axis == Direction.Axis.Y || st.getValue(QUAD) != 0 || st.getValue(BEND) != 0 || (pos.get(axis) & 3) != 0) return 0;
        BlockPos other = pos.relative(axis == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH);
        for (int n = 1; n <= CableBlock.POST_MAX + 1; n++) {
            BlockPos a = pos.below(n), b = other.below(n);
            BlockState sa = level.getBlockState(a), sb = level.getBlockState(b);
            boolean ea = sa.getCollisionShape(level, a).isEmpty(), eb = sb.getCollisionShape(level, b).isEmpty();
            if (ea && eb) continue;
            if (n == 1) return 0;
            return !ea && sa.isFaceSturdy(level, a, Direction.UP) || !eb && sb.isFaceSturdy(level, b, Direction.UP) ? n - 1 : 0;
        }
        return 0;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(state.getBlock())) refresh(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        refresh(level, pos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : Fluids.EMPTY.defaultFluidState();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BigPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != TransportRegistry.BIG_PIPE_BE.get()) return null;
        return (l, p, s, be) -> ((BigPipeBlockEntity) be).serverTick();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.isCreative()) noDrop = true;
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!moved && !state.is(newState.getBlock()) && !level.isClientSide && !cascading) {
            boolean drop = !noDrop;
            noDrop = false;
            cascading = true;
            try {
                for (BlockPos s : siblings(pos, state)) {
                    BlockState o = level.getBlockState(s);
                    if (o.is(this) && o.getValue(AXIS) == state.getValue(AXIS)) {
                        level.setBlock(s, o.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
                    }
                }
            } finally {
                cascading = false;
            }
            if (drop) Block.popResource(level, pos, new ItemStack(this));
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
