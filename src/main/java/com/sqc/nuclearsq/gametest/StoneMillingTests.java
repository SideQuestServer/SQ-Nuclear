package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class StoneMillingTests {
    private StoneMillingTests() {}

    @GameTest(template = "floor", batch = "stone_milling", timeoutTicks = 100)
    public static void cobbleToGravelToSand(GameTestHelper h) {
        expect(h, Items.COBBLESTONE, Items.GRAVEL);
        expect(h, Items.GRAVEL, Items.SAND);
        h.assertTrue(BigCrafter.findReprocessing(h.getLevel(), BigMachine.HAMMER_MILL, new ItemStack(Items.SAND)) == null, "Sand bleibt Sand");
        h.succeed();
    }

    private static void expect(GameTestHelper h, Item in, Item out) {
        ReprocessingRecipe r = BigCrafter.findReprocessing(h.getLevel(), BigMachine.HAMMER_MILL, new ItemStack(in));
        ItemStack got = r == null ? ItemStack.EMPTY : r.getResultItem(h.getLevel().registryAccess());
        h.assertTrue(got.is(out) && got.getCount() == 1 && r.count() == 1, in + " in der Hammermuehle ergibt " + got);
    }
}
