package com.sqc.nuclearsq.compat.emf;

import java.util.function.Function;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.exo.client.ExoSuit;
import com.sqc.nuclearsq.weapon.client.WeaponClient;

import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class EmfCompat {
    private EmfCompat() {}

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        if (!ModList.get().isLoaded("entity_model_features")) return;
        Function<Object, Boolean> own = e -> e instanceof Player p && (ExoSuit.wears(p) || WeaponClient.posing(p));
        try {
            Class<?> api = Class.forName("traben.entity_model_features.EMFAnimationApi");
            api.getMethod("registerVanillaModelCondition", Function.class).invoke(null, own);
            api.getMethod("registerPauseCondition", Function.class).invoke(null, own);
        } catch (ReflectiveOperationException | LinkageError ex) {
            NuclearSQ.LOGGER.warn("Entity Model Features gefunden, aber die API ist nicht lesbar", ex);
        }
    }
}
