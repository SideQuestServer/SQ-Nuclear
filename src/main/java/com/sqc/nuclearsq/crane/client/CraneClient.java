package com.sqc.nuclearsq.crane.client;

import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CraneClient {
    private CraneClient() {}

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        for (var k : CraneKeys.ALL) event.register(k);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CraneRegistry.MONITOR_BE.get(), CraneMonitorRenderer::new);
    }

    public static void openRemote(UUID id) {
        CraneHud.start(id, null);
    }
}
