package com.sqc.nuclearsq.data.client;

import com.sqc.nuclearsq.data.ScreenGrid;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class PanelDraw {
    public static final int FULL_BRIGHT = 0xF000F0;
    private static final float PX = 1 / 64f;

    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final Font font = Minecraft.getInstance().font;
    private float z;
    private int depth, lpDepth;
    private PoseStack lp;
    private java.util.List<PanelTex.Op> rec;
    private Object key;
    private boolean noWorld;

    private PanelDraw(PoseStack pose, MultiBufferSource buffers) {
        this.pose = pose;
        this.buffers = buffers;
    }

    public static PanelDraw begin(PoseStack pose, MultiBufferSource buffers, Direction facing, float depth) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, 0.5, -0.5 + depth + 0.002);
        pose.scale(PX, -PX, PX);
        return new PanelDraw(pose, buffers);
    }

    public static PanelDraw at(PoseStack pose, MultiBufferSource buffers, double x, double y, double z, float yRot) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        pose.scale(PX, -PX, PX);
        return new PanelDraw(pose, buffers);
    }

    public void end() {
        if (rec != null) PanelTex.submit(key, rec);
        rec = null;
        pose.popPose();
    }

    public boolean cached(Object key, float cw, float ch) {
        int res = key instanceof BlockEntity be ? ScreenGrid.res(be.getBlockState()) : 0;
        int mode = PanelTex.mode(key, pose.last().pose(), cw, ch, res);
        if (mode == PanelTex.DIRECT) return false;
        if (mode == PanelTex.QUAD || mode == PanelTex.QUAD_REC) {
            VertexConsumer vc = buffers.getBuffer(RenderType.text(PanelTex.entry(key).location()));
            Matrix4f m = pose.last().pose();
            vc.addVertex(m, 0, 0, z).setColor(-1).setUv(0, 1).setLight(FULL_BRIGHT);
            vc.addVertex(m, 0, ch, z).setColor(-1).setUv(0, 0).setLight(FULL_BRIGHT);
            vc.addVertex(m, cw, ch, z).setColor(-1).setUv(1, 0).setLight(FULL_BRIGHT);
            vc.addVertex(m, cw, 0, z).setColor(-1).setUv(1, 1).setLight(FULL_BRIGHT);
        }
        if (mode == PanelTex.QUAD) {
            for (; depth > 0; depth--) pose.popPose();
            pose.popPose();
            return true;
        }
        this.key = key;
        noWorld = mode == PanelTex.QUAD_REC;
        rec = new java.util.ArrayList<>();
        lp = new PoseStack();
        return false;
    }

    private void move(float x, float y, float s) {
        pose.translate(x, y, 0);
        pose.scale(s, s, 1);
        if (lp == null) return;
        lp.translate(x, y, 0);
        lp.scale(s, s, 1);
    }

    private void turn(float x, float y, float deg) {
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(deg));
        if (lp == null) return;
        lp.translate(x, y, 0);
        lp.mulPose(Axis.ZP.rotationDegrees(deg));
    }

    private void save() {
        pose.pushPose();
        if (lp == null) return;
        lp.pushPose();
        lpDepth++;
    }

    private void restore() {
        pose.popPose();
        if (lp == null || lpDepth == 0) return;
        lp.popPose();
        lpDepth--;
    }

    public void push(float x, float y, float scale) {
        save();
        depth++;
        move(x, y, scale);
    }

    public void pop() {
        restore();
        depth--;
    }

    public void layer() {
        z += 0.05f;
    }

    public void fill(float x0, float y0, float x1, float y1, int argb) {
        argb = TermKit.col(argb);
        float zz = z;
        if (rec != null) rec.add(new PanelTex.Fill(new Matrix4f(lp.last().pose()), x0, y0, x1, y1, zz, argb));
        if (noWorld) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        Matrix4f m = pose.last().pose();
        vc.addVertex(m, x0, y0, zz).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(m, x0, y1, zz).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(m, x1, y1, zz).setColor(argb).setLight(FULL_BRIGHT);
        vc.addVertex(m, x1, y0, zz).setColor(argb).setLight(FULL_BRIGHT);
    }

    public void needle(float cx, float cy, float deg, float len, float half, int argb) {
        save();
        turn(cx, cy, deg);
        fill(-half, -len, half, half, argb);
        restore();
    }

    public void tick(float cx, float cy, float deg, float r0, float r1, float half, int argb) {
        save();
        turn(cx, cy, deg);
        fill(-half, -r1, half, -r0, argb);
        restore();
    }

    public int width(Component c) {
        return font.width(c);
    }

    public void text(Component c, float x, float y, float scale, int argb) {
        argb = TermKit.tcol(argb);
        save();
        move(x, y, scale);
        draw(c.getVisualOrderText(), 0, argb);
        restore();
    }

    private void draw(FormattedCharSequence s, float x, int argb) {
        if (rec != null) {
            Matrix4f m = new Matrix4f(lp.last().pose()).translate(0, 0, z + 0.02f);
            rec.add(new PanelTex.Txt(m, s, x, argb));
        }
        if (noWorld) return;
        pose.pushPose();
        pose.translate(0, 0, z + 0.02f);
        font.drawInBatch(s, x, 0, argb, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT);
        pose.popPose();
    }

    public float textFit(Component c, float x, float y, float scale, float maxW, int argb) {
        int max = (int) (maxW / scale);
        if (font.width(c) <= max) {
            text(c, x, y, scale, argb);
            return font.width(c) * scale;
        }
        argb = TermKit.tcol(argb);
        FormattedCharSequence cut = net.minecraft.locale.Language.getInstance().getVisualOrder(
                font.substrByWidth(c, Math.max(0, max - font.width("..."))));
        save();
        move(x, y, scale);
        draw(cut, 0, argb);
        draw(Component.literal("...").getVisualOrderText(), font.width(cut), argb);
        restore();
        return maxW;
    }

    public void center(Component c, float cx, float y, float scale, float maxW, int argb) {
        float w = Math.min(font.width(c) * scale, maxW);
        textFit(c, cx - w / 2, y, scale, maxW, argb);
    }

    public void right(Component c, float xr, float y, float scale, int argb) {
        text(c, xr - font.width(c) * scale, y, scale, argb);
    }
}
