package com.sqc.nuclearsq.data;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class ControlWallBlock extends DataPanelBlock implements EntityBlock, ScreenBlock {
    public static final int MIN_W = 1, MIN_H = 1, MAX_W = 5, MAX_H = 3;
    public static final float[] TILE = {2f, 1.5f, 1f, 0.75f, 0.5f};
    public static final int PAGE_TICKS = 100;

    public final boolean panel;

    public ControlWallBlock(Properties props) {
        this(props, false);
    }

    public ControlWallBlock(Properties props, boolean panel) {
        super(props, panel, 0, 0, 0, 16, 16, panel ? 3 : 16);
        this.panel = panel;
        registerDefaultState(ScreenGrid.defaults(defaultBlockState()));
    }

    public record Layout(BlockPos origin, int w, int h, Direction right, int col, int row) {
        public List<BlockPos> cells() {
            List<BlockPos> out = new ArrayList<>();
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.add(origin.relative(right, x).above(y));
            return out;
        }
    }

    public record Grid(int cols, int rows) {
        public int tiles() {
            return cols * rows;
        }
    }

    private static Grid fixed(int w, int h, float tile) {
        return new Grid(Math.max(1, (int) Math.floor(w / tile + 1e-4)), Math.max(1, (int) Math.floor(h / tile + 1e-4)));
    }

    public static Grid grid(int w, int h, int count) {
        float min = TILE[TILE.length - 1], max = TILE[0];
        Grid best = null;
        float bestSize = 0;
        int n = Math.max(1, count);
        for (int cols = 1; cols <= n && w / (float) cols >= min - 1e-4f; cols++) {
            int rows = (n + cols - 1) / cols;
            if (h / (float) rows < min - 1e-4f) continue;
            float size = Math.min(max, Math.min(w / (float) cols, h / (float) rows));
            if (best == null || size > bestSize + 1e-4f || (size > bestSize - 1e-4f && cols * rows < best.tiles())) {
                best = new Grid(cols, rows);
                bestSize = size;
            }
        }
        return best != null ? best : fixed(w, h, min);
    }

    public static int tileIndex(Grid g, int col, int row, int count, long gameTime) {
        int pages = Math.max(1, (count + g.tiles() - 1) / g.tiles());
        int i = (int) ((gameTime / PAGE_TICKS) % pages) * g.tiles() + row * g.cols() + col;
        return i < count ? i : -1;
    }

    public static boolean originCandidate(BlockGetter level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof ControlWallBlock)) return false;
        if (st.getValue(ScreenGrid.SINGLE)) return true;
        Direction facing = st.getValue(FACING);
        Direction left = facing.getClockWise();
        Block b = st.getBlock();
        return !ScreenGrid.same(level, pos.relative(left), b, facing) && !ScreenGrid.same(level, pos.below(), b, facing);
    }

    @Nullable
    public static Layout layout(BlockGetter level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof ControlWallBlock)) return null;
        ScreenGrid.Layout g = ScreenGrid.rect(level, pos);
        if (g == null) return null;
        int col = -1, row = -1;
        for (int y = 0; y < g.h(); y++) {
            for (int x = 0; x < g.w(); x++) {
                if (g.origin().relative(g.right(), x).above(y).equals(pos)) {
                    col = x;
                    row = g.h() - 1 - y;
                }
            }
        }
        return col < 0 ? null : new Layout(g.origin(), g.w(), g.h(), g.right(), col, row);
    }

    @Override
    public int screenW() {
        return MAX_W;
    }

    @Override
    public int screenH() {
        return MAX_H;
    }

    @Override
    public List<BlockPos> screenCells(BlockGetter level, BlockPos pos) {
        Layout l = layout(level, pos);
        return l == null ? List.of(pos) : l.cells();
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ScreenGrid.SINGLE, ScreenGrid.RES);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        Layout l = layout(level, pos);
        if (l == null) {
            sp.displayClientMessage(Component.translatable("data.nuclearsq.msg.wall", MIN_W, MIN_H, MAX_W, MAX_H), true);
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(l.origin()) instanceof ControlWallBlockEntity master)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown() || master.view() == ControlWallBlockEntity.ONE) {
            ControlWallMenu.open(sp, l.origin());
            return InteractionResult.SUCCESS;
        }
        Grid g = grid(l.w(), l.h(), master.tiles().size());
        Direction facing = state.getValue(FACING);
        if (hit.getDirection() != facing) return InteractionResult.SUCCESS;
        Vec3 p = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        double fx = l.right().getStepX() * (p.x - 0.5) + l.right().getStepZ() * (p.z - 0.5) + 0.5;
        double u = l.col() + fx, v = l.row() + (1 - p.y);
        int col = Math.min(g.cols() - 1, (int) (u / l.w() * g.cols())), row = Math.min(g.rows() - 1, (int) (v / l.h() * g.rows()));
        int i = tileIndex(g, col, row, master.tiles().size(), level.getGameTime());
        if (i < 0) {
            sp.displayClientMessage(Component.translatable("data.nuclearsq.msg.none"), true);
            return InteractionResult.SUCCESS;
        }
        DataSource s = DataNet.find(level, l.cells(), master.tiles().get(i).pos());
        if (s == null) sp.displayClientMessage(Component.translatable("data.nuclearsq.msg.gone"), true);
        else DataTerminalBlock.open(sp, pos, s);
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ControlWallBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != DataRegistry.WALL_BE.get()) return null;
        return (lvl, pos, st, be) -> ((ControlWallBlockEntity) be).serverTick();
    }
}
