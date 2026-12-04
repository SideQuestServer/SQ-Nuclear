package com.sqc.nuclearsq.portal;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PortalBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<PortalBlock> CODEC = simpleCodec(PortalBlock::new);
    public static final int[][] CELLS = {{1, 0}, {0, 0}, {2, 0}, {0, 1}, {0, 2}, {0, 3}, {2, 1}, {2, 2}, {2, 3}, {0, 4}, {1, 4}, {2, 4}};
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, CELLS.length - 1);
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][CELLS.length];
    private static boolean removing, noDrop;

    static {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            for (int i = 0; i < CELLS.length; i++) {
                int cx = CELLS[i][0], cy = CELLS[i][1];
                double[] b = cy == 0 ? new double[] {0, 0, 0, 1, 1, 1}
                        : cy == 4 ? new double[] {0, 0, 0.095, 1, 0.64, 0.79}
                        : cx == 0 ? new double[] {0, 0, 0.095, 0.5, 1, 0.79} : new double[] {0.5, 0, 0.095, 1, 1, 0.79};
                SHAPES[f.get2DDataValue()][i] = rotated(f, b);
            }
        }
    }

    public PortalBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, 0));
    }

    private static VoxelShape rotated(Direction f, double[] b) {
        Direction r = f.getCounterClockWise();
        double ax = 0.5 + r.getStepX() * (b[0] - 0.5) + f.getStepX() * (b[2] - 0.5), az = 0.5 + r.getStepZ() * (b[0] - 0.5) + f.getStepZ() * (b[2] - 0.5);
        double bx = 0.5 + r.getStepX() * (b[3] - 0.5) + f.getStepX() * (b[5] - 0.5), bz = 0.5 + r.getStepZ() * (b[3] - 0.5) + f.getStepZ() * (b[5] - 0.5);
        return Shapes.box(Math.min(ax, bx), b[1], Math.min(az, bz), Math.max(ax, bx), b[4], Math.max(az, bz));
    }

    public static BlockPos cellPos(BlockPos master, Direction facing, int part) {
        return master.relative(facing.getCounterClockWise(), CELLS[part][0] - 1).above(CELLS[part][1]);
    }

    public static BlockPos masterPos(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getCounterClockWise(), 1 - CELLS[part][0]).below(CELLS[part][1]);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos master = ctx.getClickedPos();
        for (int i = 1; i < CELLS.length; i++) {
            BlockPos p = cellPos(master, facing, i);
            if (!ctx.getLevel().isInWorldBounds(p) || !ctx.getLevel().getBlockState(p).canBeReplaced(ctx)) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != 0) return;
        Direction facing = state.getValue(FACING);
        for (int i = 1; i < CELLS.length; i++) level.setBlock(cellPos(pos, facing, i), state.setValue(PART, i), 3);
        if (level.getBlockEntity(pos) instanceof PortalBlockEntity be) {
            be.placed();
            if (placer instanceof Player p) p.displayClientMessage(be.statusLine(), true);
        }
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.getAbilities().instabuild) noDrop = true;
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && !removing && !newState.is(this)) {
            removing = true;
            try {
                BlockPos master = masterPos(pos, state);
                Direction facing = state.getValue(FACING);
                if (level.getBlockEntity(master) instanceof PortalBlockEntity be) be.broken();
                for (int i = 1; i < CELLS.length; i++) {
                    BlockPos p = cellPos(master, facing, i);
                    if (!p.equals(pos) && level.getBlockState(p).is(this)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
                if (state.getValue(PART) != 0 && level.getBlockState(master).is(this)) level.destroyBlock(master, !noDrop);
            } finally {
                removing = false;
                noDrop = false;
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue()][state.getValue(PART)];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(PART) > 2;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(masterPos(pos, state)) instanceof PortalBlockEntity be) {
            if (be.base() && player instanceof ServerPlayer sp) PortalOpenPayload.openFor(sp, be.getBlockPos(), pos);
            else {
                Component line = be.statusLine();
                player.displayClientMessage(line, true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean base(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(masterPos(pos, state)) instanceof PortalBlockEntity be && be.base();
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return base(level, pos, state) ? 0.0f : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return base(level, pos, state) ? 3_600_000.0f : super.getExplosionResistance(state, level, pos, explosion);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return state.getValue(PART) == 0;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PortalBlockEntity be ? be.comparator() : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new PortalBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != PortalRegistry.PORTAL_BE.get()) return null;
        return (lv, pos, st, be) -> ((PortalBlockEntity) be).serverTick();
    }
}
