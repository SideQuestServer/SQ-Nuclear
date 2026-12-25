package com.sqc.nuclearsq.transport;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PipeFilterBlock extends BaseEntityBlock {
    public static final MapCodec<PipeFilterBlock> CODEC = simpleCodec(PipeFilterBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    private static final VoxelShape X = Shapes.or(box(3, 1.5, 1.5, 13, 14.5, 14.5), box(0, 3.5, 3.5, 16, 12.5, 12.5));
    private static final VoxelShape Y = Shapes.or(box(1.5, 3, 1.5, 14.5, 13, 14.5), box(3.5, 0, 3.5, 12.5, 16, 12.5));
    private static final VoxelShape Z = Shapes.or(box(1.5, 1.5, 3, 14.5, 14.5, 13), box(3.5, 3.5, 0, 12.5, 12.5, 16));

    public PipeFilterBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        boolean pipe = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(face.getOpposite())).getBlock() instanceof ItemPipeBlock;
        return defaultBlockState().setValue(AXIS, pipe ? face.getAxis() : ctx.getNearestLookingDirection().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        Direction.Axis a = state.getValue(AXIS);
        if (a == Direction.Axis.Y || rot == Rotation.NONE || rot == Rotation.CLOCKWISE_180) return state;
        return state.setValue(AXIS, a == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PipeFilterBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level.getBlockEntity(pos) instanceof PipeFilterBlockEntity be) be.setFilter(stack);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!WrenchItem.mayUse(level, pos, player) || !(level.getBlockEntity(pos) instanceof PipeFilterBlockEntity) || !(player instanceof ServerPlayer sp)) return InteractionResult.FAIL;
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new PipeFilterMenu(id, inv, pos), getName()), buf -> {
            buf.writeByte(2);
            buf.writeBlockPos(pos);
        });
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof PipeFilterBlockEntity be ? be.filter().copy() : super.getCloneItemStack(level, pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!moved && !state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof PipeFilterBlockEntity be) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, be.filter().copy());
        }
        super.onRemove(state, level, pos, now, moved);
    }
}
