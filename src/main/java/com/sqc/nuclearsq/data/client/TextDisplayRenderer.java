package com.sqc.nuclearsq.data.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.ScreenGrid;
import com.sqc.nuclearsq.data.TextDisplayBlock;
import com.sqc.nuclearsq.data.TextDisplayBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.AABB;

public class TextDisplayRenderer implements BlockEntityRenderer<TextDisplayBlockEntity> {
    private static final int DIM = 0xFF136B30, AMBER = 0xFFFFB23A;
    private static final String GAP = "      ";

    public TextDisplayRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(TextDisplayBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(TextDisplayBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p).inflate(TextDisplayBlock.MAX_W, TextDisplayBlock.MAX_H, TextDisplayBlock.MAX_W);
    }

    private static int width(Font f, String s, Style st) {
        return f.width(Component.literal(s).withStyle(st));
    }

    @Override
    public void render(TextDisplayBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow()) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (be.getLevel() == null) return;
        ScreenGrid.Layout l = TextDisplayBlock.layout(be.getLevel(), be.getBlockPos());
        float depth = be.getBlockState().getBlock() instanceof TextDisplayBlock b && b.panel ? 3 / 16f : 1f;
        PanelDraw d = PanelDraw.begin(pose, buffers, be.getBlockState().getValue(DataPanelBlock.FACING), depth);
        if (!l.origin().equals(be.getBlockPos())) {
            d.end();
            return;
        }
        float cw = l.w() * 64, ch = l.h() * 64;
        List<Component> lines = be.shown();
        boolean scroll = be.mode() == TextDisplayBlockEntity.MODE_SCROLL && !lines.isEmpty();
        d.push(0, -(l.h() - 1) * 64, 1);
        if (!scroll && d.cached(be, cw, ch)) return;
        d.fill(2, 2, cw - 2, ch - 2, be.bgColor());
        d.layer();
        Font font = Minecraft.getInstance().font;
        Style st = be.style();
        int fg = be.fgColor();
        float s = TextDisplayBlockEntity.SCALE[be.size()], pad = 4, vw = cw - 2 * pad;
        if (lines.isEmpty()) {
            boolean noNet = be.source() == TextDisplayBlockEntity.SOURCE_NET && !be.net();
            d.center(Component.translatable(noNet ? "data.nuclearsq.screen.no_signal" : "data.nuclearsq.text_display.empty"), cw / 2, ch / 2 - 3, 0.4f, vw,
                    noNet ? AMBER : DIM);
        } else if (!scroll) {
            float lh = 10 * s;
            if (lh * lines.size() > ch - 2 * pad) {
                s = (ch - 2 * pad) / (10f * lines.size());
                lh = 10 * s;
            }
            float y = (ch - lh * lines.size()) / 2;
            for (Component c : lines) {
                Component t = Component.empty().withStyle(st).append(c);
                int w = font.width(t);
                float ls = w * s > vw ? vw / Math.max(1, w) : s;
                d.text(t, (cw - w * ls) / 2, y + (lh - 9 * ls) / 2 + ls, ls, fg);
                y += lh;
            }
        } else {
            StringBuilder b = new StringBuilder();
            for (Component c : lines) {
                if (b.length() > 0) b.append(GAP);
                b.append(c.getString());
            }
            String str = b.toString();
            float maxS = (ch - 2 * pad) / 9f;
            if (s > maxS) s = maxS;
            int total = width(font, str, st);
            float view = vw / s;
            double t = (be.getLevel().getGameTime() + partialTick) * 1.2;
            float o = (float) (t % (total + view));
            float x0 = view - o;
            int start = 0;
            if (x0 < 0) {
                while (start < str.length() && width(font, str.substring(0, start), st) < -x0) start++;
                x0 += width(font, str.substring(0, start), st);
            }
            String rest = str.substring(start);
            String shown = font.getSplitter().plainHeadByWidth(rest, Math.max(0, (int) (view - x0)), st);
            if (!shown.isEmpty()) d.text(Component.literal(shown).withStyle(st), pad + x0 * s, (ch - 9 * s) / 2, s, fg);
        }
        d.pop();
        d.end();
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
