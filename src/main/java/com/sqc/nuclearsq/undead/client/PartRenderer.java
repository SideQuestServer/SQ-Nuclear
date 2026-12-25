package com.sqc.nuclearsq.undead.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.undead.ThrownPart;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class PartRenderer extends EntityRenderer<ThrownPart> {
    PartRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.15f;
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownPart e) {
        return UndeadModel.id("textures/entity/undead/thrower_" + (e.variant() & 3) + ".png");
    }

    @Override
    public void render(ThrownPart e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        super.render(e, yaw, pt, ps, buf, light);
        UndeadModel m = UndeadModel.model("thrower");
        int k = Mth.clamp(e.part(), 0, UndeadRenderer.PARTS.length - 1);
        ps.pushPose();
        ps.translate(0, 0.08, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.mulPose(Axis.XP.rotation(e.lying() ? 1.5f : Mth.lerp(pt, e.spinO, e.spin)));
        ps.scale(-m.scale, -m.scale, m.scale);
        UndeadRenderer.part(buf.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(e))), m, ps.last().pose(), k, 0, light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
