package com.sqc.nuclearsq.animalpen;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AnimalPenRegistry {
    private AnimalPenRegistry() {}

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<AnimalPenMenu>> MENU = MENUS.register("animal_pen",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new AnimalPenMenu(id, inv, buf.readBlockPos())));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}
