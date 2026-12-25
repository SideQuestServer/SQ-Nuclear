package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class OreSynthesisTests {
    private OreSynthesisTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h) {
        BigMachine m = BigMachine.ORE_SYNTHESIZER;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        return be;
    }

    private static void fill(BigMachineBlockEntity be, String port, Fluid f, int mb) {
        int n = be.tank(port).fill(new FluidStack(f, mb), IFluidHandler.FluidAction.EXECUTE);
        if (n != mb) throw new GameTestAssertException(port + " nimmt " + n + " statt " + mb + " mB an");
    }

    private static Item item(String id) {
        Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (it == Items.AIR) throw new GameTestAssertException("Item " + id + " nicht registriert");
        return it;
    }

    private static int count(BigMachineBlockEntity be, Item it) {
        int n = 0;
        for (int i = 1; i < be.items().getSlots(); i++) if (i != ReprocessingRecipe.AUX_SLOT && be.items().getStackInSlot(i).is(it)) n += be.items().getStackInSlot(i).getCount();
        return n;
    }

    private static void run(GameTestHelper h, String dust, String raw, String acidPort, Fluid acid, int acidMb, int delay) {
        BigMachineBlockEntity be = build(h);
        fill(be, "water_in", Fluids.WATER, 500);
        if (acidPort != null) fill(be, acidPort, acid, acidMb);
        be.items().setStackInSlot(0, new ItemStack(item(dust), 1));
        be.items().setStackInSlot(ReprocessingRecipe.AUX_SLOT, new ItemStack(Items.COBBLESTONE, 1));
        h.runAfterDelay(delay, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Erzsynthesizer nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            int n = count(be, item(raw));
            if (n != 1) throw new GameTestAssertException(raw + ": " + n + " statt 1 (Zustand " + be.crafter().status() + ")");
            if (!be.items().getStackInSlot(0).isEmpty() || !be.items().getStackInSlot(ReprocessingRecipe.AUX_SLOT).isEmpty())
                throw new GameTestAssertException("Staub oder Bruchstein uebrig");
            if (be.tank("water_in").getFluidAmount() != 0) throw new GameTestAssertException("Wasser uebrig " + be.tank("water_in").getFluidAmount());
            if (acidPort != null && be.tank(acidPort).getFluidAmount() != 0) throw new GameTestAssertException("Saeure uebrig " + be.tank(acidPort).getFluidAmount());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "ore_synth_iron", timeoutTicks = 700)
    public static void ironDustBecomesRawIron(GameTestHelper h) {
        run(h, "nuclearsq:iron_dust_sqc", "minecraft:raw_iron", null, null, 0, 480);
    }

    @GameTest(template = FLOOR, batch = "ore_synth_gold", timeoutTicks = 900)
    public static void goldDustNeedsHydrochloricAcid(GameTestHelper h) {
        run(h, "nuclearsq:gold_dust_sqc", "minecraft:raw_gold", "hcl_in", ModFluids.HYDROCHLORIC_ACID.source.get(), 250, 680);
    }

    @GameTest(template = FLOOR, batch = "ore_synth_cobalt", timeoutTicks = 900)
    public static void cobaltDustNeedsSulfuricAcid(GameTestHelper h) {
        run(h, "nuclearsq:cobalt_dust_sqc", "nuclearsq:raw_cobalt_sqc", "acid_in", ModFluids.SULFURIC_ACID.source.get(), 250, 680);
    }

    @GameTest(template = FLOOR, batch = "ore_synth_thorium", timeoutTicks = 1100)
    public static void thoriumOxideNeedsNitricAcid(GameTestHelper h) {
        run(h, "nuclearsq:thorium_oxide_sqc", "nuclearsq:raw_thorium_sqc", "nitric_in", ModFluids.NITRIC_ACID.source.get(), 500, 880);
    }

    @GameTest(template = FLOOR, batch = "ore_synth_wrong_acid", timeoutTicks = 100)
    public static void acidPortsTakeOnlyTheirAcid(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        int a = be.tank("hcl_in").fill(new FluidStack(ModFluids.SULFURIC_ACID.source.get(), 100), IFluidHandler.FluidAction.SIMULATE);
        int b = be.tank("nitric_in").fill(new FluidStack(ModFluids.HYDROCHLORIC_ACID.source.get(), 100), IFluidHandler.FluidAction.SIMULATE);
        int c = be.tank("acid_in").fill(new FluidStack(ModFluids.NITRIC_ACID.source.get(), 100), IFluidHandler.FluidAction.SIMULATE);
        if (a != 0 || b != 0 || c != 0) throw new GameTestAssertException("Falsche Saeure angenommen: " + a + "/" + b + "/" + c);
        h.succeed();
    }
}
