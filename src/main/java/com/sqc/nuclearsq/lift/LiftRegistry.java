package com.sqc.nuclearsq.lift;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LiftRegistry {
    private LiftRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    public static final DeferredBlock<LiftDriveBlock> DRIVE = BLOCKS.register("lift_power_rail_sqc", () -> new LiftDriveBlock(props()));
    public static final DeferredItem<BlockItem> DRIVE_ITEM = ITEMS.registerSimpleBlockItem("lift_power_rail_sqc", DRIVE);
    public static final DeferredBlock<Block> FLOOR = BLOCKS.register("lift_floor_sqc", () -> new LiftFloorBlock(props()));
    public static final DeferredItem<BlockItem> FLOOR_ITEM = ITEMS.registerSimpleBlockItem("lift_floor_sqc", FLOOR);
    public static final DeferredBlock<LiftStopBlock> STOP = BLOCKS.register("lift_port_rail_sqc", () -> new LiftStopBlock(props()));
    public static final DeferredItem<BlockItem> STOP_ITEM = ITEMS.registerSimpleBlockItem("lift_port_rail_sqc", STOP);
    public static final DeferredBlock<LiftTerminalBlock> TERMINAL = BLOCKS.register("lift_terminal_sqc", () -> new LiftTerminalBlock(props(), false));
    public static final DeferredItem<BlockItem> TERMINAL_ITEM = ITEMS.registerSimpleBlockItem("lift_terminal_sqc", TERMINAL);
    public static final DeferredBlock<LiftTerminalBlock> PANEL = BLOCKS.register("lift_terminal_panel_sqc", () -> new LiftTerminalBlock(props().noOcclusion(), true));
    public static final DeferredItem<BlockItem> PANEL_ITEM = ITEMS.registerSimpleBlockItem("lift_terminal_panel_sqc", PANEL);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftDriveBlockEntity>> DRIVE_BE = BLOCK_ENTITIES.register("lift_drive",
            () -> BlockEntityType.Builder.of(LiftDriveBlockEntity::new, DRIVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftStopBlockEntity>> STOP_BE = BLOCK_ENTITIES.register("lift_stop",
            () -> BlockEntityType.Builder.of(LiftStopBlockEntity::new, STOP.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<LiftPlatformEntity>> PLATFORM = ENTITIES.register("lift_platform",
            () -> EntityType.Builder.<LiftPlatformEntity>of(LiftPlatformEntity::new, MobCategory.MISC).sized(1.0f, 1.0f).clientTrackingRange(10)
                    .updateInterval(1).noSummon().fireImmune().build("lift_platform"));


    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(LiftRegistry::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, DRIVE_BE.get(), (be, side) -> be.energy());
    }
}
