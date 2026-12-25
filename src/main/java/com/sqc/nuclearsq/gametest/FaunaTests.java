package com.sqc.nuclearsq.gametest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.fauna.CraterShape;
import com.sqc.nuclearsq.fauna.FaunaLooks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class FaunaTests {
    private FaunaTests() {}

    private static final int HIGH = 110, HALF = 8, THICK = 6;

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    @GameTest(template = "floor")
    public static void craterSizes(GameTestHelper h) {
        int[][] sizes = {{7, 9, 1, 2}, {5, 7, 4, 4}, {5, 9, 2, 4}, {9, 9, 4, 4}};
        for (int look = 0; look < 4; look++) for (int seed = 0; seed < 20; seed++) {
            Set<BlockPos> shape = CraterShape.of(BlockPos.ZERO, look, 1, seed);
            int wide = shape.stream().mapToInt(p -> Math.max(Math.abs(p.getX()), Math.abs(p.getZ()))).max().orElse(-1) * 2 + 1, deep = 1 - shape.stream().mapToInt(BlockPos::getY).min().orElse(1);
            check(wide >= sizes[look][0] && wide <= sizes[look][1] && deep >= sizes[look][2] && deep <= sizes[look][3], "Krater " + look + " ist " + wide + " breit und " + deep + " tief");
        }
        h.succeed();
    }

    @GameTest(template = "floor")
    public static void spidersAreHalfSize(GameTestHelper h) {
        List<Mob> all = List.of(h.spawnWithNoFreeWill(EntityType.SPIDER, new Vec3(3, 3, 4)), h.spawnWithNoFreeWill(EntityType.CAVE_SPIDER, new Vec3(6, 3, 4)));
        h.runAfterDelay(3, () -> {
            for (Mob m : all) check(Math.abs(m.getBbWidth() - m.getType().getWidth() / 2) < 0.01, m.getType() + " ist " + m.getBbWidth() + " breit");
            all.forEach(Entity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "floor")
    public static void beesAreSmallAndEndermenTall(GameTestHelper h) {
        Mob bee = h.spawnWithNoFreeWill(EntityType.BEE, new Vec3(3, 3, 4)), tall = h.spawnWithNoFreeWill(EntityType.ENDERMAN, new Vec3(6, 3, 4));
        h.runAfterDelay(3, () -> {
            check(Math.abs(bee.getBbWidth() - EntityType.BEE.getWidth() * 0.5) < 0.01, "Biene ist " + bee.getBbWidth() + " breit");
            check(Math.abs(tall.getBbHeight() - EntityType.ENDERMAN.getHeight() * 1.35) < 0.01, "Enderman ist " + tall.getBbHeight() + " hoch");
            bee.discard();
            tall.discard();
            h.succeed();
        });
    }

    @GameTest(template = "floor")
    public static void looksFollowTheVariant(GameTestHelper h) {
        Villager v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(4, 3, 4));
        Set<Integer> seen = new HashSet<>();
        for (VillagerProfession job : BuiltInRegistries.VILLAGER_PROFESSION) if (BuiltInRegistries.VILLAGER_PROFESSION.getKey(job).getNamespace().equals("minecraft")) {
            v.setVillagerData(v.getVillagerData().setProfession(job));
            check(seen.add(FaunaLooks.of(v)), job + " sieht aus wie ein anderer Beruf");
        }
        check(seen.size() == 15, seen.size() + " Berufe");
        seen.clear();
        for (VillagerType type : List.of(VillagerType.PLAINS, VillagerType.DESERT, VillagerType.JUNGLE, VillagerType.SAVANNA, VillagerType.SNOW, VillagerType.SWAMP, VillagerType.TAIGA)) {
            v.setVillagerData(v.getVillagerData().setType(type));
            check(seen.add(FaunaLooks.of(v)), type + " sieht aus wie ein anderes Biom");
        }
        Cat cat = h.spawnWithNoFreeWill(EntityType.CAT, new Vec3(4, 3, 4));
        seen.clear();
        BuiltInRegistries.CAT_VARIANT.holders().filter(c -> c.key().location().getNamespace().equals("minecraft")).forEach(c -> {
            cat.setVariant(c);
            check(seen.add(FaunaLooks.of(cat)), c.key().location() + " sieht aus wie eine andere Katze");
        });
        Parrot parrot = h.spawnWithNoFreeWill(EntityType.PARROT, new Vec3(4, 3, 4));
        for (Parrot.Variant p : Parrot.Variant.values()) {
            parrot.setVariant(p);
            check(FaunaLooks.of(parrot) == p.getId(), p + " hat Aussehen " + FaunaLooks.of(parrot));
        }
        SnowGolem golem = h.spawnWithNoFreeWill(EntityType.SNOW_GOLEM, new Vec3(4, 3, 4));
        golem.setPumpkin(false);
        check(FaunaLooks.of(golem) == 1 || FaunaLooks.of(golem) == 2, "Schneegolem ohne Kürbis hat Aussehen " + FaunaLooks.of(golem));
        for (Entity e : List.of(v, cat, parrot, golem)) e.discard();
        h.succeed();
    }

    @GameTest(template = "floor", batch = "fauna_slimes")
    public static void slimesFollowTheBiome(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 3, 4)), from = at.offset(-8, -8, -8), to = at.offset(8, 8, 8);
        Holder<Biome> before = level.getBiome(at);
        Map<ResourceKey<Biome>, Integer> slimes = Map.of(Biomes.SWAMP, 0, Biomes.PLAINS, 1, Biomes.DESERT, 1, Biomes.MANGROVE_SWAMP, 2, Biomes.JUNGLE, 2, Biomes.LUSH_CAVES, 2, Biomes.SNOWY_PLAINS, 3, Biomes.FROZEN_PEAKS, 3);
        Map<ResourceKey<Biome>, Integer> cubes = Map.of(Biomes.NETHER_WASTES, 0, Biomes.BASALT_DELTAS, 1, Biomes.SOUL_SAND_VALLEY, 2, Biomes.CRIMSON_FOREST, 3, Biomes.WARPED_FOREST, 3);
        try {
            for (var kind : List.of(Map.entry(EntityType.SLIME, slimes), Map.entry(EntityType.MAGMA_CUBE, cubes))) for (var e : kind.getValue().entrySet()) {
                FillBiomeCommand.fill(level, from, to, level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(e.getKey()));
                for (int i = 0; i < 6; i++) {
                    Slime s = h.spawnWithNoFreeWill(kind.getKey(), new Vec3(4, 3, 4));
                    int look = FaunaLooks.of(s);
                    s.discard();
                    check(look == e.getValue(), kind.getKey() + " in " + e.getKey().location() + " hat Aussehen " + look);
                }
            }
        } finally {
            FillBiomeCommand.fill(level, from, to, before);
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = "fauna_slimes")
    public static void slimesSplitIntoTheSameKind(GameTestHelper h) {
        for (EntityType<? extends Slime> type : List.of(EntityType.SLIME, EntityType.MAGMA_CUBE)) for (int look = 0; look < 4; look++) {
            Slime big = h.spawnWithNoFreeWill(type, new Vec3(4, 3, 4));
            big.setSize(4, true);
            big.setData(FaunaLooks.LOOK, look);
            AABB around = big.getBoundingBox().inflate(4);
            big.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
            big.remove(Entity.RemovalReason.KILLED);
            List<Slime> small = h.getLevel().getEntitiesOfClass(Slime.class, around, s -> s.getSize() == 2);
            check(small.size() >= 2, small.size() + " kleine " + type);
            for (Slime s : small) {
                check(FaunaLooks.of(s) == look, type + " mit Aussehen " + look + " zerfällt in Aussehen " + FaunaLooks.of(s));
                s.discard();
            }
        }
        h.succeed();
    }

    @GameTest(template = "floor")
    public static void calvesKeepTheBreed(GameTestHelper h) {
        Cow a = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(3, 3, 4)), b = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(5, 3, 4));
        a.setData(FaunaLooks.LOOK, 11);
        b.setData(FaunaLooks.LOOK, 13);
        a.spawnChildFromBreeding(h.getLevel(), b);
        List<Cow> all = h.getLevel().getEntitiesOfClass(Cow.class, a.getBoundingBox().inflate(4), Cow::isBaby);
        check(all.size() == 1, all.size() + " Kälber");
        int look = FaunaLooks.of(all.get(0));
        check(look >= 10 && look < 15, "Kalb hat Aussehen " + look);
        for (Cow c : List.of(a, b, all.get(0))) c.discard();
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 200)
    public static void curedVillagerKeepsTheJob(GameTestHelper h) {
        ZombieVillager z = h.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new Vec3(4, 3, 4));
        int[] looks = {0, 1, 2, 3};
        VillagerProfession[] jobs = {VillagerProfession.FARMER, VillagerProfession.WEAPONSMITH, VillagerProfession.LIBRARIAN, VillagerProfession.CLERIC};
        for (int i = 0; i < 4; i++) {
            z.setVillagerData(z.getVillagerData().setProfession(jobs[i]).setLevel(3));
            check(FaunaLooks.of(z) == looks[i] * 7, jobs[i] + " hat Aussehen " + FaunaLooks.of(z));
        }
        CompoundTag tag = new CompoundTag();
        z.addAdditionalSaveData(tag);
        tag.putInt("ConversionTime", 40);
        z.readAdditionalSaveData(tag);
        check(z.isConverting(), "Heilung startet nicht");
        h.succeedWhen(() -> {
            List<Villager> all = h.getLevel().getEntitiesOfClass(Villager.class, z.getBoundingBox().inflate(4));
            check(z.isRemoved() && all.size() == 1, all.size() + " Dorfbewohner");
            VillagerData data = all.get(0).getVillagerData();
            check(data.getProfession() == VillagerProfession.CLERIC && data.getLevel() == 3, "Beruf ist " + data.getProfession() + " Stufe " + data.getLevel());
            all.get(0).discard();
        });
    }

    private static void fill(ServerLevel level, BlockPos mid, BlockState top, BlockState rest) {
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-HALF, -THICK, -HALF), mid.offset(HALF, 4, HALF))) level.setBlock(p, p.getY() > mid.getY() ? Blocks.AIR.defaultBlockState() : p.getY() == mid.getY() ? top : rest, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static List<Zombie> zombies(ServerLevel level, BlockPos mid) {
        return level.getEntitiesOfClass(Zombie.class, new AABB(mid).inflate(20, 12, 20), z -> z.hasData(FaunaLooks.LOOK) && z.getData(FaunaLooks.LOOK) >= FaunaLooks.CRATER_FIRST);
    }

    private static void blast(GameTestHelper h, int look, int up) {
        ServerLevel level = h.getLevel();
        BlockPos mid = h.absolutePos(new BlockPos(4, up, 4)), chest = mid.offset(0, -2, 0), wall = mid.offset(1, -1, 0);
        fill(level, mid, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(wall, Blocks.OBSIDIAN.defaultBlockState());
        Creeper c = EntityType.CREEPER.create(level);
        c.setData(FaunaLooks.LOOK, look);
        c.moveTo(mid.getX() + 0.5, mid.getY() + 1, mid.getZ() + 0.5, 0, 0);
        level.addFreshEntity(c);
        c.ignite();
        Map<Integer, Double> top = new HashMap<>();
        h.onEachTick(() -> zombies(level, mid).forEach(z -> top.merge(z.getId(), z.getY(), Math::max)));
        h.runAfterDelay(50, () -> {
            check(!c.isAlive(), "Creeper lebt noch");
            check(level.getBlockState(mid).getCollisionShape(level, mid).isEmpty(), "Kein Loch unter dem Creeper");
            check(level.getBlockState(wall).is(Blocks.OBSIDIAN), "Obsidian ist weg");
            check(level.getBlockState(mid.offset(HALF, 0, HALF)).is(Blocks.GRASS_BLOCK), "Rand der Platte beschädigt");
        });
        h.runAfterDelay(look == CraterShape.FLASH ? 280 : 210, () -> {
            check(top.size() >= 3 && top.size() <= 10, top.size() + " Kraterzombies");
        });
        h.runAfterDelay(look == CraterShape.FLASH ? 520 : 420, () -> {
            List<Zombie> all = zombies(level, mid);
            for (Zombie z : all) {
                check(!z.isNoAi() && !z.isInvulnerable() && !z.noPhysics, "Zombie hängt noch fest bei " + z.position().subtract(Vec3.atLowerCornerOf(mid)));
                check(top.get(z.getId()) > mid.getY() + 0.9, "Zombie kam nur bis " + (top.get(z.getId()) - mid.getY()));
            }
            fill(level, mid, Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState());
            all.forEach(Entity::discard);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(mid).inflate(20, 12, 20)).forEach(Entity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "floor", timeoutTicks = 700)
    public static void sporeCreeperCrater(GameTestHelper h) {
        blast(h, CraterShape.SPORES, HIGH);
    }

    @GameTest(template = "floor", timeoutTicks = 700)
    public static void shrapnelCreeperCrater(GameTestHelper h) {
        blast(h, CraterShape.SHRAPNEL, HIGH + 25);
    }

    @GameTest(template = "floor", timeoutTicks = 700)
    public static void goreCreeperCrater(GameTestHelper h) {
        blast(h, CraterShape.GORE, HIGH + 50);
    }

    @GameTest(template = "floor", timeoutTicks = 700)
    public static void flashCreeperCrater(GameTestHelper h) {
        blast(h, CraterShape.FLASH, HIGH + 75);
    }
}
