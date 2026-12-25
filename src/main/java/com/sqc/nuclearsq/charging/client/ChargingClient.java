package com.sqc.nuclearsq.charging.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.charging.ChargingRegistry;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ChargingClient {
    private ChargingClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ChargingRegistry.STATION_MENU.get(), ChargingStationScreen::new);
    }
}
