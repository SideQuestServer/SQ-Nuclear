package com.sqc.nuclearsq.well.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.well.WellRegistry;

import net.minecraft.client.renderer.BiomeColors;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class WellWater {
    private static final int PLAIN = 0xFF3F76E4;

    private WellWater() {}

    @SubscribeEvent
    public static void onBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level == null || pos == null ? PLAIN : BiomeColors.getAverageWaterColor(level, pos), WellRegistry.BLOCK.get());
    }

    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> PLAIN, WellRegistry.ITEM.get());
    }
}
