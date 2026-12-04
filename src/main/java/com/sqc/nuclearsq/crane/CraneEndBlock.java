package com.sqc.nuclearsq.crane;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class CraneEndBlock extends Block implements EntityBlock {
    public static final MapCodec<CraneEndBlock> CODEC = simpleCodec(CraneEndBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public CraneEndBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(FORMED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, FORMED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState below = ctx.getLevel().getBlockState(ctx.getClickedPos().below());
        Direction.Axis axis = below.getBlock() instanceof CraneRailBlock ? below.getValue(CraneRailBlock.AXIS)
                : ctx.getHorizontalDirection().getClockWise().getAxis();
        return defaultBlockState().setValue(AXIS, axis);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return switch (rot) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraneEndBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != CraneRegistry.END_BE.get()) return null;
        return (lv, pos, st, be) -> ((CraneEndBlockEntity) be).serverTick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CraneEndBlockEntity be) {
            be.tryForm();
            if (placer instanceof Player p) p.displayClientMessage(be.statusLine(), true);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (level.isClientSide || CraneEndBlockEntity.MOVING || !from.equals(pos.below())) return;
        if (level.getBlockEntity(pos) instanceof CraneEndBlockEntity be) be.checkRail();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && !CraneEndBlockEntity.MOVING && !newState.is(this) && level.getBlockEntity(pos) instanceof CraneEndBlockEntity be) be.broken();
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!CraneEndBlockEntity.isHead(stack) || !(level.getBlockEntity(pos) instanceof CraneEndBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            CraneEndBlockEntity m = be.masterEnd();
            if (m == null) player.displayClientMessage(be.statusLine(), true);
            else if (m.mountHead(stack)) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(Component.translatable("message.nuclearsq.crane.docker_mounted"), true);
            } else player.displayClientMessage(Component.translatable("message.nuclearsq.crane.docker_present"), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CraneEndBlockEntity be)) return InteractionResult.PASS;
        if (!level.isClientSide && player.isShiftKeyDown() && be.masterEnd() != null && !be.masterEnd().head().isEmpty()) {
            ItemStack out = be.masterEnd().takeHead();
            if (out.isEmpty()) player.displayClientMessage(Component.translatable("message.nuclearsq.crane.docker_busy"), true);
            else {
                if (!player.addItem(out)) player.drop(out, false);
                player.displayClientMessage(Component.translatable("message.nuclearsq.crane.docker_removed"), true);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide) {
            if (!be.formed()) be.tryForm();
            Component line = be.statusLine();
            player.displayClientMessage(line, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
