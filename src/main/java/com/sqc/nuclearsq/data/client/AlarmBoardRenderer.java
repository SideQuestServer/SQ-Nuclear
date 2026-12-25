package com.sqc.nuclearsq.data.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.AlarmBoardBlock;
import com.sqc.nuclearsq.data.AlarmBoardBlockEntity;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

public class AlarmBoardRenderer implements BlockEntityRenderer<AlarmBoardBlockEntity> {
    private static final int GLASS = 0xFF07090B, FRAME = 0xFF1A2026, GREEN = 0xFF41FF7A, DIM = 0xFF136B30;
    private static final int AMBER = 0xFFFFB23A, RED = 0xFFFF4A3E, GREY = 0xFF59616B, DARK = 0xFF111417, INK = 0xFF140804;
    private static final float HEAD = 9, MIN_W = 28, MIN_H = 14, MAX_W = 96, MAX_H = 40;
    public static final int PAGE_TICKS = 100;

    public record Grid(int cols, int rows) {
        public int tiles() {
            return cols * rows;
        }
    }

    public AlarmBoardRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(AlarmBoardBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(AlarmBoardBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p).inflate(AlarmBoardBlock.MAX_W, AlarmBoardBlock.MAX_H, AlarmBoardBlock.MAX_W);
    }

    public static Grid grid(float w, float h, int count) {
        int n = Math.max(1, count);
        Grid best = null;
        float bestSize = -1;
        for (int cols = 1; cols <= n && w / cols >= MIN_W; cols++) {
            int rows = (n + cols - 1) / cols;
            if (h / rows < MIN_H) continue;
            float size = Math.min(Math.min(w / cols, MAX_W) / 2f, Math.min(h / rows, MAX_H));
            if (size > bestSize + 1e-4f) {
                best = new Grid(cols, rows);
                bestSize = size;
            }
        }
        return best != null ? best : new Grid(Math.max(1, (int) (w / MIN_W)), Math.max(1, (int) (h / MIN_H)));
    }

    @Override
    public void render(AlarmBoardBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow()) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (be.getLevel() == null) return;
        ScreenGrid.Layout l = AlarmBoardBlock.layout(be.getLevel(), be.getBlockPos());
        float depth = be.getBlockState().getBlock() instanceof AlarmBoardBlock b && b.panel ? 3 / 16f : 1f;
        PanelDraw d = PanelDraw.begin(pose, buffers, be.getBlockState().getValue(DataPanelBlock.FACING), depth);
        if (!l.origin().equals(be.getBlockPos())) {
            d.end();
            return;
        }
        float cw = l.w() * 64, ch = l.h() * 64;
        d.push(0, -(l.h() - 1) * 64, 1);
        if (d.cached(be, cw, ch)) return;
        d.fill(2, 2, cw - 2, ch - 2, GLASS);
        d.layer();
        long time = be.getLevel().getGameTime();
        boolean blink = (time / 10) % 2 == 0;
        int fresh = be.fresh();
        d.textFit(Component.translatable("data.nuclearsq.alarm.title"), 5, 3, 0.36f, cw * 0.55f, GREEN);
        if (fresh > 0) d.right(Component.translatable("data.nuclearsq.alarm.open", fresh), cw - 5, 3, 0.36f, blink ? RED : AMBER);
        d.fill(4, HEAD, cw - 4, HEAD + 0.6f, DIM);
        List<AlarmBoardBlockEntity.Field> fields = be.fields();
        if (!be.linked()) {
            d.textFit(Component.translatable("data.nuclearsq.screen.no_signal"), 6, HEAD + 6, 0.4f, cw - 12, AMBER);
            d.pop();
            d.end();
            return;
        }
        float ax = 4, ay = HEAD + 3, aw = cw - 8, ah = ch - ay - 4;
        Grid g = grid(aw, ah, fields.size());
        int pages = Math.max(1, (fields.size() + g.tiles() - 1) / g.tiles());
        int page = (int) (time / PAGE_TICKS % pages);
        float tw = aw / g.cols(), th = ah / g.rows();
        for (int r = 0; r < g.rows(); r++) {
            for (int c = 0; c < g.cols(); c++) {
                int i = page * g.tiles() + r * g.cols() + c;
                float x0 = ax + c * tw + 1, y0 = ay + r * th + 1, x1 = ax + (c + 1) * tw - 1, y1 = ay + (r + 1) * th - 1;
                d.fill(x0, y0, x1, y1, FRAME);
                d.layer();
                if (i >= fields.size()) {
                    d.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, DARK);
                    continue;
                }
                field(d, fields.get(i), x0 + 1, y0 + 1, x1 - 1, y1 - 1, blink);
            }
        }
        if (pages > 1) d.right(Component.literal((page + 1) + "/" + pages), cw * 0.62f, 3, 0.32f, DIM);
        d.pop();
        d.end();
    }

    private static void field(PanelDraw d, AlarmBoardBlockEntity.Field f, float x0, float y0, float x1, float y1, boolean blink) {
        int lit = f.state() == DataSource.ALARM ? RED : f.state() == DataSource.WARN ? AMBER : 0;
        boolean on = lit != 0 && (!f.fresh() || blink);
        int bg = on ? lit : DARK;
        int fg = on ? INK : f.state() == DataSource.OFF ? GREY : lit != 0 ? lit : DIM;
        d.fill(x0, y0, x1, y1, bg);
        d.layer();
        float w = x1 - x0, h = y1 - y0, s = Math.min(0.5f, Math.max(0.24f, h / 30f));
        boolean two = h >= 16;
        float ty = two ? y0 + h / 2 - 9 * s - 0.5f : y0 + (h - 8 * s) / 2;
        d.center(f.name(), x0 + w / 2, ty, s, w - 3, fg);
        if (two) d.center(f.stateText(), x0 + w / 2, y0 + h / 2 + 1, s * 0.8f, w - 3, fg);
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
