package com.sqc.nuclearsq.registry;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.CreativeConsumerBlock;
import com.sqc.nuclearsq.machine.CreativeConsumerBlockEntity;
import com.sqc.nuclearsq.machine.CreativeSourceBlock;
import com.sqc.nuclearsq.machine.CreativeSourceBlockEntity;
import com.sqc.nuclearsq.machine.CreativeSourceMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TestSourceRegistry {
    private TestSourceRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 12.0f);
    }

    public static final DeferredBlock<CreativeSourceBlock> ENERGY_SOURCE =
            BLOCKS.register("creative_energy_source_sqc", () -> new CreativeSourceBlock(props(), true));
    public static final DeferredItem<BlockItem> ENERGY_SOURCE_ITEM = ITEMS.registerSimpleBlockItem("creative_energy_source_sqc", ENERGY_SOURCE);

    public static final DeferredBlock<CreativeSourceBlock> FLUID_SOURCE =
            BLOCKS.register("creative_fluid_source_sqc", () -> new CreativeSourceBlock(props(), false));
    public static final DeferredItem<BlockItem> FLUID_SOURCE_ITEM = ITEMS.registerSimpleBlockItem("creative_fluid_source_sqc", FLUID_SOURCE);

    public static final DeferredBlock<CreativeConsumerBlock> ENERGY_CONSUMER =
            BLOCKS.register("creative_energy_consumer_sqc", () -> new CreativeConsumerBlock(props(), true));
    public static final DeferredItem<BlockItem> ENERGY_CONSUMER_ITEM = ITEMS.registerSimpleBlockItem("creative_energy_consumer_sqc", ENERGY_CONSUMER);

    public static final DeferredBlock<CreativeConsumerBlock> FLUID_CONSUMER =
            BLOCKS.register("creative_fluid_consumer_sqc", () -> new CreativeConsumerBlock(props(), false));
    public static final DeferredItem<BlockItem> FLUID_CONSUMER_ITEM = ITEMS.registerSimpleBlockItem("creative_fluid_consumer_sqc", FLUID_CONSUMER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativeSourceBlockEntity>> SOURCE_BE =
            BLOCK_ENTITIES.register("creative_source",
                    () -> BlockEntityType.Builder.of(CreativeSourceBlockEntity::new, ENERGY_SOURCE.get(), FLUID_SOURCE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativeConsumerBlockEntity>> CONSUMER_BE =
            BLOCK_ENTITIES.register("creative_consumer",
                    () -> BlockEntityType.Builder.of(CreativeConsumerBlockEntity::new, ENERGY_CONSUMER.get(), FLUID_CONSUMER.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<CreativeSourceMenu>> SOURCE_MENU =
            MENUS.register("creative_source", () -> IMenuTypeExtension.create(CreativeSourceMenu::new));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(TestSourceRegistry::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) ->
                be instanceof CreativeSourceBlockEntity s ? s.energy : null, ENERGY_SOURCE.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) ->
                be instanceof CreativeSourceBlockEntity s ? s.tank : null, FLUID_SOURCE.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) ->
                be instanceof CreativeConsumerBlockEntity c ? c.energy : null, ENERGY_CONSUMER.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) ->
                be instanceof CreativeConsumerBlockEntity c ? c.tank : null, FLUID_CONSUMER.get());
    }
}
