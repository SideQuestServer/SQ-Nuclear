package com.sqc.nuclearsq.fauna.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.Vec3;

final class FaunaBeam {
    private FaunaBeam() {}

    private static final RenderType BEAM = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/entity/guardian_beam.png"));

    static void draw(Guardian e, LivingEntity target, float pt, PoseStack ps, MultiBufferSource buf) {
        float eye = e.getEyeHeight(), age = e.getClientSideAttackTime() + pt, spin = -age * 0.075f, load = e.getAttackAnimationScale(pt);
        Vec3 way = target.getPosition(pt).add(0, target.getBbHeight() * 0.5, 0).subtract(e.getPosition(pt).add(0, eye, 0));
        float length = (float) way.length();
        way = way.normalize();
        load *= load;
        int color = 0xFF000000 | 64 + (int) (load * 191) << 16 | 32 + (int) (load * 191) << 8 | 128 - (int) (load * 64);
        ps.pushPose();
        ps.translate(0, eye, 0);
        ps.mulPose(Axis.YP.rotation(Mth.HALF_PI - (float) Math.atan2(way.z, way.x)));
        ps.mulPose(Axis.XP.rotation((float) Math.acos(way.y)));
        PoseStack.Pose at = ps.last();
        VertexConsumer vc = buf.getBuffer(BEAM);
        float v = age * 0.5f % 1 - 1, v2 = length * 2.5f + v;
        for (int i = 0; i < 2; i++) {
            float a = spin + i * Mth.HALF_PI, x = Mth.cos(a) * 0.2f, z = Mth.sin(a) * 0.2f;
            put(vc, at, -x, length, -z, color, 0.4999f, v2);
            put(vc, at, -x, 0, -z, color, 0.4999f, v);
            put(vc, at, x, 0, z, color, 0, v);
            put(vc, at, x, length, z, color, 0, v2);
        }
        float shift = e.tickCount % 2 == 0 ? 0.5f : 0;
        for (int i = 0; i < 4; i++) {
            float a = spin + (i + 0.5f) * Mth.HALF_PI;
            put(vc, at, Mth.cos(a) * 0.282f, length, Mth.sin(a) * 0.282f, color, i == 0 || i == 3 ? 1 : 0.5f, shift + (i < 2 ? 0.5f : 0));
        }
        ps.popPose();
    }

    private static void put(VertexConsumer vc, PoseStack.Pose at, float x, float y, float z, int color, float u, float v) {
        vc.addVertex(at, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(at, 0, 1, 0);
    }
}
