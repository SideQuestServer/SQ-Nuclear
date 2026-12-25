package com.sqc.nuclearsq.data;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public class DataInstrumentBlock extends DataPanelBlock implements EntityBlock, ScreenBlock {
    public static final int GAUGE = 0, BAR = 1, DISPLAY = 2, MODES = 3, MAX_W = 8, MAX_H = 5;
    public static final IntegerProperty MODE = IntegerProperty.create("mode", 0, MODES - 1);
    public final boolean panel;

    public DataInstrumentBlock(Properties props, boolean panel) {
        super(props, panel, 0, 0, 0, 16, 16, panel ? 3 : 16);
        this.panel = panel;
        registerDefaultState(ScreenGrid.defaults(defaultBlockState().setValue(MODE, DISPLAY)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MODE, ScreenGrid.SINGLE, ScreenGrid.RES);
    }

    @Override
    public int screenW() {
        return MAX_W;
    }

    @Override
    public int screenH() {
        return MAX_H;
    }

    public static ScreenGrid.Layout layout(BlockGetter level, BlockPos pos) {
        return ScreenGrid.find(level, pos, MAX_W, MAX_H);
    }

    public static int mode(BlockState s) {
        if (s.hasProperty(MODE)) return s.getValue(MODE);
        return s.getBlock() instanceof DataInstrumentLegacyBlock b ? b.mode : DISPLAY;
    }

    public static void setMode(Level level, BlockPos pos, int mode) {
        for (BlockPos p : layout(level, pos).cells()) {
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(MODE)) level.setBlock(p, s.setValue(MODE, Math.floorMod(mode, MODES)), Block.UPDATE_ALL);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) DataValueMenu.open(sp, layout(level, pos).origin());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DataInstrumentBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.INSTRUMENT_BE.get()) return null;
        return (lvl, pos, st, be) -> ((DataInstrumentBlockEntity) be).serverTick();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof DataInstrumentBlockEntity be ? be.master().comparator() : 0;
    }
}
