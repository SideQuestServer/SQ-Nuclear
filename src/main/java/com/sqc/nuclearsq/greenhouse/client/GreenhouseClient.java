package com.sqc.nuclearsq.greenhouse.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.greenhouse.GreenhouseRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class GreenhouseClient {
    private GreenhouseClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(GreenhouseRegistry.MENU.get(), GreenhouseScreen::new);
    }
}
