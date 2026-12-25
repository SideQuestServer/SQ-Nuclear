package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.transport.TransportRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class GroundwaterPumpTests {
    private GroundwaterPumpTests() {}

    private static final String FLOOR = "floor";
    private static final BigMachine M = BigMachine.GROUNDWATER_PUMP;
    private static final String[] PORTS = {"water_out_w", "water_out_e", "water_out_s"};

    private static BigMachineBlockEntity build(GameTestHelper h, int power) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(M.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : M.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("kein Controller");
        be.energy().setStored(power);
        return be;
    }

    private static int water(BigMachineBlockEntity be) {
        int n = 0;
        for (String p : PORTS) n += be.tank(p).getFluidAmount();
        return n;
    }

    private static void empty(BigMachineBlockEntity be) {
        for (String p : PORTS) be.tank(p).drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
    }

    @GameTest(template = FLOOR, batch = "gw_pump_rate", timeoutTicks = 200)
    public static void pumpLiftsFiveHundredPerTick(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, M.energy.capacity());
        h.runAfterDelay(60, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("nicht aufgebaut " + be.matched() + "/" + be.total());
            empty(be);
            be.energy().setStored(M.energy.capacity());
            long start = h.getTick();
            h.runAfterDelay(10, () -> {
                int t = (int) (h.getTick() - start), used = M.energy.capacity() - be.energy().getEnergyStored();
                if (Math.abs(water(be) - 500 * t) > 500) throw new GameTestAssertException(water(be) + " mB in " + t + " Ticks");
                if (used * 500 != water(be) * M.energy.use()) throw new GameTestAssertException(used + " FE fuer " + water(be) + " mB");
                for (String p : PORTS) if (Math.abs(be.tank(p).getFluidAmount() * 3 - water(be)) > 60) throw new GameTestAssertException(p + " bekommt " + be.tank(p).getFluidAmount() + " von " + water(be));
                h.succeed();
            });
        });
    }

    @GameTest(template = FLOOR, batch = "gw_pump_power", timeoutTicks = 200)
    public static void pumpStopsWithoutPower(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, 0);
        h.runAfterDelay(60, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("nicht aufgebaut");
            if (water(be) != 0 || !be.stateKey().equals("no_power")) throw new GameTestAssertException("ohne Strom: " + water(be) + " mB, " + be.stateKey());
            be.energy().setStored(M.energy.capacity());
            be.setEnabled(false);
            h.runAfterDelay(10, () -> {
                if (water(be) != 0) throw new GameTestAssertException("ausgeschaltet: " + water(be) + " mB");
                be.setEnabled(true);
                h.runAfterDelay(10, () -> {
                    if (water(be) == 0) throw new GameTestAssertException("foerdert nach dem Einschalten nicht");
                    for (String p : PORTS) be.tank(p).fill(new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER, 100000), IFluidHandler.FluidAction.EXECUTE);
                    be.energy().setStored(20000);
                    h.runAfterDelay(10, () -> {
                        if (be.energy().getEnergyStored() != 20000) throw new GameTestAssertException("verbraucht Strom bei vollen Tanks");
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = FLOOR, batch = "gw_pump_pipe", timeoutTicks = 200)
    public static void everyWaterPortFeedsAPipe(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, M.energy.capacity());
        Direction[] sides = {Direction.WEST, Direction.EAST, Direction.SOUTH};
        BlockPos[] pipes = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            BigMachine.Port p = M.port(PORTS[i]);
            pipes[i] = M.structure.world(be.getBlockPos(), 0, p.x(), p.y(), p.z()).relative(sides[i]);
            h.getLevel().setBlockAndUpdate(pipes[i], TransportRegistry.PIPES.get(com.sqc.nuclearsq.transport.TransportTier.BASIC).get().defaultBlockState());
        }
        h.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                IFluidHandler f = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pipes[i], sides[i].getOpposite());
                if (f == null || f.getFluidInTank(0).getFluid() != Fluids.WATER) throw new GameTestAssertException(PORTS[i] + " liefert nichts ins Rohr");
            }
        });
    }
}
