package com.sqc.nuclearsq.conveyor;

import com.sqc.nuclearsq.kit.BlockPlacePayload;
import com.sqc.nuclearsq.transport.WrenchItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class ItemLiftBlock extends ConveyorBlock {
    public static final BooleanProperty DOWNWARD = BooleanProperty.create("downward"), LOW = BooleanProperty.create("low"), HIGH = BooleanProperty.create("high");

    public ItemLiftBlock(Properties props, int speed) {
        super(props, speed);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DOWNWARD, false).setValue(LOW, true).setValue(HIGH, true).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DOWNWARD, LOW, HIGH, POWERED);
    }

    private boolean same(BlockState a, BlockState b) {
        return b.getBlock() == this && a.getValue(FACING) == b.getValue(FACING) && a.getValue(DOWNWARD) == b.getValue(DOWNWARD);
    }

    private BlockState joined(LevelReader level, BlockPos pos, BlockState s) {
        return s.setValue(LOW, !same(s, level.getBlockState(pos.below()))).setValue(HIGH, !same(s, level.getBlockState(pos.above())));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState s = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        for (Direction d : new Direction[] {Direction.UP, Direction.DOWN}) {
            BlockState o = level.getBlockState(pos.relative(d));
            if (o.getBlock() == this && (!(ctx instanceof BlockPlacePayload.Turned) || o.getValue(FACING) == s.getValue(FACING))) s = s.setValue(FACING, o.getValue(FACING)).setValue(DOWNWARD, o.getValue(DOWNWARD));
        }
        return joined(level, pos, s).setValue(POWERED, level.hasNeighborSignal(pos));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos at) {
        return joined(level, pos, state);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos at, boolean moving) {
        boolean p = level.hasNeighborSignal(pos);
        if (!level.isClientSide && p != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, p), UPDATE_CLIENTS);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof WrenchItem)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && WrenchItem.mayUse(level, pos, player)) {
            boolean flip = player.isShiftKeyDown();
            BlockState turned = flip ? state.cycle(DOWNWARD) : rotate(state, Rotation.CLOCKWISE_90);
            BlockPos.MutableBlockPos p = pos.mutable();
            while (same(state, level.getBlockState(p.below()))) p.move(Direction.DOWN);
            int bottom = p.getY();
            for (; same(state, level.getBlockState(p)); p.move(Direction.UP)) {
                level.setBlock(p, level.getBlockState(p).setValue(FACING, turned.getValue(FACING)).setValue(DOWNWARD, turned.getValue(DOWNWARD)), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
                if (flip && level.getBlockEntity(p) instanceof ConveyorBlockEntity be) be.reverse();
            }
            for (int y = bottom; y < p.getY(); y++) {
                BlockPos q = pos.atY(y);
                level.setBlock(q, joined(level, q, level.getBlockState(q)), UPDATE_ALL);
                level.updateNeighborsAt(q, this);
            }
            if (flip) player.displayClientMessage(Component.translatable("message.nuclearsq.item_lift." + (turned.getValue(DOWNWARD) ? "down" : "up")), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean ends(BlockState s) {
        return s.getValue(s.getValue(DOWNWARD) ? LOW : HIGH);
    }

    private static boolean starts(BlockState s) {
        return s.getValue(s.getValue(DOWNWARD) ? HIGH : LOW);
    }

    private static Direction flow(BlockState s) {
        return s.getValue(DOWNWARD) ? s.getValue(FACING).getOpposite() : s.getValue(FACING);
    }

    @Override
    public int length(BlockState s) {
        return s.getValue(LOW) == s.getValue(HIGH) ? 10 : s.getValue(LOW) ? 15 : 5;
    }

    @Override
    public boolean accepts(BlockState s, Direction move, boolean fromAbove) {
        if (fromAbove) return false;
        return starts(s) ? move == flow(s) : move == (s.getValue(DOWNWARD) ? Direction.DOWN : Direction.UP);
    }

    @Override
    public boolean feeds(BlockState s, Direction dir) {
        return ends(s) && dir == flow(s);
    }

    @Override
    public Direction out(BlockState s) {
        return ends(s) ? flow(s) : s.getValue(DOWNWARD) ? Direction.DOWN : Direction.UP;
    }

    @Override
    public Vec3 path(BlockState state, Direction move, double s, double side, double h) {
        boolean down = state.getValue(DOWNWARD), low = state.getValue(LOW), high = state.getValue(HIGH);
        Direction f = state.getValue(FACING);
        double t = down ? length(state) * PIXELS_PER_TICK - s : s;
        if (down) side = -side;
        if (low && high) return Conveyor.flat(f, t, side, h);
        if (low) return Conveyor.flat(f, Math.min(t, 8), side, h + Math.max(t - 8, 0));
        return high && t >= 0 ? Conveyor.flat(f, t + 8, side, h) : Conveyor.flat(f, 8, side, h + t);
    }
}
