package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class OreWasherTests {
    private OreWasherTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h) {
        BigMachine m = BigMachine.ORE_WASHER;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        return be;
    }

    private static Item own(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
    }

    private static void wash(GameTestHelper h, Item in, Item rest) {
        BigMachineBlockEntity be = build(h);
        be.tank("water_in").fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        be.items().setStackInSlot(0, new ItemStack(in, 4));
        h.runAfterDelay(220, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Waschanlage nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            int got = 0;
            for (int i = 1; i < be.items().getSlots(); i++) if (be.items().getStackInSlot(i).is(rest)) got += be.items().getStackInSlot(i).getCount();
            if (got != 4) throw new GameTestAssertException(got + " statt 4 " + rest + " (Zustand " + be.crafter().status() + ")");
            if (be.tank("water_in").getFluidAmount() != 0) throw new GameTestAssertException("Wasser uebrig " + be.tank("water_in").getFluidAmount());
            if (!be.shown().is(in)) throw new GameTestAssertException("Gezeigtes Material: " + be.shown());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "ore_washer_gravel", timeoutTicks = 300)
    public static void gravelLeavesTailings(GameTestHelper h) {
        wash(h, Items.GRAVEL, own("tailings_sqc"));
    }

    @GameTest(template = FLOOR, batch = "ore_washer_sand", timeoutTicks = 300)
    public static void sandLeavesHeavyMinerals(GameTestHelper h) {
        wash(h, Items.SAND, own("heavy_mineral_sand_sqc"));
    }

    @GameTest(template = FLOOR, batch = "ore_washer_recipes")
    public static void recipesGiveTheRightMetals(GameTestHelper h) {
        expect(h, Items.GRAVEL, own("tailings_sqc"), Items.IRON_NUGGET, own("copper_nugget_sqc"), Items.REDSTONE);
        expect(h, Items.SAND, own("heavy_mineral_sand_sqc"), Items.CLAY_BALL, Items.IRON_NUGGET, own("tin_nugget_sqc"));
        expect(h, own("heavy_mineral_sand_sqc"), own("tailings_sqc"), own("rutile_dust_sqc"), own("zircon_sqc"));
        expect(h, Items.RED_SAND, own("tailings_sqc"), Items.GOLD_NUGGET);
        expect(h, Items.SOUL_SAND, own("tailings_sqc"), Items.QUARTZ);
        if (BigCrafter.findReprocessing(h.getLevel(), BigMachine.ORE_WASHER, new ItemStack(own("tailings_sqc"))) != null)
            throw new GameTestAssertException("Abraum darf nicht waschbar sein");
        if (h.getLevel().getRecipeManager().getAllRecipesFor(ReprocessingRecipe.Kind.ORE_WASHING.type()).size() != 5)
            throw new GameTestAssertException("Falsche Zahl Rezepte");
        h.succeed();
    }

    private static void expect(GameTestHelper h, Item in, Item... out) {
        ReprocessingRecipe r = BigCrafter.findReprocessing(h.getLevel(), BigMachine.ORE_WASHER, new ItemStack(in));
        if (r == null || r.results().size() != out.length) throw new GameTestAssertException("Rezept fuer " + in + " fehlt");
        for (int i = 0; i < out.length; i++) {
            if (!r.results().get(i).stack().is(out[i])) throw new GameTestAssertException(in + ": " + r.results().get(i).stack() + " statt " + out[i]);
            if (i == 0 != r.results().get(i).chance() >= 1f) throw new GameTestAssertException(in + ": falsche Chance bei " + out[i]);
        }
    }
}
