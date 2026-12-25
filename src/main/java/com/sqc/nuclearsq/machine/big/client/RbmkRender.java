package com.sqc.nuclearsq.machine.big.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.data.client.PanelDraw;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkDesk;
import com.sqc.nuclearsq.machine.big.RbmkLayout;
import com.sqc.nuclearsq.machine.big.RbmkPlant;
import com.sqc.nuclearsq.machine.client.RbmkScreen;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

public final class RbmkRender {
    private static final float TOP = 160f / 16f;
    private static final int PLATE = 0xFF8C9398, HOLE = 0xFF0A0B0C, BROKEN = 0xFF2A1E18;
    private static final int[] RING = {0, 0xFF2B2F33, 0xFFEDEFF0, 0xFFF2D23C, 0xFFD8352B, 0xFF3B7FE0};
    private static final float[] RING_D = {0, 7.0f, 7.6f, 8.2f, 8.8f, 9.4f};

    private RbmkRender() {}

    public static void render(BigMachineBlockEntity be, int rot, PoseStack pose, MultiBufferSource buffers, int light, long time) {
        if (be.machine().isRbmkPool()) {
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
            pose.translate(-0.5, 0, -0.5);
            pool(be.poolView(), pose, buffers, light, time);
            pose.popPose();
            return;
        }
        byte[] v = be.rbmkView();
        RbmkCore.Layout c = RbmkCore.forView(v.length);
        if (v.length < c.N * 3) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.translate(-0.5, 0, -0.5);
        if (be.machine().isRbmk()) {
            caps(c, v, pose, buffers, light);
            if (be.rbmkJump() < 0) heads(be, c, v, be.rbmkSink(), pose, buffers, light, time);
            else jump(c, v, time - be.rbmkJump() + net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), be.rbmkJump(), pose, buffers, light);
        }
        else {
            RbmkLayout L = RbmkLayout.of(be.machine());
            RbmkDesk.View dv = be.rbmkDeskView();
            if (L.hasScreen(RbmkLayout.SCR_MAP)) {
                region(L, pose, L.screenRegion(RbmkLayout.SCR_MAP));
                map(L, c, v, dv, pose, buffers, time);
                pose.popPose();
            }
            if (dv != null) {
                if (L.hasScreen(RbmkLayout.SCR_KEYS)) {
                    region(L, pose, L.screenRegion(RbmkLayout.SCR_KEYS));
                    keys(c, v, dv, pose, buffers, light);
                    pose.popPose();
                }
                RbmkDeskScreens.render(L, v, dv, pose, buffers, time, FarPanels.far(be.getBlockPos()));
            }
        }
        pose.popPose();
    }

    public static void region(RbmkLayout L, PoseStack pose, int r) {
        float[] a = L.aff;
        int o = Math.max(0, r) * 12;
        Matrix4f m = new Matrix4f(a[o], a[o + 3], a[o + 6], 0, a[o + 1], a[o + 4], a[o + 7], 0, a[o + 2], a[o + 5], a[o + 8], 0, a[o + 9], a[o + 10], a[o + 11], 1);
        pose.pushPose();
        pose.last().pose().mul(m);
        pose.last().normal().mul(new org.joml.Matrix3f(m));
    }

    private static void caps(RbmkCore.Layout c, byte[] v, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        Matrix4f m = pose.last().pose();
        for (int i = 0; i < c.N; i++) {
            int type = v[i * 3] & 7;
            if (type == RbmkCore.EMPTY) continue;
            float cx = c.DX[i] + 0.5f, cz = c.CENTER_Z + c.DZ[i] + 0.5f;
            float h = 6.5f / 16f;
            if (type == RbmkCore.BROKEN) {
                quad(vc, m, cx - h, cz - h, cx + h, cz + h, TOP + 0.002f, BROKEN, light);
                disc(vc, m, cx, cz, 0f, 3.5f / 16f, TOP + 0.004f, HOLE, light);
                continue;
            }
            quad(vc, m, cx - h, cz - h, cx + h, cz + h, TOP + 0.002f, PLATE, light);
            disc(vc, m, cx, cz, 2.2f / 16f, RING_D[type] / 32f, TOP + 0.004f, RING[type], light);
            disc(vc, m, cx, cz, 0f, 2.2f / 16f, TOP + 0.004f, HOLE, light);
        }
    }

    private record Column(int light, java.util.Map<RenderType, ?> head, java.util.Map<RenderType, ?> body) {}

    private static final Column[] COLUMNS = new Column[RbmkCore.BROKEN + 1];

    private static Column column(int kind, int light) {
        Column c = COLUMNS[kind];
        if (c == null || c.light != light) {
            java.util.List<net.minecraft.world.level.block.state.BlockState> st = com.sqc.nuclearsq.machine.big.RbmkInsertBlock.states(kind == RbmkCore.BROKEN ? RbmkCore.FUEL : kind);
            c = COLUMNS[kind] = new Column(light, record(st.get(0), light), record(st.get(1), light));
        }
        return c;
    }

    private static java.util.Map<RenderType, ?> record(net.minecraft.world.level.block.state.BlockState st, int light) {
        return BakedMachines.recordRaw((ps, bufs) -> net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(st, ps, bufs, light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null));
    }

    public static void insert(int kind, int cells, PoseStack pose, MultiBufferSource buffers, int light) {
        Column c = column(kind, light);
        for (int k = 0; k < cells; k++) {
            pose.pushPose();
            pose.translate(0, -k, 0);
            BakedMachines.replayRaw(k == 0 ? c.head : c.body, pose, buffers);
            pose.popPose();
        }
    }

    private static void jump(RbmkCore.Layout c, byte[] v, float t, long start, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        int[] src = sources(c, v);
        for (int i = 0; i < c.N; i++) {
            if ((v[i * 3] & 7) == RbmkCore.EMPTY) continue;
            float h = 4.5f / 16f, cx = c.DX[i] + 0.5f, cz = c.CENTER_Z + c.DZ[i] + 0.5f;
            if (RbmkCore.hop(c, i, t) > 0f || (v[i * 3] & 7) == RbmkCore.BROKEN) quad(vc, pose.last().pose(), cx - h, cz - h, cx + h, cz + h, TOP + 0.045f, 0xFFFF8A2A, 0xF000F0);
        }
        for (int i = 0; i < c.N; i++) {
            int type = v[i * 3] & 7;
            if (type == RbmkCore.EMPTY) continue;
            rod(c, i, type, Math.max(RbmkCore.hop(c, i, t), RbmkCore.loose(c, v, src, i, Math.floorMod(start, 72000L) + t)), pose, buffers, light);
        }
    }

    private static void rod(RbmkCore.Layout c, int i, int type, float up, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(c.DX[i], TOP - 14f / 16f + up, c.CENTER_Z + c.DZ[i]);
        insert(type, Math.min(com.sqc.nuclearsq.machine.big.RbmkInsert.CELLS, 1 + Mth.ceil(up)), pose, buffers, light);
        pose.popPose();
    }

    private static final java.util.Map<byte[], int[]> SOURCES = new java.util.WeakHashMap<>();

    private static int[] sources(RbmkCore.Layout c, byte[] v) {
        return SOURCES.computeIfAbsent(v, k -> RbmkCore.sources(c, k));
    }

    private record Heads(int[] key, java.util.Map<RenderType, ?> recs) {}

    private static final java.util.Map<BigMachineBlockEntity, Heads> HEADS = new java.util.WeakHashMap<>();

    private static void heads(BigMachineBlockEntity be, RbmkCore.Layout c, byte[] v, long[] sink, PoseStack pose, MultiBufferSource buffers, int light, long time) {
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        float now = time + net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float rest = TOP - 14f / 16f;
        int[] key = new int[c.N + 1], src = sources(c, v);
        key[c.N] = light;
        for (int i = 0; i < c.N; i++) {
            int type = v[i * 3] & 7;
            boolean moving = i < sink.length && sink[i] - now > 0f;
            key[i] = type == RbmkCore.EMPTY || src[i] >= 0 || moving ? -1 : type;
        }
        Heads hd = HEADS.get(be);
        if (hd == null || !java.util.Arrays.equals(hd.key, key)) {
            hd = new Heads(key, BakedMachines.recordRaw((ps, bufs) -> {
                for (int i = 0; i < c.N; i++) {
                    if (key[i] < 0) continue;
                    ps.pushPose();
                    ps.translate(c.DX[i], rest, c.CENTER_Z + c.DZ[i]);
                    dispatcher.renderSingleBlock(com.sqc.nuclearsq.machine.big.RbmkInsertBlock.states(key[i]).get(0), ps, bufs, light,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
                    ps.popPose();
                }
            }));
            HEADS.put(be, hd);
        }
        BakedMachines.replayRaw(hd.recs, pose, buffers);
        float loose = Math.floorMod(time, 72000L) + now - time;
        for (int i = 0; i < c.N; i++) {
            int type = v[i * 3] & 7;
            if (type == RbmkCore.EMPTY) continue;
            float left = i < sink.length ? sink[i] - now : 0f;
            if (src[i] >= 0 && (left <= 0f || type == RbmkCore.BROKEN)) rod(c, i, type, RbmkCore.loose(c, v, src, i, loose), pose, buffers, light);
            if (type == RbmkCore.BROKEN) continue;
            java.util.List<net.minecraft.world.level.block.state.BlockState> st = com.sqc.nuclearsq.machine.big.RbmkInsertBlock.states(type);
            int x = c.DX[i], z = c.CENTER_Z + c.DZ[i];
            if (left <= 0f) continue;
            float p = 1f - Math.min(1f, left / RbmkCore.SINK_TICKS);
            float bottom = TOP - (st.size() - 1 + 14f / 16f) * p;
            for (int k = 0; k < st.size(); k++) {
                pose.pushPose();
                pose.translate(x, bottom + st.size() - 1 - k, z);
                dispatcher.renderSingleBlock(st.get(k), pose, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                        net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
                pose.popPose();
            }
        }
    }

    public static void plantRod(BigMachineBlockEntity be, int rot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        RbmkPlant p = be.rbmkPlant();
        if (p == null || p.anim() == RbmkPlant.ANIM_NONE || p.carry() == null || be.getLevel() == null) return;
        float t = p.animTime(be.getLevel().getGameTime(), partialTick);
        float lift = RbmkPlant.lift(p.anim(), true, t), up = RbmkPlant.upright(p.anim(), true, t);
        java.util.List<net.minecraft.world.level.block.state.BlockState> st = com.sqc.nuclearsq.machine.big.RbmkInsertBlock.states(p.carry().kind());
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.translate(-0.5, 0, -0.5);
        pose.translate(0, (lift - 1f) * 40f / 16f, 0);
        pose.rotateAround(Axis.ZP.rotationDegrees(90f * (1f - up)), 68.5f / 16f, 4f, 0f);
        for (int i = 0; i < st.size(); i++) {
            pose.pushPose();
            pose.translate(4, 4 + st.size() - 1 - i, 1);
            dispatcher.renderSingleBlock(st.get(i), pose, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                    net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void pool(byte[] v, PoseStack pose, MultiBufferSource buffers, int light, long time) {
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        Matrix4f m = pose.last().pose();
        float top = 155.2f / 16f, h = 6.5f / 16f;
        int n = (int) Math.round(Math.sqrt(v.length)), ax = (n + 2) / 2;
        for (int i = 0; i < Math.min(v.length, n * n); i++) {
            int b = v[i] & 0xFF, type = b & 7;
            if (type == RbmkCore.EMPTY) continue;
            float cx = i % n + 1 - ax + 0.5f, cz = i / n + 1 + 0.5f;
            boolean broken = (b & 16) != 0, hot = (b & 8) != 0;
            quad(vc, m, cx - h, cz - h, cx + h, cz + h, top, broken ? BROKEN : PLATE, light);
            disc(vc, m, cx, cz, 2.2f / 16f, RING_D[type] / 32f, top + 0.002f, RING[type], light);
            disc(vc, m, cx, cz, 0f, 2.2f / 16f, top + 0.002f, HOLE, light);
            int lamp = hot ? ((time / 10) % 2 == 0 ? 0xFFFF4040 : 0xFF601010) : 0xFF43E88D;
            quad(vc, m, cx + 4f / 16f, cz - 7.6f / 16f, cx + 6f / 16f, cz - 6.4f / 16f, top + 0.35f / 16f, lamp, 0xF000F0);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1, float y, int c, int light) {
        vc.addVertex(m, x0, y, z0).setColor(c).setLight(light);
        vc.addVertex(m, x0, y, z1).setColor(c).setLight(light);
        vc.addVertex(m, x1, y, z1).setColor(c).setLight(light);
        vc.addVertex(m, x1, y, z0).setColor(c).setLight(light);
    }

    private static void disc(VertexConsumer vc, Matrix4f m, float cx, float cz, float r0, float r1, float y, int c, int light) {
        int n = 16;
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
            float s0 = (float) Math.sin(a0), c0 = (float) Math.cos(a0), s1 = (float) Math.sin(a1), c1 = (float) Math.cos(a1);
            vc.addVertex(m, cx + c0 * r0, y, cz + s0 * r0).setColor(c).setLight(light);
            vc.addVertex(m, cx + c0 * r1, y, cz + s0 * r1).setColor(c).setLight(light);
            vc.addVertex(m, cx + c1 * r1, y, cz + s1 * r1).setColor(c).setLight(light);
            vc.addVertex(m, cx + c1 * r0, y, cz + s1 * r0).setColor(c).setLight(light);
        }
    }

    private static final float KEY_Y = 21.72f / 16f, KEY_STEP = 1.3f / 16f, KEY_H = 0.4f / 16f;

    private static void keys(RbmkCore.Layout kl, byte[] v, RbmkDesk.View dv, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        Matrix4f m = pose.last().pose();
        for (int i = 0; i < kl.N; i++) {
            int type = v[i * 3] & 7;
            float ks = KEY_STEP * RbmkCore.SMALL.HALF / kl.HALF, cx = 0.5f + kl.DX[i] * ks, cz = (29f + 8f) / 16f + kl.DZ[i] * ks;
            boolean sel = dv.sel.get(i);
            int c = sel ? 0xFFFFE24A : switch (type) {
                case RbmkCore.FUEL -> 0xFFB8BEC2;
                case RbmkCore.CONTROL -> 0xFF8A7A2C;
                case RbmkCore.SCRAM -> 0xFF8A2C26;
                case RbmkCore.SENSOR -> 0xFF2C548A;
                case RbmkCore.BROKEN -> 0xFF6A206A;
                case RbmkCore.GRAPHITE -> 0xFF2E3236;
                default -> 0xFF5A5F62;
            };
            float kh = KEY_H * RbmkCore.SMALL.HALF / kl.HALF;
            quad(vc, m, cx - kh, cz - kh, cx + kh, cz + kh, KEY_Y, c, sel ? 0xF000F0 : light);
        }
    }

    private static void map(RbmkLayout L, RbmkCore.Layout cl, byte[] v, RbmkDesk.View dv, PoseStack pose, MultiBufferSource buffers, long time) {
        float[] sc = L.scr;
        int so = RbmkLayout.SCR_MAP * 6;
        float k = RbmkCore.SMALL.HALF / (float) cl.HALF, half = L.mapg[0], step = L.mapg[1] * k, lamp = L.mapg[2] * k;
        PanelDraw d = PanelDraw.at(pose, buffers, sc[so + 1], sc[so + 2], sc[so + 3], 180);
        int view = dv == null ? 0 : dv.pos("rot.1.0"), filter = dv == null ? 0 : dv.pos("rot.0.4");
        if (dv != null && !dv.sel.isEmpty()) {
            for (int i = dv.sel.nextSetBit(0); i >= 0 && i < cl.N; i = dv.sel.nextSetBit(i + 1)) {
                float u = (half - cl.DX[i] * step) * 4, w = (half - cl.DZ[i] * step) * 4, hh = lamp * 2 + 1.2f;
                d.fill(u - hh, w - hh, u + hh, w + hh, 0xFFFFE24A);
            }
            d.layer();
        }
        for (int i = 0; i < cl.N; i++) {
            int b = v[i * 3] & 0xFF, type = b & 7;
            boolean fuel = (b & 8) != 0;
            float temp = (v[i * 3 + 1] & 0xFF) * 8f;
            int rod = v[i * 3 + 2] & 0xFF;
            float u = (half - cl.DX[i] * step) * 4, w = (half - cl.DZ[i] * step) * 4, hh = lamp * 2;
            boolean rodType = type == RbmkCore.CONTROL || type == RbmkCore.SCRAM;
            boolean dim = filter == 1 && dv != null && !dv.sel.get(i) || filter == 2 && !rodType;
            int c = switch (type) {
                case RbmkCore.GRAPHITE -> 0xFF2E3236;
                case RbmkCore.FUEL -> !fuel ? 0xFF9AA2A6 : view == 2 && dv != null ? burnColor(i < dv.burn.length ? dv.burn[i] : 0) : view == 1 ? 0xFF6A7074 : heat(temp);
                case RbmkCore.CONTROL -> 0xFFF2D23C;
                case RbmkCore.SCRAM -> 0xFFE0443A;
                case RbmkCore.SENSOR -> 0xFF4A8CE8;
                case RbmkCore.BROKEN -> (time / 10) % 2 == 0 ? 0xFFFF40FF : 0xFF300030;
                default -> 0xFF5A5F62;
            };
            if (dim) c = (c & 0xFEFEFE) >> 1 | 0xFF000000;
            d.fill(u - hh, w - hh, u + hh, w + hh, c);
            if (type == RbmkCore.CONTROL || type == RbmkCore.SCRAM) {
                d.layer();
                float len = (hh * 2 - 2 * k) * Mth.clamp(rod, 0, 100) / 100f;
                d.fill(u - k, w - hh + k, u + k, w - hh + k + len, 0xFFFFFFFF);
            }
        }
        d.end();
    }

    private static int burnColor(byte b) {
        int p = Mth.clamp(b, 0, 100);
        int r = 255 - p * 2, g = 60 + p * 19 / 10;
        return 0xFF000000 | r << 16 | g << 8 | 0x40;
    }

    private static int heat(float t) {
        return RbmkScreen.heatColor(t);
    }
}
