package com.sqc.nuclearsq.animalpen.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.animalpen.AnimalPenRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class AnimalPenClient {
    private AnimalPenClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(AnimalPenRegistry.MENU.get(), AnimalPenScreen::new);
    }
}
