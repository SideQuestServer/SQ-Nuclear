package com.sqc.nuclearsq.extractor;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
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

public final class ExtractorRegistry {
    private ExtractorRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion();
    }

    public static final DeferredBlock<ItemExtractorBlock> EXTRACTOR = BLOCKS.register("item_extractor_sqc", () -> new ItemExtractorBlock(props()));
    public static final DeferredItem<BlockItem> EXTRACTOR_ITEM = ITEMS.register("item_extractor_sqc", () -> new BlockItem(EXTRACTOR.get(), new Item.Properties()));
    public static final DeferredBlock<VacuumHopperBlock> HOPPER = BLOCKS.register("vacuum_hopper_sqc", () -> new VacuumHopperBlock(props()));
    public static final DeferredItem<BlockItem> HOPPER_ITEM = ITEMS.register("vacuum_hopper_sqc", () -> new BlockItem(HOPPER.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemExtractorBlockEntity>> EXTRACTOR_BE = BLOCK_ENTITIES.register(
            "item_extractor", () -> BlockEntityType.Builder.of(ItemExtractorBlockEntity::new, EXTRACTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VacuumHopperBlockEntity>> HOPPER_BE = BLOCK_ENTITIES.register(
            "vacuum_hopper", () -> BlockEntityType.Builder.of(VacuumHopperBlockEntity::new, HOPPER.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<ItemExtractorMenu>> EXTRACTOR_MENU = MENUS.register("item_extractor",
            () -> IMenuTypeExtension.create(ItemExtractorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<VacuumHopperMenu>> HOPPER_MENU = MENUS.register("vacuum_hopper",
            () -> IMenuTypeExtension.create(VacuumHopperMenu::new));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(ExtractorRegistry::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, EXTRACTOR_BE.get(), (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HOPPER_BE.get(), (be, side) -> be.handler());
    }

    public static boolean isHopper(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.HOPPER) || state.is(HOPPER.get());
    }

    public static Direction facing(net.minecraft.world.level.block.state.BlockState state) {
        return state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
    }
}
