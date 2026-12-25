package com.sqc.nuclearsq.charging.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.charging.ChargingBays;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class ChargingLights {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/charging_station_lights.png");
    private static final float[][] BAYS = {{14, 0.5f}, {2, 0.5f}, {14, 10}, {2, 10}};
    private static final float OUT = 0.15f;
    private static final int ITEM_DIST = 32, LIGHT_DIST = 96;

    private ChargingLights() {}

    public static void render(BigMachineBlockEntity be, int rot, BlockPos off, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        double dist = NuclearClientConfig.cameraDistSq(be.getBlockPos());
        if (dist > LIGHT_DIST * LIGHT_DIST) return;
        pose.pushPose();
        pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.pushPose();
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
        int v = be.bays().state() * 10;
        front(vc, pose.last(), -3, 19, 19, 29, 15.5f - OUT, 0, v, 22, v + 10);
        strip(vc, pose.last(), -2, 18, 29.5f, 31, 14, 15, v);
        strip(vc, pose.last(), -1, 17, 12.5f, 13.5f, -7.5f, -6, v);
        pose.popPose();
        if (dist <= ITEM_DIST * ITEM_DIST) for (int i = 0; i < ChargingBays.BAYS; i++) {
            ItemStack stack = be.bays().items().getStackInSlot(i);
            if (stack.isEmpty()) continue;
            pose.pushPose();
            pose.translate(BAYS[i][0] / 16, 18.8 / 16, BAYS[i][1] / 16);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.6f, 0.6f, 0.6f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), i);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void strip(VertexConsumer vc, PoseStack.Pose p, float x0, float x1, float y0, float y1, float z0, float z1, int v) {
        float a = x0 - OUT, b = x1 + OUT, c = y0 - OUT, d = y1 + OUT, e = z0 - OUT;
        front(vc, p, a, b, c, d, e, 24, v, 28, v + 2);
        quad(vc, p, 0, 1, 0, 24, v, 28, v + 1, b, d, z1, a, d, z1, a, d, e, b, d, e);
        quad(vc, p, 1, 0, 0, 24, v + 1, 28, v + 2, b, d, z1, b, d, e, b, c, e, b, c, z1);
        quad(vc, p, -1, 0, 0, 24, v + 1, 28, v + 2, a, d, e, a, d, z1, a, c, z1, a, c, e);
    }

    private static void front(VertexConsumer vc, PoseStack.Pose p, float x0, float x1, float y0, float y1, float z, float u0, float v0, float u1, float v1) {
        quad(vc, p, 0, 0, -1, u0, v0, u1, v1, x1, y1, z, x0, y1, z, x0, y0, z, x1, y0, z);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, float nx, float ny, float nz, float u0, float v0, float u1, float v1, float... c) {
        for (int k = 3; k >= 0; k--) {
            vc.addVertex(p, c[k * 3], c[k * 3 + 1], c[k * 3 + 2]).setColor(-1).setUv((k == 0 || k == 3 ? u0 : u1) / 32f, (k < 2 ? v0 : v1) / 32f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, nx, ny, nz);
        }
    }
}
