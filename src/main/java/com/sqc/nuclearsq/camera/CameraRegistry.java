package com.sqc.nuclearsq.camera;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CameraRegistry {
    private CameraRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).noOcclusion();
    }

    public static final DeferredBlock<CameraBlock> CAMERA = BLOCKS.register("security_camera_sqc", () -> new CameraBlock(props()));
    public static final DeferredItem<BlockItem> CAMERA_ITEM = ITEMS.registerSimpleBlockItem("security_camera_sqc", CAMERA);
    public static final DeferredBlock<MonitorBlock> MONITOR = BLOCKS.register("camera_monitor_sqc", () -> new MonitorBlock(props()));
    public static final DeferredItem<BlockItem> MONITOR_ITEM = ITEMS.registerSimpleBlockItem("camera_monitor_sqc", MONITOR);
    public static final DeferredBlock<MonitorBlock> MONITOR_BLOCK = BLOCKS.register("camera_monitor_block_sqc", () -> new MonitorBlock(props(), false));
    public static final DeferredItem<BlockItem> MONITOR_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("camera_monitor_block_sqc", MONITOR_BLOCK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CameraBlockEntity>> CAMERA_BE = BLOCK_ENTITIES.register("security_camera",
            () -> BlockEntityType.Builder.of(CameraBlockEntity::new, CAMERA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MonitorBlockEntity>> MONITOR_BE = BLOCK_ENTITIES.register("camera_monitor",
            () -> BlockEntityType.Builder.of(MonitorBlockEntity::new, MONITOR.get(), MONITOR_BLOCK.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(CameraRegistry::registerCapabilities);
        modBus.addListener(CameraRegistry::registerPayloads);
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.CLIENT, CameraConfig.SPEC, "nuclearsq-camera-client.toml");
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MONITOR_BE.get(), (be, side) -> be.energyAccess());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(CameraOpenPayload.TYPE, CameraOpenPayload.STREAM_CODEC, CameraOpenPayload::handle);
        registrar.playToServer(CameraSetPayload.TYPE, CameraSetPayload.STREAM_CODEC, CameraSetPayload::handle);
        registrar.playToServer(MonitorSelectPayload.TYPE, MonitorSelectPayload.STREAM_CODEC, MonitorSelectPayload::handle);
        registrar.playToServer(MonitorControlPayload.TYPE, MonitorControlPayload.STREAM_CODEC, MonitorControlPayload::handle);
    }
}
