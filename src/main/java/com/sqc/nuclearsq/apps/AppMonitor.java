package com.sqc.nuclearsq.apps;

import java.util.List;

import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class AppMonitor {
    private AppMonitor() {}

    public static final int LOGIN = 0, AUCTION = 1, CHAT = 2, EXCHANGE = 3, POST = 4, JOBS = 5, PLANT = 6, RANKING = 7, GAMES = 8, VIEWS = 9;
    public static final int[] ORDER = {LOGIN, EXCHANGE, AUCTION, POST, JOBS, CHAT, RANKING, GAMES};

    private static Block block(int view, boolean panel) {
        return view == AUCTION ? (panel ? AppRegistry.AUCTION_MONITOR : AppRegistry.AUCTION_BLOCK).get()
                : (panel ? AppRegistry.LOGIN_MONITOR : AppRegistry.LOGIN_BLOCK).get();
    }

    public static void set(ServerPlayer sp, BlockPos pos, int view) {
        Level level = sp.level();
        if (!(level.getBlockState(pos).getBlock() instanceof AppMonitorBlock b) || view < 0 || view >= VIEWS || view == PLANT) return;
        int cur = b instanceof AuctionMonitorBlock ? AUCTION : LOGIN;
        List<BlockPos> cells = b.screenCells(level, pos);
        BlockPos origin = cells.get(0);
        if (cur != view) {
            Block nb = block(view, b.panel);
            for (BlockPos p : cells) {
                BlockState s = level.getBlockState(p);
                if (!s.is(b)) continue;
                level.setBlock(p, nb.defaultBlockState().setValue(AppMonitorBlock.FACING, s.getValue(AppMonitorBlock.FACING))
                        .setValue(ScreenGrid.SINGLE, s.getValue(ScreenGrid.SINGLE)).setValue(ScreenGrid.RES, s.getValue(ScreenGrid.RES)), Block.UPDATE_ALL);
            }
        }
        if (sp.containerMenu instanceof PageMenu && (view < EXCHANGE || view == CHAT)) sp.closeContainer();
        if (view == AUCTION) AuctionMonitor.send(sp, origin, "", false);
        else if (view == CHAT) ChatApp.send(sp, origin, "", false);
        else if (view >= EXCHANGE) PageApp.send(sp, origin, view, 0, "");
        else LoginMonitor.send(sp, origin, "", false);
    }
}
