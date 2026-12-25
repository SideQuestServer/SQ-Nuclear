package com.sqc.nuclearsq.undead.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.undead.UndeadHazard;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class HazardRenderer extends EntityRenderer<UndeadHazard> {
    private static final ResourceLocation PUDDLE = UndeadModel.id("textures/entity/undead/puddle.png");
    private static final float LAYER_STEP = 0.0003f;
    private static final RenderType LAYERED = RenderType.create("nuclearsq_puddle", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(PUDDLE, false, false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .setOverlayState(RenderStateShard.OVERLAY)
                    .createCompositeState(true));

    HazardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(UndeadHazard e) {
        return PUDDLE;
    }

    @Override
    public void render(UndeadHazard e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (e.kind() != UndeadHazard.PUDDLE) return;
        float t = e.tickCount + pt, r = UndeadHazard.PUDDLE_RADIUS * (0.35f + 0.65f * Mth.sqrt(Math.min(1, t / 8))), a = Mth.clamp((UndeadHazard.LIFE[UndeadHazard.PUDDLE] - t) / 20, 0, 1);
        ps.pushPose();
        ps.translate(0, Math.floorMod(e.getId(), 64) * LAYER_STEP, 0);
        ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
        VertexConsumer vc = buf.getBuffer(LAYERED);
        float[][] c = {{-r, -r, 0, 0}, {-r, r, 0, 1}, {r, r, 1, 1}, {r, -r, 1, 0}};
        for (float[] v : c) vc.addVertex(ps.last(), v[0], 0.032f, v[1]).setColor(255, 255, 255, (int) (255 * a)).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), 0, 1, 0);
        ps.popPose();
    }
}
