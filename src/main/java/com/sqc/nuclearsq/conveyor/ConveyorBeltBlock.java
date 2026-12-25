package com.sqc.nuclearsq.conveyor;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.transport.WrenchItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ConveyorBeltBlock extends ConveyorBlock {
    public enum Shape implements StringRepresentable {
        STRAIGHT, LEFT, RIGHT, UP, DOWN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public boolean slope() {
            return this == UP || this == DOWN;
        }
    }

    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);
    private static final double PUSH = 0.083;
    private static final VoxelShape FLAT = box(0, 0, 0, 16, 4, 16), WALK = box(0, 0, 0, 16, 3, 16);
    private static final VoxelShape[] RAMPS = new VoxelShape[4];

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            for (int i = 0; i < 4; i++) {
                Vec3 a = Conveyor.flat(d, i * 4, -8, 0), b = Conveyor.flat(d, 16, 8, 0);
                s = Shapes.or(s, box(Math.min(a.x, b.x), i * 4, Math.min(a.z, b.z), Math.max(a.x, b.x), i * 4 + 5, Math.max(a.z, b.z)));
            }
            RAMPS[d.get2DDataValue()] = s;
        }
    }

    public ConveyorBeltBlock(Properties props, int speed) {
        super(props, speed);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHAPE, Shape.STRAIGHT).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE, POWERED);
    }

    public static Direction entry(BlockState state) {
        Direction f = state.getValue(FACING);
        return switch (state.getValue(SHAPE)) {
            case LEFT -> f.getCounterClockWise();
            case RIGHT -> f.getClockWise();
            default -> f;
        };
    }

    private static boolean free(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    static boolean comesIn(LevelReader level, BlockPos pos, Direction dir) {
        BlockPos from = pos.relative(dir.getOpposite());
        if (Conveyor.feeds(level, from, dir)) return true;
        return belt(level, from.below(), dir) && !Conveyor.accepts(level, pos.below(), dir) && free(level, from);
    }

    private static boolean belt(LevelReader level, BlockPos pos, Direction dir) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof ConveyorBeltBlock && s.getValue(FACING) == dir;
    }

    static Shape shape(LevelReader level, BlockPos pos, Direction f) {
        BlockPos front = pos.relative(f), up = pos.above();
        BlockState high = level.getBlockState(front.above());
        boolean free = free(level, up);
        if (free && !Conveyor.accepts(level, front, f) && !Conveyor.extractor(level.getBlockState(front), f.getOpposite())
                && high.getBlock() instanceof ConveyorBeltBlock && high.getValue(FACING) != f.getOpposite()) return Shape.UP;
        if (comesIn(level, pos, f)) return Shape.STRAIGHT;
        if (free && belt(level, pos.relative(f.getOpposite()).above(), f)) return Shape.DOWN;
        boolean left = comesIn(level, pos, f.getCounterClockWise()), right = comesIn(level, pos, f.getClockWise());
        return left == right ? Shape.STRAIGHT : left ? Shape.LEFT : Shape.RIGHT;
    }

    static boolean joins(LevelReader level, BlockPos pos, BlockState s) {
        if (!s.hasProperty(SHAPE) || s.getValue(SHAPE) != Shape.STRAIGHT) return false;
        Direction f = s.getValue(FACING);
        return comesIn(level, pos, f.getClockWise()) || comesIn(level, pos, f.getCounterClockWise());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState below = level.getBlockState(pos.below());
        if (below.getBlock() instanceof ConveyorBeltBlock && below.getValue(SHAPE).slope()) return null;
        Direction f = ctx.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, f).setValue(SHAPE, shape(level, pos, f)).setValue(POWERED, level.hasNeighborSignal(pos));
    }

    private void refresh(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof ConveyorBeltBlock)) return;
        BlockState n = s.setValue(SHAPE, shape(level, pos, s.getValue(FACING))).setValue(POWERED, level.hasNeighborSignal(pos));
        if (n != s) level.setBlock(pos, n, UPDATE_CLIENTS);
    }

    private void refreshAround(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (Direction d : Direction.Plane.HORIZONTAL) for (int dy = -1; dy < 2; dy++) refresh(level, pos.relative(d).above(dy));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this) || old.getValue(FACING) != state.getValue(FACING)) {
            level.scheduleTick(pos, this, 1);
            refreshAround(level, pos);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!now.is(this)) refreshAround(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos at, boolean moving) {
        if (!level.isClientSide) refresh(level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof WrenchItem) || player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && WrenchItem.mayUse(level, pos, player)) level.setBlock(pos, rotate(state, Rotation.CLOCKWISE_90), UPDATE_ALL);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ramp(state, FLAT);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ramp(state, WALK);
    }

    private static VoxelShape ramp(BlockState state, VoxelShape flat) {
        Direction f = state.getValue(FACING);
        return switch (state.getValue(SHAPE)) {
            case UP -> RAMPS[f.get2DDataValue()];
            case DOWN -> RAMPS[f.getOpposite().get2DDataValue()];
            default -> flat;
        };
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity e) {
        if (state.getValue(POWERED) || e.isPassenger() || !e.onGround() || !BlockPos.containing(e.getX(), pos.getY() + 0.5, e.getZ()).equals(pos)
                || e instanceof Player p && p.getAbilities().flying) return;
        Direction in = entry(state), f = state.getValue(FACING);
        double x = e.getX() - pos.getX() - 0.5, z = e.getZ() - pos.getZ() - 0.5;
        if (e instanceof ItemEntity item) {
            e.setDeltaMovement(0, e.getDeltaMovement().y, 0);
            if (level.isClientSide || !(level.getBlockEntity(pos) instanceof ConveyorBlockEntity be)) return;
            item.setExtendedLifetime();
            ItemStack st = item.getItem();
            int p = Mth.clamp((int) ((x * f.getStepX() + z * f.getStepZ() + 0.5) * length(state)), 1, length(state) - 1);
            if (be.fits(f, p)) {
                be.put(st.copyWithCount(ConveyorBlockEntity.BATCH), f, p);
                ItemStack rest = st.copy();
                rest.shrink(ConveyorBlockEntity.BATCH);
                if (rest.isEmpty()) item.discard();
                else item.setItem(rest);
            }
            return;
        }
        Direction d = x * in.getStepX() + z * in.getStepZ() < 0 ? in : f;
        e.setDeltaMovement(e.getDeltaMovement().add(d.getStepX() * PUSH * speed(), 0, d.getStepZ() * PUSH * speed()));
    }

    @Override
    public int length(BlockState state) {
        return 10;
    }

    @Override
    public boolean accepts(BlockState state, Direction move, boolean fromAbove) {
        Direction f = state.getValue(FACING);
        Shape s = state.getValue(SHAPE);
        return s == Shape.DOWN ? fromAbove && move == f : !fromAbove && (s == Shape.UP ? move == f : move.getAxis().isHorizontal() && move != f.getOpposite());
    }

    @Override
    public boolean feeds(BlockState state, Direction dir) {
        return state.getValue(FACING) == dir;
    }

    @Override
    public Direction out(BlockState state) {
        return state.getValue(FACING);
    }

    @Override
    public Vec3 path(BlockState state, Direction move, double s, double side, double h) {
        Direction f = state.getValue(FACING);
        Shape shape = state.getValue(SHAPE);
        double rise = Mth.clamp(s, 0, 16);
        if (move == f.getOpposite()) move = f;
        if (move == f || s < 0) return Conveyor.flat(move, s, side, h + (shape == Shape.UP ? rise : shape == Shape.DOWN ? 16 - rise : 0));
        if (s > 16) return Conveyor.flat(f, s, side, h);
        double a = s / 32 * Math.PI, r = move.getClockWise() == f ? 8 - side : 8 + side, in = r * Math.sin(a) - 8, across = 8 - r * Math.cos(a);
        return new Vec3(8 + move.getStepX() * in + f.getStepX() * across, h, 8 + move.getStepZ() * in + f.getStepZ() * across);
    }
}
