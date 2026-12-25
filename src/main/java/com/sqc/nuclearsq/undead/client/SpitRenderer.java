package com.sqc.nuclearsq.undead.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.undead.SpitProjectile;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class SpitRenderer extends EntityRenderer<SpitProjectile> {
    private static final ResourceLocation SLIME = UndeadModel.id("textures/entity/undead/slime.png");
    private static final int SIDES = 8, STEPS = 4;

    SpitRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.12f;
    }

    @Override
    public ResourceLocation getTextureLocation(SpitProjectile e) {
        return SLIME;
    }

    @Override
    public void render(SpitProjectile e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        super.render(e, yaw, pt, ps, buf, light);
        Vec3 here = new Vec3(Mth.lerp(pt, e.xOld, e.getX()), Mth.lerp(pt, e.yOld, e.getY()), Mth.lerp(pt, e.zOld, e.getZ()));
        List<Vec3> line = new ArrayList<>();
        line.add(Vec3.ZERO);
        for (Vec3 p : e.trail) if (p.distanceToSqr(here) > 0.01) line.add(p.subtract(here));
        if (line.size() < 2) line.add(e.getDeltaMovement().scale(-0.6));
        int n = (line.size() - 1) * STEPS;
        float time = (e.tickCount + pt) * 0.35f;
        ps.pushPose();
        ps.translate(0, 0.15, 0);
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(SLIME));
        Vec3[] last = null, lastN = null;
        for (int i = 0; i <= n; i++) {
            int a = Math.min(line.size() - 2, i / STEPS);
            float f = i / (float) STEPS - a, u = i / (float) n;
            Vec3 c = line.get(a).lerp(line.get(a + 1), f), dir = line.get(a + 1).subtract(line.get(a)).normalize();
            Vec3 side = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(dir);
            float r = (i == 0 ? 0.02f : 0.13f * Mth.sqrt(Math.min(1, u * 7)) * (1 - u * 0.85f)) * (0.75f + 0.35f * Mth.sin(u * 17 + time) + 0.15f * Mth.sin(u * 41 - time * 1.7f));
            Vec3[] ring = new Vec3[SIDES + 1], normal = new Vec3[SIDES + 1];
            for (int k = 0; k <= SIDES; k++) {
                float w = k % SIDES * Mth.TWO_PI / SIDES;
                normal[k] = side.scale(Mth.cos(w)).add(up.scale(Mth.sin(w)));
                ring[k] = c.add(normal[k].scale(r * (1 + 0.25f * Mth.sin(w * 2 + u * 9))));
            }
            if (last != null) for (int k = 0; k < SIDES; k++) {
                float v0 = (i - 1) / (float) n * 2, v1 = u * 2;
                vertex(vc, ps, last[k], lastN[k], k / (float) SIDES, v0, light);
                vertex(vc, ps, last[k + 1], lastN[k + 1], (k + 1) / (float) SIDES, v0, light);
                vertex(vc, ps, ring[k + 1], normal[k + 1], (k + 1) / (float) SIDES, v1, light);
                vertex(vc, ps, ring[k], normal[k], k / (float) SIDES, v1, light);
            }
            last = ring;
            lastN = normal;
        }
        ps.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack ps, Vec3 p, Vec3 n, float u, float v, int light) {
        vc.addVertex(ps.last(), (float) p.x, (float) p.y, (float) p.z).setColor(255, 255, 255, 235).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), (float) n.x, (float) n.y, (float) n.z);
    }
}
