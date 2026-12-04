package com.sqc.nuclearsq.camera;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.sqc.nuclearsq.data.DataDevice;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MonitorBlock extends HorizontalDirectionalBlock implements EntityBlock, DataDevice {
    public static final MapCodec<MonitorBlock> CODEC = simpleCodec(MonitorBlock::new);
    public static final int MAX_W = 12, MAX_H = 8;
    private static final VoxelShape NORTH = Block.box(0, 0, 12, 16, 16, 16);
    private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, 4);
    private static final VoxelShape WEST = Block.box(12, 0, 0, 16, 16, 16);
    private static final VoxelShape EAST = Block.box(0, 0, 0, 4, 16, 16);

    public record Screen(BlockPos origin, Direction facing, Direction right, int width, int height) {
        public List<BlockPos> cells() {
            List<BlockPos> out = new ArrayList<>(width * height);
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) out.add(origin.relative(right, x).above(y));
            return out;
        }

        public boolean contains(BlockPos p) {
            for (BlockPos c : cells()) if (c.equals(p)) return true;
            return false;
        }
    }

    public MonitorBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Direction f = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, f);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    private static boolean same(BlockGetter level, BlockPos p, Direction facing) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof MonitorBlock && s.getValue(FACING) == facing;
    }

    @Nullable
    public static Screen screen(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MonitorBlock)) return null;
        Direction facing = state.getValue(FACING);
        Direction right = facing.getCounterClockWise();
        BlockPos o = pos;
        for (int i = 0; i < MAX_W - 1 && same(level, o.relative(right, -1), facing); i++) o = o.relative(right, -1);
        for (int i = 0; i < MAX_H - 1 && same(level, o.below(), facing); i++) o = o.below();
        int w = 1, h = 1;
        while (w < MAX_W && same(level, o.relative(right, w), facing)) w++;
        while (h < MAX_H && same(level, o.above(h), facing)) h++;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (!same(level, o.relative(right, x).above(y), facing)) return new Screen(pos, facing, right, 1, 1);
        Screen s = new Screen(o, facing, right, w, h);
        return s.contains(pos) ? s : new Screen(pos, facing, right, 1, 1);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MonitorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != CameraRegistry.MONITOR_BE.get() ? null : (l, p, s, be) -> ((MonitorBlockEntity) be).serverTick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) return InteractionResult.CONSUME;
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            Screen s = screen(level, pos);
            if (s != null && level.getBlockEntity(s.origin()) instanceof MonitorBlockEntity m) m.openFor(sp, s);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
