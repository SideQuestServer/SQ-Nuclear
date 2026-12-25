package com.sqc.nuclearsq.extractor.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.extractor.ExtractorRegistry;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ExtractorClient {
    private ExtractorClient() {}

    public static final ModelResourceLocation FLAP = model("item_extractor_sqc_flap"), MODE_IN = model("item_extractor_sqc_mode_in"),
            MODE_OUT = model("item_extractor_sqc_mode_out"), LAMP = model("item_extractor_sqc_lamp"),
            HOPPER_LAMP = model("vacuum_hopper_sqc_lamp"), STATUS_ON = model("vacuum_hopper_sqc_status_on"), STATUS_OFF = model("vacuum_hopper_sqc_status_off");

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block/" + name));
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ExtractorRegistry.EXTRACTOR_BE.get(), ItemExtractorRenderer::new);
        event.registerBlockEntityRenderer(ExtractorRegistry.HOPPER_BE.get(), VacuumHopperRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation m : new ModelResourceLocation[] {FLAP, MODE_IN, MODE_OUT, LAMP, HOPPER_LAMP, STATUS_ON, STATUS_OFF}) event.register(m);
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ExtractorRegistry.EXTRACTOR_MENU.get(), ItemExtractorScreen::new);
        event.register(ExtractorRegistry.HOPPER_MENU.get(), VacuumHopperScreen::new);
    }
}
