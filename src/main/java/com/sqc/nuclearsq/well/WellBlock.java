package com.sqc.nuclearsq.well;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WellBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<WellBlock> CODEC = simpleCodec(WellBlock::new);
    public static final int PARTS = 12;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);
    private static final int GONE = UPDATE_ALL | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS;
    private static final double[][] BOXES = {
            {0, 0, 0, 32, 10, 32}, {0, 10, 0, 32, 16, 5}, {0, 10, 27, 32, 16, 32}, {0, 10, 5, 5, 16, 27}, {27, 10, 5, 32, 16, 27},
            {2, 16, 14, 6, 43, 18}, {26, 16, 14, 30, 43, 18}, {13, 17, 13, 19, 25, 19}, {5, 26.5, 14, 27, 30.5, 18},
            {0, 33, 1, 32, 37, 31}, {0, 37, 5, 32, 41, 27}, {0, 41, 9, 32, 45, 23}, {0, 45, 13, 32, 48, 19}};
    private static final VoxelShape[][] SHAPES = shapes();

    public WellBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    private static VoxelShape[][] shapes() {
        VoxelShape[][] out = new VoxelShape[4][PARTS];
        for (int p = 0; p < PARTS; p++) {
            for (int r = 0; r < 4; r++) out[r][p] = Shapes.empty();
            for (double[] b : BOXES) {
                double x0 = clip(b[0], p % 2), y0 = clip(b[1], p / 4), z0 = clip(b[2], p / 2 % 2);
                double x1 = clip(b[3], p % 2), y1 = clip(b[4], p / 4), z1 = clip(b[5], p / 2 % 2);
                if (x1 <= x0 || y1 <= y0 || z1 <= z0) continue;
                for (int r = 0; r < 4; r++) {
                    out[r][p] = Shapes.or(out[r][p], Block.box(x0, y0, z0, x1, y1, z1));
                    double a = 16 - z1, c = 16 - z0;
                    z0 = x0;
                    z1 = x1;
                    x0 = a;
                    x1 = c;
                }
            }
        }
        return out;
    }

    private static double clip(double v, int cell) {
        return Math.clamp(v - cell * 16, 0, 16);
    }

    public static BlockPos cell(BlockPos pos, BlockState state, int part) {
        Direction back = state.getValue(FACING).getOpposite(), side = state.getValue(FACING).getClockWise();
        int own = state.getValue(PART);
        return pos.relative(side, part % 2 - own % 2).relative(back, part / 2 % 2 - own / 2 % 2).above(part / 4 - own / 4);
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
        for (int part = 1; part >= 0; part--) {
            BlockState state = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(PART, part);
            if (fits(ctx, state)) return state;
        }
        return null;
    }

    private static boolean fits(BlockPlaceContext ctx, BlockState state) {
        Level level = ctx.getLevel();
        for (int i = 0; i < PARTS; i++) {
            BlockPos p = cell(ctx.getClickedPos(), state, i);
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p) || !level.getBlockState(p).canBeReplaced(ctx)
                    || !level.isUnobstructed(state.setValue(PART, i), p, CollisionContext.empty())) return false;
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int i = 0; i < PARTS; i++) if (i != state.getValue(PART)) level.setBlock(cell(pos, state, i), state.setValue(PART, i), UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        for (int i = 0; i < PARTS; i++) {
            if (i != state.getValue(PART) && cell(pos, state, i).equals(otherPos) && other != state.setValue(PART, i)) return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            if (state.getValue(PART) != 0 && !player.isCreative() && player.hasCorrectToolForDrops(state, level, pos)) {
                Block.dropResources(state.setValue(PART, 0), level, pos, null, player, player.getMainHandItem());
            }
            for (int i = 0; i < PARTS; i++) {
                BlockPos p = cell(pos, state, i);
                if (i == state.getValue(PART) || level.getBlockState(p) != state.setValue(PART, i)) continue;
                level.setBlock(p, Blocks.AIR.defaultBlockState(), GONE);
                for (Direction d : Direction.values()) {
                    if (!level.getBlockState(p.relative(d)).is(this)) level.neighborShapeChanged(d.getOpposite(), Blocks.AIR.defaultBlockState(), p.relative(d), p, UPDATE_ALL, UPDATE_LIMIT);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue() + 2 & 3][state.getValue(PART)];
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.BUCKET)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0f, 1.0f);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
