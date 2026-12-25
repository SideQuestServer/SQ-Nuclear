package com.sqc.nuclearsq.extractor.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.extractor.ItemExtractorBlockEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class ItemExtractorRenderer implements BlockEntityRenderer<ItemExtractorBlockEntity> {
    private static final float[][] SWING = {{0f, 0f}, {2f, 75f}, {4f, 62f}, {6.4f, 70f}, {10f, 25f}, {12f, -14f}, {14f, 9f}, {16f, -5f}, {18f, 2f}, {20f, 0f}};
    private static final float[] LAMP_X = {0f, 1.75f, 3.5f, 5.25f};
    private static final float PIVOT_X = 8f / 16f, PIVOT_Y = 10.5f / 16f, PIVOT_Z = 9.375f / 16f, STAGGER = 1.2f;

    public ItemExtractorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    static float swing(float t) {
        if (t <= 0f || t >= SWING[SWING.length - 1][0]) return 0f;
        for (int i = 1; i < SWING.length; i++) {
            if (t <= SWING[i][0]) {
                float a = (t - SWING[i - 1][0]) / (SWING[i][0] - SWING[i - 1][0]);
                return SWING[i - 1][1] + (SWING[i][1] - SWING[i - 1][1]) * a;
            }
        }
        return 0f;
    }

    @Override
    public void render(ItemExtractorBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        float t = be.getLevel().getGameTime() - be.animStart() + partial;
        pose.pushPose();
        Parts.face(pose, be.facing());
        Parts.lit(pose, buffers, be.output() ? ExtractorClient.MODE_OUT : ExtractorClient.MODE_IN, 0f, 0f);
        for (int i = 0; i < ItemExtractorBlockEntity.FILTER_SLOTS; i++)
            if (!be.filters().getItem(i).isEmpty()) Parts.lit(pose, buffers, ExtractorClient.LAMP, LAMP_X[i % 4], i < 4 ? 0f : -1f);
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(i * 2f / 16f + PIVOT_X, PIVOT_Y, PIVOT_Z);
            pose.mulPose(Axis.XP.rotationDegrees(swing(t - i * STAGGER)));
            pose.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);
            Parts.draw(pose, buffers, ExtractorClient.FLAP, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
