package com.sqc.nuclearsq.tool;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ToolRegistry {
    private ToolRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);

    public static final DeferredBlock<ToolbenchBlock> TOOLBENCH = BLOCKS.register("toolbench_sqc",
            () -> new ToolbenchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 12.0f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<BlockItem> TOOLBENCH_ITEM = ITEMS.register("toolbench_sqc",
            () -> new BlockItem(TOOLBENCH.get(), new Item.Properties()));

    public static final DeferredHolder<MenuType<?>, MenuType<ToolbenchMenu>> MENU = MENUS.register("toolbench",
            () -> new MenuType<>(ToolbenchMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
    }
}
