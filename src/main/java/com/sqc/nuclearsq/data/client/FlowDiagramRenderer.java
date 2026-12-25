package com.sqc.nuclearsq.data.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.FlowDiagramBlock;
import com.sqc.nuclearsq.data.FlowDiagramBlockEntity;
import com.sqc.nuclearsq.data.ScreenGrid;
import com.sqc.nuclearsq.machine.big.BigPortKind;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

public class FlowDiagramRenderer implements BlockEntityRenderer<FlowDiagramBlockEntity> {
    private static final int GLASS = 0xFF040A06, BOX = 0xFF0C1E12, EDGE = 0xFF22B04E, GREEN = 0xFF41FF7A, DIM = 0xFF136B30;
    private static final int AMBER = 0xFFFFB23A, RED = 0xFFFF4A3E, GREY = 0xFF5A6066, TEXT = 0xFFD8F5E0;

    public FlowDiagramRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(FlowDiagramBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(FlowDiagramBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p).inflate(FlowDiagramBlock.MAX_W, FlowDiagramBlock.MAX_H, FlowDiagramBlock.MAX_W);
    }

    public static int kindColor(int kind) {
        BigPortKind[] k = BigPortKind.values();
        if (kind < 0 || kind >= k.length) return GREEN;
        return switch (k[kind]) {
            case COOLANT, PRIMARY -> 0xFFFF6A4A;
            case WET_STEAM -> 0xFFB8C4CC;
            case STEAM -> 0xFFF2F4F6;
            case WATER, BIG_WATER -> 0xFF3A8CFF;
            case FEEDWATER -> 0xFF7FD0FF;
            case GAS -> 0xFF3FD8C8;
            case ACID -> 0xFFC8E83A;
            default -> GREEN;
        };
    }

    private static int stateColor(int state) {
        return switch (state) {
            case DataSource.OK -> GREEN;
            case DataSource.WARN -> AMBER;
            case DataSource.ALARM -> RED;
            default -> GREY;
        };
    }

    private static void hline(PanelDraw d, float x0, float x1, float y, float w, int c) {
        d.fill(Math.min(x0, x1) - w, y - w, Math.max(x0, x1) + w, y + w, c);
    }

    private static void vline(PanelDraw d, float x, float y0, float y1, float w, int c) {
        d.fill(x - w, Math.min(y0, y1) - w, x + w, Math.max(y0, y1) + w, c);
    }

    private static void dots(PanelDraw d, float[] pts, float phase, float w, int c) {
        float step = 6, at = phase;
        for (int i = 0; i + 3 < pts.length; i += 2) {
            float x0 = pts[i], y0 = pts[i + 1], x1 = pts[i + 2], y1 = pts[i + 3];
            float len = Math.abs(x1 - x0) + Math.abs(y1 - y0);
            for (; at < len; at += step) {
                float f = len == 0 ? 0 : at / len, x = x0 + (x1 - x0) * f, y = y0 + (y1 - y0) * f;
                d.fill(x - w, y - w, x + w, y + w, c);
            }
            at -= len;
        }
    }

    @Override
    public void render(FlowDiagramBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow()) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (be.getLevel() == null) return;
        ScreenGrid.Layout l = FlowDiagramBlock.layout(be.getLevel(), be.getBlockPos());
        float depth = be.getBlockState().getBlock() instanceof FlowDiagramBlock b && b.panel ? 3 / 16f : 1f;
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
        List<FlowDiagramBlockEntity.Node> nodes = be.nodes();
        float ts = Math.min(0.45f, 0.3f + 0.025f * Math.min(l.w(), l.h()));
        d.textFit(Component.translatable("data.nuclearsq.flow_diagram.title"), 5, 4, ts, cw * 0.7f, GREEN);
        if (!be.net() || nodes.isEmpty()) {
            d.textFit(Component.translatable(be.net() ? "data.nuclearsq.flow_diagram.none" : "data.nuclearsq.screen.no_signal"),
                    6, 8 + 9 * ts / 0.35f, 0.4f, cw - 12, AMBER);
            d.pop();
            d.end();
            return;
        }
        List<FlowDiagramBlockEntity.Edge> edges = be.edges();
        int cols = Math.max(1, be.layers()), rows = Math.max(1, be.rows());
        float top = 8 + 9 * ts / 0.35f, lanes = Math.min(edges.size(), 6) * 3 + 4;
        float colW = (cw - 12) / cols, rowH = (ch - top - 6 - lanes) / rows;
        float bw = Math.min(colW * 0.6f, 60), bh = Math.min(rowH * 0.6f, 16);
        float[] bx = new float[nodes.size()], by = new float[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            FlowDiagramBlockEntity.Node n = nodes.get(i);
            bx[i] = 6 + colW * n.layer() + (colW - bw) / 2;
            by[i] = top + rowH * n.row() + (rowH - bh) / 2;
        }
        float laneY = top + rowH * rows + 2, w = 0.5f, phase = (be.getLevel().getGameTime() % 30) / 5f;
        int lane = 0;
        for (FlowDiagramBlockEntity.Edge e : edges) {
            int c = kindColor(e.kind());
            int a = e.from(), b = e.to();
            float[] pts;
            if (nodes.get(b).layer() > nodes.get(a).layer()) {
                float x0 = bx[a] + bw, y0 = by[a] + bh / 2, x1 = bx[b], y1 = by[b] + bh / 2, mx = x0 + Math.min(4, (x1 - x0) / 2);
                if (nodes.get(b).layer() > nodes.get(a).layer() + 1) mx = x0 + (colW - bw) / 2;
                pts = new float[] {x0, y0, mx, y0, mx, y1, x1 - 2.5f, y1};
            } else {
                float ly = laneY + (lane++ % 6) * 3;
                float x0 = bx[a] + bw * 0.7f, y0 = by[a] + bh, x1 = bx[b] + bw * 0.3f, y1 = by[b] + bh;
                pts = new float[] {x0, y0, x0, ly, x1, ly, x1, y1 + 2.5f};
            }
            for (int i = 0; i + 3 < pts.length; i += 2) {
                if (pts[i + 1] == pts[i + 3]) hline(d, pts[i], pts[i + 2], pts[i + 1], w, dimmed(c));
                else vline(d, pts[i], pts[i + 1], pts[i + 3], w, dimmed(c));
            }
            d.layer();
            if (e.flow() > 0) dots(d, pts, phase, w * 1.2f, c);
            float ex = pts[pts.length - 2], ey = pts[pts.length - 1];
            boolean up = pts[pts.length - 3] != ex;
            if (!up) {
                for (int k = 0; k < 3; k++) d.fill(ex + k * 0.8f, ey - 1.6f + k * 0.55f, ex + k * 0.8f + 0.8f, ey + 1.6f - k * 0.55f, c);
            } else {
                for (int k = 0; k < 3; k++) d.fill(ex - 1.6f + k * 0.55f, ey - k * 0.8f - 0.8f, ex + 1.6f - k * 0.55f, ey - k * 0.8f, c);
            }
            if (e.flow() > 0 && rowH > 10) {
                float lx = (pts[0] + pts[2]) / 2, lyy = pts[1] - 3.2f;
                if (up) lx = pts[2] + 1.5f;
                d.textFit(Component.literal(e.flow() + " mB/t"), lx, up ? pts[3] - 3.4f : lyy, 0.24f, colW, c);
            }
            d.layer();
        }
        for (int i = 0; i < nodes.size(); i++) {
            FlowDiagramBlockEntity.Node n = nodes.get(i);
            d.fill(bx[i], by[i], bx[i] + bw, by[i] + bh, EDGE);
            d.layer();
            d.fill(bx[i] + 0.4f, by[i] + 0.4f, bx[i] + bw - 0.4f, by[i] + bh - 0.4f, BOX);
            d.layer();
            d.fill(bx[i] + 0.4f, by[i] + 0.4f, bx[i] + 1.8f, by[i] + bh - 0.4f, stateColor(n.state()));
            float s = Math.min(0.32f, bh / 22f);
            d.textFit(n.name(), bx[i] + 2.6f, by[i] + (bh - 8 * s) / 2, s, bw - 3.4f, TEXT);
        }
        d.right(Component.literal(nodes.size() + " / " + edges.size()), cw - 5, 4, ts * 0.8f, DIM);
        d.pop();
        d.end();
    }

    private static int dimmed(int c) {
        return 0xFF000000 | ((c >> 1) & 0x7F7F7F);
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
