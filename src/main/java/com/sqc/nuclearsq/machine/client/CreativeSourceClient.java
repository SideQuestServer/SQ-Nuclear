package com.sqc.nuclearsq.machine.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.registry.TestSourceRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CreativeSourceClient {
    private CreativeSourceClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(TestSourceRegistry.SOURCE_MENU.get(), CreativeSourceScreen::new);
    }
}
