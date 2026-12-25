package com.sqc.nuclearsq.data.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.RadiationMapBlock;
import com.sqc.nuclearsq.data.RadiationMapBlockEntity;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

public class RadiationMapRenderer implements BlockEntityRenderer<RadiationMapBlockEntity> {
    private static final int GLASS = 0xFF040A06, GRID = 0xFF0E2416, GREEN = 0xFF41FF7A, DIM = 0xFF136B30, MID = 0xFF22B04E;
    private static final int AMBER = 0xFFFFB23A, RED = 0xFFFF4A3E, HERE = 0xFFD8DEE4;

    public RadiationMapRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(RadiationMapBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(RadiationMapBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p).inflate(RadiationMapBlock.MAX_W, RadiationMapBlock.MAX_H, RadiationMapBlock.MAX_W);
    }

    public static int color(RadiationMapBlockEntity.Point p) {
        if (p.threshold() <= 0) return GREEN;
        double f = p.rate() / p.threshold();
        return f >= 1 ? RED : f >= 0.25 ? AMBER : GREEN;
    }

    @Override
    public void render(RadiationMapBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow()) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (be.getLevel() == null) return;
        ScreenGrid.Layout l = RadiationMapBlock.layout(be.getLevel(), be.getBlockPos());
        float depth = be.getBlockState().getBlock() instanceof RadiationMapBlock b && b.panel ? 3 / 16f : 1f;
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
        List<RadiationMapBlockEntity.Point> pts = be.points();
        float ts = Math.min(0.45f, 0.3f + 0.025f * Math.min(l.w(), l.h()));
        d.textFit(Component.translatable("data.nuclearsq.radiation_map.title"), 5, 4, ts, cw * 0.5f, GREEN);
        if (!be.net() || pts.isEmpty()) {
            d.textFit(Component.translatable(be.net() ? "data.nuclearsq.radiation_map.none" : "data.nuclearsq.screen.no_signal"),
                    6, 8 + 9 * ts / 0.35f, 0.4f, cw - 12, AMBER);
            d.pop();
            d.end();
            return;
        }
        RadiationMapBlockEntity.Point hot = be.hottest();
        d.right(Component.literal(RadiationMapBlockEntity.usv(hot.rate())), cw - 5, 4, ts, color(hot));
        BlockPos here = be.getBlockPos();
        int minX = here.getX(), maxX = here.getX(), minZ = here.getZ(), maxZ = here.getZ();
        for (RadiationMapBlockEntity.Point p : pts) {
            minX = Math.min(minX, p.pos().getX());
            maxX = Math.max(maxX, p.pos().getX());
            minZ = Math.min(minZ, p.pos().getZ());
            maxZ = Math.max(maxZ, p.pos().getZ());
        }
        float top = 6 + 9 * ts / 0.35f, px0 = 8, px1 = cw - 8, py0 = top + 4, py1 = ch - 8;
        float spanX = Math.max(8, maxX - minX), spanZ = Math.max(8, maxZ - minZ);
        float scale = Math.min((px1 - px0) / spanX, (py1 - py0) / spanZ);
        float cx = (px0 + px1) / 2 - (minX + maxX) / 2f * scale, cz = (py0 + py1) / 2 - (minZ + maxZ) / 2f * scale;
        d.fill(px0 - 2, py0 - 2, px1 + 2, py1 + 2, 0xFF050E08);
        d.layer();
        for (int g = 1; g < 8; g++) {
            float gx = px0 + (px1 - px0) * g / 8f, gy = py0 + (py1 - py0) * g / 8f;
            d.fill(gx - 0.2f, py0, gx + 0.2f, py1, GRID);
            d.fill(px0, gy - 0.2f, px1, gy + 0.2f, GRID);
        }
        d.right(Component.literal("N"), px1, py0, 0.3f, DIM);
        d.layer();
        float hx = cx + (here.getX() + 0.5f) * scale, hz = cz + (here.getZ() + 0.5f) * scale;
        d.fill(hx - 1.2f, hz - 0.3f, hx + 1.2f, hz + 0.3f, HERE);
        d.fill(hx - 0.3f, hz - 1.2f, hx + 0.3f, hz + 1.2f, HERE);
        long time = be.getLevel().getGameTime();
        boolean label = l.w() * l.h() >= 4;
        for (RadiationMapBlockEntity.Point p : pts) {
            float x = cx + (p.pos().getX() + 0.5f) * scale, z = cz + (p.pos().getZ() + 0.5f) * scale;
            int c = color(p);
            if (p.alarm() && (time / 10) % 2 == 0) d.fill(x - 3.2f, z - 3.2f, x + 3.2f, z + 3.2f, 0xFF5A1410);
            d.layer();
            d.fill(x - 1.8f, z - 1.8f, x + 1.8f, z + 1.8f, c);
            if (label) d.textFit(Component.literal(RadiationMapBlockEntity.usv(p.rate())), x + 2.6f, z - 1.6f, 0.26f, 40, MID);
        }
        d.pop();
        d.end();
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
