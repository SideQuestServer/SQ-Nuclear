package com.sqc.nuclearsq.accelerator.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.accelerator.AcceleratorRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class AcceleratorClient {
    private AcceleratorClient() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(AcceleratorRegistry.SEGMENT_BE.get(), AcceleratorRenderer::new);
    }
}
