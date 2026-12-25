package com.sqc.nuclearsq.gametest;

import java.util.HashMap;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.exo.ExoEvents;
import com.sqc.nuclearsq.exo.ExoJetpack;
import com.sqc.nuclearsq.exo.ExoModule;
import com.sqc.nuclearsq.exo.ExoRegistry;
import com.sqc.nuclearsq.exo.ModuleEntry;

import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ExoModuleMoreTests {
    private ExoModuleMoreTests() {}

    private static final String FLOOR = "floor";
    private static final int HELMET = 0, CHEST = 1, LEGGINGS = 2;

    private static ItemStack piece(int index, String... ids) {
        ItemStack s = new ItemStack(ExoRegistry.ARMOR.get(index).get());
        s.set(ExoRegistry.MODULES.get(), java.util.Arrays.stream(ids).map(id -> new ModuleEntry(id, ExoModule.of(id).level())).toList());
        s.set(ExoRegistry.ACTIVE.get(), true);
        return s;
    }

    private static double sum(ItemStack s, EquipmentSlot slot, Holder<Attribute> attr) {
        Map<Holder<Attribute>, Double> m = new HashMap<>();
        s.forEachModifier(slot, (a, mod) -> m.merge(a, mod.amount(), Double::sum));
        return m.getOrDefault(attr, 0.0);
    }

    @GameTest(template = FLOOR, batch = "exo_modules_more", timeoutTicks = 20)
    public static void strengthAndBreathAttributes(GameTestHelper h) {
        ItemStack chest = piece(CHEST, "exo_module_strength_3_sqc");
        ItemStack helmet = piece(HELMET, "exo_module_breath_2_sqc");
        if (Math.abs(sum(chest, EquipmentSlot.CHEST, Attributes.ATTACK_DAMAGE) - 3.0) > 1e-6) throw new GameTestAssertException("Staerke III: +3 erwartet");
        if (Math.abs(sum(helmet, EquipmentSlot.HEAD, Attributes.OXYGEN_BONUS) - 8.0) > 1e-6) throw new GameTestAssertException("Unterwasser Atmung II: +8 erwartet");
        if (sum(chest, EquipmentSlot.FEET, Attributes.ATTACK_DAMAGE) != 0) throw new GameTestAssertException("Staerke gilt in einem anderen Platz");
        chest.set(ExoRegistry.ACTIVE.get(), false);
        if (sum(chest, EquipmentSlot.CHEST, Attributes.ATTACK_DAMAGE) != 0) throw new GameTestAssertException("Staerke wirkt ohne Strom");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "exo_modules_more", timeoutTicks = 20)
    public static void fireProtectionReducesFireDamage(GameTestHelper h) {
        ServerPlayer sp = AuditFixTests.testPlayer(h);
        if (Math.abs(ExoEvents.fireDamage(5f, 2) - 3f) > 1e-4f) throw new GameTestAssertException("Stufe II: 3 statt 5 Schaden erwartet, ist " + ExoEvents.fireDamage(5f, 2));
        if (ExoEvents.fireDamage(5f, 5) != 0f || ExoEvents.fireDamage(5f, 7) != 0f) throw new GameTestAssertException("Stufe V: kein Schaden erwartet");
        if (ExoEvents.fireDamage(5f, 0) != 5f) throw new GameTestAssertException("Ohne Modul darf der Schaden nicht sinken");
        sp.setItemSlot(EquipmentSlot.LEGS, piece(LEGGINGS, "exo_module_fire_3_sqc", "exo_module_fire_2_sqc"));
        if (ExoEvents.level(sp, ExoModule.Kind.FIRE) != 5 || ExoEvents.fireDamage(5f, ExoEvents.level(sp, ExoModule.Kind.FIRE)) != 0f) throw new GameTestAssertException("Zwei Module am Teil: Summe 5 erwartet");
        sp.getItemBySlot(EquipmentSlot.LEGS).set(ExoRegistry.ACTIVE.get(), false);
        if (ExoEvents.level(sp, ExoModule.Kind.FIRE) != 0) throw new GameTestAssertException("Feuerschutz wirkt ohne Strom");
        sp.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "exo_modules_more", timeoutTicks = 20)
    public static void lootAndLuckLevels(GameTestHelper h) {
        ServerPlayer sp = AuditFixTests.testPlayer(h);
        ItemStack helmet = piece(HELMET, "exo_module_loot_3_sqc");
        ItemStack chest = piece(CHEST, "exo_module_luck_2_sqc", "exo_module_luck_1_sqc");
        sp.setItemSlot(EquipmentSlot.HEAD, helmet);
        sp.setItemSlot(EquipmentSlot.CHEST, chest);
        if (ExoEvents.level(sp, ExoModule.Kind.LOOT) != 3) throw new GameTestAssertException("Pluenderung III erwartet");
        if (ExoEvents.level(sp, ExoModule.Kind.LUCK) != 3) throw new GameTestAssertException("Glueck II + I = 3 erwartet");
        chest.set(ExoRegistry.ACTIVE.get(), false);
        if (ExoEvents.level(sp, ExoModule.Kind.LUCK) != 0) throw new GameTestAssertException("Glueck wirkt ohne Strom");
        sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        sp.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "exo_modules_more", timeoutTicks = 20)
    public static void jetpackMovement(GameTestHelper h) {
        ServerPlayer sp = AuditFixTests.testPlayer(h);
        int[] ticks = new int[3];
        for (int i = 0; i < 3; i++) {
            double up = 0, turn = 0;
            while (up != 0.8 && ticks[i] < 100) {
                up = ExoJetpack.climb(up, 0.8, i * 50);
                ticks[i]++;
            }
            for (int k = 0; k < 100; k++) turn = ExoJetpack.steer(turn, 0.6, i * 50);
            if (up != 0.8 || Math.abs(turn - 0.6) > 0.01) throw new GameTestAssertException("Einstellung " + i * 50 + " erreicht das Tempo nicht: " + up + "/" + turn);
        }
        if (ticks[0] <= ticks[1] || ticks[1] <= ticks[2]) throw new GameTestAssertException("Weicher muss langsamer anfahren als direkter: " + ticks[0] + "/" + ticks[1] + "/" + ticks[2]);
        double v = fly(sp, 3, ExoJetpack.UP, 0, 30, 0.2);
        if (Math.abs(v - 0.8) > 1e-6) throw new GameTestAssertException("Steigtempo Stufe 3: 0,8 erwartet, ist " + v);
        v = fly(sp, 2, ExoJetpack.HOVER, v, 30, 0.25);
        if (Math.abs(v) > 1e-6) throw new GameTestAssertException("Stufe 2 schwebt nicht, ist " + v);
        v = fly(sp, 2, ExoJetpack.DOWN, v, 8, 0.2);
        if (v > -0.45) throw new GameTestAssertException("Schleichen sinkt nicht schnell, ist " + v);
        v = fly(sp, 1, ExoJetpack.HOVER, v, 30, 0.2);
        if (Math.abs(v + 0.1) > 1e-6) throw new GameTestAssertException("Stufe 1 darf nicht schweben (gleitet mit -0,1), ist " + v);
        sp.fallDistance = 10f;
        v = fly(sp, 1, 0, -1.0, 30, 0.35);
        if (Math.abs(v + 0.1) > 1e-6 || sp.fallDistance != 0f) throw new GameTestAssertException("Loslassen gleitet nicht oder Fallschaden bleibt, ist " + v);
        sp.setOnGround(false);
        sp.setYRot(0);
        sp.zza = 1;
        sp.setDeltaMovement(0, 0, 0);
        double last = 0;
        for (int level = 1; level <= 5; level++) {
            double cruise = push(sp, level, ExoJetpack.CRUISE, 0, 100), boost = push(sp, level, ExoJetpack.CRUISE | ExoJetpack.BOOST, cruise, 100);
            double[] want = {0.7, 0.9, 1.15, 1.4, 1.7};
            if (cruise <= 0.3 || boost <= cruise || boost <= last || Math.abs(boost - want[level - 1]) > 1e-3) throw new GameTestAssertException("Tempo Stufe " + level + " falsch: " + cruise + "/" + boost);
            last = boost;
        }
        sp.zza = 0;
        v = push(sp, 5, ExoJetpack.CRUISE, last, 40);
        if (Math.abs(v) > 0.01) throw new GameTestAssertException("Ohne Richtungstaste bremst das Jetpack nicht, ist " + v);
        h.succeed();
    }

    private static double push(ServerPlayer sp, int level, int bits, double v, int ticks) {
        for (int i = 0; i < ticks; i++) {
            sp.setDeltaMovement(0, 0, (v + 0.02 * sp.zza) * 0.91);
            ExoJetpack.apply(sp, level, bits);
            v = sp.getDeltaMovement().z;
        }
        return v;
    }

    private static double fly(ServerPlayer sp, int level, int bits, double v, int ticks, double maxStep) {
        for (int i = 0; i < ticks; i++) {
            sp.setDeltaMovement(0, (v - 0.08) * 0.98, 0);
            ExoJetpack.apply(sp, level, bits);
            double next = sp.getDeltaMovement().y;
            if (Math.abs(next - v) > maxStep) throw new GameTestAssertException("Ruck von " + v + " auf " + next);
            v = next;
        }
        return v;
    }
}
