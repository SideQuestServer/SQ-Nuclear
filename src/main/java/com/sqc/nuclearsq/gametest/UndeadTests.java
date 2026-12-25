package com.sqc.nuclearsq.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import com.google.gson.JsonParser;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.CorpseBlockEntity;
import com.sqc.nuclearsq.undead.SeveredLimb;
import com.sqc.nuclearsq.undead.UndeadBody;
import com.sqc.nuclearsq.undead.UndeadEntity;
import com.sqc.nuclearsq.undead.UndeadGrip;
import com.sqc.nuclearsq.undead.UndeadHazard;
import com.sqc.nuclearsq.undead.UndeadHerd;
import com.sqc.nuclearsq.undead.UndeadPowers;
import com.sqc.nuclearsq.undead.UndeadRegistry;
import com.sqc.nuclearsq.undead.UndeadSounds;
import com.sqc.nuclearsq.undead.UndeadType;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class UndeadTests {
    private UndeadTests() {}

    private static final String FLOOR = "floor", BATCH = "undead";

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    private static void noMoney(List<ItemStack> loot, String from) {
        for (ItemStack s : loot) {
            String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            check(!id.contains("gold") && !id.contains("coin") && !id.contains("emerald") && !id.contains("diamond"), from + ": " + id);
        }
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void lootIsUsefulWithoutMoney(GameTestHelper h) {
        var level = h.getLevel();
        var tables = level.getServer().reloadableRegistries();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        LootParams chest = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
        for (int t = 0; t < CorpseBlockEntity.TYPES; t++) {
            LootTable table = tables.getLootTable(CorpseBlockEntity.table(t));
            check(table != LootTable.EMPTY, "Leiche " + t + " ohne Beute");
            List<ItemStack> all = new ArrayList<>();
            for (int i = 0; i < 200; i++) all.addAll(table.getRandomItems(chest));
            check(all.size() >= 100, "Leiche " + t + ": nur " + all.size() + " Stapel in 200");
            noMoney(all, "Leiche " + t);
        }
        for (UndeadType t : UndeadType.ALL) {
            UndeadEntity e = t.entity().create(level);
            LootParams kill = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).withParameter(LootContextParams.THIS_ENTITY, e)
                    .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
            List<ItemStack> all = new ArrayList<>();
            for (int i = 0; i < 200; i++) all.addAll(tables.getLootTable(e.getLootTable()).getRandomItems(kill));
            check(!all.isEmpty(), t + " ohne Beute");
            check(all.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.ROTTEN_FLESH)), t + " ohne Beute normaler Zombies");
            check(all.stream().anyMatch(s -> !s.is(net.minecraft.world.item.Items.ROTTEN_FLESH)), t + " ohne eigene Beute");
            noMoney(all, t.name());
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void corpseIsSearchedOnce(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 4, 5);
        h.setBlock(p, UndeadRegistry.CORPSE_SUIT.get());
        CorpseBlockEntity be = h.getBlockEntity(p);
        be.setType(30);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.useBlock(p, player);
        int n = h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds()).size();
        check(be.loot(h.getLevel(), player) == -1, "zweimal durchsucht");
        h.useBlock(p, player);
        h.destroyBlock(p);
        check(h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds()).size() == n, "Beute doppelt");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 400)
    public static void crawlerFitsThroughHole(GameTestHelper h) {
        for (int x = 0; x < 15; x++) for (int y = 4; y < 8; y++) h.setBlock(new BlockPos(x, y, 7), x == 7 && y == 4 ? Blocks.AIR : Blocks.STONE);
        UndeadEntity e = UndeadType.CRAWLER.entity().create(h.getLevel());
        e.moveTo(h.absoluteVec(new Vec3(7.5, 4, 10.5)));
        h.getLevel().addFreshEntity(e);
        h.onEachTick(() -> {
            if (h.getTick() % 10 == 0) e.getNavigation().moveTo(h.absoluteVec(new Vec3(7.5, 4, 3.5)).x, h.absoluteVec(new Vec3(7.5, 4, 3.5)).y, h.absoluteVec(new Vec3(7.5, 4, 3.5)).z, 1);
        });
        h.succeedWhen(() -> check(h.relativeVec(e.position()).z < 5.5, "Kriecher noch bei " + h.relativeVec(e.position())));
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void undeadLeaveCreativePlayersAlone(GameTestHelper h) {
        List<UndeadEntity> all = new ArrayList<>();
        int i = 0;
        for (UndeadType t : UndeadType.ALL) {
            UndeadEntity e = t.entity().create(h.getLevel());
            e.moveTo(h.absoluteVec(new Vec3(1.5 + i % 5 * 2.9, 4, 1.5 + i / 5 * 2.9)));
            h.getLevel().addFreshEntity(e);
            all.add(e);
            i++;
        }
        h.runAfterDelay(60, () -> {
            for (UndeadEntity e : all) {
                LivingEntity t = e.getTarget();
                check(e.isAlive(), e.kind + " tot");
                check(t == null, e.kind + " jagt " + t);
            }
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 20)
    public static void soundsPlayInRandomOrder(GameTestHelper h) {
        var random = h.getLevel().random;
        List<List<UndeadSounds.Voice>> runs = new ArrayList<>();
        for (int z = 0; z < 3; z++) {
            var unused = new HashMap<List<UndeadSounds.Voice>, List<UndeadSounds.Voice>>();
            List<UndeadSounds.Voice> run = new ArrayList<>();
            for (int i = 0; i < UndeadSounds.CLICK.size(); i++) run.add(UndeadSounds.pick(UndeadSounds.CLICK, unused, random, 200));
            check(new HashSet<>(run).size() == UndeadSounds.CLICK.size(), "Laut doppelt vor dem Ende der Runde");
            runs.add(run);
        }
        check(!runs.get(0).equals(runs.get(1)) && !runs.get(1).equals(runs.get(2)), "gleiche Reihenfolge");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 20)
    public static void soundsAndTextsExist(GameTestHelper h) throws Exception {
        List<String> missing = new ArrayList<>();
        for (String lang : List.of("de_de", "en_us", "es_es", "fr_fr", "hu_hu", "pl_pl", "ru_ru", "uk_ua", "zh_cn")) {
            try (var in = UndeadTests.class.getResourceAsStream("/assets/" + NuclearSQ.MODID + "/lang/" + lang + ".json");
                 var sounds = UndeadTests.class.getResourceAsStream("/assets/" + NuclearSQ.MODID + "/sounds.json")) {
                var l = JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                var s = JsonParser.parseReader(new java.io.InputStreamReader(sounds, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                for (var id : BuiltInRegistries.SOUND_EVENT.keySet()) {
                    if (!id.getNamespace().equals(NuclearSQ.MODID) || !id.getPath().startsWith("undead_")) continue;
                    if (!s.has(id.getPath())) missing.add(id.getPath());
                    else if (!l.has(s.getAsJsonObject(id.getPath()).get("subtitle").getAsString())) missing.add(lang + " " + id.getPath());
                }
                for (UndeadType t : UndeadType.ALL) if (!l.has(t.entity().getDescriptionId())) missing.add(lang + " " + t);
            }
        }
        check(missing.isEmpty(), String.join(", ", missing));
        h.succeed();
    }

    private static final int READY = 65;

    private static ServerPlayer survivor(GameTestHelper h, double x, double z, float yaw) {
        var server = h.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "undead-test"), false);
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c);
        p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server, c, p, cookie) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet) {
            }

            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet, @javax.annotation.Nullable net.minecraft.network.PacketSendListener listener) {
            }
        };
        Vec3 at = h.absoluteVec(new Vec3(x, 4, z));
        p.moveTo(at.x, at.y, at.z, yaw, 0);
        p.setYHeadRot(yaw);
        p.setGameMode(GameType.SURVIVAL);
        h.getLevel().addNewPlayer(p);
        h.onEachTick(() -> {
            if (!p.isRemoved() && p.isAlive()) p.doTick();
        });
        return p;
    }

    private static void finish(GameTestHelper h, ServerPlayer p) {
        p.discard();
        h.succeed();
    }

    private static UndeadEntity put(GameTestHelper h, UndeadType t, double x, double z, float yaw) {
        UndeadEntity e = t.entity().create(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(x, 4, z));
        e.moveTo(at.x, at.y, at.z, yaw, 0);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    private static void aim(Player p, Vec3 at) {
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
    }

    private static void chop(Player p, UndeadEntity e, double side, double up, float damage) {
        aim(p, e.position().add(side, up, 0));
        e.invulnerableTime = 0;
        e.hurt(e.damageSources().playerAttack(p), damage);
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void limbsComeOffWhereHit(GameTestHelper h) {
        UndeadEntity e = put(h, UndeadType.BROKEN, 7.5, 5.5, 0);
        e.setNoAi(true);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(7.5, 4, 7.5));
        p.moveTo(at.x, at.y, at.z);
        chop(p, e, 0, 1.2, 1);
        check(e.cuts() == 0, "Treffer am Bauch trennt etwas ab: " + e.cuts());
        chop(p, e, 0.25, 1.2, 6);
        check(e.has(UndeadBody.ARM_R) && !e.has(UndeadBody.ARM_L), "linker Arm noch dran: " + e.cuts());
        e.setHealth(e.getMaxHealth());
        chop(p, e, -0.15, 0.4, 8);
        check(e.legless() && e.crawling() && e.getBbHeight() < 1, "Bein noch dran: " + e.cuts());
        List<SeveredLimb> parts = h.getLevel().getEntitiesOfClass(SeveredLimb.class, e.getBoundingBox().inflate(4));
        check(parts.size() == 2 && parts.stream().anyMatch(SeveredLimb::arm), "Teile: " + parts.size());
        e.setHealth(e.getMaxHealth());
        chop(p, e, 0, 0.5, 11);
        check(!e.isAlive() && !e.has(UndeadBody.HEAD), "Kopf ab, lebt aber: " + e.cuts());
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 200)
    public static void severedArmsSlowUntilShakenOff(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 7.5, 0);
        double free = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        for (int i = 0; i < 3; i++) {
            UndeadEntity e = put(h, UndeadType.BROKEN, 7.5, 5.5 - i, 0);
            e.setNoAi(true);
            Vec3 back = p.position();
            p.setPos(e.position().add(0, 0, 2));
            chop(p, e, 0.25, 1.2, 6);
            p.setPos(back);
            check(!e.has(UndeadBody.ARM_L), "Arm noch dran");
            e.discard();
        }
        h.runAfterDelay(150, () -> {
            double now = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            check(Math.abs(now / free - 0.65 * 0.65) < 0.01, "Tempo mit Armen: " + now / free + h.getLevel().getEntitiesOfClass(SeveredLimb.class, h.getBounds().inflate(6)).stream().map(l -> " " + l.tickCount + "@" + h.relativeVec(l.position())).toList());
            for (int i = 0; i < SeveredLimb.JUMPS; i++) p.jumpFromGround();
            check(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) / free - 1) < 0.01, "Arme halten noch fest");
            h.getLevel().getEntitiesOfClass(SeveredLimb.class, h.getBounds()).forEach(SeveredLimb::discard);
            finish(h, p);
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 260)
    public static void leaperKnocksDownForOneSecond(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 9.5, 180);
        int[] down = new int[2];
        h.runAfterDelay(READY, () -> put(h, UndeadType.LEAPER, 7.5, 4.5, 0).hunt(p));
        h.onEachTick(() -> {
            if (UndeadGrip.down(p)) down[0]++;
            else if (down[0] > 0 && down[1]++ == 0) {
                check(down[0] >= UndeadGrip.DOWN_TICKS - 1 && down[0] <= UndeadGrip.DOWN_TICKS + 1, "lag " + down[0] + " Ticks");
                check(p.getForcedPose() == null && p.getHealth() < 20, "Haltung " + p.getForcedPose() + ", Leben " + p.getHealth());
                finish(h, p);
            }
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 300)
    public static void grabberHoldsUntilSixJumps(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 8, 180);
        UndeadEntity[] e = new UndeadEntity[1];
        int[] held = new int[1];
        h.runAfterDelay(READY, () -> {
            e[0] = put(h, UndeadType.GRABBER, 7.5, 6, 0);
            e[0].hunt(p);
        });
        h.onEachTick(() -> {
            if (e[0] == null || e[0].state() != UndeadEntity.HOLD || ++held[0] < 50) return;
            check(UndeadGrip.held(p) && p.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "kann weglaufen");
            check(e[0].distanceTo(p) < 0.9, "Abstand " + e[0].distanceTo(p));
            for (int i = 1; i <= UndeadPowers.JUMPS; i++) {
                check(UndeadGrip.held(p), "schon nach " + (i - 1) + " Sprüngen frei");
                p.jumpFromGround();
            }
            check(!UndeadGrip.held(p) && p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "nicht frei");
            held[0] = -1000;
            finish(h, p);
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void twinLeavesHalfAndBloaterLeavesCloud(GameTestHelper h) {
        UndeadEntity twin = put(h, UndeadType.TWIN, 3.5, 3.5, 0), bloater = put(h, UndeadType.BLOATER, 11.5, 11.5, 0), other = put(h, UndeadType.BROKEN, 11.5, 9.5, 0);
        twin.kill();
        bloater.kill();
        h.runAfterDelay(3, () -> {
            check(h.getLevel().getEntitiesOfClass(UndeadEntity.class, twin.getBoundingBox().inflate(1.5), e -> e.kind == UndeadType.HALVED).size() == 1, "kein Halbierter");
            check(h.getLevel().getEntitiesOfClass(UndeadHazard.class, h.getBounds(), e -> e.kind() == UndeadHazard.CLOUD).size() == 1, "keine Wolke");
            check(bloater.isRemoved() && other.isAlive() && other.getHealth() == other.getMaxHealth(), "Platzer noch da oder Zombie verletzt");
            h.assertBlockPresent(Blocks.STONE, new BlockPos(11, 3, 11));
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 300)
    public static void spitterHitsFromDistance(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 12.5, 180);
        UndeadEntity[] e = new UndeadEntity[1];
        h.runAfterDelay(READY, () -> {
            e[0] = put(h, UndeadType.SPITTER, 7.5, 4.5, 0);
            e[0].hunt(p);
        });
        h.succeedWhen(() -> {
            check(p.getHealth() < 20 && e[0].distanceTo(p) > 3, "nicht getroffen");
            p.discard();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 200)
    public static void liquidatorTankExplodesOnlyFromBehind(GameTestHelper h) {
        UndeadEntity e = put(h, UndeadType.LIQUIDATOR, 7.5, 7.5, 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(e.position().add(0, 0, 2));
        float hp = e.getHealth();
        chop(p, e, 0, 1.2, 4);
        check(e.state() != UndeadEntity.LEAK && Math.abs(hp - e.getHealth() - 3) < 0.6, "vorne: " + (hp - e.getHealth()));
        p.setPos(e.position().add(0, 0, -2));
        chop(p, e, 0, 1.2, 4);
        check(e.state() == UndeadEntity.LEAK, "Flasche dicht");
        h.runAfterDelay(UndeadPowers.LEAK_TICKS + 5, () -> {
            check(e.isRemoved(), "nicht explodiert");
            h.assertBlockPresent(Blocks.STONE, new BlockPos(7, 3, 7));
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 300)
    public static void sleeperWakesNearbyAndHolds(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 12.5, 180);
        UndeadEntity e = put(h, UndeadType.SLEEPER, 7.5, 5.5, 0);
        e.finalizeSpawn(h.getLevel(), h.getLevel().getCurrentDifficultyAt(e.blockPosition()), net.minecraft.world.entity.MobSpawnType.NATURAL, null);
        h.runAfterDelay(READY, () -> {
            check(e.state() == UndeadEntity.SLEEP, "wach obwohl weit weg");
            p.setPos(e.position().add(0, 0, 1.6));
        });
        h.succeedWhen(() -> {
            check(UndeadGrip.held(p) && e.state() == UndeadEntity.WAKE, "packt nicht");
            p.discard();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void radiantIrradiatesWithinSixBlocks(GameTestHelper h) {
        UndeadEntity e = put(h, UndeadType.RADIANT, 7.5, 7.5, 0);
        h.runAfterDelay(5, () -> {
            Vec3 c = e.position().add(0, 1, 0);
            double near = UndeadPowers.radiance(h.getLevel(), c.add(1, 0, 0)), far = UndeadPowers.radiance(h.getLevel(), c.add(6.2, 0, 0));
            check(near > 0.1 && far == 0, "nah " + near + ", fern " + far);
            e.discard();
            check(UndeadPowers.radiance(h.getLevel(), c) == 0, "strahlt nach dem Verschwinden");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 300)
    public static void leaderPutsOutLight(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 13.5, 0);
        BlockPos torch = new BlockPos(5, 4, 3);
        h.setBlock(torch, Blocks.TORCH);
        h.runAfterDelay(READY, () -> put(h, UndeadType.LEADER, 7.5, 1.5, 0).hunt(p));
        h.succeedWhen(() -> {
            h.assertBlockNotPresent(Blocks.TORCH, torch);
            p.discard();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 400)
    public static void everyUprightZombieLandsHits(GameTestHelper h) {
        List<UndeadType> kinds = java.util.stream.Stream.of(UndeadType.ALL).filter(t -> t != UndeadType.BLOATER && t != UndeadType.SLEEPER && t != UndeadType.THROWER && t != UndeadType.WHISTLER && t != UndeadType.COLOSSUS).toList();
        List<UndeadEntity> all = new ArrayList<>();
        List<Player> prey = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            double x = 1.2 + i % 5 * 3, z = 1.2 + i / 5 * 3.4;
            UndeadEntity e = put(h, kinds.get(i), x, z, 0);
            Player p = h.makeMockPlayer(GameType.SURVIVAL);
            p.setPos(h.absoluteVec(new Vec3(x, 4, z + 1.1)));
            e.hunt(p);
            all.add(e);
            prey.add(p);
        }
        h.succeedWhen(() -> {
            List<String> none = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) if (prey.get(i).getHealth() >= 20) none.add(all.get(i).kind + " Zustand " + all.get(i).state());
            check(none.isEmpty(), "trifft nie: " + none);
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 300)
    public static void colossusThrowsPlayersAway(GameTestHelper h) {
        ServerPlayer p = survivor(h, 7.5, 6.5, 180);
        h.runAfterDelay(READY, () -> put(h, UndeadType.COLOSSUS, 7.5, 4.5, 0).hunt(p));
        h.succeedWhen(() -> {
            check(p.getHealth() < 14, "nicht getroffen: " + p.getHealth());
            p.discard();
        });
    }

    private static void box(GameTestHelper h, int x, int z) {
        for (BlockPos p : BlockPos.betweenClosed(x - 1, 4, z - 1, x + 1, 6, z + 1)) if (p.getX() != x || p.getZ() != z || p.getY() == 6) h.setBlock(p, Blocks.STONE);
    }

    @GameTest(template = FLOOR, batch = "undead_difficulty", timeoutTicks = 20)
    public static void difficultyRaisesHealthSpeedAndDamage(GameTestHelper h) {
        UndeadEntity e = put(h, UndeadType.HEADLESS, 7.5, 7.5, 0);
        double[][] v = new double[2][];
        var was = NuclearConfig.UNDEAD_DIFFICULTY.get();
        try {
            for (int i = 0; i < 2; i++) {
                NuclearConfig.UNDEAD_DIFFICULTY.set(i == 0 ? NuclearConfig.UndeadDifficulty.NORMAL : NuclearConfig.UndeadDifficulty.HARD);
                e.finalizeSpawn(h.getLevel(), h.getLevel().getCurrentDifficultyAt(e.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
                v[i] = new double[] {e.getAttributeBaseValue(Attributes.MAX_HEALTH), e.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), Math.pow(e.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), 2)};
            }
        } finally {
            NuclearConfig.UNDEAD_DIFFICULTY.set(was);
            NuclearConfig.UNDEAD_DIFFICULTY.save();
        }
        e.discard();
        check(v[0][0] == UndeadType.HEADLESS.health && v[0][1] == UndeadType.HEADLESS.damage, "Standard verändert: " + v[0][0] + ", " + v[0][1]);
        check(Math.abs(v[1][0] / v[0][0] - 1.5) < 0.01 && Math.abs(v[1][1] / v[0][1] - 1.5) < 0.01 && Math.abs(v[1][2] / v[0][2] - 1.15) < 0.01, "schwer wirkt nicht: " + java.util.Arrays.deepToString(v));
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "undead_call", timeoutTicks = 400)
    public static void noticingZombieCallsOthersBehindWall(GameTestHelper h) {
        for (int x = 0; x < 13; x++) for (int y = 4; y < 8; y++) h.setBlock(new BlockPos(x, y, 9), Blocks.STONE);
        ServerPlayer p = survivor(h, 1.5, 1.5, 0);
        UndeadEntity far = put(h, UndeadType.TWIN, 1.5, 13.5, 0);
        h.runAfterDelay(READY, () -> {
            check(far.getTarget() == null, "sieht durch die Wand");
            put(h, UndeadType.CRAWLER, 7.5, 7.5, 180);
        });
        h.succeedWhen(() -> {
            check(h.getTick() > READY && far.getTarget() == p, "kommt nicht: " + h.relativeVec(far.position()));
            p.discard();
        });
    }

    @GameTest(template = FLOOR, batch = "undead_group", timeoutTicks = 400)
    public static void zombiesGatherInLimitedGroups(GameTestHelper h) {
        int[][] steps = {{0, 1}, {3, 1}, {4, 2}, {8, 3}, {12, 4}, {16, 5}, {24, 5}, {25, 6}, {35, 7}, {45, 8}, {55, 9}};
        for (int[] s : steps) check(UndeadHerd.limit(s[0]) == s[1], "Level " + s[0] + ": " + UndeadHerd.limit(s[0]));
        gathers(h, 1, 5);
    }

    @GameTest(template = FLOOR, batch = "undead_group_weak", timeoutTicks = 400)
    public static void hordeStrengthShrinksGroups(GameTestHelper h) {
        gathers(h, 0.4, 2);
    }

    private static void gathers(GameTestHelper h, double strength, int max) {
        NuclearConfig.UNDEAD_HORDE_STRENGTH.set(strength);
        box(h, 1, 1);
        ServerPlayer p = survivor(h, 1.5, 1.5, 0);
        p.experienceLevel = 16;
        List<UndeadEntity> all = new ArrayList<>();
        for (int i = 0; i < 12; i++) all.add(put(h, UndeadType.HEADLESS, 4.5 + i % 4 * 3, 7.5 + i / 4 * 3, 0));
        h.runAfterDelay(300, () -> {
            NuclearConfig.UNDEAD_HORDE_STRENGTH.set(1.0);
            NuclearConfig.UNDEAD_HORDE_STRENGTH.save();
            int most = all.stream().mapToInt(e -> e.herd.group().size()).max().orElse(0);
            check(most > 1 && most <= max, "größte Gruppe " + most);
            all.forEach(UndeadEntity::discard);
            finish(h, p);
        });
    }

    @GameTest(template = FLOOR, batch = "undead_hordes_off", timeoutTicks = 200)
    public static void hordesCanBeTurnedOff(GameTestHelper h) {
        NuclearConfig.UNDEAD_HORDES.set(false);
        for (int x = 0; x < 13; x++) for (int y = 4; y < 8; y++) h.setBlock(new BlockPos(x, y, 9), Blocks.STONE);
        ServerPlayer p = survivor(h, 1.5, 1.5, 0);
        p.experienceLevel = 55;
        List<UndeadEntity> far = List.of(put(h, UndeadType.TWIN, 1.5, 13.5, 0), put(h, UndeadType.TWIN, 4.5, 13.5, 0));
        UndeadEntity near = put(h, UndeadType.CRAWLER, 7.5, 7.5, 180);
        h.runAfterDelay(100, () -> {
            NuclearConfig.UNDEAD_HORDES.set(true);
            NuclearConfig.UNDEAD_HORDES.save();
            check(near.getTarget() == p, "entdeckt den Spieler nicht");
            for (UndeadEntity e : far) check(!e.isAggressive() && e.getTarget() == null && e.herd.group().size() == 1, "Horde trotz Schalter");
            p.discard();
            h.succeed();
        });
    }
}
