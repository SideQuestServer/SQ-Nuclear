package com.sqc.nuclearsq.crane;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataPanelBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class CraneMonitorBlock extends DataPanelBlock implements EntityBlock {
    public static final int MAX_W = 4, MAX_H = 4;

    public CraneMonitorBlock(Properties props) {
        super(props, true, 0, 0, 0, 16, 16, 3);
    }

    public record Layout(BlockPos origin, int w, int h, Direction right) {
        public List<BlockPos> cells() {
            List<BlockPos> out = new ArrayList<>();
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.add(origin.relative(right, x).above(y));
            return out;
        }
    }

    private static boolean same(BlockGetter level, BlockPos p, Direction facing) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof CraneMonitorBlock && s.getValue(FACING) == facing;
    }

    public static Layout layout(BlockGetter level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        Direction facing = st.getBlock() instanceof CraneMonitorBlock ? st.getValue(FACING) : Direction.NORTH;
        Direction right = facing.getCounterClockWise(), left = right.getOpposite();
        Layout single = new Layout(pos, 1, 1, right);
        if (!(st.getBlock() instanceof CraneMonitorBlock)) return single;
        BlockPos o = pos;
        for (int i = 0; i < MAX_W && same(level, o.relative(left), facing); i++) o = o.relative(left);
        for (int i = 0; i < MAX_H && same(level, o.below(), facing); i++) o = o.below();
        if (same(level, o.relative(left), facing) || same(level, o.below(), facing)) return single;
        int w = 1, h = 1;
        while (w <= MAX_W && same(level, o.relative(right, w), facing)) w++;
        while (h <= MAX_H && same(level, o.above(h), facing)) h++;
        if (w > MAX_W || h > MAX_H) return single;
        for (int y = -1; y <= h; y++) {
            for (int x = -1; x <= w; x++) {
                boolean inside = x >= 0 && y >= 0 && x < w && y < h;
                if (same(level, o.relative(right, x).above(y), facing) != inside) return single;
            }
        }
        return new Layout(o, w, h, right);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(layout(level, pos).origin()) instanceof CraneMonitorBlockEntity be) || be.crane() == null) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.crane.monitor_no_net"), true);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraneMonitorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != CraneRegistry.MONITOR_BE.get()) return null;
        return (lvl, pos, st, be) -> ((CraneMonitorBlockEntity) be).serverTick();
    }
}
