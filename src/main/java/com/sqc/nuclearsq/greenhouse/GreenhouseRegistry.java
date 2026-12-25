package com.sqc.nuclearsq.greenhouse;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class GreenhouseRegistry {
    private GreenhouseRegistry() {}

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<GreenhouseMenu>> MENU = MENUS.register("greenhouse",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new GreenhouseMenu(id, inv, buf.readBlockPos())));
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    public static final DeferredItem<Item> GROWTH_MODULE = ITEMS.registerSimpleItem("growth_module_sqc", new Item.Properties().stacksTo(16));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        ITEMS.register(modBus);
    }
}
