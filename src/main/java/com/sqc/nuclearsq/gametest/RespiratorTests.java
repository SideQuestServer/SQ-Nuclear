package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.Contamination;
import com.sqc.nuclearsq.radiation.HazmatArmorItem;
import com.sqc.nuclearsq.radiation.ProtectionRegistry;
import com.sqc.nuclearsq.radiation.RadiationManager;
import com.sqc.nuclearsq.radiation.RadiationValues;
import com.sqc.nuclearsq.radiation.HelmetFilter;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RespiratorTests {
    private RespiratorTests() {}

    private static final String FLOOR = "floor";

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = AuditFixTests.testPlayer(h);
        sp.getInventory().clearContent();
        Contamination.setBody(sp, 0);
        RadiationManager.setDose(sp, 0);
        return sp;
    }

    private static ItemStack helmet(int tier) {
        return new ItemStack(ProtectionRegistry.SUIT.get(tier - 1).get(0).get());
    }

    private static ItemStack helmetWithFilter(ServerPlayer sp) {
        ItemStack helmet = helmet(1);
        sp.setItemSlot(EquipmentSlot.HEAD, helmet);
        ItemStack filter = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get(), 2);
        if (!HelmetFilter.insert(sp, helmet, filter)) throw new GameTestAssertException("Filter liess sich nicht einsetzen");
        if (filter.getCount() != 1) throw new GameTestAssertException("Filter wurde nicht verbraucht: " + filter.getCount());
        return helmet;
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void filterCutsUptakeFromGroundAndWears(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        ServerPlayer sp = player(h);
        BlockPos feet = sp.blockPosition();
        try {
            Contamination.add(lv, feet, 1e-4f);
            sp.setItemSlot(EquipmentSlot.HEAD, helmet(1));
            RadiationManager.tickOnce(lv, sp);
            double without = Contamination.body(sp);
            if (!(without > 0)) throw new GameTestAssertException("Keine Aufnahme vom Boden");
            if (HelmetFilter.filterLeft(sp.getItemBySlot(EquipmentSlot.HEAD)) != 0) throw new GameTestAssertException("Helm ohne Filter hat Restzeit");
            Contamination.setBody(sp, 0);
            ItemStack helmet = helmetWithFilter(sp);
            RadiationManager.tickOnce(lv, sp);
            double with = Contamination.body(sp);
            double want = 1.0 - HelmetFilter.DUST_BLOCK;
            if (Math.abs(with / without - want) > 1e-3) throw new GameTestAssertException("Aufnahme mit Filter " + with / without + " statt " + want);
            int left = HelmetFilter.filterLeft(helmet);
            if (left >= HelmetFilter.FILTER_SECONDS) throw new GameTestAssertException("Filter nutzt sich in belasteter Luft nicht ab: " + left);
            h.succeed();
        } finally {
            Contamination.clean(lv, feet, 1, 1f);
            Contamination.setBody(sp, 0);
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void filterKeepsInCleanAir(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        ServerPlayer sp = player(h);
        BlockPos feet = sp.blockPosition();
        try {
            Contamination.clean(lv, feet, 2, 1f);
            ItemStack helmet = helmetWithFilter(sp);
            for (int i = 0; i < 5; i++) RadiationManager.tickOnce(lv, sp);
            int left = HelmetFilter.filterLeft(helmet);
            if (left != HelmetFilter.FILTER_SECONDS) throw new GameTestAssertException("Filter laeuft in sauberer Luft ab: " + left);
            h.succeed();
        } finally {
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void filterCutsLeakAirAndEmpties(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        ServerPlayer sp = player(h);
        BlockPos feet = sp.blockPosition();
        try {
            sp.setItemSlot(EquipmentSlot.HEAD, helmet(1));
            RadiationManager.breatheLeak(sp);
            double without = Contamination.body(sp);
            if (!(without > 0)) throw new GameTestAssertException("Kein Dampf am Leck aufgenommen");
            Contamination.setBody(sp, 0);
            ItemStack helmet = helmetWithFilter(sp);
            RadiationManager.breatheLeak(sp);
            double with = Contamination.body(sp);
            double want = 1.0 - HelmetFilter.AIR_BLOCK;
            if (Math.abs(with / without - want) > 1e-3) throw new GameTestAssertException("Leck-Aufnahme mit Filter " + with / without + " statt " + want);
            if (HelmetFilter.filterLeft(helmet) != HelmetFilter.FILTER_SECONDS - HelmetFilter.LEAK_WEAR) {
                throw new GameTestAssertException("Leck kostet falsche Filterzeit: " + HelmetFilter.filterLeft(helmet));
            }
            for (int i = 0; i < HelmetFilter.FILTER_SECONDS / HelmetFilter.LEAK_WEAR + 1; i++) HelmetFilter.leakWear(sp);
            if (HelmetFilter.filterLeft(helmet) != 0) throw new GameTestAssertException("Filter wird nicht leer");
            if (HelmetFilter.airFactor(sp) != 1.0 || HelmetFilter.dustFactor(sp) != 1.0) throw new GameTestAssertException("Leerer Filter schuetzt noch");
            ItemStack spare = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get());
            if (!HelmetFilter.insert(sp, helmet, spare) || HelmetFilter.filterLeft(helmet) != HelmetFilter.FILTER_SECONDS) {
                throw new GameTestAssertException("Neuer Filter nach leerem laesst sich nicht einsetzen");
            }
            ItemStack spare2 = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get());
            if (HelmetFilter.insert(sp, helmet, spare2) || spare2.getCount() != 1) throw new GameTestAssertException("Zweiter Filter in vollen Helm");
            h.succeed();
        } finally {
            Contamination.clean(lv, feet, RadiationValues.LEAK_DEPOSIT_RANGE, 1f);
            Contamination.setBody(sp, 0);
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void filterGoesIntoEveryHelmetTier(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            for (int tier = 1; tier <= ProtectionRegistry.TIERS; tier++) {
                ItemStack helmet = helmet(tier);
                sp.setItemSlot(EquipmentSlot.HEAD, helmet);
                if (HelmetFilter.active(sp)) throw new GameTestAssertException("Helm " + tier + " filtert ohne Filter");
                ItemStack filter = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get());
                if (!HelmetFilter.insert(sp, helmet, filter) || !filter.isEmpty()) throw new GameTestAssertException("Filter passt nicht in Helm " + tier);
                if (!HelmetFilter.active(sp) || Math.abs(HelmetFilter.dustFactor(sp) - (1.0 - HelmetFilter.DUST_BLOCK)) > 1e-9) throw new GameTestAssertException("Helm " + tier + " filtert nicht");
            }
            ItemStack chest = new ItemStack(ProtectionRegistry.SUIT.get(0).get(1).get());
            ItemStack filter = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get());
            if (HelmetFilter.insert(sp, chest, filter) || filter.isEmpty()) throw new GameTestAssertException("Filter passt ins Oberteil");
            if (HelmetFilter.insert(sp, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET), filter)) throw new GameTestAssertException("Filter passt in einen Eisenhelm");
            h.succeed();
        } finally {
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void helmetWithFilterKeepsFullShielding(GameTestHelper h) {
        ArmorStand st = h.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 3));
        ItemStack helmet = helmet(3);
        helmet.set(com.sqc.nuclearsq.registry.ModDataComponents.FILTER_LEFT.get(), HelmetFilter.FILTER_SECONDS);
        st.setItemSlot(EquipmentSlot.HEAD, helmet);
        double s = HazmatArmorItem.shielding(st);
        if (Math.abs(s - 0.25 * HazmatArmorItem.SHIELD[2]) > 1e-6) throw new GameTestAssertException("Helm mit Filter schirmt anders ab: " + s);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void oldMaskBecomesPlainFilter(GameTestHelper h) {
        ServerPlayer sp = player(h);
        var old = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "respirator_mask_sqc"));
        if (old != ProtectionRegistry.RESPIRATOR_FILTER.get()) throw new GameTestAssertException("Alte Maske wird nicht zum Filter: " + old);
        ItemStack stack = new ItemStack(old);
        stack.set(com.sqc.nuclearsq.registry.ModDataComponents.FILTER_LEFT.get(), 120);
        stack.set(com.sqc.nuclearsq.registry.ModDataComponents.FILTER_COMBO.get(), net.minecraft.util.Unit.INSTANCE);
        sp.getInventory().setItem(0, stack);
        stack.inventoryTick(h.getLevel(), sp, 0, false);
        if (stack.has(com.sqc.nuclearsq.registry.ModDataComponents.FILTER_LEFT.get()) || stack.has(com.sqc.nuclearsq.registry.ModDataComponents.FILTER_COMBO.get())) throw new GameTestAssertException("Filter aus alter Maske behaelt Maskendaten");
        if (!ItemStack.isSameItemSameComponents(stack, new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get()))) throw new GameTestAssertException("Filter aus alter Maske stapelt nicht mit neuen");
        sp.getInventory().clearContent();
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "prot_mask", timeoutTicks = 20)
    public static void comboFilterActsLikeIodineAndDosimeterShowsFilter(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            if (com.sqc.nuclearsq.radiation.DosimeterItem.payload(sp).filter() != -1) throw new GameTestAssertException("Dosimeter meldet Helm ohne Helm");
            ItemStack helmet = helmet(1);
            sp.setItemSlot(EquipmentSlot.HEAD, helmet);
            if (com.sqc.nuclearsq.radiation.DosimeterItem.payload(sp).filter() != 0) throw new GameTestAssertException("Helm ohne Filter nicht als 0 gemeldet");
            ItemStack plain = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER.get());
            HelmetFilter.insert(sp, helmet, plain);
            if (RadiationManager.iodineFactor(sp) != 1.0) throw new GameTestAssertException("Einfacher Filter wirkt wie Iod");
            if (com.sqc.nuclearsq.radiation.DosimeterItem.payload(sp).filter() != HelmetFilter.FILTER_SECONDS) throw new GameTestAssertException("Dosimeter zeigt Filter nicht");
            for (int i = 0; i < HelmetFilter.FILTER_SECONDS; i++) HelmetFilter.leakWear(sp);
            ItemStack combo = new ItemStack(ProtectionRegistry.RESPIRATOR_FILTER_IODINE.get());
            if (!HelmetFilter.insert(sp, helmet, combo)) throw new GameTestAssertException("Kombifilter nicht einsetzbar");
            if (Math.abs(RadiationManager.iodineFactor(sp) - RadiationValues.IODINE_FACTOR) > 1e-9) throw new GameTestAssertException("Kombifilter ohne Iod-Wirkung");
            double dust = HelmetFilter.dustFactor(sp);
            if (Math.abs(dust - (1.0 - HelmetFilter.DUST_BLOCK)) > 1e-9) throw new GameTestAssertException("Kombifilter filtert nicht wie der Normale: " + dust);
            for (int i = 0; i < HelmetFilter.FILTER_SECONDS; i++) HelmetFilter.leakWear(sp);
            if (RadiationManager.iodineFactor(sp) != 1.0) throw new GameTestAssertException("Leerer Kombifilter wirkt noch");
            h.succeed();
        } finally {
            Contamination.setBody(sp, 0);
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
    }
}
