package com.sqc.nuclearsq.portal;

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

public final class PortalRegistry {
    private PortalRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 30.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK);
    }

    public static final DeferredBlock<PortalBlock> PORTAL = BLOCKS.register("portal_sqc", () -> new PortalBlock(props().noOcclusion().dynamicShape()));
    public static final DeferredItem<BlockItem> PORTAL_ITEM = ITEMS.register("portal_sqc", () -> new BlockItem(PORTAL.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<PortalDialerBlock> DIALER = BLOCKS.register("portal_dialer_sqc", () -> new PortalDialerBlock(props().noOcclusion()));
    public static final DeferredItem<BlockItem> DIALER_ITEM = ITEMS.registerSimpleBlockItem("portal_dialer_sqc", DIALER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortalBlockEntity>> PORTAL_BE = BLOCK_ENTITIES.register("portal",
            () -> BlockEntityType.Builder.of(PortalBlockEntity::new, PORTAL.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(PortalRegistry::registerCapabilities);
        modBus.addListener(PortalRegistry::registerPayloads);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> {
            if (state.getValue(PortalBlock.PART) > 2) return null;
            return level.getBlockEntity(PortalBlock.masterPos(pos, state)) instanceof PortalBlockEntity m ? m.energyAccess() : null;
        }, PORTAL.get());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(PortalDialPayload.TYPE, PortalDialPayload.STREAM_CODEC, PortalDialPayload::handle);
        registrar.playToServer(PortalBookPayload.TYPE, PortalBookPayload.STREAM_CODEC, PortalBookPayload::handle);
        registrar.playToClient(PortalOpenPayload.TYPE, PortalOpenPayload.STREAM_CODEC, PortalOpenPayload::handle);
    }
}
