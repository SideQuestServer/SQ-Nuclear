package com.sqc.nuclearsq.fauna.client;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.client.model.SquidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.AllayRenderer;
import net.minecraft.client.renderer.entity.ArmadilloRenderer;
import net.minecraft.client.renderer.entity.AxolotlRenderer;
import net.minecraft.client.renderer.entity.BatRenderer;
import net.minecraft.client.renderer.entity.BeeRenderer;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.BreezeRenderer;
import net.minecraft.client.renderer.entity.CamelRenderer;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.client.renderer.entity.ChestedHorseRenderer;
import net.minecraft.client.renderer.entity.CodRenderer;
import net.minecraft.client.renderer.entity.DolphinRenderer;
import net.minecraft.client.renderer.entity.ElderGuardianRenderer;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EndermiteRenderer;
import net.minecraft.client.renderer.entity.EvokerRenderer;
import net.minecraft.client.renderer.entity.FoxRenderer;
import net.minecraft.client.renderer.entity.FrogRenderer;
import net.minecraft.client.renderer.entity.GhastRenderer;
import net.minecraft.client.renderer.entity.GlowSquidRenderer;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.client.renderer.entity.GuardianRenderer;
import net.minecraft.client.renderer.entity.HoglinRenderer;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.client.renderer.entity.IllusionerRenderer;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.LlamaRenderer;
import net.minecraft.client.renderer.entity.MagmaCubeRenderer;
import net.minecraft.client.renderer.entity.MushroomCowRenderer;
import net.minecraft.client.renderer.entity.OcelotRenderer;
import net.minecraft.client.renderer.entity.PandaRenderer;
import net.minecraft.client.renderer.entity.ParrotRenderer;
import net.minecraft.client.renderer.entity.PhantomRenderer;
import net.minecraft.client.renderer.entity.PiglinRenderer;
import net.minecraft.client.renderer.entity.PillagerRenderer;
import net.minecraft.client.renderer.entity.PolarBearRenderer;
import net.minecraft.client.renderer.entity.PufferfishRenderer;
import net.minecraft.client.renderer.entity.RabbitRenderer;
import net.minecraft.client.renderer.entity.RavagerRenderer;
import net.minecraft.client.renderer.entity.SalmonRenderer;
import net.minecraft.client.renderer.entity.ShulkerRenderer;
import net.minecraft.client.renderer.entity.SilverfishRenderer;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.client.renderer.entity.SnifferRenderer;
import net.minecraft.client.renderer.entity.SnowGolemRenderer;
import net.minecraft.client.renderer.entity.SquidRenderer;
import net.minecraft.client.renderer.entity.StriderRenderer;
import net.minecraft.client.renderer.entity.TadpoleRenderer;
import net.minecraft.client.renderer.entity.TropicalFishRenderer;
import net.minecraft.client.renderer.entity.TurtleRenderer;
import net.minecraft.client.renderer.entity.UndeadHorseRenderer;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.VindicatorRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.entity.WardenRenderer;
import net.minecraft.client.renderer.entity.WitchRenderer;
import net.minecraft.client.renderer.entity.ZoglinRenderer;
import net.minecraft.client.renderer.entity.BoggedRenderer;
import net.minecraft.client.renderer.entity.CaveSpiderRenderer;
import net.minecraft.client.renderer.entity.ChickenRenderer;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.DrownedRenderer;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HuskRenderer;
import net.minecraft.client.renderer.entity.PigRenderer;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.StrayRenderer;
import net.minecraft.client.renderer.entity.WitherBossRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.ZombieVillagerRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class FaunaClient {
    private FaunaClient() {}

    private static <T extends Mob> void put(EntityRenderersEvent.RegisterRenderers event, EntityType<T> type, FaunaKind kind, java.util.function.Function<EntityRendererProvider.Context, EntityRenderer<? super T>> plain) {
        event.registerEntityRenderer(type, ctx -> new FaunaRenderer<>(ctx, kind, plain.apply(ctx)));
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        put(event, EntityType.SPIDER, FaunaKind.SPIDER, SpiderRenderer::new);
        put(event, EntityType.CAVE_SPIDER, FaunaKind.CAVE_SPIDER, CaveSpiderRenderer::new);
        put(event, EntityType.ZOMBIE, FaunaKind.ZOMBIE, ZombieRenderer::new);
        put(event, EntityType.HUSK, FaunaKind.HUSK, HuskRenderer::new);
        put(event, EntityType.DROWNED, FaunaKind.DROWNED, DrownedRenderer::new);
        put(event, EntityType.ZOMBIE_VILLAGER, FaunaKind.ZOMBIE_VILLAGER, ZombieVillagerRenderer::new);
        put(event, EntityType.SKELETON, FaunaKind.SKELETON, SkeletonRenderer::new);
        put(event, EntityType.STRAY, FaunaKind.STRAY, StrayRenderer::new);
        put(event, EntityType.BOGGED, FaunaKind.BOGGED, BoggedRenderer::new);
        put(event, EntityType.WITHER_SKELETON, FaunaKind.WITHER_SKELETON, WitherSkeletonRenderer::new);
        put(event, EntityType.CREEPER, FaunaKind.CREEPER, CreeperRenderer::new);
        put(event, EntityType.COW, FaunaKind.COW, CowRenderer::new);
        put(event, EntityType.PIG, FaunaKind.PIG, PigRenderer::new);
        put(event, EntityType.SHEEP, FaunaKind.SHEEP, SheepRenderer::new);
        put(event, EntityType.CHICKEN, FaunaKind.CHICKEN, ChickenRenderer::new);
        put(event, EntityType.WOLF, FaunaKind.WOLF, WolfRenderer::new);
        put(event, EntityType.WITHER, FaunaKind.WITHER, WitherBossRenderer::new);
        put(event, EntityType.WITCH, FaunaKind.WITCH, WitchRenderer::new);
        put(event, EntityType.SLIME, FaunaKind.SLIME, SlimeRenderer::new);
        put(event, EntityType.PHANTOM, FaunaKind.PHANTOM, PhantomRenderer::new);
        put(event, EntityType.SILVERFISH, FaunaKind.SILVERFISH, SilverfishRenderer::new);
        put(event, EntityType.GUARDIAN, FaunaKind.GUARDIAN, GuardianRenderer::new);
        put(event, EntityType.ELDER_GUARDIAN, FaunaKind.ELDER_GUARDIAN, ElderGuardianRenderer::new);
        put(event, EntityType.WARDEN, FaunaKind.WARDEN, WardenRenderer::new);
        put(event, EntityType.BREEZE, FaunaKind.BREEZE, BreezeRenderer::new);
        put(event, EntityType.PILLAGER, FaunaKind.PILLAGER, PillagerRenderer::new);
        put(event, EntityType.VINDICATOR, FaunaKind.VINDICATOR, VindicatorRenderer::new);
        put(event, EntityType.EVOKER, FaunaKind.EVOKER, EvokerRenderer::new);
        put(event, EntityType.ILLUSIONER, FaunaKind.ILLUSIONER, IllusionerRenderer::new);
        put(event, EntityType.VEX, FaunaKind.VEX, VexRenderer::new);
        put(event, EntityType.RAVAGER, FaunaKind.RAVAGER, RavagerRenderer::new);
        put(event, EntityType.BLAZE, FaunaKind.BLAZE, BlazeRenderer::new);
        put(event, EntityType.GHAST, FaunaKind.GHAST, GhastRenderer::new);
        put(event, EntityType.MAGMA_CUBE, FaunaKind.MAGMA_CUBE, MagmaCubeRenderer::new);
        put(event, EntityType.PIGLIN, FaunaKind.PIGLIN, c -> new PiglinRenderer(c, ModelLayers.PIGLIN, ModelLayers.PIGLIN_INNER_ARMOR, ModelLayers.PIGLIN_OUTER_ARMOR, false));
        put(event, EntityType.PIGLIN_BRUTE, FaunaKind.PIGLIN_BRUTE, c -> new PiglinRenderer(c, ModelLayers.PIGLIN_BRUTE, ModelLayers.PIGLIN_BRUTE_INNER_ARMOR, ModelLayers.PIGLIN_BRUTE_OUTER_ARMOR, false));
        put(event, EntityType.HOGLIN, FaunaKind.HOGLIN, HoglinRenderer::new);
        put(event, EntityType.ZOGLIN, FaunaKind.ZOGLIN, ZoglinRenderer::new);
        put(event, EntityType.ENDERMAN, FaunaKind.ENDERMAN, EndermanRenderer::new);
        put(event, EntityType.ENDERMITE, FaunaKind.ENDERMITE, EndermiteRenderer::new);
        put(event, EntityType.SHULKER, FaunaKind.SHULKER, ShulkerRenderer::new);
        put(event, EntityType.HORSE, FaunaKind.HORSE, HorseRenderer::new);
        put(event, EntityType.DONKEY, FaunaKind.DONKEY, c -> new ChestedHorseRenderer<>(c, 0.87f, ModelLayers.DONKEY));
        put(event, EntityType.MULE, FaunaKind.MULE, c -> new ChestedHorseRenderer<>(c, 0.92f, ModelLayers.MULE));
        put(event, EntityType.SKELETON_HORSE, FaunaKind.SKELETON_HORSE, c -> new UndeadHorseRenderer(c, ModelLayers.SKELETON_HORSE));
        put(event, EntityType.ZOMBIE_HORSE, FaunaKind.ZOMBIE_HORSE, c -> new UndeadHorseRenderer(c, ModelLayers.ZOMBIE_HORSE));
        put(event, EntityType.LLAMA, FaunaKind.LLAMA, c -> new LlamaRenderer(c, ModelLayers.LLAMA));
        put(event, EntityType.TRADER_LLAMA, FaunaKind.TRADER_LLAMA, c -> new LlamaRenderer(c, ModelLayers.TRADER_LLAMA));
        put(event, EntityType.CAMEL, FaunaKind.CAMEL, c -> new CamelRenderer(c, ModelLayers.CAMEL));
        put(event, EntityType.GOAT, FaunaKind.GOAT, GoatRenderer::new);
        put(event, EntityType.MOOSHROOM, FaunaKind.MOOSHROOM, MushroomCowRenderer::new);
        put(event, EntityType.VILLAGER, FaunaKind.VILLAGER, VillagerRenderer::new);
        put(event, EntityType.WANDERING_TRADER, FaunaKind.WANDERING_TRADER, WanderingTraderRenderer::new);
        put(event, EntityType.IRON_GOLEM, FaunaKind.IRON_GOLEM, IronGolemRenderer::new);
        put(event, EntityType.SNOW_GOLEM, FaunaKind.SNOW_GOLEM, SnowGolemRenderer::new);
        put(event, EntityType.RABBIT, FaunaKind.RABBIT, RabbitRenderer::new);
        put(event, EntityType.FOX, FaunaKind.FOX, FoxRenderer::new);
        put(event, EntityType.CAT, FaunaKind.CAT, CatRenderer::new);
        put(event, EntityType.OCELOT, FaunaKind.OCELOT, OcelotRenderer::new);
        put(event, EntityType.PANDA, FaunaKind.PANDA, PandaRenderer::new);
        put(event, EntityType.POLAR_BEAR, FaunaKind.POLAR_BEAR, PolarBearRenderer::new);
        put(event, EntityType.ARMADILLO, FaunaKind.ARMADILLO, ArmadilloRenderer::new);
        put(event, EntityType.SNIFFER, FaunaKind.SNIFFER, SnifferRenderer::new);
        put(event, EntityType.STRIDER, FaunaKind.STRIDER, StriderRenderer::new);
        put(event, EntityType.TURTLE, FaunaKind.TURTLE, TurtleRenderer::new);
        put(event, EntityType.PARROT, FaunaKind.PARROT, ParrotRenderer::new);
        put(event, EntityType.BEE, FaunaKind.BEE, BeeRenderer::new);
        put(event, EntityType.BAT, FaunaKind.BAT, BatRenderer::new);
        put(event, EntityType.ALLAY, FaunaKind.ALLAY, AllayRenderer::new);
        put(event, EntityType.FROG, FaunaKind.FROG, FrogRenderer::new);
        put(event, EntityType.TADPOLE, FaunaKind.TADPOLE, TadpoleRenderer::new);
        put(event, EntityType.SQUID, FaunaKind.SQUID, c -> new SquidRenderer<>(c, new SquidModel<>(c.bakeLayer(ModelLayers.SQUID))));
        put(event, EntityType.GLOW_SQUID, FaunaKind.GLOW_SQUID, c -> new GlowSquidRenderer(c, new SquidModel<>(c.bakeLayer(ModelLayers.GLOW_SQUID))));
        put(event, EntityType.DOLPHIN, FaunaKind.DOLPHIN, DolphinRenderer::new);
        put(event, EntityType.COD, FaunaKind.COD, CodRenderer::new);
        put(event, EntityType.SALMON, FaunaKind.SALMON, SalmonRenderer::new);
        put(event, EntityType.TROPICAL_FISH, FaunaKind.TROPICAL_FISH, TropicalFishRenderer::new);
        put(event, EntityType.PUFFERFISH, FaunaKind.PUFFERFISH, PufferfishRenderer::new);
        put(event, EntityType.AXOLOTL, FaunaKind.AXOLOTL, AxolotlRenderer::new);
        put(event, EntityType.ZOMBIFIED_PIGLIN, FaunaKind.ZOMBIFIED_PIGLIN, c -> new PiglinRenderer(c, ModelLayers.ZOMBIFIED_PIGLIN, ModelLayers.ZOMBIFIED_PIGLIN_INNER_ARMOR, ModelLayers.ZOMBIFIED_PIGLIN_OUTER_ARMOR, true));
        event.registerEntityRenderer(EntityType.ENDER_DRAGON, ctx -> new FaunaDragonRenderer(ctx, new EnderDragonRenderer(ctx)));
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new FaunaLibrary());
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof Projectile q && q.getOwner() instanceof LivingEntity o) FaunaActs.shot(o);
        if (event.getEntity() instanceof WitherSkull s && s.getOwner() instanceof WitherBoss w) FaunaAnimator.shot(w, s.getX(), s.getZ());
        if (event.getEntity() instanceof DragonFireball f && f.getOwner() instanceof EnderDragon d) FaunaAnimator.spit(d);
    }
}
