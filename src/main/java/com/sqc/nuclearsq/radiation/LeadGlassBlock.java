package com.sqc.nuclearsq.radiation;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

import com.sqc.nuclearsq.transport.WrenchItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public class LeadGlassBlock extends TransparentBlock {
    public static final int STYLES = 6, MAX_PANE = 2048;
    public static final IntegerProperty STYLE = IntegerProperty.create("style", 1, STYLES);

    public LeadGlassBlock(Properties props) {
        super(props);
        BlockState st = defaultBlockState().setValue(STYLE, 1);
        for (Direction d : Direction.values()) st = st.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), false);
        registerDefaultState(st);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STYLE);
        for (Direction d : Direction.values()) builder.add(PipeBlock.PROPERTY_BY_DIRECTION.get(d));
    }

    private boolean joins(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(STYLE).equals(state.getValue(STYLE));
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.values())
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), joins(state, level.getBlockState(pos.relative(d))));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState st = defaultBlockState();
        BlockPos pos = ctx.getClickedPos();
        for (Direction d : ctx.getNearestLookingDirections()) {
            BlockState other = ctx.getLevel().getBlockState(pos.relative(d));
            if (!other.is(this)) continue;
            st = st.setValue(STYLE, other.getValue(STYLE));
            break;
        }
        return connect(st, ctx.getLevel(), pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), joins(state, neighbor));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof WrenchItem)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide && WrenchItem.mayUse(level, pos, player)) {
            int next = state.getValue(STYLE) % STYLES + 1;
            for (BlockPos p : player.isShiftKeyDown() ? Set.of(pos) : pane(level, pos, state, player))
                level.setBlock(p, connect(level.getBlockState(p).setValue(STYLE, next), level, p), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.5f, 1.2f);
            player.displayClientMessage(Component.translatable("data.nuclearsq.msg.control_style", next, STYLES), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private Set<BlockPos> pane(Level level, BlockPos start, BlockState state, Player player) {
        Set<BlockPos> out = new LinkedHashSet<>(Set.of(start));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(out);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (Direction d : Direction.values()) {
                BlockPos p = at.relative(d);
                if (out.size() < MAX_PANE && !out.contains(p) && level.isLoaded(p) && joins(state, level.getBlockState(p))
                        && WrenchItem.mayUse(level, p, player)) {
                    out.add(p);
                    open.add(p);
                }
            }
        }
        return out;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        BlockState out = state;
        for (Direction d : Direction.values())
            out = out.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rot.rotate(d)), state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d)));
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state;
        for (Direction d : Direction.values())
            out = out.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(mirror.mirror(d)), state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d)));
        return out;
    }
}
