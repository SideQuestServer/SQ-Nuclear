package com.sqc.nuclearsq.robotics.pet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.robotics.pet.BallSqueakPayload;
import com.sqc.nuclearsq.robotics.pet.RoboBallEntity;
import com.sqc.nuclearsq.robotics.pet.RoboPetRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class RoboBallClient {
    private RoboBallClient() {}

    private static final float MODEL = 0.625f;
    private static boolean down;

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RoboPetRegistry.BALL_ENTITY.get(), Renderer::new);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!Minecraft.getInstance().options.keyAttack.isDown()) down = false;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        var p = Minecraft.getInstance().player;
        if (!event.isAttack() || p == null || p.isSpectator() || !p.getMainHandItem().is(RoboPetRegistry.BALL)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!down) PacketDistributor.sendToServer(new BallSqueakPayload());
        down = true;
    }

    private static final class Renderer extends EntityRenderer<RoboBallEntity> {
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            shadowRadius = 0.18f;
        }

        @Override
        public void render(RoboBallEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose();
            ps.translate(0, RoboBallEntity.SIZE / 2, 0);
            ps.mulPose(e.spin(pt));
            ps.scale(RoboBallEntity.SIZE / MODEL, RoboBallEntity.SIZE / MODEL, RoboBallEntity.SIZE / MODEL);
            Minecraft.getInstance().getItemRenderer().renderStatic(e.getItem(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, ps, buf, e.level(), e.getId());
            ps.popPose();
            super.render(e, yaw, pt, ps, buf, light);
        }

        @Override
        public ResourceLocation getTextureLocation(RoboBallEntity e) {
            return TextureAtlas.LOCATION_BLOCKS;
        }
    }
}
