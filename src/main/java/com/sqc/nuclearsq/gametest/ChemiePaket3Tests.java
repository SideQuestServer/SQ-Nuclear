package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;
import com.sqc.nuclearsq.registry.ModFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ChemiePaket3Tests {
    private ChemiePaket3Tests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        return be;
    }

    private static void fill(BigMachineBlockEntity be, String port, Fluid f, int mb) {
        int n = be.tank(port).fill(new FluidStack(f, mb), IFluidHandler.FluidAction.EXECUTE);
        if (n != mb) throw new GameTestAssertException(be.machine().id + "." + port + " nimmt " + n + " statt " + mb + " mB an");
    }

    private static void feedPower(GameTestHelper h, BigMachineBlockEntity be) {
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
    }

    private static void formed(BigMachineBlockEntity be) {
        if (!be.isFormed()) throw new GameTestAssertException(be.machine().id + " nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
    }

    private static Item item(String id) {
        Item it = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
        if (it == net.minecraft.world.item.Items.AIR) throw new GameTestAssertException("Item " + id + " nicht registriert");
        return it;
    }

    private static int count(BigMachineBlockEntity be, Item it) {
        int n = 0;
        for (int i = 1; i <= 4; i++) if (be.items().getStackInSlot(i).is(it)) n += be.items().getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "chlor_alkali", timeoutTicks = 200)
    public static void chlorAlkaliMakesChlorineLyeAndHydrogen(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.CHLOR_ALKALI);
        feedPower(h, be);
        fill(be, "water_in", Fluids.WATER, 1000);
        be.items().setStackInSlot(0, new ItemStack(item("salt_sqc"), 2));
        h.runAfterDelay(120, () -> {
            formed(be);
            int w = be.tank("water_in").getFluidAmount(), cl = be.tank("chlorine_out").getFluidAmount(),
                    lye = be.tank("lye_out").getFluidAmount(), h2 = be.tank("hydrogen_out").getFluidAmount();
            if (w != 0 || cl != 500 || lye != 500 || h2 != 500)
                throw new GameTestAssertException("Elektrolyse: Wasser " + w + ", Chlor " + cl + ", Lauge " + lye + ", H2 " + h2 + " (Zustand " + be.crafter().status() + ")");
            if (!be.tank("chlorine_out").getFluid().is(ModFluids.CHLORINE.source.get()) || !be.tank("lye_out").getFluid().is(ModFluids.LYE.source.get())
                    || !be.tank("hydrogen_out").getFluid().is(ModFluids.HYDROGEN.source.get())) throw new GameTestAssertException("Falsche Stoffe in den Tanks");
            if (!be.items().getStackInSlot(0).isEmpty()) throw new GameTestAssertException("Salz uebrig");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "chlorinator_titanium", timeoutTicks = 300)
    public static void chlorinatorMakesTitaniumSponge(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.CHLORINATOR);
        feedPower(h, be);
        fill(be, "chlorine_in", ModFluids.CHLORINE.source.get(), 200);
        be.items().setStackInSlot(0, new ItemStack(item("rutile_sqc"), 2));
        be.items().setStackInSlot(ReprocessingRecipe.AUX_SLOT, new ItemStack(item("coke_sqc"), 1));
        h.runAfterDelay(240, () -> {
            formed(be);
            int s = count(be, item("titanium_sponge_sqc"));
            if (s != 2) throw new GameTestAssertException("Titanschwamm " + s + " (Zustand " + be.crafter().status() + ")");
            if (be.tank("chlorine_in").getFluidAmount() != 0) throw new GameTestAssertException("Chlor uebrig " + be.tank("chlorine_in").getFluidAmount());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "chlorinator_gases", timeoutTicks = 200)
    public static void chlorinatorMakesHydrochloricAcidAndPvc(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.CHLORINATOR);
        feedPower(h, be);
        fill(be, "chlorine_in", ModFluids.CHLORINE.source.get(), 400);
        fill(be, "hydrogen_in", ModFluids.HYDROGEN.source.get(), 100);
        fill(be, "ethylene_in", ModFluids.ETHYLENE.source.get(), 100);
        h.runAfterDelay(80, () -> {
            formed(be);
            int hcl = be.tank("hcl_out").getFluidAmount(), cl = be.tank("chlorine_in").getFluidAmount(), pvc = count(be, item("pvc_sqc"));
            if (hcl != 200 || !be.tank("hcl_out").getFluid().is(ModFluids.HYDROCHLORIC_ACID.source.get())) throw new GameTestAssertException("Salzsaeure " + hcl);
            if (pvc != 2) throw new GameTestAssertException("PVC " + pvc);
            if (cl != 200 || be.tank("hydrogen_in").getFluidAmount() != 0 || be.tank("ethylene_in").getFluidAmount() != 0)
                throw new GameTestAssertException("Verbrauch falsch: Chlor " + cl);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "chlorinator_resin", timeoutTicks = 300)
    public static void chlorinatorRegeneratesResinWithHydrochloricAcid(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.CHLORINATOR);
        feedPower(h, be);
        fill(be, "hcl_out", ModFluids.HYDROCHLORIC_ACID.source.get(), 100);
        be.items().setStackInSlot(0, new ItemStack(item("spent_resin_sqc"), 2));
        h.runAfterDelay(200, () -> {
            formed(be);
            int r = count(be, item("ion_resin_sqc"));
            if (r != 2 || be.tank("hcl_out").getFluidAmount() != 0) throw new GameTestAssertException("Ionenharz " + r + ", Salzsaeure " + be.tank("hcl_out").getFluidAmount());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "chlor_ports", timeoutTicks = 20)
    public static void chlorPortsTakeOnlyTheirFluid(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.CHLORINATOR);
        if (be.tank("chlorine_in").fill(new FluidStack(ModFluids.HYDROGEN.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Chlor-Eingang nimmt Wasserstoff");
        if (be.tank("hydrogen_in").fill(new FluidStack(ModFluids.CHLORINE.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Wasserstoff-Eingang nimmt Chlor");
        if (be.tank("hcl_out").fill(new FluidStack(ModFluids.SULFURIC_ACID.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Salzsaeure-Tank nimmt Schwefelsaeure");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "chlor_kiln", timeoutTicks = 20)
    public static void kilnTurnsSpongeIntoTitanium(GameTestHelper h) {
        ReprocessingRecipe r = BigCrafter.findReprocessing(h.getLevel(), BigMachine.KILN, new ItemStack(item("titanium_sponge_sqc")));
        if (r == null || !r.getResultItem(h.getLevel().registryAccess()).is(item("titanium_ingot_sqc")) || r.count() != 1)
            throw new GameTestAssertException("Brennofen: Titanschwamm wird kein Titanbarren");
        h.succeed();
    }
}
