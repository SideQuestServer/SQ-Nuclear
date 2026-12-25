package com.sqc.nuclearsq.data;

import java.util.List;

import com.sqc.nuclearsq.storage.StorageMonitorBlock;
import com.sqc.nuclearsq.storage.StorageMonitorMenu;
import com.sqc.nuclearsq.storage.StorageRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class NetMonitor {
    private NetMonitor() {}

    public static final int POWER = 0, LOG = 1, STORAGE = 2, VIEWS = 3;

    public static int view(Block b) {
        if (b instanceof PowerMonitorBlock) return POWER;
        if (b instanceof LogbookBlock) return LOG;
        return b instanceof StorageMonitorBlock ? STORAGE : -1;
    }

    private static boolean panel(Block b) {
        if (b instanceof PowerMonitorBlock p) return p.panel;
        if (b instanceof LogbookBlock l) return l.panel;
        return !(b instanceof StorageMonitorBlock s) || s.panel;
    }

    private static Block block(int view, boolean panel) {
        return switch (view) {
            case LOG -> (panel ? DataRegistry.LOGBOOK : DataRegistry.LOGBOOK_BLOCK).get();
            case STORAGE -> (panel ? StorageRegistry.MONITOR : StorageRegistry.MONITOR_BLOCK).get();
            default -> (panel ? DataRegistry.POWER : DataRegistry.POWER_BLOCK).get();
        };
    }

    public static void set(ServerPlayer sp, BlockPos pos, int view) {
        Level level = sp.level();
        Block b = level.getBlockState(pos).getBlock();
        if (b instanceof com.sqc.nuclearsq.apps.AppMonitorBlock) {
            com.sqc.nuclearsq.apps.AppMonitor.set(sp, pos, view);
            return;
        }
        int cur = view(b);
        if (cur < 0 || view < 0 || view >= VIEWS) return;
        List<BlockPos> cells = ((ScreenBlock) b).screenCells(level, pos);
        BlockPos origin = cells.get(0);
        if (cur != view) {
            Block nb = block(view, panel(b));
            for (BlockPos p : cells) {
                BlockState s = level.getBlockState(p);
                if (!s.is(b)) continue;
                level.setBlock(p, nb.defaultBlockState().setValue(DataPanelBlock.FACING, s.getValue(DataPanelBlock.FACING))
                        .setValue(ScreenGrid.SINGLE, s.getValue(ScreenGrid.SINGLE)).setValue(ScreenGrid.RES, s.getValue(ScreenGrid.RES)), Block.UPDATE_ALL);
            }
        }
        switch (view) {
            case LOG -> LogbookMenu.open(sp, origin);
            case STORAGE -> StorageMonitorMenu.open(sp, origin);
            default -> PowerMonitorMenu.open(sp, origin);
        }
    }
}
