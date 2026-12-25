package com.sqc.nuclearsq.transport;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class PowerSplitterBlock extends Block implements EntityBlock {
    public enum Mode implements StringRepresentable {
        IN("in"), OUT("out"), OFF("off");

        private final String name;

        Mode(String name) { this.name = name; }

        @Override public String getSerializedName() { return name; }

        public Mode next() { return values()[(ordinal() + 1) % 3]; }
    }

    public static final Map<Direction, EnumProperty<Mode>> SIDES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) SIDES.put(d, EnumProperty.create(d.getSerializedName(), Mode.class));
    }

    public PowerSplitterBlock(Properties props) {
        super(props);
        BlockState s = stateDefinition.any();
        for (var p : SIDES.values()) s = s.setValue(p, Mode.OFF);
        registerDefaultState(s);
    }

    public static Mode mode(BlockState state, Direction d) {
        return state.getValue(SIDES.get(d));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        for (Direction d : Direction.values()) b.add(SIDES.get(d));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(SIDES.get(ctx.getClickedFace().getOpposite()), Mode.IN);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        BlockState out = state;
        for (Direction d : Direction.values()) out = out.setValue(SIDES.get(rot.rotate(d)), mode(state, d));
        return out;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerSplitterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != TransportRegistry.POWER_SPLITTER_BE.get()) return null;
        return (l, p, s, be) -> ((PowerSplitterBlockEntity) be).serverTick();
    }

    public static void setMode(Level level, BlockPos pos, Direction d, Mode m) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof PowerSplitterBlock) || mode(st, d) == m) return;
        level.setBlock(pos, st.setValue(SIDES.get(d), m), Block.UPDATE_ALL);
        level.invalidateCapabilities(pos);
        refreshCables(level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof WrenchItem)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!WrenchItem.mayUse(level, pos, player)) return ItemInteractionResult.FAIL;
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) WrenchItem.dismantle(level, pos, player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) setMode(level, pos, hit.getDirection(), mode(state, hit.getDirection()).next());
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof PowerSplitterBlockEntity be) {
            be.openTerminal(sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        refreshCables(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (!state.is(newState.getBlock())) refreshCables(level, pos);
    }

    private static void refreshCables(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).getBlock() instanceof ConduitBlock c) c.refresh(level, n);
        }
    }
}
