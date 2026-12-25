package com.sqc.nuclearsq.data.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.CoreMap;
import com.sqc.nuclearsq.data.CoreMapBlock;
import com.sqc.nuclearsq.data.CoreMapBlockEntity;
import com.sqc.nuclearsq.data.DataEntry;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

public class CoreMapRenderer implements BlockEntityRenderer<CoreMapBlockEntity> {
    private static final int GLASS = 0xFF040A06, GREEN = 0xFF41FF7A, DIM = 0xFF136B30, AMBER = 0xFFFFB23A, RED = 0xFFFF4A3E;
    private static final int COLD = 0xFF0B3A6B, ROD = 0xFFD8DEE4, SENSOR = 0xFF4AD8FF, GRAPHITE = 0xFF2A2F33, EMPTY = 0xFF0C0F11;
    private static final int BROKEN = 0xFFB040FF, CELL_BG = 0xFF101518, SPENT = 0xFF3A1A10, DRIVE = 0xFFFFD84A;

    public CoreMapRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(CoreMapBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(CoreMapBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p).inflate(CoreMapBlock.MAX_W, CoreMapBlock.MAX_H, CoreMapBlock.MAX_W);
    }

    private static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    public static int heat(float h) {
        if (h < 0.5f) return mix(COLD, GREEN, h / 0.5f);
        if (h < 0.75f) return mix(GREEN, AMBER, (h - 0.5f) / 0.25f);
        return mix(AMBER, RED, (h - 0.75f) / 0.25f);
    }

    @Override
    public void render(CoreMapBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow()) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (be.getLevel() == null) return;
        ScreenGrid.Layout l = CoreMapBlock.layout(be.getLevel(), be.getBlockPos());
        float depth = be.getBlockState().getBlock() instanceof CoreMapBlock b && b.panel ? 3 / 16f : 1f;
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
        CoreMap m = be.map();
        if (m == null) {
            d.textFit(Component.translatable(be.net() ? "data.nuclearsq.core_map.none" : "data.nuclearsq.screen.no_signal"), 6, 6, 0.4f, cw - 12, AMBER);
            d.pop();
            d.end();
            return;
        }
        float ts = Math.min(0.45f, 0.3f + 0.025f * Math.min(l.w(), l.h()));
        d.textFit(be.name(), 5, 4, ts, cw * 0.6f, DataEntry.color(be.state()));
        d.right(Component.translatable("gui.nuclearsq.core_map.view." + be.view()), cw - 5, 4, ts, DIM);
        float top = 6 + 9 * ts / 0.35f, bottom = ch - 4 - 8 * ts / 0.35f;
        float size = Math.min(cw - 10, bottom - top), cell = size / m.side();
        float ox = (cw - size) / 2, oy = top + (bottom - top - size) / 2;
        for (int i = 0; i < m.size(); i++) {
            float x0 = ox + m.x()[i] * cell, y0 = oy + m.z()[i] * cell, g = Math.max(0.3f, cell * 0.08f);
            cell(d, be.view(), m, i, x0 + g, y0 + g, x0 + cell - g, y0 + cell - g);
        }
        legend(d, be.view(), 5, ch - 3 - 8 * ts / 0.35f, cw - 10, ts * 0.85f);
        d.pop();
        d.end();
    }

    private static void cell(PanelDraw d, int view, CoreMap m, int i, float x0, float y0, float x1, float y1) {
        int t = m.type()[i];
        float h = m.heat()[i], r = m.rod()[i], f = m.fuel()[i];
        if (t == CoreMap.BROKEN) {
            d.fill(x0, y0, x1, y1, BROKEN);
            return;
        }
        if (t == CoreMap.EMPTY) {
            d.fill(x0, y0, x1, y1, EMPTY);
            return;
        }
        if (view == CoreMapBlockEntity.RODS) {
            boolean rod = t == CoreMap.CONTROL || t == CoreMap.SCRAM || (t == CoreMap.FUEL && m.fuelRods());
            d.fill(x0, y0, x1, y1, rod ? CELL_BG : t == CoreMap.GRAPHITE ? GRAPHITE : mix(CELL_BG, GRAPHITE, 0.5f));
            if (rod) {
                d.layer();
                int c = t == CoreMap.SCRAM ? RED : t == CoreMap.CONTROL ? ROD : DRIVE;
                d.fill(x0, y0, x1, y0 + (y1 - y0) * r, c);
            }
            return;
        }
        int c = switch (t) {
            case CoreMap.FUEL -> view == CoreMapBlockEntity.FUEL ? (f <= 0 ? SPENT : mix(DIM, GREEN, f)) : heat(h);
            case CoreMap.CONTROL -> mix(GRAPHITE, ROD, 0.35f + 0.65f * r);
            case CoreMap.SCRAM -> mix(GRAPHITE, RED, 0.35f + 0.65f * r);
            case CoreMap.SENSOR -> SENSOR;
            default -> GRAPHITE;
        };
        d.fill(x0, y0, x1, y1, c);
    }

    private static void legend(PanelDraw d, int view, float x, float y, float w, float s) {
        int[] colors = switch (view) {
            case CoreMapBlockEntity.FUEL -> new int[] {GREEN, DIM, SPENT};
            case CoreMapBlockEntity.RODS -> new int[] {ROD, RED, DRIVE};
            default -> new int[] {COLD, GREEN, RED};
        };
        float step = w / colors.length;
        for (int k = 0; k < colors.length; k++) {
            float lx = x + k * step;
            d.fill(lx, y + 0.5f, lx + 3, y + 3.5f, colors[k]);
            d.textFit(Component.translatable("data.nuclearsq.core_map.legend." + view + "." + k), lx + 4.5f, y, s, step - 6, DIM);
        }
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
