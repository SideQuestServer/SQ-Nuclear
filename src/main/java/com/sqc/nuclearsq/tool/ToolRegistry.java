package com.sqc.nuclearsq.tool;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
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
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ToolRegistry {
    private ToolRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, NuclearSQ.MODID);

    public static final DeferredBlock<ToolbenchBlock> TOOLBENCH = BLOCKS.register("toolbench_sqc",
            () -> new ToolbenchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 12.0f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<BlockItem> TOOLBENCH_ITEM = ITEMS.register("toolbench_sqc",
            () -> new BlockItem(TOOLBENCH.get(), new Item.Properties()));

    public static final DeferredHolder<MenuType<?>, MenuType<ToolbenchMenu>> MENU = MENUS.register("toolbench",
            () -> new MenuType<>(ToolbenchMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<BuildingToolMenu>> BUILDING_MENU = MENUS.register("building_tool",
            () -> new MenuType<>(BuildingToolMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BuildingToolItem.Settings>> BUILDING_SETTINGS = COMPONENTS.register("building_settings",
            () -> DataComponentType.<BuildingToolItem.Settings>builder().persistent(BuildingToolItem.Settings.CODEC).networkSynchronized(BuildingToolItem.Settings.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> BUILDING_CORNER = COMPONENTS.register("building_corner",
            () -> DataComponentType.<BlockPos>builder().persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> BUILDING_CORNER2 = COMPONENTS.register("building_corner2",
            () -> DataComponentType.<BlockPos>builder().persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> BUILDING_ANCHOR = COMPONENTS.register("building_anchor",
            () -> DataComponentType.<BlockPos>builder().persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BuildingInfo>> BUILDING_TEMPLATE = COMPONENTS.register("building_template",
            () -> DataComponentType.<BuildingInfo>builder().persistent(BuildingInfo.CODEC).networkSynchronized(BuildingInfo.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.Map<String, BuildingInfo>>> BUILDING_SLOTS = COMPONENTS.register("building_slots",
            () -> DataComponentType.<java.util.Map<String, BuildingInfo>>builder().persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, BuildingInfo.CODEC))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.<io.netty.buffer.ByteBuf, String, BuildingInfo, java.util.Map<String, BuildingInfo>>map(java.util.HashMap::new, net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, BuildingInfo.STREAM_CODEC)).build());

    public static final DeferredItem<BuildingToolItem> BUILDING_TOOL = ITEMS.register("building_tool_sqc",
            () -> new BuildingToolItem(new Item.Properties().stacksTo(1).attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("nuclearsq", "building_tool_reach"),
                                    BuildingToolItem.REACH - 4.5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.HAND)
                    .build().withTooltip(false))));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(ToolRegistry::registerPayloads);
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> event.registerItem(
                net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM, (stack, ctx) -> BuildingToolItem.storage(stack), BUILDING_TOOL.get()));
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(BuildingToolPayload.TYPE, BuildingToolPayload.STREAM_CODEC, BuildingToolPayload::handle);
        event.registrar("1").playToClient(BuildingTemplatePayload.TYPE, BuildingTemplatePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.tool.client.BuildingToolPreview.template(payload)));
    }
}
