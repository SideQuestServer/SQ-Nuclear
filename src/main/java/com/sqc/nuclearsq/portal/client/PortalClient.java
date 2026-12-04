package com.sqc.nuclearsq.portal.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.portal.PortalRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PortalClient {
    private PortalClient() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PortalRegistry.PORTAL_BE.get(), PortalRenderer::new);
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) rm -> PortalMesh.reset());
    }

    public static void openDial(BlockPos pos) {
        Minecraft.getInstance().setScreen(new PortalDialScreen(pos));
    }
}
