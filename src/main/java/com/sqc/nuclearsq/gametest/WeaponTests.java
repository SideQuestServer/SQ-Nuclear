package com.sqc.nuclearsq.gametest;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import com.mojang.serialization.JsonOps;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.tool.ToolRegistry;
import com.sqc.nuclearsq.tool.ToolbenchBlock;
import com.sqc.nuclearsq.tool.ToolbenchCraftMenu;
import com.sqc.nuclearsq.tool.ToolbenchMenu;
import com.sqc.nuclearsq.undead.UndeadBody;
import com.sqc.nuclearsq.undead.UndeadEntity;
import com.sqc.nuclearsq.undead.UndeadType;
import com.sqc.nuclearsq.weapon.Binding;
import com.sqc.nuclearsq.weapon.Cost;
import com.sqc.nuclearsq.weapon.Extra;
import com.sqc.nuclearsq.weapon.Handle;
import com.sqc.nuclearsq.weapon.Head;
import com.sqc.nuclearsq.weapon.WeaponBenchMenu;
import com.sqc.nuclearsq.weapon.ToolCombat;
import com.sqc.nuclearsq.weapon.WeaponCombat;
import com.sqc.nuclearsq.weapon.WeaponItem;
import com.sqc.nuclearsq.weapon.WeaponMoves;
import com.sqc.nuclearsq.weapon.WeaponParts;
import com.sqc.nuclearsq.weapon.WeaponRegistry;
import com.sqc.nuclearsq.weapon.WeaponSkills;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class WeaponTests {
    private WeaponTests() {}

    private static final String FLOOR = "floor", BATCH = "weapon";

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    private static Player fighter(GameTestHelper h, WeaponParts parts, double x, double z) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(x, 4, z));
        p.moveTo(at.x, at.y, at.z);
        p.setItemInHand(InteractionHand.MAIN_HAND, WeaponItem.make(parts));
        return p;
    }

    private static <T extends LivingEntity> T put(GameTestHelper h, EntityType<T> type, double x, double z) {
        T e = type.create(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(x, 4, z));
        e.moveTo(at.x, at.y, at.z, 0, 0);
        e.setYBodyRot(0);
        e.setYHeadRot(0);
        if (e instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    private static UndeadEntity undead(GameTestHelper h, double x, double z) {
        UndeadEntity e = put(h, UndeadType.BROKEN.entity(), x, z);
        e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);
        e.setHealth(40);
        return e;
    }

    private static void aim(Player p, LivingEntity e, double side, double up) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, e.position().add(side, up, 0));
    }

    private static boolean strike(Player p, int swing) {
        ItemStack s = p.getMainHandItem();
        WeaponParts parts = WeaponItem.parts(s);
        return WeaponCombat.strike(p, s, parts, WeaponMoves.of(parts), swing);
    }

    private static void all(BiConsumer<WeaponParts, String> each) {
        for (Handle a : Handle.values()) for (Head b : Head.values()) for (Binding c : Binding.values()) for (Extra d : Extra.values()) {
            each.accept(new WeaponParts(a, b, c, d), a.id + "/" + b.id + "/" + c.id + "/" + d.id);
        }
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void everyCombinationWorks(GameTestHelper h) {
        int[] n = new int[1];
        Map<Cost, java.util.Set<Item>> items = new HashMap<>();
        all((p, name) -> {
            n[0]++;
            check(WeaponParts.unpack(p.pack()).equals(p), name + ": Netz");
            var json = WeaponParts.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow();
            check(WeaponParts.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(p), name + ": Speicher");
            for (int v : new int[] {p.damage(), p.speed(), p.reach(), p.durability()}) check(v >= 1 && v <= 10, name + ": Wert " + v);
            check(p.blocks() < 4.6f && WeaponItem.make(p).getMaxDamage() == p.uses(), name + ": Reichweite oder Haltbarkeit");
            WeaponMoves.Swing[] swings = WeaponMoves.of(p).set().swings();
            for (var s : swings) check(s.hit > 0 && s.hit < s.end && s.end < 3, name + ": Schlag " + s.hit + "/" + s.end);
            java.util.Set<Item> seen = new java.util.HashSet<>();
            for (Cost c : p.costs()) {
                check(!c.icon().isEmpty() && c.matches(c.icon()), name + ": Material fehlt " + c);
                var from = items.computeIfAbsent(new Cost(1, c.from()), k -> {
                    java.util.Set<Item> out = new java.util.HashSet<>();
                    for (Item i : BuiltInRegistries.ITEM) if (k.matches(new ItemStack(i))) out.add(i);
                    return out;
                });
                for (Item i : from) check(seen.add(i), name + ": Material doppelt " + i);
            }
        });
        check(n[0] == 800, "Kombinationen: " + n[0]);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void benchTakesExactMaterial(GameTestHelper h) {
        all((parts, name) -> {
            if (parts.binding() != Binding.WIRE && parts.extra() != Extra.WEIGHT) return;
            Player p = h.makeMockPlayer(GameType.SURVIVAL);
            WeaponBenchMenu m = new WeaponBenchMenu(1, p.getInventory());
            for (int k = 0; k < 4; k++) check(m.clickMenuButton(p, WeaponBenchMenu.pick(k, ((Enum<?>) parts.part(k)).ordinal())), name + ": Auswahl");
            check(m.parts().equals(parts), name + ": gewählt " + m.parts());
            check(!m.clickMenuButton(p, WeaponBenchMenu.BUILD), name + ": ohne Material gebaut");
            var costs = parts.costs();
            for (int i = 0; i < costs.size(); i++) p.getInventory().setItem(10 + i, costs.get(i).icon());
            ItemStack first = p.getInventory().getItem(10);
            first.shrink(1);
            check(!m.clickMenuButton(p, WeaponBenchMenu.BUILD), name + ": mit zu wenig gebaut");
            p.getInventory().setItem(10, costs.get(0).icon());
            check(m.clickMenuButton(p, WeaponBenchMenu.BUILD), name + ": nicht gebaut");
            int left = 0;
            ItemStack made = ItemStack.EMPTY;
            for (ItemStack s : p.getInventory().items) {
                if (s.is(WeaponRegistry.WEAPON.get())) made = s;
                else left += s.getCount();
            }
            check(left == 0 && !made.isEmpty() && WeaponItem.parts(made).equals(parts), name + ": übrig " + left + ", gebaut " + made);
        });
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        WeaponBenchMenu m = new WeaponBenchMenu(1, p.getInventory());
        for (int id : new int[] {-1, 4, 15, WeaponBenchMenu.pick(0, 5), WeaponBenchMenu.pick(3, 9), WeaponBenchMenu.pick(4, 0), 9999}) check(!m.clickMenuButton(p, id), "Knopf " + id);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void benchSwitchesBetweenPages(GameTestHelper h) {
        var pos = new net.minecraft.core.BlockPos(7, 4, 7);
        h.setBlock(pos, ToolRegistry.TOOLBENCH.get());
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        var access = ContainerLevelAccess.create(h.getLevel(), h.absolutePos(pos));
        var open = new net.minecraft.world.inventory.AbstractContainerMenu[1];
        java.util.function.Function<net.minecraft.world.MenuProvider, net.minecraft.world.inventory.AbstractContainerMenu> make = mp -> mp.createMenu(1, p.getInventory(), p);
        open[0] = make.apply(ToolbenchBlock.weapons(access));
        Vec3 at = h.absoluteVec(new Vec3(7.5, 4, 9));
        p.moveTo(at.x, at.y, at.z);
        check(open[0] instanceof WeaponBenchMenu && open[0].stillValid(p), "Waffenseite");
        check(open[0].clickMenuButton(p, ToolbenchBlock.SWITCH) && open[0].clickMenuButton(p, ToolbenchBlock.TO_MODULES), "zurück");
        check(make.apply(ToolbenchBlock.crafting(access)) instanceof ToolbenchCraftMenu c && c.clickMenuButton(p, ToolbenchBlock.TO_WEAPONS), "von der Werkbank");
        check(make.apply(ToolbenchBlock.modules(access)) instanceof ToolbenchMenu t && t.clickMenuButton(p, ToolbenchBlock.TO_WEAPONS), "von den Modulen");
        p.moveTo(at.x + 30, at.y, at.z);
        check(!open[0].stillValid(p), "aus der Ferne");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void swordsAndAxesNeedNoCharge(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(0), 7.5, 7.5);
        Pig pig = target(h);
        pig.setHealth(1000);
        aim(p, pig, 0, 0.5);
        for (var item : new net.minecraft.world.item.Item[] {net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.Items.DIAMOND_AXE}) {
            ItemStack s = new ItemStack(item);
            p.setItemInHand(InteractionHand.MAIN_HAND, s);
            s.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (a, m) -> p.getAttribute(a).addOrReplacePermanentModifier(m));
            int pause = ToolCombat.pause(p), expect = item == net.minecraft.world.item.Items.IRON_SWORD ? 13 : 20, hits = 0;
            check(pause == expect, s + ": Pause " + pause);
            for (int i = 0; i < 40; i++) WeaponCombat.tick(p);
            float full = (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            for (int i = 0; i < pause * 5; i++) {
                float before = pig.getHealth();
                pig.invulnerableTime = 0;
                p.attack(pig);
                float lost = before - pig.getHealth();
                if (lost > 0) {
                    hits++;
                    check(Math.abs(lost - full) < 0.01f, s + ": " + lost + " statt " + full);
                }
                WeaponCombat.tick(p);
            }
            check(hits == 5 || hits == 6, s + ": " + hits + " Treffer in 5 Pausen");
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, WeaponItem.make(WeaponParts.EXAMPLES.get(7)));
        WeaponCombat.attack(p);
        check(!WeaponCombat.swinging(p), "Waffenwechsel umgeht die Pause");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH)
    public static void heavyWeaponsHitHarder(GameTestHelper h) {
        WeaponParts knife = WeaponParts.EXAMPLES.get(7);
        for (Head head : new Head[] {Head.CONCRETE, Head.CHAIN, Head.SAW}) {
            WeaponParts heavy = new WeaponParts(Handle.REBAR, head, Binding.LEATHER, Extra.NONE);
            check(heavy.hit() > 2.5f * knife.hit(), head + " schlägt nur mit " + heavy.hit());
            check(heavy.hit() / heavy.pause() > 1.15f * knife.hit() / knife.pause(), head + " verliert über die Zeit gegen das Messer");
            WeaponParts most = new WeaponParts(Handle.REBAR, head, Binding.LEATHER, Extra.WEIGHT);
            check(most.hit() < 18, head + " tötet Spieler fast mit einem Schlag: " + most.hit());
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH)
    public static void lightWeaponsHitAtOnce(GameTestHelper h) {
        for (Head head : new Head[] {Head.SHARD, Head.BLADE, Head.TIP}) {
            WeaponParts parts = new WeaponParts(head == Head.TIP ? Handle.WOOD : Handle.SHORT, head, WeaponParts.EXAMPLES.get(0).binding(), Extra.NONE);
            float hit = WeaponMoves.of(parts).set().swings()[0].hit / (0.05f * parts.rate(0));
            check(hit <= 0.45f * parts.pause(), head + " trifft erst nach " + hit + " von " + parts.pause() + " Ticks");
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void swingHitsInTheMiddle(GameTestHelper h) {
        WeaponParts parts = WeaponParts.EXAMPLES.get(0);
        Player p = fighter(h, parts, 7.5, 7.5);
        UndeadEntity e = undead(h, 7.5, 5.8);
        aim(p, e, 0, 1.2);
        var s = WeaponMoves.of(parts).set().swings();
        int expect = (int) Math.ceil(s[0].hit / (0.05 * parts.rate(0)) - 1e-3), hits = 0;
        WeaponCombat.attack(p);
        check(WeaponCombat.swinging(p), "schlägt nicht");
        for (int i = 1; i <= expect; i++) {
            check(e.getHealth() == e.getMaxHealth(), "Treffer schon nach " + (i - 1) + " statt " + expect);
            WeaponCombat.tick(p);
        }
        check(e.getHealth() < e.getMaxHealth(), "kein Treffer nach " + expect);
        check(p.getMainHandItem().getDamageValue() == 1, "Haltbarkeit " + p.getMainHandItem().getDamageValue());
        float before = e.getHealth();
        e.invulnerableTime = 0;
        aim(p, e, 0, 1.2);
        for (int i = 0; i < 60; i++) {
            if (i == parts.pause() - expect) WeaponCombat.attack(p);
            WeaponCombat.tick(p);
        }
        check(e.getHealth() < before && p.getMainHandItem().getDamageValue() == 2, "zweiter Schlag: " + e.getHealth());
        check(!WeaponCombat.swinging(p), "hört nicht auf");
        WeaponCombat.attack(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        WeaponCombat.tick(p);
        check(!WeaponCombat.swinging(p), "schlägt ohne Waffe weiter");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void missCostsNothing(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(2), 7.5, 12.5);
        UndeadEntity far = undead(h, 7.5, 6.5), back = undead(h, 7.5, 14);
        aim(p, far, 0, 1.2);
        check(!strike(p, 0) && p.getMainHandItem().getDamageValue() == 0, "Treffer ins Leere");
        check(far.getHealth() == 40 && back.getHealth() == 40, "falsches Ziel");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void sawCutsArmOff(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(1), 7.5, 7.5);
        UndeadEntity e = undead(h, 7.5, 5.8);
        for (int i = 0; i < 3 && e.has(UndeadBody.ARM_L); i++) {
            aim(p, e, 0.25, 1.2);
            e.invulnerableTime = 0;
            e.setHealth(40);
            check(strike(p, 0), "kein Treffer");
        }
        check(!e.has(UndeadBody.ARM_L) && e.isAlive(), "Arm noch dran");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void concreteBreaksLegs(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(4), 7.5, 7.5);
        UndeadEntity e = undead(h, 7.5, 5.8);
        aim(p, e, 0, 0.8);
        check(strike(p, 1), "kein Treffer");
        check(e.isAlive() && e.legless() && e.crawling() && e.has(UndeadBody.LEG_L) && e.has(UndeadBody.LEG_R), "Beine: " + e.cuts());
        var tag = new net.minecraft.nbt.CompoundTag();
        e.saveWithoutId(tag);
        UndeadEntity again = UndeadType.BROKEN.entity().create(h.getLevel());
        again.load(tag);
        check(again.legless(), "nach dem Laden wieder gesund");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 120)
    public static void gearKnocksOverAndTheyGetUp(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(3), 7.5, 7.5);
        UndeadEntity e = undead(h, 7.5, 5.8);
        aim(p, e, 0, 1.2);
        h.runAfterDelay(5, () -> {
            check(e.downTicks() == 0, "liegt schon");
            check(strike(p, 0), "kein Treffer");
        });
        h.runAfterDelay(12, () -> check(e.downTicks() > 15, "steht noch: " + e.downTicks()));
        h.runAfterDelay(50, () -> {
            check(e.downTicks() == 0 && !e.legless(), "steht nicht auf: " + e.downTicks());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void flailHitsSeveral(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(6), 7.5, 7.5);
        UndeadEntity[] all = {undead(h, 7.5, 5.8), undead(h, 6.2, 6.1), undead(h, 8.8, 6.1)};
        aim(p, all[0], 0, 1.2);
        check(strike(p, 0), "kein Treffer");
        for (UndeadEntity e : all) check(e.getHealth() < 40, "nicht alle getroffen");
        check(p.getMainHandItem().getDamageValue() == 1, "Haltbarkeit je Schlag");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void shardStabsFromBehind(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(7), 7.5, 7.5);
        UndeadEntity e = undead(h, 7.5, 6.2);
        aim(p, e, 0, 1.2);
        check(strike(p, 0), "von vorn");
        float front = 40 - e.getHealth();
        e.setHealth(40);
        e.setYBodyRot(180);
        e.yBodyRotO = 180;
        e.invulnerableTime = 0;
        aim(p, e, 0, 1.2);
        check(strike(p, 0), "von hinten");
        check(40 - e.getHealth() > front * 2, "vorn " + front + ", hinten " + (40 - e.getHealth()));
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 160)
    public static void extrasWork(GameTestHelper h) {
        LivingEntity[] pigs = new LivingEntity[3];
        Extra[] extras = {Extra.NAILS, Extra.BARBED, Extra.FIRE};
        float[] after = new float[1];
        h.runAfterDelay(2, () -> {
            for (int i = 0; i < 3; i++) {
                Player p = fighter(h, new WeaponParts(Handle.WOOD, Head.BLADE, Binding.LEATHER, extras[i]), 3.5 + i * 4, 7.5);
                Pig pig = put(h, EntityType.PIG, 3.5 + i * 4, 6);
                pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
                pig.setHealth(60);
                aim(p, pig, 0, 0.5);
                check(strike(p, 0), extras[i].id + ": kein Treffer");
                pigs[i] = pig;
            }
            check(WeaponCombat.bleeding(pigs[0]) && !WeaponCombat.bleeding(pigs[1]), "Nägel bluten nicht");
            check(pigs[1].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Stacheldraht bremst nicht");
            check(pigs[2].isOnFire(), "Öllappen brennt nicht");
            after[0] = pigs[0].getHealth();
        });
        h.runAfterDelay(110, () -> {
            check(!WeaponCombat.bleeding(pigs[0]) && Math.abs(after[0] - pigs[0].getHealth() - 4) < 0.01, "Blutung: " + (after[0] - pigs[0].getHealth()));
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void weaponBreaksWhenUsedUp(GameTestHelper h) {
        var server = h.getLevel();
        ItemStack s = WeaponItem.make(WeaponParts.EXAMPLES.get(7));
        s.setDamageValue(s.getMaxDamage() - 1);
        boolean[] broke = new boolean[1];
        s.hurtAndBreak(1, server, null, i -> broke[0] = true);
        check(broke[0] && s.isEmpty(), "bricht nicht");
        ItemStack club = WeaponItem.make(WeaponParts.EXAMPLES.get(0));
        check(club.getItem().isValidRepairItem(club, new ItemStack(net.minecraft.world.item.Items.LEATHER)) && !club.getItem().isValidRepairItem(club, new ItemStack(net.minecraft.world.item.Items.STICK)), "Reparatur");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void craftingGridRepairs(GameTestHelper h) {
        ItemStack stick = new ItemStack(net.minecraft.world.item.Items.STICK);
        for (Binding b : Binding.values()) for (Extra x : Extra.values()) {
            WeaponParts parts = new WeaponParts(Handle.PIPE, Head.SAW, b, x);
            ItemStack worn = WeaponItem.make(parts), unit = b.costs()[0].icon().copyWithCount(1);
            int max = worn.getMaxDamage(), step = max / 4;
            worn.setDamageValue(max - 1);
            worn.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Test"));
            ItemStack one = craft(h, worn, unit), four = craft(h, unit, unit, worn, unit, unit);
            check(one.getDamageValue() == max - 1 - step && WeaponItem.parts(one).equals(parts) && one.getMaxDamage() == max && one.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME), b + ": ein Stück ergibt " + one + " mit " + one.getDamageValue() + " von " + max);
            check(!four.isEmpty() && four.getDamageValue() == Math.max(0, max - 1 - 4 * step) && WeaponItem.parts(four).equals(parts), b + ": vier Stücke ergeben " + four);
            check(craft(h, worn, stick).isEmpty() && craft(h, worn, unit, stick).isEmpty() && craft(h, worn).isEmpty(), b + ": falsches Material");
            check(craft(h, worn, worn).isEmpty() && craft(h, worn, worn, unit).isEmpty(), b + ": zwei Waffen");
            check(craft(h, WeaponItem.make(parts), unit).isEmpty(), b + ": heile Waffe");
            ItemStack light = WeaponItem.make(parts);
            light.setDamageValue(step);
            check(craft(h, light, unit).getDamageValue() == 0 && craft(h, light, unit, unit).isEmpty(), b + ": Material verschwendet");
        }
        var p = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "bench"));
        var bench = new com.sqc.nuclearsq.tool.ToolbenchCraftMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(), p.blockPosition()));
        ItemStack club = WeaponItem.make(WeaponParts.EXAMPLES.get(0));
        int worn = club.getMaxDamage() / 2;
        club.setDamageValue(worn);
        bench.getSlot(1).set(club);
        bench.getSlot(5).set(new ItemStack(net.minecraft.world.item.Items.LEATHER, 5));
        ItemStack out = bench.getSlot(0).getItem().copy();
        check(out.getDamageValue() == worn - club.getMaxDamage() / 4 && WeaponItem.parts(out).equals(WeaponParts.EXAMPLES.get(0)), "Werkzeugbank zeigt " + out);
        bench.getSlot(0).onTake(p, out);
        check(bench.getSlot(1).getItem().isEmpty() && bench.getSlot(5).getItem().getCount() == 4, "Werkzeugbank verbraucht falsch");
        h.succeed();
    }

    private static ItemStack craft(GameTestHelper h, ItemStack... in) {
        java.util.List<ItemStack> grid = new java.util.ArrayList<>(java.util.List.of(in));
        while (grid.size() < 9) grid.add(ItemStack.EMPTY);
        var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, grid);
        return h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, h.getLevel())
                .map(r -> r.value().assemble(input, h.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static float fight(Player p, Pig pig, WeaponParts parts, int every, int ticks) {
        p.setItemInHand(InteractionHand.MAIN_HAND, WeaponItem.make(parts));
        float sum = 0;
        int last = -99;
        String name = parts.handle().id + "/" + parts.head().id;
        for (int i = 0; i < ticks; i++) {
            if (pig.invulnerableTime > 0) pig.invulnerableTime--;
            if (i % every == 0) WeaponCombat.attack(p);
            pig.setHealth(1000);
            WeaponCombat.tick(p);
            p.getMainHandItem().setDamageValue(0);
            float lost = 1000 - pig.getHealth();
            if (lost == 0) continue;
            boolean more = parts.head() == Head.BLADE || parts.head() == Head.CLUB;
            check(Math.abs(lost - parts.hit()) < 0.01f || more && Math.abs(lost - parts.hit() * 1.5f) < 0.01f, name + ": " + lost + " statt " + parts.hit());
            check(i - last >= 10, name + ": zweiter Treffer nach " + (i - last));
            last = i;
            sum += lost;
        }
        for (int i = 0; i < 40; i++) WeaponCombat.tick(p);
        pig.invulnerableTime = 0;
        return sum / ticks * 20;
    }

    private static Pig target(GameTestHelper h) {
        Pig pig = put(h, EntityType.PIG, 7.5, 6);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        return pig;
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void weaponsAreBalanced(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(0), 7.5, 7.5);
        Pig pig = target(h);
        aim(p, pig, 0, 0.5);
        StringBuilder out = new StringBuilder();
        for (Handle a : Handle.values()) for (Head b : Head.values()) {
            WeaponParts parts = new WeaponParts(a, b, Binding.LEATHER, Extra.NONE);
            float dps = fight(p, pig, parts, 1, 600), expect = parts.hit() * 20 / parts.pause() * (b == Head.CLUB ? 7 / 6f : b == Head.BLADE ? 1.1f : 1);
            fight(p, pig, parts, 7, 300);
            if (dps < 6 || dps > 13 || Math.abs(dps / expect - 1) > (b == Head.BLADE ? 0.2f : 0.06f)) out.append(a.id).append('/').append(b.id).append(' ').append(dps).append('/').append(expect).append("  ");
        }
        check(out.isEmpty(), "Schaden pro Sekunde: " + out);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void oneClickIsOneSwing(GameTestHelper h) {
        WeaponParts parts = WeaponParts.EXAMPLES.get(0);
        Player p = fighter(h, parts, 7.5, 7.5);
        Pig pig = target(h);
        aim(p, pig, 0, 0.5);
        ItemStack s = p.getMainHandItem();
        WeaponCombat.attack(p);
        check(p.getCooldowns().isOnCooldown(s.getItem()), "Pause wird nicht angezeigt");
        for (int i = 0; i < 100; i++) {
            if (i > 0 && i < parts.pause() - 5) WeaponCombat.attack(p);
            pig.invulnerableTime = 0;
            WeaponCombat.tick(p);
        }
        check(s.getDamageValue() == 1, "Treffer aus einem Klick: " + s.getDamageValue());
        WeaponCombat.attack(p);
        for (int i = 1; i < parts.pause(); i++) {
            if (i == 3) p.setItemInHand(InteractionHand.MAIN_HAND, WeaponItem.make(WeaponParts.EXAMPLES.get(7)));
            WeaponCombat.tick(p);
        }
        WeaponCombat.attack(p);
        check(!WeaponCombat.swinging(p), "Waffenwechsel umgeht die Pause");
        WeaponCombat.tick(p);
        check(WeaponCombat.swinging(p), "früher Klick verloren");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void hasteShortensThePause(GameTestHelper h) {
        WeaponParts parts = WeaponParts.EXAMPLES.get(1);
        Player p = fighter(h, parts, 7.5, 7.5);
        Pig pig = target(h);
        aim(p, pig, 0, 0.5);
        float normal = fight(p, pig, parts, 1, 600);
        var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "test"), 0.5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        float fast = fight(p, pig, parts, 1, 600);
        check(fast / normal > 1.4f && fast / normal < 1.6f, "Tempo wirkt nicht: " + normal + ", " + fast);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void heavyHeadsKnockShieldsAside(GameTestHelper h) {
        for (Head head : Head.values()) {
            Player p = fighter(h, new WeaponParts(Handle.WOOD, head, Binding.LEATHER, Extra.NONE), 7.5, 7.5);
            Player other = h.makeMockPlayer(GameType.SURVIVAL);
            Vec3 at = h.absoluteVec(new Vec3(7.5, 4, 6));
            other.moveTo(at.x, at.y, at.z, 0, 0);
            other.setYHeadRot(0);
            other.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
            h.getLevel().addFreshEntity(other);
            other.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 8; i++) other.tick();
            other.moveTo(at.x, at.y, at.z, 0, 0);
            other.setYHeadRot(0);
            check(other.isBlocking(), "blockt nicht");
            aim(p, other, 0, 1);
            strike(p, 0);
            boolean heavy = head == Head.SAW || head == Head.CONCRETE || head == Head.CHAIN;
            check(other.getHealth() == other.getMaxHealth(), head.id + ": durch den Schild");
            check(other.getCooldowns().isOnCooldown(net.minecraft.world.item.Items.SHIELD) == heavy, head.id + ": Schild aus");
            other.discard();
        }
        h.succeed();
    }

    private static Player skilled(GameTestHelper h, Head head) {
        for (WeaponParts w : WeaponParts.EXAMPLES) if (w.head() == head) return fighter(h, w, 7.5, 8.5);
        throw new IllegalStateException();
    }

    private static Pig tough(GameTestHelper h, double x, double z) {
        Pig pig = put(h, EntityType.PIG, x, z);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        pig.setHealth(1000);
        return pig;
    }

    private static void swingThrough(Player p) {
        for (int i = 0; i < 60; i++) WeaponCombat.tick(p);
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void headsHaveTheirOwnEffect(GameTestHelper h) {
        Pig pig = tough(h, 7.5, 7);
        java.util.EnumMap<Head, Integer> stuns = new java.util.EnumMap<>(Head.class), strong = new java.util.EnumMap<>(Head.class);
        for (Head head : Head.values()) {
            Player p = skilled(h, head);
            aim(p, pig, 0, 0.5);
            float hit = WeaponItem.parts(p.getMainHandItem()).hit();
            for (int i = 0; i < 120; i++) {
                pig.setHealth(1000);
                pig.invulnerableTime = 0;
                p.getMainHandItem().setDamageValue(0);
                check(strike(p, 0), head + ": kein Treffer");
                if (WeaponSkills.stunned(pig)) stuns.merge(head, 1, Integer::sum);
                if (1000 - pig.getHealth() > hit * 1.4f) strong.merge(head, 1, Integer::sum);
            }
            check(head != Head.SHARD || WeaponCombat.bleeding(pig), "blutet nicht");
            check(pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) == (head == Head.CLUB || head == Head.CONCRETE || head == Head.CHAIN), head + ": bremst falsch");
            pig.removeAllEffects();
        }
        check(stuns.keySet().equals(java.util.Set.of(Head.CONCRETE)), "betäubt: " + stuns);
        check(strong.getOrDefault(Head.CLUB, 0) == 40 && strong.getOrDefault(Head.BLADE, 0) > 5 && strong.getOrDefault(Head.BLADE, 0) < 50 && strong.size() == 2, "kritisch: " + strong);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void armorAgainstTipAndGear(GameTestHelper h) {
        float[] lost = new float[2];
        Head[] heads = {Head.TIP, Head.GEAR};
        for (int k = 0; k < 2; k++) {
            UndeadEntity e = undead(h, 7.5, 7);
            e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(20);
            e.setHealth(1000);
            ItemStack chest = new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE);
            e.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
            Player p = skilled(h, heads[k]);
            aim(p, e, 0, 1.2);
            check(strike(p, 0), "kein Treffer");
            lost[k] = (1000 - e.getHealth()) / WeaponItem.parts(p.getMainHandItem()).hit();
            if (k == 1) check(e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getDamageValue() >= 4, "Rüstung heil");
            e.discard();
        }
        check(lost[0] > lost[1] * 1.3f, "Spitze " + lost[0] + ", Zahnrad " + lost[1]);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void onlyBigThingsPushFar(GameTestHelper h) {
        double[] speed = new double[3];
        Head[] heads = {Head.SHARD, Head.CLUB, Head.CONCRETE};
        for (int k = 0; k < 3; k++) {
            Player target = fighter(h, WeaponParts.EXAMPLES.get(0), 7.5, 7);
            target.setHealth(20);
            Player p = skilled(h, heads[k]);
            aim(p, target, 0, 1.2);
            target.setDeltaMovement(Vec3.ZERO);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(target, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().playerAttack(p), 1)));
            target.knockback(0.4, 0, 1);
            speed[k] = target.getDeltaMovement().horizontalDistance();
        }
        check(speed[0] < 0.08 && speed[1] < 0.2 && speed[2] > 0.4, "Rückstoß " + java.util.Arrays.toString(speed));
        UndeadEntity small = undead(h, 5, 5), big = put(h, UndeadType.COLOSSUS.entity(), 10, 10);
        check(com.sqc.nuclearsq.weapon.SizeKnockback.push(small) < 0.4f && com.sqc.nuclearsq.weapon.SizeKnockback.push(big) > 1, "Zombies");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void rightClickSkillsWork(GameTestHelper h) {
        for (Head head : Head.values()) {
            if (head == Head.TIP || head == Head.BLADE) continue;
            Pig pig = tough(h, 7.5, head == Head.CHAIN ? 4 : 7);
            pig.setDeltaMovement(Vec3.ZERO);
            Player p = skilled(h, head);
            aim(p, pig, 0, 0.5);
            check(WeaponCombat.skill(p), head + ": startet nicht");
            check(!WeaponCombat.skill(p), head + ": doppelt");
            swingThrough(p);
            check(pig.getHealth() < 1000 && p.getMainHandItem().getDamageValue() == 1, head + ": kein Treffer");
            Vec3 v = pig.getDeltaMovement();
            switch (head) {
                case CLUB, GEAR -> check(v.z < -0.4, head + ": Rückstoß " + v);
                case CHAIN -> check(v.z > 0.3 && pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), head + ": zieht nicht " + v);
                case CONCRETE -> check(WeaponSkills.stunned(pig), head + ": betäubt nicht");
                default -> check(WeaponCombat.bleeding(pig), head + ": blutet nicht");
            }
            check(!WeaponCombat.skill(p), head + ": keine Wartezeit");
            for (int i = 0; i < WeaponSkills.cooldown(head); i++) WeaponCombat.tick(p);
            check(WeaponCombat.skill(p), head + ": kommt nicht wieder");
            pig.discard();
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void noSkillKillsAPlayerAtOnce(GameTestHelper h) {
        for (Head head : new Head[] {Head.SAW, Head.BLADE, Head.CLUB}) for (int i = 0; i < 12; i++) {
            Player target = fighter(h, WeaponParts.EXAMPLES.get(0), 7.5, 7), p = fighter(h, new WeaponParts(Handle.REBAR, head, Binding.LEATHER, Extra.WEIGHT), 7.5, 8.5);
            h.getLevel().addFreshEntity(target);
            aim(p, target, 0, 1.2);
            check(WeaponCombat.skill(p), head + ": startet nicht");
            swingThrough(p);
            check(target.getHealth() < 15 && target.getHealth() > 0, head + ": Spieler hat noch " + target.getHealth());
            target.discard();
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void backstabKeepsTheLimit(GameTestHelper h) {
        WeaponParts parts = new WeaponParts(Handle.REBAR, Head.SHARD, Binding.LEATHER, Extra.NONE);
        Player target = fighter(h, WeaponParts.EXAMPLES.get(0), 7.5, 7), p = fighter(h, parts, 7.5, 5.5);
        target.setYRot(0);
        target.setYBodyRot(0);
        h.getLevel().addFreshEntity(target);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1));
        float plain = parts.hit() + ((float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) - 1) * parts.pause() / 12.5f;
        check(plain * 1.8f > 20, "Rueckenstich waere ohne Grenze nur " + plain * 1.8f);
        aim(p, target, 0, 1.2);
        check(strike(p, 0), "kein Treffer");
        check(target.getHealth() > 0 && target.getHealth() < 20, "Spieler hat noch " + target.getHealth());
        target.discard();
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void spearFliesAndComesBack(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(2), 7.5, 12.5);
        Pig pig = tough(h, 7.5, 6);
        aim(p, pig, 0, 0.6);
        check(WeaponCombat.skill(p), "startet nicht");
        swingThrough(p);
        check(p.getMainHandItem().isEmpty() && !WeaponCombat.swinging(p), "Speer noch in der Hand");
        h.runAfterDelay(40, () -> {
            check(pig.getHealth() < 1000, "nicht getroffen");
            var all = h.getLevel().getEntitiesOfClass(com.sqc.nuclearsq.weapon.ThrownWeapon.class, h.getBounds());
            check(all.size() == 1, "Speere: " + all.size());
            var tag = new net.minecraft.nbt.CompoundTag();
            all.get(0).saveWithoutId(tag);
            var again = WeaponRegistry.THROWN.get().create(h.getLevel());
            again.load(tag);
            check(WeaponItem.parts(again.shown()).equals(WeaponParts.EXAMPLES.get(2)), "nach dem Laden falsch");
            Player other = h.makeMockPlayer(GameType.SURVIVAL);
            all.get(0).playerTouch(other);
            int found = 0;
            for (ItemStack s : other.getInventory().items) if (s.is(WeaponRegistry.WEAPON.get()) && WeaponItem.parts(s).equals(WeaponParts.EXAMPLES.get(2)) && s.getDamageValue() == 1) found++;
            check(found == 1 && all.get(0).isRemoved(), "nicht aufgehoben: " + found);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void nextSpearComesFromTheBag(GameTestHelper h) {
        for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
            Player p = h.makeMockPlayer(mode);
            p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(7.5, 2, 12.5)));
            var inv = p.getInventory();
            WeaponParts first = WeaponParts.EXAMPLES.get(2), second = new WeaponParts(Handle.WOOD, Head.TIP, Binding.WIRE, Extra.NAILS);
            inv.setItem(0, WeaponItem.make(first));
            inv.setItem(1, WeaponItem.make(WeaponParts.EXAMPLES.get(0)));
            inv.setItem(3, WeaponItem.make(first));
            inv.setItem(20, WeaponItem.make(second));
            check(WeaponSkills.spears(p) == 3, mode + ": gezählt " + WeaponSkills.spears(p));
            check(WeaponCombat.skill(p), mode + ": startet nicht");
            for (int i = 0; i < 25; i++) WeaponCombat.tick(p);
            check(WeaponItem.parts(p.getMainHandItem()).equals(second) && inv.getItem(20).isEmpty() && WeaponSkills.spears(p) == 2, mode + ": nächster Speer " + p.getMainHandItem());
            int before = inv.items.stream().mapToInt(ItemStack::getCount).sum();
            WeaponCombat.skill(p);
            for (int i = 0; i < 25; i++) WeaponCombat.tick(p);
            check(WeaponSkills.spears(p) == 2 && before == 3, mode + ": Abklingzeit übersprungen");
            for (int i = 0; i < 40; i++) WeaponCombat.tick(p);
            check(WeaponCombat.skill(p), mode + ": zweiter Wurf");
            for (int i = 0; i < 25; i++) WeaponCombat.tick(p);
            check(WeaponItem.parts(p.getMainHandItem()).equals(first) && inv.getItem(3).isEmpty() && WeaponSkills.spears(p) == 1 && !inv.getItem(1).isEmpty(), mode + ": aus der Leiste");
            for (int i = 0; i < 70; i++) WeaponCombat.tick(p);
            check(WeaponCombat.skill(p), mode + ": dritter Wurf");
            for (int i = 0; i < 25; i++) WeaponCombat.tick(p);
            check(p.getMainHandItem().isEmpty() && WeaponSkills.spears(p) == 0 && !inv.getItem(1).isEmpty(), mode + ": Hand am Ende " + p.getMainHandItem());
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void spearFinishesTheWeak(GameTestHelper h) {
        Player p = fighter(h, WeaponParts.EXAMPLES.get(2), 7.5, 12.5);
        Pig strong = tough(h, 7.5, 6), weak = tough(h, 10.5, 6);
        weak.setHealth(400);
        float hit = WeaponParts.EXAMPLES.get(2).hit();
        aim(p, strong, 0, 0.6);
        check(WeaponCombat.skill(p), "startet nicht");
        swingThrough(p);
        Player q = fighter(h, WeaponParts.EXAMPLES.get(2), 10.5, 12.5);
        aim(q, weak, 0, 0.6);
        check(WeaponCombat.skill(q), "startet nicht");
        swingThrough(q);
        h.runAfterDelay(40, () -> {
            float a = 1000 - strong.getHealth(), b = 400 - weak.getHealth();
            check(Math.abs(a - hit * 1.2f) < 0.2f && Math.abs(b - hit * 2.4f) < 0.2f, "voll " + a + ", schwach " + b + ", Schlag " + hit);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void parryThenCounter(GameTestHelper h) {
        Player p = skilled(h, Head.BLADE);
        UndeadEntity e = undead(h, 7.5, 7);
        aim(p, e, 0, 1.2);
        p.setYBodyRot(p.getYRot());
        check(WeaponCombat.skill(p), "startet nicht");
        WeaponCombat.tick(p);
        check(!p.hurt(p.damageSources().mobAttack(e), 5) && p.getHealth() == p.getMaxHealth(), "nicht geblockt");
        float full = WeaponItem.parts(p.getMainHandItem()).hit();
        e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
        swingThrough(p);
        check(40 - e.getHealth() > full * 1.4f, "Gegenhieb " + (40 - e.getHealth()) + " statt " + full * 1.5f);
        p.invulnerableTime = 0;
        check(p.hurt(p.damageSources().mobAttack(e), 5), "blockt ewig");
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 9));
        WeaponCombat.attack(p);
        check(!WeaponCombat.swinging(p), "betäubt und schlägt trotzdem");
        e.invulnerableTime = 0;
        check(!e.hurt(p.damageSources().playerAttack(p), 5), "betäubt und trifft trotzdem");
        h.succeed();
    }
}
