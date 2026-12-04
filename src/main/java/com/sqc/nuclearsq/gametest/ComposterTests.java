package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.GreenhouseCore;
import com.sqc.nuclearsq.registry.CatalogRegistry;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ComposterTests {
    private ComposterTests() {}

    @GameTest(template = "floor", batch = "composter", timeoutTicks = 100)
    public static void composterMakesCompost(GameTestHelper h) {
        expect(h, Items.WHEAT_SEEDS, 8);
        expect(h, Items.OAK_LEAVES, 8);
        expect(h, Items.OAK_SAPLING, 4);
        expect(h, Items.WHEAT, 4);
        expect(h, Items.DANDELION, 4);
        h.assertTrue(BigCrafter.findReprocessing(h.getLevel(), BigMachine.COMPOSTER, new ItemStack(Items.STONE)) == null, "Stein ohne Rezept");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "composter", timeoutTicks = 100)
    public static void compostWorksAsBoneMealAndInGreenhouse(GameTestHelper h) {
        ItemStack fert = new ItemStack(CatalogRegistry.COMPOST.get());
        h.assertTrue(fert.getItem() instanceof BoneMealItem, "Kompost wirkt wie Knochenmehl");
        h.assertTrue(GreenhouseCore.isFertilizer(fert), "Gewaechshaus nimmt Kompost");
        h.succeed();
    }

    private static void expect(GameTestHelper h, Item in, int count) {
        ReprocessingRecipe r = BigCrafter.findReprocessing(h.getLevel(), BigMachine.COMPOSTER, new ItemStack(in));
        h.assertTrue(r != null, "kein Komposter-Rezept fuer " + in);
        ItemStack res = r.getResultItem(h.getLevel().registryAccess());
        h.assertTrue(res.is(CatalogRegistry.COMPOST.get()) && res.getCount() == 1 && r.count() == count, in + " ergibt " + res + " aus " + r.count());
    }
}
