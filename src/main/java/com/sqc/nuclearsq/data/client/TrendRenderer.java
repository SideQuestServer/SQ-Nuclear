package com.sqc.nuclearsq.data.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataValue;
import com.sqc.nuclearsq.data.ScreenGrid;
import com.sqc.nuclearsq.data.TrendRecorderBlock;
import com.sqc.nuclearsq.data.TrendRecorderBlockEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

public class TrendRenderer implements BlockEntityRenderer<TrendRecorderBlockEntity> {
    public static final int[] COLORS = {0xFF41FF7A, 0xFFFFB23A, 0xFF4AD8FF, 0xFFFF6AD5};
    private static final int GLASS = 0xFF040A06, GRID = 0xFF0E2416, AXIS = 0xFF1C4A2A, DIM = 0xFF136B30, MID = 0xFF22B04E, AMBER = 0xFFFFB23A;

    public TrendRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(TrendRecorderBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(TrendRecorderBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p).inflate(TrendRecorderBlock.MAX_W, TrendRecorderBlock.MAX_H, TrendRecorderBlock.MAX_W);
    }

    @Override
    public void render(TrendRecorderBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow()) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (be.getLevel() == null) return;
        ScreenGrid.Layout l = TrendRecorderBlock.layout(be.getLevel(), be.getBlockPos());
        float depth = be.getBlockState().getBlock() instanceof TrendRecorderBlock b && b.panel ? 3 / 16f : 1f;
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
        float ts = Math.min(0.5f, 0.3f + 0.03f * Math.min(l.w(), l.h()));
        int shown = 0;
        for (int i = 0; i < TrendRecorderBlockEntity.CHANNELS; i++) if (be.channel(i).on()) shown++;
        float legend = 5 + Math.max(1, shown) * 9 * ts / 0.35f;
        if (!be.net()) {
            d.textFit(Component.translatable("data.nuclearsq.screen.no_signal"), 6, 6, 0.4f, cw - 12, AMBER);
            d.pop();
            d.end();
            return;
        }
        float y = 4;
        for (int i = 0; i < TrendRecorderBlockEntity.CHANNELS; i++) {
            TrendRecorderBlockEntity.Channel c = be.channel(i);
            if (!c.on()) continue;
            d.fill(5, y + 1, 9, y + 5, COLORS[i]);
            Component left = c.linked() ? Component.empty().append(c.name()).append(": ").append(c.label())
                    : Component.translatable("data.nuclearsq.screen.no_signal");
            float vw = c.linked() ? Math.min(d.width(Component.literal(c.text())) * ts, cw * 0.35f) : 0;
            d.textFit(left, 12, y, ts, cw - 22 - vw, c.linked() ? MID : AMBER);
            if (c.linked()) d.textFit(Component.literal(c.text()), cw - 6 - vw, y, ts, vw + 0.1f, COLORS[i]);
            y += 9 * ts / 0.35f;
        }
        float px0 = 6, px1 = cw - 6, py0 = legend + 2, py1 = ch - 12;
        if (py1 - py0 < 12) py0 = py1 - 12;
        d.fill(px0, py0, px1, py1, 0xFF050E08);
        d.layer();
        for (int g = 1; g < 6; g++) {
            float gx = px0 + (px1 - px0) * g / 6f;
            d.fill(gx - 0.25f, py0, gx + 0.25f, py1, GRID);
        }
        for (int g = 1; g < 4; g++) {
            float gy = py0 + (py1 - py0) * g / 4f;
            d.fill(px0, gy - 0.25f, px1, gy + 0.25f, GRID);
        }
        d.fill(px0, py1 - 0.4f, px1, py1 + 0.4f, AXIS);
        d.layer();
        int range = be.range(), head = be.head(), count = be.count(), slots = TrendRecorderBlockEntity.SLOTS;
        for (int i = 0; i < TrendRecorderBlockEntity.CHANNELS; i++) {
            TrendRecorderBlockEntity.Channel c = be.channel(i);
            if (!c.on()) continue;
            float lo = 0, hi = (float) c.max();
            if (hi <= 0) {
                lo = Float.MAX_VALUE;
                hi = -Float.MAX_VALUE;
                for (int k = slots - count; k < slots; k++) {
                    float v = c.at(range, head, k);
                    if (Float.isNaN(v)) continue;
                    lo = Math.min(lo, v);
                    hi = Math.max(hi, v);
                }
                if (lo > hi) continue;
                if (hi - lo < 1e-3f) {
                    lo -= 1;
                    hi += 1;
                }
            }
            float lastX = 0, lastY = 0;
            boolean have = false;
            for (int k = slots - count; k < slots; k++) {
                float v = c.at(range, head, k);
                if (Float.isNaN(v)) {
                    have = false;
                    continue;
                }
                float x = px0 + (px1 - px0) * k / (slots - 1f);
                float f = Math.max(0, Math.min(1, (v - lo) / (hi - lo)));
                float yy = py1 - (py1 - py0) * f;
                if (have) segment(d, lastX, lastY, x, yy, COLORS[i]);
                else d.fill(x - 0.5f, yy - 0.5f, x + 0.5f, yy + 0.5f, COLORS[i]);
                lastX = x;
                lastY = yy;
                have = true;
            }
            if (c.max() <= 0 && shown == 1) {
                d.textFit(Component.literal(DataValue.number(hi)), px0 + 1, py0 + 1, 0.28f, 40, DIM);
                d.textFit(Component.literal(DataValue.number(lo)), px0 + 1, py1 - 4, 0.28f, 40, DIM);
            }
        }
        d.textFit(Component.translatable("data.nuclearsq.trend.ago." + range), px0, py1 + 3, 0.3f, cw * 0.5f, DIM);
        d.right(Component.translatable("data.nuclearsq.trend.now"), px1, py1 + 3, 0.3f, DIM);
        d.pop();
        d.end();
    }

    private static void segment(PanelDraw d, float x0, float y0, float x1, float y1, int argb) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-3f) return;
        d.needle(x0, y0, (float) Math.toDegrees(Math.atan2(dx, -dy)), len, 0.45f, argb);
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
