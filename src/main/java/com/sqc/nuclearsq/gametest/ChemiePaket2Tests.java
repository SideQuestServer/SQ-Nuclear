package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.LegacyPorts;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.registry.ModFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ChemiePaket2Tests {
    private ChemiePaket2Tests() {}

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

    @GameTest(template = FLOOR, batch = "steam_reformer", timeoutTicks = 200)
    public static void steamReformerMakesHydrogen(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.STEAM_REFORMER);
        feedPower(h, be);
        fill(be, "gas_in", ModFluids.NATURAL_GAS.source.get(), 100);
        fill(be, "steam_in", ModFluids.STEAM.source.get(), 400);
        h.runAfterDelay(100, () -> {
            formed(be);
            int gas = be.tank("gas_in").getFluidAmount(), steam = be.tank("steam_in").getFluidAmount(), h2 = be.tank("hydrogen_out").getFluidAmount();
            if (gas != 0 || steam != 200 || h2 != 400) throw new GameTestAssertException("Dampfreformer: Erdgas " + gas + ", Dampf " + steam + ", H2 " + h2);
            if (!be.tank("hydrogen_out").getFluid().is(ModFluids.HYDROGEN.source.get())) throw new GameTestAssertException("Kein Wasserstoff im Tank");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "steam_reformer_ports", timeoutTicks = 20)
    public static void steamReformerPortsTakeOnlyTheirFluid(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.STEAM_REFORMER);
        if (be.tank("gas_in").fill(new FluidStack(ModFluids.HYDROGEN.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Erdgas-Eingang nimmt Wasserstoff");
        if (be.tank("steam_in").fill(new FluidStack(ModFluids.NATURAL_GAS.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Dampf-Eingang nimmt Erdgas");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "distillation_gas", timeoutTicks = 200)
    public static void distillationMakesNaturalGas(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.DISTILLATION_COLUMN);
        feedPower(h, be);
        fill(be, "crude_in", ModFluids.CRUDE_OIL.source.get(), 1000);
        h.runAfterDelay(120, () -> {
            formed(be);
            int crude = be.tank("crude_in").getFluidAmount(), gas = be.tank("gas_out").getFluidAmount();
            if (crude != 0 || gas != 100) throw new GameTestAssertException("Destille: Rohoel " + crude + ", Erdgas " + gas + " statt 100");
            if (!be.tank("gas_out").getFluid().is(ModFluids.NATURAL_GAS.source.get())) throw new GameTestAssertException("Kein Erdgas im Tank");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "distillation_legacy_port", timeoutTicks = 40)
    public static void oldDistillationGetsGasPort(GameTestHelper h) {
        BigMachine m = BigMachine.DISTILLATION_COLUMN;
        BigMachineBlockEntity be = build(h, m);
        var p = m.port("gas_out");
        BlockPos at = m.structure.world(be.getBlockPos(), 0, p.x(), p.y(), p.z());
        h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        if (LegacyPorts.convert(h.getLevel(), be.getBlockPos()) != 1) throw new GameTestAssertException("Erdgas-Port nicht gesetzt");
        if (LegacyPorts.convert(h.getLevel(), be.getBlockPos()) != 0) throw new GameTestAssertException("Erdgas-Port doppelt gesetzt");
        h.succeed();
    }
}
