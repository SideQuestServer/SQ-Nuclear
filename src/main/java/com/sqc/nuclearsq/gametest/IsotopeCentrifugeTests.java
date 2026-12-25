package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.isotope.IsotopeItem;
import com.sqc.nuclearsq.isotope.IsotopeRegistry;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class IsotopeCentrifugeTests {
    private IsotopeCentrifugeTests() {}

    @GameTest(template = "floor", batch = "isotope_centrifuge", timeoutTicks = 100)
    public static void separatesLithiumAndBoronInFourStages(GameTestHelper h) {
        cascade(h, item("lithium_ingot_sqc"), IsotopeRegistry.LITHIUM_6.get());
        cascade(h, item("borax_sqc"), IsotopeRegistry.BORON_10.get());
        h.assertTrue(BigCrafter.findReprocessing(h.getLevel(), BigMachine.ISOTOPE_CENTRIFUGE, new ItemStack(item("uranium_pellet_sqc"))) == null, "Uran-Pellet ohne Rezept");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "isotope_centrifuge", timeoutTicks = 100)
    public static void onlyStageFourIsUsedLater(GameTestHelper h) {
        h.assertTrue(BigCrafter.findReprocessing(h.getLevel(), BigMachine.PELLET_FACTORY, staged(IsotopeRegistry.LITHIUM_6.get(), 3)) == null, "Li-6 Stufe 3 nicht in der Pellet-Fabrik");
        ReprocessingRecipe pellets = BigCrafter.findReprocessing(h.getLevel(), BigMachine.PELLET_FACTORY, staged(IsotopeRegistry.LITHIUM_6.get(), 4));
        h.assertTrue(pellets != null && pellets.getResultItem(h.getLevel().registryAccess()).is(item("lithium_pellet_sqc"))
                && pellets.getResultItem(h.getLevel().registryAccess()).getCount() == 16, "Li-6 Stufe 4 gibt 16 Lithium-Pellets");
        h.assertTrue(BigCrafter.findReprocessing(h.getLevel(), BigMachine.BORIC_ACID_PLANT, staged(IsotopeRegistry.BORON_10.get(), 3)) == null, "B-10 Stufe 3 nicht in der Borsaeure-Anlage");
        ReprocessingRecipe acid = BigCrafter.findReprocessing(h.getLevel(), BigMachine.BORIC_ACID_PLANT, staged(IsotopeRegistry.BORON_10.get(), 4));
        h.assertTrue(acid != null && acid.fluidResults().stream().anyMatch(o -> o.port().equals("boric_out") && o.amount() == 1600), "B-10 Stufe 4 gibt 1600 mB Borsaeure-Loesung");
        h.succeed();
    }

    private static void cascade(GameTestHelper h, Item raw, Item isotope) {
        ReprocessingRecipe first = BigCrafter.findReprocessing(h.getLevel(), BigMachine.ISOTOPE_CENTRIFUGE, new ItemStack(raw));
        h.assertTrue(first != null && first.count() == 2 && first.energyPerTick() == 36000, "kein Startrezept fuer " + raw);
        ItemStack out = first.getResultItem(h.getLevel().registryAccess());
        h.assertTrue(out.is(isotope) && IsotopeItem.stage(out) == 1 && ItemStack.isSameItemSameComponents(out, new ItemStack(isotope)), raw + " gibt Stufe 1");
        for (int stage = 1; stage < IsotopeItem.MAX_STAGE; stage++) {
            ReprocessingRecipe up = BigCrafter.findReprocessing(h.getLevel(), BigMachine.ISOTOPE_CENTRIFUGE, out);
            h.assertTrue(up != null && up.count() == 1, isotope + " Stufe " + stage + " ohne naechste Stufe");
            out = up.getResultItem(h.getLevel().registryAccess());
            h.assertTrue(out.is(isotope) && IsotopeItem.stage(out) == stage + 1, isotope + " Stufe " + stage + " gibt " + IsotopeItem.stage(out));
        }
        h.assertTrue(BigCrafter.findReprocessing(h.getLevel(), BigMachine.ISOTOPE_CENTRIFUGE, out) == null, isotope + " Stufe 4 ist die letzte");
    }

    private static ItemStack staged(Item isotope, int stage) {
        ItemStack s = new ItemStack(isotope);
        s.set(IsotopeRegistry.PURITY.get(), stage);
        return s;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
    }
}
