package com.sqc.nuclearsq.extractor.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.extractor.VacuumHopperBlockEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

public class VacuumHopperRenderer implements BlockEntityRenderer<VacuumHopperBlockEntity> {
    private static final float[] LAMP_X = {0f, 1.5f, 3f, 0f, 1.5f}, LAMP_Y = {0f, 0f, 0f, -1.5f, -1.5f};

    public VacuumHopperRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(VacuumHopperBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction f = be.facing();
        pose.pushPose();
        if (f != Direction.DOWN) Parts.face(pose, f);
        Parts.lit(pose, buffers, be.powered() ? ExtractorClient.STATUS_OFF : ExtractorClient.STATUS_ON, 0f, 0f);
        for (int i = 0; i < VacuumHopperBlockEntity.FILTER_SLOTS; i++)
            if (!be.filters().getItem(i).isEmpty()) Parts.lit(pose, buffers, ExtractorClient.HOPPER_LAMP, LAMP_X[i], LAMP_Y[i]);
        pose.popPose();
    }
}
