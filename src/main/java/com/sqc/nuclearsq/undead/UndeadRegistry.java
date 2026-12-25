package com.sqc.nuclearsq.undead;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class UndeadRegistry {
    private UndeadRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NuclearSQ.MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, NuclearSQ.MODID);

    public static final Map<UndeadType, DeferredHolder<EntityType<?>, EntityType<UndeadEntity>>> TYPES = new EnumMap<>(UndeadType.class);
    public static final Map<UndeadType, DeferredItem<DeferredSpawnEggItem>> EGGS = new EnumMap<>(UndeadType.class);

    static {
        for (UndeadType t : UndeadType.ALL) {
            var type = ENTITIES.<EntityType<UndeadEntity>>register(t.id, () -> EntityType.Builder.<UndeadEntity>of((e, l) -> new UndeadEntity(e, l, t), MobCategory.MONSTER)
                    .sized(t.width, t.height).eyeHeight(t.eye).clientTrackingRange(t == UndeadType.WHISTLER ? 10 : 8).build(t.id));
            TYPES.put(t, type);
            EGGS.put(t, ITEMS.register(t.id + "_spawn_egg_sqc", () -> new DeferredSpawnEggItem(type, t.color, t.spots, new Item.Properties())));
        }
    }

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownPart>> PART = ENTITIES.register("thrown_part",
            () -> EntityType.Builder.<ThrownPart>of(ThrownPart::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(4).updateInterval(10).build("thrown_part"));

    public static final DeferredHolder<EntityType<?>, EntityType<SeveredLimb>> LIMB = ENTITIES.register("severed_limb",
            () -> EntityType.Builder.<SeveredLimb>of(SeveredLimb::new, MobCategory.MISC).sized(0.5f, 0.3f).eyeHeight(0.2f).clientTrackingRange(4).updateInterval(2).build("severed_limb"));
    public static final DeferredHolder<EntityType<?>, EntityType<SpitProjectile>> SPIT = ENTITIES.register("undead_spit",
            () -> EntityType.Builder.<SpitProjectile>of(SpitProjectile::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(4).updateInterval(10).build("undead_spit"));
    public static final DeferredHolder<EntityType<?>, EntityType<UndeadHazard>> HAZARD = ENTITIES.register("undead_hazard",
            () -> EntityType.Builder.<UndeadHazard>of(UndeadHazard::new, MobCategory.MISC).sized(0.5f, 0.2f).clientTrackingRange(4).fireImmune().build("undead_hazard"));

    public static final DeferredBlock<CorpseBlock> CORPSE_ZOMBIE = corpse("corpse_zombie_sqc", 0, 15);
    public static final DeferredBlock<CorpseBlock> CORPSE_SURVIVOR = corpse("corpse_survivor_sqc", 15, 10);
    public static final DeferredBlock<CorpseBlock> CORPSE_SUIT = corpse("corpse_suit_sqc", 25, 6);
    public static final DeferredItem<BlockItem> CORPSE_ZOMBIE_ITEM = ITEMS.registerSimpleBlockItem(CORPSE_ZOMBIE);
    public static final DeferredItem<BlockItem> CORPSE_SURVIVOR_ITEM = ITEMS.registerSimpleBlockItem(CORPSE_SURVIVOR);
    public static final DeferredItem<BlockItem> CORPSE_SUIT_ITEM = ITEMS.registerSimpleBlockItem(CORPSE_SUIT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CorpseBlockEntity>> CORPSE_BE = BLOCK_ENTITIES.register("corpse",
            () -> BlockEntityType.Builder.of(CorpseBlockEntity::new, CORPSE_ZOMBIE.get(), CORPSE_SURVIVOR.get(), CORPSE_SUIT.get()).build(null));
    public static final DeferredHolder<Feature<?>, CorpseFeature> CORPSE_FEATURE = FEATURES.register("corpse", CorpseFeature::new);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD = PARTICLES.register("undead_blood", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GAS = PARTICLES.register("undead_gas", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ACID = PARTICLES.register("undead_acid", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GLOW = PARTICLES.register("undead_glow", () -> new SimpleParticleType(false));

    private static DeferredBlock<CorpseBlock> corpse(String id, int first, int count) {
        return BLOCKS.register(id, () -> new CorpseBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.8f).sound(SoundType.SLIME_BLOCK)
                .noOcclusion().noCollission().noLootTable().pushReaction(PushReaction.DESTROY), first, count));
    }

    public static List<ItemLike> tabItems() {
        List<ItemLike> items = new ArrayList<>(EGGS.values());
        items.addAll(List.of(CORPSE_ZOMBIE_ITEM, CORPSE_SURVIVOR_ITEM, CORPSE_SUIT_ITEM));
        return items;
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        FEATURES.register(modBus);
        PARTICLES.register(modBus);
        UndeadSounds.SOUNDS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            for (UndeadType t : UndeadType.ALL) event.put(t.entity(), UndeadEntity.attributes(t).build());
            event.put(LIMB.get(), SeveredLimb.attributes().build());
        });
    }
}
