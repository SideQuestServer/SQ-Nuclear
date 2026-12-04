package com.sqc.nuclearsq.accelerator.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.accelerator.AcceleratorSegmentBlockEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public class AcceleratorRenderer extends GeoBlockRenderer<AcceleratorSegmentBlockEntity> {
    public AcceleratorRenderer(BlockEntityRendererProvider.Context context) {
        super(new AcceleratorGeoModel());
    }

    @Override
    public void preRender(PoseStack poseStack, AcceleratorSegmentBlockEntity be, BakedGeoModel model, MultiBufferSource bufferSource,
                          VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        model.getBone("panel").ifPresent(b -> b.setHidden(!be.panel()));
        super.preRender(poseStack, be, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }

    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
        AcceleratorSegmentBlockEntity be = getAnimatable();
        if (be == null || be.diameter() == 0) return;
        poseStack.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - be.angle())));
    }

    @Override
    public AABB getRenderBoundingBox(AcceleratorSegmentBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(3);
    }

    @Override
    public boolean shouldRenderOffScreen(AcceleratorSegmentBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }
}
