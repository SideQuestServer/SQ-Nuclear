package com.sqc.nuclearsq.transport;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FlowValveBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape X = Shapes.or(box(0, 3.5, 3.5, 16, 12.5, 12.5), box(3, 3, 3, 13, 16, 13));
    private static final VoxelShape Z = Shapes.or(box(3.5, 3.5, 0, 12.5, 12.5, 16), box(3, 3, 3, 13, 16, 13));
    private static final VoxelShape UP = Shapes.or(box(3.5, 0, 3.5, 12.5, 16, 12.5), box(3, 3, 3, 13, 13, 16));
    private static final VoxelShape DOWN = Shapes.or(box(3.5, 0, 3.5, 12.5, 16, 12.5), box(3, 3, 0, 13, 13, 13));

    public FlowValveBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        boolean pipe = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(face.getOpposite())).getBlock() instanceof ConduitBlock c && c.fluid;
        Direction to = pipe ? face : ctx.getNearestLookingDirection();
        return defaultBlockState().setValue(FACING, ctx.isSecondaryUseActive() ? to.getOpposite() : to);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(FACING)) {
            case EAST, WEST -> X;
            case NORTH, SOUTH -> Z;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FlowValveBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof WrenchItem)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!WrenchItem.mayUse(level, pos, player)) return ItemInteractionResult.FAIL;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) WrenchItem.dismantle(level, pos, player);
        else turn(level, pos, hit.getDirection());
        return ItemInteractionResult.SUCCESS;
    }

    public static void turn(Level level, BlockPos pos, Direction clicked) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof FlowValveBlock)) return;
        level.setBlock(pos, st.setValue(FACING, st.getValue(FACING) == clicked ? clicked.getOpposite() : clicked), Block.UPDATE_ALL);
        level.invalidateCapabilities(pos);
        refreshPipes(level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!WrenchItem.mayUse(level, pos, player) || !(level.getBlockEntity(pos) instanceof FlowValveBlockEntity be) || !(player instanceof ServerPlayer sp)) return InteractionResult.FAIL;
        if (!player.isShiftKeyDown()) {
            be.openTerminal(sp);
            return InteractionResult.CONSUME;
        }
        be.setEnabled(!be.enabled());
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5f, be.enabled() ? 1.3f : 0.9f);
        String key = !be.enabled() ? "closed" : be.allowed() > 0 ? "opened" : be.limit() == 0 ? "zero" : "held";
        player.displayClientMessage(Component.translatable("message.nuclearsq.flow_valve." + key)
                .withStyle(key.equals("opened") ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FlowValveBlockEntity be) be.readSignal();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level.isClientSide || old.is(state.getBlock())) return;
        if (level.getBlockEntity(pos) instanceof FlowValveBlockEntity be) be.readSignal();
        refreshPipes(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        if (!state.is(now.getBlock())) refreshPipes(level, pos);
    }

    private static void refreshPipes(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).getBlock() instanceof ConduitBlock c) c.refresh(level, n);
        }
    }
}
