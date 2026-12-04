package com.sqc.nuclearsq.quarry;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class QuarryRegistry {
    private QuarryRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);

    public static final DeferredBlock<QuarryMarkerBlock> MARKER = BLOCKS.register("quarry_marker_sqc", () -> new QuarryMarkerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(1.0f, 6.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7)));
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<QuarryMenu>> MENU = MENUS.register("quarry",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new QuarryMenu(id, inv, buf.readBlockPos())));
    public static final java.util.Map<QuarryModule, DeferredItem<QuarryModuleItem>> MODULES = new java.util.EnumMap<>(QuarryModule.class);

    static {
        for (QuarryModule m : QuarryModule.values()) MODULES.put(m, ITEMS.registerItem(m.itemId(), p -> new QuarryModuleItem(m, p.stacksTo(16))));
    }

    public static final DeferredItem<BlockItem> MARKER_ITEM = ITEMS.registerSimpleBlockItem("quarry_marker_sqc", MARKER);
    public static final DeferredBlock<QuarryFrameBlock> FRAME = BLOCKS.register("quarry_frame_sqc", () -> new QuarryFrameBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_YELLOW).strength(-1.0f, 3_600_000.0f).sound(SoundType.METAL).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK)));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        QuarryChunks.register(modBus);
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> {
            if (e.getState().getBlock() instanceof QuarryFrameBlock && !e.getPlayer().getAbilities().instabuild) e.setCanceled(true);
        });
    }
}
