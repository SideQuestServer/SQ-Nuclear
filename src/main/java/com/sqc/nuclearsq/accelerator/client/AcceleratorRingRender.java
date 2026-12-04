package com.sqc.nuclearsq.accelerator.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.accelerator.AcceleratorMesh;
import com.sqc.nuclearsq.accelerator.AcceleratorSegmentBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class AcceleratorRingRender {
    private static final ResourceLocation RING = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/accelerator_ring.png");
    private static final float[][] CORNERS = { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, 1 } };

    private AcceleratorRingRender() {}

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        AcceleratorSegmentBlockEntity.clientRing = null;
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        AcceleratorSegmentBlockEntity.Ring ring = AcceleratorSegmentBlockEntity.clientRing;
        ClientLevel level = Minecraft.getInstance().level;
        if (ring == null || level == null || !ring.dimension().equals(level.dimension().location().toString())) return;
        AcceleratorMesh mesh = AcceleratorMesh.get();
        float s = (float) (ring.diameter() / mesh.outer);
        BlockPos c = ring.center();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(c.getX() + 0.5 - cam.x, c.getY() - cam.y, c.getZ() + 0.5 - cam.z);
        poseStack.scale(s, s, s);
        PoseStack.Pose pose = poseStack.last();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutout(RING);
        VertexConsumer vc = buffers.getBuffer(type);
        double r = mesh.radius * s, y = (mesh.centerY + mesh.halfY) * s + 1;
        for (int k = 0; k < AcceleratorMesh.SEGMENTS; k++) {
            double a = k * AcceleratorMesh.STEP;
            int raw = LevelRenderer.getLightColor(level, c.offset((int) Math.round(Math.cos(a) * r), (int) y, (int) Math.round(Math.sin(a) * r)));
            int light = LightTexture.pack(Math.max(LightTexture.block(raw), 12), LightTexture.sky(raw));
            for (AcceleratorMesh.Face f : mesh.part(k)) {
                float u0 = f.leg() ? 0.5f : 0f;
                float[] q = f.xyz(), n = f.normal();
                for (int j = 0; j < 4; j++) {
                    vc.addVertex(pose, q[j * 3], q[j * 3 + 1], q[j * 3 + 2]).setColor(-1).setUv(u0 + CORNERS[j][0] * 0.5f, CORNERS[j][1])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n[0], n[1], n[2]);
                }
            }
        }
        poseStack.popPose();
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
        buffers.endBatch(type);
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
    }
}
