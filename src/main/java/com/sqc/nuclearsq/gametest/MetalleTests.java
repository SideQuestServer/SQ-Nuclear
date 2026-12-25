package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.assembler.SmallPartsRecipe;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class MetalleTests {
    private MetalleTests() {}

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void bronzeInKiln(GameTestHelper h) {
        var level = h.getLevel();
        Item bronze = item("bronze_ingot_sqc");
        ReprocessingRecipe r = BigCrafter.findReprocessing(level, BigMachine.KILN, new ItemStack(Items.COPPER_INGOT));
        h.assertTrue(r != null, "kein Brennofenrezept fuer Kupfer");
        ItemStack res = r.getResultItem(level.registryAccess());
        h.assertTrue(res.is(bronze) && res.getCount() == 4 && r.count() == 3, "Kupfer ergibt " + res + " aus " + r.count());
        h.assertTrue(r.aux() != null && r.aux().test(new ItemStack(item("tin_ingot_sqc"))) && r.auxCount() == 1, "Zinn im Zusatzplatz");
        h.assertTrue(BigCrafter.auxFor(level, BigMachine.KILN, new ItemStack(Items.COPPER_INGOT), new ItemStack(item("tin_ingot_sqc"))), "Zinn wird als Zusatz angenommen");
        h.assertTrue(new ItemStack(bronze).is(ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "ingots/bronze"))), "Tag c:ingots/bronze");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void brassBearingWithoutGold(GameTestHelper h) {
        var bearing = SmallPartsRecipe.forItem(h.getLevel().getRecipeManager(), item("brass_bearing_sqc"));
        h.assertTrue(bearing != null, "Messing-Lager ohne Rezept");
        var metal = bearing.ingredients().get(0).ingredient();
        h.assertTrue(metal.test(new ItemStack(item("bronze_ingot_sqc"))), "Bronze geht ins Messing-Lager");
        h.assertTrue(!metal.test(new ItemStack(Items.GOLD_INGOT)), "Gold geht nicht mehr ins Messing-Lager");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void stainlessSteelChain(GameTestHelper h) {
        var level = h.getLevel();
        ReprocessingRecipe fc = null;
        for (var r : level.getRecipeManager().getAllRecipesFor(BigMachine.BLAST_FURNACE.recipeKind().type()))
            if (r.value().accepts(new ItemStack(item("chromite_dust_sqc"))) && r.value().getResultItem(level.registryAccess()).is(item("ferrochrome_sqc"))) fc = r.value();
        h.assertTrue(fc != null && fc.getResultItem(level.registryAccess()).is(item("ferrochrome_sqc")) && fc.count() == 4
                && fc.aux() != null && fc.aux().test(new ItemStack(item("coke_sqc"))) && fc.auxCount() == 2, "Ferrochrom im Hochofen");
        ReprocessingRecipe ss = BigCrafter.findReprocessing(level, BigMachine.FOUNDRY, new ItemStack(item("steel_ingot_sqc")));
        h.assertTrue(ss != null && ss.getResultItem(level.registryAccess()).is(item("stainless_steel_ingot_sqc")) && ss.count() == 4
                && ss.getResultItem(level.registryAccess()).getCount() == 4 && ss.aux() != null && ss.aux().test(new ItemStack(item("ferrochrome_sqc"))), "Edelstahl in der Giesserei");
        ReprocessingRecipe sh = BigCrafter.findReprocessing(level, BigMachine.PLATE_MILL, new ItemStack(item("stainless_steel_ingot_sqc")));
        h.assertTrue(sh != null && sh.getResultItem(level.registryAccess()).is(item("stainless_steel_sheet_sqc")) && sh.count() == 4, "Edelstahlblech im Walzwerk");
        ReprocessingRecipe mill = BigCrafter.findReprocessing(level, BigMachine.HAMMER_MILL, new ItemStack(item("raw_chromite_sqc")));
        h.assertTrue(mill != null && mill.getResultItem(level.registryAccess()).is(item("chromite_dust_sqc")), "Chromit in der Hammermuehle");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void aluminumChain(GameTestHelper h) {
        var level = h.getLevel();
        ReprocessingRecipe mill = BigCrafter.findReprocessing(level, BigMachine.HAMMER_MILL, new ItemStack(item("raw_bauxite_sqc")));
        h.assertTrue(mill != null && mill.getResultItem(level.registryAccess()).is(item("bauxite_dust_sqc")), "Bauxit in der Hammermuehle");
        ReprocessingRecipe leach = BigCrafter.findReprocessing(level, BigMachine.LEACHING_PLANT, new ItemStack(item("bauxite_dust_sqc")));
        h.assertTrue(leach != null && leach.getResultItem(level.registryAccess()).is(item("alumina_sqc")) && leach.count() == 2 && leach.fluids().size() == 2, "Tonerde in der Auslaugung");
        ReprocessingRecipe al = BigCrafter.findReprocessing(level, BigMachine.BLAST_FURNACE, new ItemStack(item("alumina_sqc")));
        h.assertTrue(al != null && al.getResultItem(level.registryAccess()).is(item("aluminum_ingot_sqc")) && al.count() == 4
                && al.aux() != null && al.aux().test(new ItemStack(item("fluorite_gem_sqc"))), "Aluminium im Hochofen");
        ReprocessingRecipe sh = BigCrafter.findReprocessing(level, BigMachine.PLATE_MILL, new ItemStack(item("aluminum_ingot_sqc")));
        h.assertTrue(sh != null && sh.getResultItem(level.registryAccess()).is(item("aluminum_sheet_sqc")) && sh.count() == 4, "Aluminiumblech im Walzwerk");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void titaniumChain(GameTestHelper h) {
        var level = h.getLevel();
        ReprocessingRecipe mill = BigCrafter.findReprocessing(level, BigMachine.HAMMER_MILL, new ItemStack(item("rutile_sqc")));
        h.assertTrue(mill != null && mill.getResultItem(level.registryAccess()).is(item("rutile_dust_sqc")), "Rutil in der Hammermuehle");
        ReprocessingRecipe chem = BigCrafter.findReprocessing(level, BigMachine.CHEMICAL_LAB, new ItemStack(item("rutile_dust_sqc")));
        h.assertTrue(chem != null && chem.getResultItem(level.registryAccess()).is(item("fluorotitanate_sqc")) && chem.count() == 2, "Fluorotitanat im Chemielabor");
        ReprocessingRecipe ti = BigCrafter.findReprocessing(level, BigMachine.BLAST_FURNACE, new ItemStack(item("fluorotitanate_sqc")));
        h.assertTrue(ti != null && ti.getResultItem(level.registryAccess()).is(item("titanium_ingot_sqc")) && ti.count() == 4
                && ti.aux() != null && ti.aux().test(new ItemStack(item("lithium_ingot_sqc"))), "Titan im Hochofen");
        ReprocessingRecipe sh = BigCrafter.findReprocessing(level, BigMachine.PLATE_MILL, new ItemStack(item("titanium_ingot_sqc")));
        h.assertTrue(sh != null && sh.getResultItem(level.registryAccess()).is(item("titanium_sheet_sqc")) && sh.count() == 4, "Titanblech im Walzwerk");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void nickelAndChromium(GameTestHelper h) {
        var level = h.getLevel();
        ReprocessingRecipe mill = BigCrafter.findReprocessing(level, BigMachine.HAMMER_MILL, new ItemStack(item("raw_nickel_sqc")));
        h.assertTrue(mill != null && mill.getResultItem(level.registryAccess()).is(item("nickel_dust_sqc")), "Nickel in der Hammermuehle");
        ReprocessingRecipe ni = BigCrafter.findReprocessing(level, BigMachine.BLAST_FURNACE, new ItemStack(item("nickel_dust_sqc")));
        h.assertTrue(ni != null && ni.getResultItem(level.registryAccess()).is(item("nickel_ingot_sqc")), "Nickelstaub im Hochofen");
        boolean chrom = false;
        for (var r : level.getRecipeManager().getAllRecipesFor(BigMachine.BLAST_FURNACE.recipeKind().type())) {
            ReprocessingRecipe c = r.value();
            if (c.accepts(new ItemStack(item("chromite_dust_sqc"))) && c.getResultItem(level.registryAccess()).is(item("chromium_ingot_sqc"))
                    && c.count() == 4 && c.acceptsAux(new ItemStack(item("aluminum_ingot_sqc"))) && c.auxCount() == 1) chrom = true;
        }
        h.assertTrue(chrom, "Chrom im Hochofen");
        h.assertTrue(BigCrafter.auxFor(level, BigMachine.BLAST_FURNACE, new ItemStack(item("chromite_dust_sqc")), new ItemStack(item("aluminum_ingot_sqc"))), "Aluminium als Zusatz");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void alloysStufe2(GameTestHelper h) {
        var level = h.getLevel();
        ReprocessingRecipe inc = BigCrafter.findReprocessing(level, BigMachine.FOUNDRY, new ItemStack(item("nickel_ingot_sqc")));
        h.assertTrue(inc != null && inc.getResultItem(level.registryAccess()).is(item("inconel_ingot_sqc")) && inc.count() == 3
                && inc.getResultItem(level.registryAccess()).getCount() == 4 && inc.aux() != null && inc.aux().test(new ItemStack(item("chromium_ingot_sqc"))), "Inconel in der Giesserei");
        ReprocessingRecipe tia = BigCrafter.findReprocessing(level, BigMachine.FOUNDRY, new ItemStack(item("titanium_ingot_sqc")));
        h.assertTrue(tia != null && tia.getResultItem(level.registryAccess()).is(item("titanium_alloy_ingot_sqc")) && tia.count() == 4
                && tia.aux() != null && tia.aux().test(new ItemStack(item("aluminum_ingot_sqc"))), "Titanlegierung in der Giesserei");
        ReprocessingRecipe bs = BigCrafter.findReprocessing(level, BigMachine.BLAST_FURNACE, new ItemStack(item("steel_ingot_sqc")));
        h.assertTrue(bs != null && bs.getResultItem(level.registryAccess()).is(item("boron_steel_ingot_sqc")) && bs.count() == 4
                && bs.aux() != null && bs.aux().test(new ItemStack(item("borax_sqc"))), "Borstahl im Hochofen");
        for (String m : new String[] {"inconel", "titanium_alloy", "boron_steel"}) {
            ReprocessingRecipe sh = BigCrafter.findReprocessing(level, BigMachine.PLATE_MILL, new ItemStack(item(m + "_ingot_sqc")));
            h.assertTrue(sh != null && sh.getResultItem(level.registryAccess()).is(item(m + "_sheet_sqc")) && sh.count() == 4, m + " Blech im Walzwerk");
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void tungstenChain(GameTestHelper h) {
        var level = h.getLevel();
        ReprocessingRecipe mill = BigCrafter.findReprocessing(level, BigMachine.HAMMER_MILL, new ItemStack(item("raw_tungsten_sqc")));
        h.assertTrue(mill != null && mill.getResultItem(level.registryAccess()).is(item("tungsten_dust_sqc")), "Wolfram in der Hammermuehle");
        ReprocessingRecipe w = BigCrafter.findReprocessing(level, BigMachine.BLAST_FURNACE, new ItemStack(item("tungsten_dust_sqc")));
        h.assertTrue(w != null && w.getResultItem(level.registryAccess()).is(item("tungsten_ingot_sqc")) && w.count() == 4
                && w.aux() != null && w.aux().test(new ItemStack(item("coke_sqc"))) && w.auxCount() == 2, "Wolfram im Hochofen");
        ReprocessingRecipe sh = BigCrafter.findReprocessing(level, BigMachine.PLATE_MILL, new ItemStack(item("tungsten_ingot_sqc")));
        h.assertTrue(sh != null && sh.getResultItem(level.registryAccess()).is(item("tungsten_sheet_sqc")) && sh.count() == 4, "Wolframblech im Walzwerk");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "metalle", timeoutTicks = 100)
    public static void cobaltManganeseSilverChain(GameTestHelper h) {
        var level = h.getLevel();
        for (String m : new String[] {"cobalt", "manganese", "silver"}) {
            ReprocessingRecipe mill = BigCrafter.findReprocessing(level, BigMachine.HAMMER_MILL, new ItemStack(item("raw_" + m + "_sqc")));
            h.assertTrue(mill != null && mill.getResultItem(level.registryAccess()).is(item(m + "_dust_sqc")), m + " in der Hammermuehle");
            ReprocessingRecipe b = BigCrafter.findReprocessing(level, BigMachine.BLAST_FURNACE, new ItemStack(item(m + "_dust_sqc")));
            h.assertTrue(b != null && b.getResultItem(level.registryAccess()).is(item(m + "_ingot_sqc")) && b.count() == 4
                    && b.aux() != null && b.aux().test(new ItemStack(item("coke_sqc"))) && b.auxCount() == 2, m + " im Hochofen");
            ReprocessingRecipe sh = BigCrafter.findReprocessing(level, BigMachine.PLATE_MILL, new ItemStack(item(m + "_ingot_sqc")));
            h.assertTrue(sh != null && sh.getResultItem(level.registryAccess()).is(item(m + "_sheet_sqc")) && sh.count() == 4, m + " im Walzwerk");
        }
        h.succeed();
    }
}
