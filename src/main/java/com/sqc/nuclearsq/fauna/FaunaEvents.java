package com.sqc.nuclearsq.fauna;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class FaunaEvents {
    private FaunaEvents() {}

    public static final double SPIDER_SCALE = 0.5, BEE_SCALE = 0.5, ENDERMAN_SCALE = 1.35;

    @SubscribeEvent
    public static void onAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.SPIDER, Attributes.SCALE, SPIDER_SCALE);
        event.add(EntityType.CAVE_SPIDER, Attributes.SCALE, SPIDER_SCALE);
        event.add(EntityType.BEE, Attributes.SCALE, BEE_SCALE);
        event.add(EntityType.ENDERMAN, Attributes.SCALE, ENDERMAN_SCALE);
    }

    @SubscribeEvent
    public static void onSpawn(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType() != EntityType.CREEPER || event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION) return;
        if (event.getRandom().nextDouble() >= NuclearConfig.value(NuclearConfig.CREEPER_SHARE)) event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
    }

    @SubscribeEvent
    public static void onBaby(BabyEntitySpawnEvent event) {
        Mob child = event.getChild();
        if (child == null || !FaunaLooks.hasBreeds(child.getType()) || child.getType() != event.getParentA().getType()) return;
        RandomSource r = child.getRandom();
        int breed = FaunaLooks.of(r.nextBoolean() ? event.getParentA() : event.getParentB()) / FaunaLooks.PER_BREED;
        child.setData(FaunaLooks.LOOK, breed * FaunaLooks.PER_BREED + r.nextInt(FaunaLooks.PER_BREED));
    }

    @SubscribeEvent
    public static void onSplit(MobSplitEvent event) {
        Mob parent = event.getParent();
        if (parent.getType() != EntityType.SLIME && parent.getType() != EntityType.MAGMA_CUBE) return;
        int look = FaunaLooks.of(parent);
        for (Mob child : event.getChildren()) if (child.getType() == parent.getType()) child.setData(FaunaLooks.LOOK, look);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !(event.getEntity() instanceof Slime slime) || slime.getData(FaunaLooks.LOOK) >= 0) return;
        Holder<Biome> biome = event.getLevel().getBiome(slime.blockPosition());
        if (slime.getType() == EntityType.SLIME) slime.setData(FaunaLooks.LOOK, FaunaLooks.slime(biome));
        else if (slime.getType() == EntityType.MAGMA_CUBE) slime.setData(FaunaLooks.LOOK, FaunaLooks.magmaCube(biome));
    }
}
