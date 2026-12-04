package com.sqc.nuclearsq.camera.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.camera.CameraOpenPayload;
import com.sqc.nuclearsq.camera.CameraRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CameraClient {
    private CameraClient() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CameraRegistry.MONITOR_BE.get(), MonitorRenderer::new);
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> RenderSystem.recordRenderCall(CameraFeeds::reload));
    }

    public static void open(CameraOpenPayload msg) {
        Minecraft mc = Minecraft.getInstance();
        if (msg.kind() == CameraOpenPayload.CAMERA) mc.setScreen(new CameraScreen(msg.pos()));
        else mc.setScreen(new MonitorScreen(msg));
    }
}
