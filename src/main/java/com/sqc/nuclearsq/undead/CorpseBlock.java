package com.sqc.nuclearsq.undead;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CorpseBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty SITTING = BooleanProperty.create("sitting");
    private static final int SITTERS = 1 << 2 | 1 << 7 | 1 << 11 | 1 << 13 | 1 << 15 | 1 << 17 | 1 << 19 | 1 << 23 | 1 << 26 | 1 << 28 | 1 << 30;
    private static final VoxelShape LYING_SHAPE = Block.box(1, 0, 1, 15, 6, 15), SITTING_SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    public final int first, count;

    public CorpseBlock(Properties props, int first, int count) {
        super(props);
        this.first = first;
        this.count = count;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SITTING, false));
    }

    public static boolean sits(int type) {
        return (SITTERS >> type & 1) != 0;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new CorpseBlock(p, first, count));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SITTING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(SITTING) ? SITTING_SHAPE : LYING_SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CorpseBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        return s.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? s : null;
    }

    int pick(RandomSource random, boolean sitting) {
        int type = first + random.nextInt(count);
        for (int i = 0; i < 64 && sits(type) != sitting; i++) type = first + random.nextInt(count);
        return type;
    }

    static boolean leans(LevelReader level, BlockPos pos, Direction facing) {
        BlockPos b = pos.relative(facing.getOpposite());
        return level.getBlockState(b).isCollisionShapeFullBlock(level, b);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof CorpseBlockEntity be)) return;
        boolean wall = leans(level, pos, state.getValue(FACING));
        be.setType(wall ? pick(level.random, level.random.nextBoolean()) : pick(level.random, false));
        level.setBlock(pos, state.setValue(SITTING, sits(be.type())), 3);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof CorpseBlockEntity be) {
            int n = be.loot(sl, player);
            if (n > 0) level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.8f, 0.8f);
            else player.displayClientMessage(Component.translatable(n < 0 ? "message.nuclearsq.corpse_searched" : "message.nuclearsq.corpse_empty"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && !player.isCreative() && level.getBlockEntity(pos) instanceof CorpseBlockEntity be) be.loot(sl, player);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
