package com.sqc.nuclearsq.conveyor.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.conveyor.ConveyorRegistry;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ConveyorClient {
    private ConveyorClient() {}

    static final ModelResourceLocation SHELF = ModelResourceLocation.standalone(id("block/item_lift_sqc_shelf"));

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, path);
    }

    @SubscribeEvent
    public static void onRegisterLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(id("conveyor"), (IGeometryLoader<ConveyorModel>) (json, ctx) -> new ConveyorModel());
    }

    @SubscribeEvent
    public static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        event.register(SHELF);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ConveyorRegistry.BE.get(), ConveyorRenderer::new);
    }
}
