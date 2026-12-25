package com.sqc.nuclearsq.fauna;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.FrogVariant;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.Markings;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class FaunaLooks {
    private FaunaLooks() {}

    public static final int PER_BREED = 5, MONSTER = 4, CRATER_FIRST = 4;

    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, NuclearSQ.MODID);
    public static final Supplier<AttachmentType<Integer>> LOOK = TYPES.register("mob_look",
            () -> AttachmentType.builder(() -> -1).serialize(Codec.INT, v -> v >= 0).sync(ByteBufCodecs.VAR_INT).build());

    private static final Map<EntityType<?>, Integer> COUNTS = new HashMap<>();

    private static final Map<VillagerProfession, Integer> JOBS = Map.of(
            VillagerProfession.ARMORER, 1, VillagerProfession.TOOLSMITH, 1, VillagerProfession.WEAPONSMITH, 1, VillagerProfession.MASON, 1, VillagerProfession.BUTCHER, 1, VillagerProfession.LEATHERWORKER, 1,
            VillagerProfession.LIBRARIAN, 2, VillagerProfession.CARTOGRAPHER, 2, VillagerProfession.CLERIC, 3);

    private static final int NO_JOB = 13;
    private static final List<VillagerProfession> TRADES = List.of(VillagerProfession.FARMER, VillagerProfession.LIBRARIAN, VillagerProfession.CLERIC, VillagerProfession.ARMORER, VillagerProfession.TOOLSMITH, VillagerProfession.WEAPONSMITH, VillagerProfession.BUTCHER,
            VillagerProfession.FISHERMAN, VillagerProfession.SHEPHERD, VillagerProfession.FLETCHER, VillagerProfession.CARTOGRAPHER, VillagerProfession.LEATHERWORKER, VillagerProfession.MASON, VillagerProfession.NONE, VillagerProfession.NITWIT);
    private static final List<VillagerType> BIOMES = List.of(VillagerType.PLAINS, VillagerType.DESERT, VillagerType.JUNGLE, VillagerType.SAVANNA, VillagerType.SNOW, VillagerType.SWAMP, VillagerType.TAIGA);
    private static final List<ResourceKey<CatVariant>> CATS = List.of(CatVariant.TABBY, CatVariant.BLACK, CatVariant.RED, CatVariant.SIAMESE, CatVariant.BRITISH_SHORTHAIR, CatVariant.CALICO, CatVariant.PERSIAN, CatVariant.RAGDOLL, CatVariant.WHITE, CatVariant.JELLIE, CatVariant.ALL_BLACK);

    static {
        for (EntityType<?> t : new EntityType<?>[] {EntityType.COW, EntityType.PIG, EntityType.CHICKEN, EntityType.SHEEP, EntityType.WOLF}) COUNTS.put(t, 4 * PER_BREED);
    }

    public static boolean hasBreeds(EntityType<?> type) {
        return COUNTS.containsKey(type);
    }

    public static int hash(Entity e) {
        long m = e.getUUID().getMostSignificantBits() ^ e.getUUID().getLeastSignificantBits();
        m *= 0x9E3779B97F4A7C15L;
        return (int) (m >>> 33);
    }

    public static int of(Entity e) {
        if (e.hasData(LOOK)) {
            int look = e.getData(LOOK);
            if (look >= 0) return look;
        }
        return switch (e) {
            case ZombieVillager z -> JOBS.getOrDefault(z.getVillagerData().getProfession(), 0) * BIOMES.size() + biome(z.getVillagerData().getType());
            case Villager v -> trade(v.getVillagerData().getProfession()) * BIOMES.size() + biome(v.getVillagerData().getType());
            case Cat c -> Math.max(0, CATS.indexOf(c.getVariant().unwrapKey().orElse(null)));
            case Frog f -> frog(f, hash(e));
            case Rabbit r -> switch (r.getVariant()) {
                case BROWN -> 0;
                case WHITE -> 1;
                case BLACK -> 2;
                case WHITE_SPLOTCHED -> 3;
                case GOLD -> 4;
                case SALT -> 5;
                case EVIL -> 6;
            };
            case Fox f -> (f.getVariant() == Fox.Type.SNOW ? 2 : 0) + (hash(e) % 4 == 0 ? 1 : 0);
            case Panda p -> switch (p.getVariant()) {
                case NORMAL -> 0;
                case LAZY -> 1;
                case WORRIED -> 2;
                case PLAYFUL -> 3;
                case AGGRESSIVE -> 4;
                case WEAK -> 5;
                case BROWN -> 6;
            };
            case Parrot p -> switch (p.getVariant()) {
                case RED_BLUE -> 0;
                case BLUE -> 1;
                case GREEN -> 2;
                case YELLOW_BLUE -> 3;
                case GRAY -> 4;
            };
            case Axolotl a -> a.getVariant().getId();
            case MushroomCow m -> (m.getVariant() == MushroomCow.MushroomType.BROWN ? 1 : 0) + hash(e) % 2 * 2;
            case Llama l when l.getType() == EntityType.LLAMA -> l.getVariant().getId();
            case Horse h -> horse(h);
            case TropicalFish t -> ((t.getVariant().getPackedId() * 256 + t.getBaseColor().getId() * 16 + t.getPatternColor().getId()) * 0x9E3779B1 >>> 7) % 6;
            case Strider s -> s.isSuffocating() ? 1 : hash(e) % 3 == 0 ? 3 : 0;
            case SnowGolem g -> {
                int look = hash(e) % MONSTER;
                yield g.hasPumpkin() || look == 2 ? look : 1;
            }
            default -> hash(e) % COUNTS.getOrDefault(e.getType(), MONSTER);
        };
    }

    public static int slime(Holder<Biome> biome) {
        if (biome.is(Biomes.SWAMP)) return 0;
        if (biome.is(Biomes.MANGROVE_SWAMP) || biome.is(Biomes.LUSH_CAVES) || biome.is(BiomeTags.IS_JUNGLE)) return 2;
        return biome.is(Tags.Biomes.IS_COLD_OVERWORLD) ? 3 : 1;
    }

    public static int magmaCube(Holder<Biome> biome) {
        if (biome.is(Biomes.BASALT_DELTAS)) return 1;
        if (biome.is(Biomes.SOUL_SAND_VALLEY)) return 2;
        return biome.is(Biomes.CRIMSON_FOREST) || biome.is(Biomes.WARPED_FOREST) ? 3 : 0;
    }

    private static int biome(VillagerType type) {
        return Math.max(0, BIOMES.indexOf(type));
    }

    private static int trade(VillagerProfession job) {
        int n = TRADES.indexOf(job);
        return n < 0 ? NO_JOB : n;
    }

    private static int frog(Frog f, int hash) {
        if (f.getVariant().is(FrogVariant.WARM)) return 1;
        if (f.getVariant().is(FrogVariant.COLD)) return 2;
        return hash % 4 == 0 ? 3 : 0;
    }

    private static int horse(Horse h) {
        if (h.getMarkings() != Markings.NONE && h.getMarkings() != Markings.WHITE) return 1;
        return switch (h.getVariant()) {
            case WHITE, GRAY -> 3;
            case CREAMY, CHESTNUT -> 0;
            case BROWN -> h.getMarkings() == Markings.WHITE ? 0 : 2;
            case BLACK, DARK_BROWN -> 2;
        };
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
