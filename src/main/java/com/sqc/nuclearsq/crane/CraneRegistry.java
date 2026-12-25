package com.sqc.nuclearsq.crane;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CraneRegistry {
    private CraneRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK);
    }

    public static final DeferredBlock<CraneRailBlock> RAIL = BLOCKS.register("crane_rail_sqc", () -> new CraneRailBlock(props()));
    public static final DeferredItem<BlockItem> RAIL_ITEM = ITEMS.registerSimpleBlockItem("crane_rail_sqc", RAIL);
    public static final DeferredBlock<CraneEndBlock> END = BLOCKS.register("crane_end_sqc", () -> new CraneEndBlock(props().noOcclusion()));
    public static final DeferredItem<BlockItem> END_ITEM = ITEMS.registerSimpleBlockItem("crane_end_sqc", END);
    public static final DeferredItem<CraneRemoteItem> REMOTE = ITEMS.register("crane_remote_sqc", () -> new CraneRemoteItem(new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<CraneRailBlock> POWER_PORT = BLOCKS.register("crane_power_port_sqc", () -> new CraneRailBlock(props()));
    public static final DeferredItem<BlockItem> POWER_PORT_ITEM = ITEMS.registerSimpleBlockItem("crane_power_port_sqc", POWER_PORT);
    public static final DeferredBlock<CraneDataPortBlock> DATA_PORT = BLOCKS.register("crane_data_port_sqc", () -> new CraneDataPortBlock(props()));
    public static final DeferredItem<BlockItem> DATA_PORT_ITEM = ITEMS.registerSimpleBlockItem("crane_data_port_sqc", DATA_PORT);
    public static final DeferredBlock<CranePanelBlock> PANEL = BLOCKS.register("crane_panel_sqc", () -> new CranePanelBlock(props().noOcclusion()));
    public static final DeferredItem<BlockItem> PANEL_ITEM = ITEMS.registerSimpleBlockItem("crane_panel_sqc", PANEL);
    public static final DeferredBlock<CraneMonitorBlock> MONITOR = BLOCKS.register("crane_monitor_sqc", () -> new CraneMonitorBlock(props().noOcclusion()));
    public static final DeferredItem<BlockItem> MONITOR_ITEM = ITEMS.registerSimpleBlockItem("crane_monitor_sqc", MONITOR);
    public static final DeferredBlock<CraneMonitorBlock> MONITOR_BLOCK = BLOCKS.register("crane_monitor_block_sqc", () -> new CraneMonitorBlock(props().noOcclusion(), false));
    public static final DeferredItem<BlockItem> MONITOR_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("crane_monitor_block_sqc", MONITOR_BLOCK);
    public static final DeferredBlock<CraneBridgeBlock> BRIDGE = BLOCKS.register("crane_bridge_sqc", () -> new CraneBridgeBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE).strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, e) -> false)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraneEndBlockEntity>> END_BE = BLOCK_ENTITIES.register("crane_end",
            () -> BlockEntityType.Builder.of(CraneEndBlockEntity::new, END.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraneDataPortBlockEntity>> DATA_PORT_BE = BLOCK_ENTITIES.register("crane_data_port",
            () -> BlockEntityType.Builder.of(CraneDataPortBlockEntity::new, DATA_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraneMonitorBlockEntity>> MONITOR_BE = BLOCK_ENTITIES.register("crane_monitor",
            () -> BlockEntityType.Builder.of(CraneMonitorBlockEntity::new, MONITOR.get(), MONITOR_BLOCK.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(CraneRegistry::registerCapabilities);
        modBus.addListener(CraneRegistry::registerPayloads);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> new CraneRailEnergy(level, pos, state.getValue(CraneRailBlock.AXIS)), POWER_PORT.get());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(CraneControlPayload.TYPE, CraneControlPayload.STREAM_CODEC, CraneControlPayload::handle);
        registrar.playToServer(CraneMonitorPayload.TYPE, CraneMonitorPayload.STREAM_CODEC, CraneMonitorPayload::handle);
        registrar.playToClient(CraneOpenPayload.TYPE, CraneOpenPayload.STREAM_CODEC, CraneOpenPayload::handle);
    }
}
