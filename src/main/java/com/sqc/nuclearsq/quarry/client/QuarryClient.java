package com.sqc.nuclearsq.quarry.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.quarry.QuarryRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class QuarryClient {
    private QuarryClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(QuarryRegistry.MENU.get(), QuarryScreen::new);
    }
}
