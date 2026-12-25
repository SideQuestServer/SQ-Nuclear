package com.sqc.nuclearsq.data.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.DataEntry;
import com.sqc.nuclearsq.data.DataInstrumentBlock;
import com.sqc.nuclearsq.data.DataInstrumentBlockEntity;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public class InstrumentRenderer implements BlockEntityRenderer<DataInstrumentBlockEntity> {
    private static final int FACE = 0xFF07100A, FRAME = 0xFF1C2226, SCALE = 0xFFB9C4C9, RED = 0xFFE04A3C;
    private static final int GREEN = 0xFF41FF7A, AMBER = 0xFFFFB23A, DIM = 0xFF9AA6AB;
    private final java.util.Map<Long, Float> shown = new java.util.HashMap<>();

    public InstrumentRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(DataInstrumentBlockEntity be) {
        return be.getLevel() != null && be.layout().big();
    }

    @Override
    public AABB getRenderBoundingBox(DataInstrumentBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(DataInstrumentBlock.MAX_W, DataInstrumentBlock.MAX_H, DataInstrumentBlock.MAX_W);
    }

    @Override
    public void render(DataInstrumentBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow() || be.getLevel() == null) return;
        if (!(be.getBlockState().getBlock() instanceof DataInstrumentBlock block)) return;
        ScreenGrid.Layout l = be.layout();
        if (!l.origin().equals(be.getBlockPos())) return;
        int w = l.w(), h = l.h();
        AABB area = new AABB(l.origin()).minmax(new AABB(l.origin().relative(l.right(), w - 1).above(h - 1)));
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), area)) return;
        PanelDraw d = PanelDraw.begin(pose, buffers, be.getBlockState().getValue(DataPanelBlock.FACING), block.panel ? 3 / 16f : 1f);
        float cw = w * 64, ch = h * 64;
        d.push(0, -(h - 1) * 64, 1);
        if (d.cached(be, cw, ch)) return;
        float s = Math.min(w, h), iw = cw / s, ih = ch / s;
        d.push(0, 0, s);
        d.fill(6, 6, iw - 6, ih - 6, FRAME);
        d.layer();
        d.fill(7, 7, iw - 7, ih - 7, FACE);
        d.layer();
        if (!be.linked()) {
            d.center(Component.translatable("data.nuclearsq.screen.no_signal"), iw / 2, ih / 2 - 3, 0.42f, iw - 18, AMBER);
        } else {
            int stateColor = DataEntry.color(be.state());
            float oy = (ih - 64) / 2;
            d.center(be.name(), iw / 2, 8.5f, 0.34f, iw - 24, DIM);
            d.fill(iw - 13, 9, iw - 10, 12, stateColor);
            Component value = Component.literal(be.text());
            switch (be.mode()) {
                case DataInstrumentBlock.GAUGE -> {
                    float cx = iw / 2, cy = oy + 38, r = 19;
                    for (int i = 0; i <= 10; i++) {
                        float deg = -120 + i * 24;
                        d.tick(cx, cy, deg, i % 5 == 0 ? r - 5 : r - 3, r, 0.5f, i >= 8 ? RED : SCALE);
                    }
                    d.layer();
                    float target = be.scaled() ? be.frac() : 0;
                    long key = be.getBlockPos().asLong();
                    float cur = shown.getOrDefault(key, target);
                    cur += (target - cur) * Mth.clamp(0.15f * (1 + partialTick), 0, 1);
                    shown.put(key, cur);
                    d.needle(cx, cy, -120 + cur * 240, r - 2, 0.6f, 0xFFFF8040);
                    d.layer();
                    d.fill(cx - 1.5f, cy - 1.5f, cx + 1.5f, cy + 1.5f, SCALE);
                    d.center(value, cx, oy + 44, 0.42f, iw - 18, GREEN);
                    d.center(be.label(), cx, oy + 50.5f, 0.32f, iw - 18, DIM);
                }
                case DataInstrumentBlock.BAR -> {
                    d.center(be.label(), iw / 2, oy + 15.5f, 0.34f, iw - 18, DIM);
                    d.fill(11, oy + 25, iw - 11, oy + 37, 0xFF020604);
                    d.layer();
                    float f = be.scaled() ? be.frac() : 0, bw = iw - 24;
                    int c = f >= 0.9f ? RED : f >= 0.75f ? AMBER : GREEN;
                    d.fill(12, oy + 26, 12 + bw * f, oy + 36, c);
                    d.layer();
                    for (int i = 1; i < 10; i++) d.fill(12 + i * bw / 10, oy + 26, 12.4f + i * bw / 10, oy + (i % 5 == 0 ? 36 : 28), 0x80000000);
                    d.center(value, iw / 2, oy + 42, 0.42f, iw - 18, GREEN);
                    if (be.scaled()) d.center(Component.literal(Math.round(f * 100) + " %"), iw / 2, oy + 50, 0.34f, iw - 18, DIM);
                }
                default -> {
                    d.center(be.label(), iw / 2, 16.5f, 0.34f, iw - 18, DIM);
                    float top = 25, bottom = ih - 21, bh = bottom - top;
                    d.fill(10, top, iw - 10, bottom, 0xFF020604);
                    d.layer();
                    float vs = Math.min(0.85f * bh / 18f, (iw - 22) / Math.max(1f, d.width(value)));
                    d.center(value, iw / 2, top + (bh - 9 * vs) / 2 - vs * 1.4f, vs, iw - 22, stateColor == 0xFF8792A0 ? GREEN : stateColor);
                    if (be.scaled()) {
                        d.fill(10, ih - 17, iw - 10, ih - 15, 0xFF0B3319);
                        d.layer();
                        d.fill(10, ih - 17, 10 + (iw - 20) * be.frac(), ih - 15, GREEN);
                    }
                }
            }
        }
        d.pop();
        d.pop();
        d.end();
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
