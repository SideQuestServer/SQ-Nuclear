package com.sqc.nuclearsq.portal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.portal.PortalBlockEntity;
import com.sqc.nuclearsq.portal.PortalNetwork;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class PortalRenderer implements BlockEntityRenderer<PortalBlockEntity> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/portal_sqc.png");
    private static final ResourceLocation SYM = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/portal_symbols_sqc.png");
    private static final ResourceLocation HORIZON = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/portal_horizon_sqc.png");
    private static final ResourceLocation HORIZON_GLOW = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/portal_horizon_glow_sqc.png");
    private static final int FULL_BRIGHT = 0xF000F0, GW = 24, GH = 34;
    private static final float SPEED = 0.7f, SHOWN = 1.3f;
    private final int[] light = new int[PortalMesh.GX * PortalMesh.GY * PortalMesh.GZ];

    public PortalRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public boolean shouldRenderOffScreen(PortalBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(PortalBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 3, p.getY(), p.getZ() - 3, p.getX() + 4, p.getY() + 5, p.getZ() + 4);
    }

    @Override
    public void render(PortalBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) return;
        PortalMesh mesh = PortalMesh.get();
        Direction f = be.facing(), r = f.getCounterClockWise();
        BlockPos m = be.getBlockPos();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int gx = 0; gx < PortalMesh.GX; gx++) {
            for (int gy = 0; gy < PortalMesh.GY; gy++) {
                for (int gz = 0; gz < PortalMesh.GZ; gz++) {
                    int dx = gx - 2, dz = gz - 1;
                    q.set(m.getX() + r.getStepX() * dx + f.getStepX() * dz, m.getY() + gy - 1, m.getZ() + r.getStepZ() * dx + f.getStepZ() * dz);
                    light[(gx * PortalMesh.GY + gy) * PortalMesh.GZ + gz] = LevelRenderer.getLightColor(level, q);
                }
            }
        }
        long now = level.getGameTime();
        float time = now + partial;
        int locked = be.locked(now);
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
        ps.translate(-1.5, 0, -0.5);
        PoseStack.Pose pose = ps.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        for (PortalMesh.Quad qd : mesh.quads) emit(vc, pose, qd, light[qd.cell()], packedOverlay);
        for (PortalMesh.Lamp lp : mesh.lamps) {
            boolean on = lp.index() < locked;
            for (PortalMesh.Quad qd : on ? lp.on() : lp.off()) emit(vc, pose, qd, on ? FULL_BRIGHT : light[qd.cell()], packedOverlay);
        }
        VertexConsumer sv = buffers.getBuffer(RenderType.entityCutoutNoCull(SYM));
        for (PortalMesh.Window w : mesh.windows) reel(sv, pose, w, be, time, packedOverlay);
        horizon(buffers, pose, mesh, be, time, packedOverlay);
        ps.popPose();
    }

    private static void emit(VertexConsumer vc, PoseStack.Pose pose, PortalMesh.Quad q, int light, int overlay) {
        float[] v = q.v();
        for (int i = 0; i < 4; i++) {
            vc.addVertex(pose, v[i * 5], v[i * 5 + 1], v[i * 5 + 2]).setColor(255, 255, 255, 255).setUv(v[i * 5 + 3], v[i * 5 + 4]).setOverlay(overlay)
                    .setLight(light).setNormal(pose, q.nx(), q.ny(), q.nz());
        }
    }

    static float reelPos(PortalBlockEntity be, int i, float time) {
        int st = be.state();
        if (st == PortalBlockEntity.IDLE) return be.address()[i];
        float target = be.dialed()[i];
        if (st != PortalBlockEntity.DIALING && st != PortalBlockEntity.RINGING) return target;
        float left = be.stateStart() + PortalBlockEntity.SPIN + PortalBlockEntity.STEP * i - time;
        if (left <= 0) return target;
        float d = left > 10 ? SPEED * (left - 5) : SPEED * left * left / 20f;
        return target + d;
    }

    private static void reel(VertexConsumer vc, PoseStack.Pose pose, PortalMesh.Window w, PortalBlockEntity be, float time, int overlay) {
        if (w.index() < 0 || w.index() >= PortalNetwork.LENGTH) return;
        float p = reelPos(be, w.index(), time);
        float s0 = p + 0.5f - SHOWN / 2;
        s0 = ((s0 % PortalNetwork.SYMBOLS) + PortalNetwork.SYMBOLS) % PortalNetwork.SYMBOLS;
        float s1 = s0 + SHOWN;
        float z = w.z() + 0.001f;
        if (s1 <= PortalNetwork.SYMBOLS) {
            strip(vc, pose, w.x0(), w.y0(), w.x1(), w.y1(), z, s0, s1, overlay);
        } else {
            float split = w.y1() - (PortalNetwork.SYMBOLS - s0) / SHOWN * (w.y1() - w.y0());
            strip(vc, pose, w.x0(), split, w.x1(), w.y1(), z, s0, PortalNetwork.SYMBOLS, overlay);
            strip(vc, pose, w.x0(), w.y0(), w.x1(), split, z, 0, s1 - PortalNetwork.SYMBOLS, overlay);
        }
    }

    private static void strip(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float x1, float y1, float z, float s0, float s1, int overlay) {
        float v0 = s0 / PortalNetwork.SYMBOLS, v1 = s1 / PortalNetwork.SYMBOLS;
        vc.addVertex(pose, x0, y0, z).setColor(255, 255, 255, 255).setUv(0, v1).setOverlay(overlay).setLight(FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y0, z).setColor(255, 255, 255, 255).setUv(1, v1).setOverlay(overlay).setLight(FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y1, z).setColor(255, 255, 255, 255).setUv(1, v0).setOverlay(overlay).setLight(FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x0, y1, z).setColor(255, 255, 255, 255).setUv(0, v0).setOverlay(overlay).setLight(FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }

    private static void horizon(MultiBufferSource buffers, PoseStack.Pose pose, PortalMesh mesh, PortalBlockEntity be, float time, int overlay) {
        int st = be.state();
        boolean open = st == PortalBlockEntity.OPEN || st == PortalBlockEntity.INCOMING;
        float reach, kaw = 0, flash = 0, spin = 0;
        if (open) {
            float t = time - be.stateStart();
            float o = Mth.clamp(t / 8f, 0f, 1f);
            reach = 1 - (1 - o) * (1 - o);
            if (t < PortalBlockEntity.KAWOOSH) {
                float k = Mth.clamp(t / PortalBlockEntity.KAWOOSH, 0f, 1f);
                kaw = Mth.sin((float) Math.PI * k) * 3.2f;
                flash = (1 - k) * (1 - k);
            }
        } else {
            float t = time - be.closeStart();
            if (t < 0 || t >= PortalBlockEntity.CLOSE_TICKS) return;
            float k = t / PortalBlockEntity.CLOSE_TICKS;
            reach = 1 - k;
            spin = k * 4;
            flash = k * 0.6f;
        }
        if (reach <= 0.01f) return;
        float cx = (mesh.hx0 + mesh.hx1) / 2, cy = (mesh.hy0 + mesh.hy1) / 2, hw = (mesh.hx1 - mesh.hx0) / 2, hh = (mesh.hy1 - mesh.hy0) / 2;
        float maxd = Mth.sqrt(hw * hw + hh * hh), front = reach * (maxd + 0.3f);
        float s1x = 0.45f * Mth.cos(time * 0.031f), s1y = 0.55f * Mth.sin(time * 0.027f);
        float s2x = 0.5f * Mth.cos(time * -0.023f + 2.1f), s2y = 0.4f * Mth.sin(time * 0.037f + 1.3f);
        float[][][] g = new float[GW + 1][GH + 1][];
        for (int i = 0; i <= GW; i++) {
            for (int j = 0; j <= GH; j++) {
                float u = i / (float) GW * 2 - 1, v = j / (float) GH * 2 - 1;
                float rr = Mth.sqrt(u * u + v * v) / Mth.SQRT_OF_TWO;
                float border = Math.min(1 - Math.abs(u), 1 - Math.abs(v));
                float edge = Math.min(1f, border * 8);
                float w1 = Mth.sin(rr * 22 - time * 0.35f);
                float d1 = Mth.sqrt((u - s1x) * (u - s1x) + (v - s1y) * (v - s1y));
                float d2 = Mth.sqrt((u - s2x) * (u - s2x) + (v - s2y) * (v - s2y));
                float w2 = Mth.sin(d1 * 19 - time * 0.5f), w3 = Mth.sin(d2 * 15 - time * 0.42f);
                float wave = w1 * 0.5f + w2 * 0.3f + w3 * 0.2f;
                float dist = Mth.sqrt(u * hw * u * hw + v * hh * v * hh);
                float fade = Mth.clamp((front - dist) / 0.3f, 0f, 1f);
                float ring = reach < 1 ? Math.max(0, 1 - Math.abs(front - 0.15f - dist) / 0.25f) : 0;
                float swirl = (float) Math.atan2(v, u);
                float bq = Math.max(0, 1 - rr * rr / 0.5f);
                float bulge = bq * Mth.sqrt(bq) * (1 + 0.12f * Mth.sin(swirl * 6 + time * 0.9f));
                float dz = edge * fade * (0.022f * wave + kaw * bulge);
                float ang = time * 0.02f + (1 - rr) * (1.2f + spin);
                float a = u * hw / 3f * 0.95f, b = v * hh / 3f * 0.95f;
                float tu = 0.5f + (Mth.cos(ang) * a - Mth.sin(ang) * b) * 0.5f, tv = 0.5f + (Mth.sin(ang) * a + Mth.cos(ang) * b) * 0.5f;
                float ang2 = -time * 0.034f + (1 - rr) * 2.2f;
                float a2 = a * 1.3f, b2 = b * 1.3f;
                float gu = 0.5f + (Mth.cos(ang2) * a2 - Mth.sin(ang2) * b2) * 0.5f + time * 0.0015f, gv = 0.5f + (Mth.sin(ang2) * a2 + Mth.cos(ang2) * b2) * 0.5f;
                float rim = Math.max(0, 1 - border * 7);
                float core = Math.max(0, 1 - rr * 3.5f);
                float lum = Mth.clamp(0.74f + 0.16f * wave + 0.22f * rim + 0.2f * core + flash * 0.6f + ring * 0.3f, 0f, 1f);
                float gl = Mth.clamp(0.45f + 0.35f * (0.5f + 0.5f * w2) + 0.9f * rim * rim + flash * 1.2f + kaw * bulge * 0.4f + ring * 1.4f, 0f, 1.6f) * fade;
                g[i][j] = new float[] {cx + u * hw, cy + v * hh, mesh.hz + dz, tu, tv, gu, gv, lum, gl, fade};
            }
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(HORIZON));
        for (int i = 0; i < GW; i++) {
            for (int j = 0; j < GH; j++) {
                if (g[i][j][9] + g[i + 1][j][9] + g[i + 1][j + 1][9] + g[i][j + 1][9] <= 0) continue;
                float[][] c = {g[i][j], g[i + 1][j], g[i + 1][j + 1], g[i][j + 1]};
                for (float[] p : c) {
                    int l = (int) (255 * p[7]);
                    vc.addVertex(pose, p[0], p[1], p[2]).setColor((int) (l * 0.9f), (int) (l * 0.96f), l, (int) (228 * p[9])).setUv(p[3], p[4]).setOverlay(overlay).setLight(FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                }
            }
        }
        VertexConsumer gc = buffers.getBuffer(RenderType.eyes(HORIZON_GLOW));
        for (int side = 0; side < 2; side++) {
            float off = side == 0 ? 0.004f : -0.004f;
            for (int i = 0; i < GW; i++) {
                for (int j = 0; j < GH; j++) {
                    float[][] c = side == 0 ? new float[][] {g[i][j], g[i + 1][j], g[i + 1][j + 1], g[i][j + 1]} : new float[][] {g[i][j + 1], g[i + 1][j + 1], g[i + 1][j], g[i][j]};
                    for (float[] p : c) {
                        int l = (int) Math.min(255, 160 * p[8]);
                        gc.addVertex(pose, p[0], p[1], p[2] + off).setColor(l, l, l, 255).setUv(p[5], p[6]).setOverlay(overlay).setLight(FULL_BRIGHT).setNormal(pose, 0, 0, side == 0 ? 1 : -1);
                    }
                }
            }
        }
    }
}
