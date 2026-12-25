package com.sqc.nuclearsq.undead.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.UndeadRegistry;
import com.sqc.nuclearsq.undead.UndeadType;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class UndeadClient {
    private UndeadClient() {}

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (UndeadType t : UndeadType.ALL) event.registerEntityRenderer(t.entity(), ctx -> new UndeadRenderer(ctx, t));
        event.registerEntityRenderer(UndeadRegistry.PART.get(), PartRenderer::new);
        event.registerEntityRenderer(UndeadRegistry.LIMB.get(), LimbRenderer::new);
        event.registerEntityRenderer(UndeadRegistry.SPIT.get(), SpitRenderer::new);
        event.registerEntityRenderer(UndeadRegistry.HAZARD.get(), HazardRenderer::new);
        event.registerBlockEntityRenderer(UndeadRegistry.CORPSE_BE.get(), ctx -> new CorpseRenderer());
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            UndeadModel.clear();
            LimbRenderer.clear();
            BloodParticle.clear();
        });
    }

    @SubscribeEvent
    public static void onParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(UndeadRegistry.BLOOD.get(), BloodParticle.Provider::new);
        event.registerSpriteSet(UndeadRegistry.GAS.get(), s -> new SoftParticle.Provider(s, SoftParticle.Look.GAS));
        event.registerSpriteSet(UndeadRegistry.ACID.get(), s -> new SoftParticle.Provider(s, SoftParticle.Look.ACID));
        event.registerSpriteSet(UndeadRegistry.GLOW.get(), s -> new SoftParticle.Provider(s, SoftParticle.Look.GLOW));
    }
}
