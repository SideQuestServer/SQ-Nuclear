package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.registry.ModFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class DieselTests {
    private DieselTests() {}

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

    private static void formed(BigMachineBlockEntity be) {
        if (!be.isFormed()) throw new GameTestAssertException(be.machine().id + " nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
    }

    private static int sulfur(BigMachineBlockEntity be) {
        var dust = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "sulfur_dust_sqc"));
        int n = 0;
        for (int s = 0; s < be.items().getSlots(); s++) if (be.items().getStackInSlot(s).is(dust)) n += be.items().getStackInSlot(s).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "hydrotreater", timeoutTicks = 260)
    public static void hydrotreaterMakesRefinedDiesel(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.HYDROTREATER);
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        fill(be, "diesel_in", ModFluids.DIESEL.source.get(), 2100);
        fill(be, "hydrogen_in", ModFluids.HYDROGEN.source.get(), 200);
        h.runAfterDelay(200, () -> {
            formed(be);
            int raw = be.tank("diesel_in").getFluidAmount(), h2 = be.tank("hydrogen_in").getFluidAmount(), out = be.tank("refined_diesel_out").getFluidAmount();
            if (raw != 0 || h2 != 50 || out != 2100) throw new GameTestAssertException("Entschwefelung: Rohdiesel " + raw + ", H2 " + h2 + ", Diesel " + out);
            if (!be.tank("refined_diesel_out").getFluid().is(ModFluids.REFINED_DIESEL.source.get())) throw new GameTestAssertException("Kein entschwefelter Diesel");
            if (sulfur(be) != 1) throw new GameTestAssertException("Schwefelstaub " + sulfur(be) + " statt 1");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "hydrotreater_ports", timeoutTicks = 20)
    public static void hydrotreaterPortsTakeOnlyTheirFluid(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.HYDROTREATER);
        if (be.tank("diesel_in").fill(new FluidStack(ModFluids.REFINED_DIESEL.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Rohdiesel-Eingang nimmt entschwefelten Diesel");
        if (be.tank("refined_diesel_out").fill(new FluidStack(ModFluids.DIESEL.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Ausgang nimmt Rohdiesel");
        if (be.tank("hydrogen_in").fill(new FluidStack(ModFluids.NATURAL_GAS.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
            throw new GameTestAssertException("Wasserstoff-Eingang nimmt Erdgas");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "emergency_diesel", timeoutTicks = 200)
    public static void emergencyDieselRampsUpOnRefinedDiesel(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.EMERGENCY_DIESEL);
        if (be.tank("diesel_in").getCapacity() != 256000) throw new GameTestAssertException("Tank " + be.tank("diesel_in").getCapacity());
        be.setDiesel(0, 2);
        fill(be, "diesel_in", ModFluids.REFINED_DIESEL.source.get(), 4000);
        h.runAfterDelay(140, () -> {
            formed(be);
            int used = 4000 - be.tank("diesel_in").getFluidAmount();
            if (used == 0 || used % 8 != 0) throw new GameTestAssertException("Verbrauch entschwefelt " + used + " mB");
            if (!be.isGenerator() || be.generatorPeak() != 16000) throw new GameTestAssertException("Kein Erzeuger mit 16000 FE/t");
            if (be.dieselRampPct() != 100) throw new GameTestAssertException("Hochlauf nach 5 s erst " + be.dieselRampPct() + " %");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "emergency_diesel_raw", timeoutTicks = 100)
    public static void emergencyDieselBurnsRawDieselTwiceAsFast(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.EMERGENCY_DIESEL);
        be.setDiesel(0, 2);
        fill(be, "diesel_in", ModFluids.DIESEL.source.get(), 4000);
        h.runAfterDelay(40, () -> {
            int used = 4000 - be.tank("diesel_in").getFluidAmount();
            if (used == 0 || used % 16 != 0) throw new GameTestAssertException("Verbrauch Rohdiesel " + used + " mB");
            if (be.tank("diesel_in").fill(new FluidStack(ModFluids.NATURAL_GAS.source.get(), 10), IFluidHandler.FluidAction.SIMULATE) != 0)
                throw new GameTestAssertException("Diesel-Eingang nimmt Erdgas");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "emergency_diesel_auto", timeoutTicks = 100)
    public static void emergencyDieselAutoWaitsForBattery(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.EMERGENCY_DIESEL);
        if (be.dieselMode() != 1 || be.dieselOn() != 20 || be.dieselOff() != 90) throw new GameTestAssertException("Standard " + be.dieselMode() + " " + be.dieselOn() + " " + be.dieselOff());
        be.setDiesel(1, 95);
        if (be.dieselOn() != 95 || be.dieselOff() != 100) throw new GameTestAssertException("Schwellen " + be.dieselOn() + "/" + be.dieselOff());
        be.setDiesel(2, 30);
        if (be.dieselOn() != 25 || be.dieselOff() != 30) throw new GameTestAssertException("Schwellen " + be.dieselOn() + "/" + be.dieselOff());
        fill(be, "diesel_in", ModFluids.REFINED_DIESEL.source.get(), 1000);
        h.runAfterDelay(40, () -> {
            formed(be);
            if (be.tank("diesel_in").getFluidAmount() != 1000) throw new GameTestAssertException("Auto ohne Akku verbraucht Diesel");
            if (!"no_battery".equals(be.stateKey())) throw new GameTestAssertException("Zustand " + be.stateKey());
            be.setDiesel(0, 0);
            if (!"off".equals(be.stateKey())) throw new GameTestAssertException("Zustand aus " + be.stateKey());
            h.succeed();
        });
    }
}
