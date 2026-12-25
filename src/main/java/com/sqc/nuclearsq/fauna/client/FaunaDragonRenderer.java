package com.sqc.nuclearsq.fauna.client;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

final class FaunaDragonRenderer extends EntityRenderer<EnderDragon> {
    private static final ResourceLocation DISSOLVE = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon_exploding.png");
    private final FaunaModel<EnderDragon> model = new FaunaModel<>(FaunaKind.ENDER_DRAGON);
    private final EnderDragonRenderer plain;

    FaunaDragonRenderer(EntityRendererProvider.Context ctx, EnderDragonRenderer plain) {
        super(ctx);
        this.plain = plain;
        shadowRadius = FaunaKind.ENDER_DRAGON.shadow;
    }

    private boolean own(EnderDragon e) {
        return FaunaLibrary.active(FaunaKind.ENDER_DRAGON.id) && model.shape(e) != null;
    }

    @Override
    public ResourceLocation getTextureLocation(EnderDragon e) {
        return own(e) ? model.shape(e).texture : plain.getTextureLocation(e);
    }

    @Override
    public void render(EnderDragon e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (!own(e)) {
            plain.render(e, yaw, pt, ps, buf, light);
            return;
        }
        ps.pushPose();
        float turn = (float) e.getLatencyPos(7, pt)[0], rise = (float) (e.getLatencyPos(5, pt)[1] - e.getLatencyPos(10, pt)[1]);
        ps.mulPose(Axis.YP.rotationDegrees(-turn));
        ps.rotateAround(Axis.XP.rotationDegrees(Mth.clamp(rise * 10, -60, 60)), 0, 2, 0);
        ps.translate(0, 0, 1);
        ps.scale(-1, -1, 1);
        ps.translate(0, -1.501f, 0);
        model.setupAnim(e, 0, 0, e.tickCount + pt, 0, 0);
        ResourceLocation skin = model.pose.shape.texture;
        int overlay = OverlayTexture.pack(0, e.hurtTime > 0);
        if (e.dragonDeathTime > 0) {
            float gone = e.dragonDeathTime / 200f;
            model.renderToBuffer(ps, buf.getBuffer(RenderType.dragonExplosionAlpha(DISSOLVE)), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(Mth.floor(gone * 255), -1));
            model.renderToBuffer(ps, buf.getBuffer(RenderType.entityDecal(skin)), light, overlay, -1);
        } else model.renderToBuffer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(skin)), light, overlay, -1);
        if (model.pose.shape.mesh.filled[FaunaMesh.GLOW]) model.draw(ps, buf.getBuffer(RenderType.eyes(model.pose.shape.glow)), FaunaMesh.GLOW, light, OverlayTexture.NO_OVERLAY, -1);
        if (e.dragonDeathTime > 0) {
            float done = (e.dragonDeathTime + pt) / 200;
            ps.pushPose();
            ps.translate(0, -1, -2);
            rays(ps, done, buf.getBuffer(RenderType.dragonRays()));
            rays(ps, done, buf.getBuffer(RenderType.dragonRaysDepth()));
            ps.popPose();
        }
        ps.popPose();
        if (e.nearestCrystal != null) {
            ps.pushPose();
            EnderDragonRenderer.renderCrystalBeams((float) (e.nearestCrystal.getX() - Mth.lerp(pt, e.xo, e.getX())),
                    (float) (e.nearestCrystal.getY() - Mth.lerp(pt, e.yo, e.getY())) + EndCrystalRenderer.getY(e.nearestCrystal, pt),
                    (float) (e.nearestCrystal.getZ() - Mth.lerp(pt, e.zo, e.getZ())), pt, e.tickCount, ps, buf, light);
            ps.popPose();
        }
        super.render(e, yaw, pt, ps, buf, light);
    }

    private static void rays(PoseStack ps, float done, VertexConsumer vc) {
        ps.pushPose();
        float fade = Math.min(done > 0.8f ? (done - 0.8f) / 0.2f : 0, 1);
        int inner = FastColor.ARGB32.colorFromFloat(1 - fade, 1, 1, 1), outer = 0xFF00FF;
        RandomSource r = RandomSource.create(432);
        for (int n = Mth.floor((done + done * done) / 2 * 60); n > 0; n--) {
            ps.mulPose(new Quaternionf().rotationXYZ(r.nextFloat() * Mth.TWO_PI, r.nextFloat() * Mth.TWO_PI, r.nextFloat() * Mth.TWO_PI)
                    .rotateXYZ(r.nextFloat() * Mth.TWO_PI, r.nextFloat() * Mth.TWO_PI, r.nextFloat() * Mth.TWO_PI + done * Mth.HALF_PI));
            float length = r.nextFloat() * 20 + 5 + fade * 10, width = r.nextFloat() * 2 + 1 + fade * 2, side = 0.8660254f * width;
            PoseStack.Pose at = ps.last();
            float[][] ends = {{-side, -0.5f * width}, {side, -0.5f * width}, {0, width}};
            for (int i = 0; i < 3; i++) {
                float[] a = ends[i], b = ends[(i + 1) % 3];
                vc.addVertex(at, 0, 0, 0).setColor(inner);
                vc.addVertex(at, a[0], length, a[1]).setColor(outer);
                vc.addVertex(at, b[0], length, b[1]).setColor(outer);
            }
        }
        ps.popPose();
    }
}
