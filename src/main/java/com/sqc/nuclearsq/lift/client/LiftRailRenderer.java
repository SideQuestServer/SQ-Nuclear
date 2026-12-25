package com.sqc.nuclearsq.lift.client;

import java.util.List;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.lift.LiftDriveBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class LiftRailRenderer implements BlockEntityRenderer<LiftDriveBlockEntity> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block/lift_rail_sqc");
    private static final ResourceLocation WEB = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block/lift_rail_web_sqc");
    private static final double FLANGE = 5 / 16.0, THICK = 2 / 16.0, STEM = 1 / 16.0;

    public LiftRailRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(LiftDriveBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        List<BlockPos> chain = be.chain();
        if (chain.size() < 2 || be.getLevel() == null) return;
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(TEX);
        TextureAtlasSprite web = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WEB);
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        BlockPos origin = be.getBlockPos();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 1; i < chain.size(); i++) {
            Vec3 a = Vec3.atCenterOf(chain.get(i - 1).subtract(origin)), b = Vec3.atCenterOf(chain.get(i).subtract(origin));
            Vec3 d = b.subtract(a);
            double len = d.length();
            if (len <= 1.0e-3) continue;
            Vec3 dir = d.scale(1 / len);
            Vec3 ref = Math.abs(dir.y) > 0.99 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
            Vec3 u = dir.cross(ref).normalize(), v = dir.cross(u).normalize();
            double from = 0, to = len;
            for (double s = from; s < to - 1.0e-4; s += 1) {
                double e = Math.min(to, s + 1);
                Vec3 p0 = a.add(dir.scale(s)), p1 = a.add(dir.scale(e));
                Vec3 mid = a.add(dir.scale(Math.max(Math.min(0.75, len / 2), Math.min(len - Math.min(0.75, len / 2), (s + e) / 2))));
                m.set(origin.getX() + mid.x, origin.getY() + mid.y, origin.getZ() + mid.z);
                int l = LevelRenderer.getLightColor(be.getLevel(), m);
                float len1 = (float) (e - s);
                box(vc, ps, p0, p1, u, v, -FLANGE, FLANGE, FLANGE - THICK, FLANGE, sprite, web, true, len1, l);
                box(vc, ps, p0, p1, u.scale(-1), v.scale(-1), -FLANGE, FLANGE, FLANGE - THICK, FLANGE, sprite, web, true, len1, l);
                box(vc, ps, p0, p1, u, v, -STEM, STEM, -(FLANGE - THICK), FLANGE - THICK, web, web, false, len1, l);
            }
        }
    }

    private static void box(VertexConsumer vc, PoseStack ps, Vec3 p0, Vec3 p1, Vec3 u, Vec3 v, double u0, double u1, double v0, double v1,
            TextureAtlasSprite outer, TextureAtlasSprite side, boolean flange, float len, int light) {
        face(vc, ps, p0, p1, v, v1, u.scale(-1), -u1, -u0, flange ? outer : side, flange ? 3 : 0, flange ? 13 : 16, len, light);
        face(vc, ps, p0, p1, v.scale(-1), -v0, u, u0, u1, side, 0, 16, len, light);
        face(vc, ps, p0, p1, u, u1, v, v0, v1, side, 0, 16, len, light);
        face(vc, ps, p0, p1, u.scale(-1), -u0, v.scale(-1), -v1, -v0, side, 0, 16, len, light);
    }

    private static void face(VertexConsumer vc, PoseStack ps, Vec3 p0, Vec3 p1, Vec3 n, double dist, Vec3 side, double a, double b, TextureAtlasSprite sp,
            float ua, float ub, float len, int light) {
        Vec3 o = n.scale(dist), sa = side.scale(a), sb = side.scale(b);
        float u0 = sp.getU(ua / 16f), u1 = sp.getU(ub / 16f), v0 = sp.getV0(), v1 = sp.getV(len);
        PoseStack.Pose pose = ps.last();
        Vector3f nn = new Vector3f((float) n.x, (float) n.y, (float) n.z);
        vertex(vc, pose, p0.add(o).add(sa), u0, v0, light, nn);
        vertex(vc, pose, p0.add(o).add(sb), u1, v0, light, nn);
        vertex(vc, pose, p1.add(o).add(sb), u1, v1, light, nn);
        vertex(vc, pose, p1.add(o).add(sa), u0, v1, light, nn);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, int light, Vector3f n) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }

    @Override
    public boolean shouldRenderOffScreen(LiftDriveBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(LiftDriveBlockEntity be) {
        AABB box = new AABB(be.getBlockPos());
        for (BlockPos p : be.chain()) box = box.minmax(new AABB(p));
        return box;
    }
}
