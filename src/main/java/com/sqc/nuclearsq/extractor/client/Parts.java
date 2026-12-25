package com.sqc.nuclearsq.extractor.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.data.ModelData;

final class Parts {
    private Parts() {}

    static final float LIFT = 0.003f;

    static void face(PoseStack pose, Direction d) {
        float yaw = switch (d) {
            case EAST -> 90f;
            case SOUTH -> 180f;
            case WEST -> 270f;
            default -> 0f;
        };
        pose.translate(0.5f, 0f, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.translate(-0.5f, 0f, -0.5f);
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, ModelResourceLocation id, int light) {
        Minecraft mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null,
                mc.getModelManager().getModel(id), 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
    }

    static void lit(PoseStack pose, MultiBufferSource buffers, ModelResourceLocation id, float dx, float dy) {
        pose.pushPose();
        pose.translate(dx / 16f, dy / 16f, -LIFT);
        draw(pose, buffers, id, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
