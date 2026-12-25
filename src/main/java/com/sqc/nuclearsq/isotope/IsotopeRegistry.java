package com.sqc.nuclearsq.isotope;

import com.mojang.serialization.Codec;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class IsotopeRegistry {
    private IsotopeRegistry() {}

    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, NuclearSQ.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PURITY = COMPONENTS.register("isotope_purity",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(1, IsotopeItem.MAX_STAGE)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final DeferredItem<IsotopeItem> LITHIUM_6 = ITEMS.register("lithium_6_sqc", () -> new IsotopeItem(new Item.Properties()));
    public static final DeferredItem<IsotopeItem> BORON_10 = ITEMS.register("boron_10_sqc", () -> new IsotopeItem(new Item.Properties()));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(IsotopeRegistry::defaults);
    }

    private static void defaults(ModifyDefaultComponentsEvent event) {
        event.modify(LITHIUM_6.get(), b -> b.set(PURITY.get(), 1));
        event.modify(BORON_10.get(), b -> b.set(PURITY.get(), 1));
    }
}
