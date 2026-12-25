package com.sqc.nuclearsq.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PumpRangeTests {
    private PumpRangeTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity place(GameTestHelper h, BigMachine m, BlockPos rel, Set<Long> chunks) {
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def(m.id), h.absolutePos(rel), Direction.SOUTH);
        for (BlockPos p : pl.footprint()) chunks.add(ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
        for (long c : chunks) h.getLevel().setChunkForced(ChunkPos.getX(c), ChunkPos.getZ(c), true);
        List<BlockPos> blocked = MachineKits.blocked(h.getLevel(), pl, null);
        if (!blocked.isEmpty()) throw new GameTestAssertException(m.id + ": " + blocked.size() + " Felder belegt");
        MachineKits.place(h.getLevel(), pl);
        if (!(h.getLevel().getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein Controller");
        return be;
    }

    @GameTest(template = FLOOR, batch = "pump_range", timeoutTicks = 600)
    public static void pumpNeedsPipeToReactor(GameTestHelper h) {
        Set<Long> chunks = new HashSet<>();
        BigMachineBlockEntity drive = place(h, BigMachine.CONTROL_ROD_DRIVE, new BlockPos(4, 60, 4), chunks);
        BigMachineBlockEntity pump = place(h, BigMachine.MAIN_COOLANT_PUMP, new BlockPos(4, 60, 20), chunks);
        h.runAfterDelay(25, () -> {
            if (!drive.isFormed() || !pump.isFormed()) throw new GameTestAssertException("Antrieb oder Pumpe nicht aufgebaut");
            while (pump.energy().receiveEnergy(100000, false) > 0) { }
            pump.tank("primary_in").fill(new FluidStack(ModFluids.PRIMARY_WATER.source.get(), 32000), IFluidHandler.FluidAction.EXECUTE);
        });
        h.onEachTick(() -> {
            if (drive.isFormed()) drive.tank("primary_cold_in").drain(100000, IFluidHandler.FluidAction.EXECUTE);
            if (pump.isFormed()) pump.tank("primary_in").fill(new FluidStack(ModFluids.PRIMARY_WATER.source.get(), 32000), IFluidHandler.FluidAction.EXECUTE);
        });
        h.runAfterDelay(70, () -> {
            if (drive.pumpFlow() != 0) throw new GameTestAssertException("Antrieb bekommt " + drive.pumpFlow() + " mB/t ohne Rohr");
            if (pump.portLink("primary_out") != BigMachineBlockEntity.LINK_MISSING) throw new GameTestAssertException("Pumpe zeigt Ausgang ohne Rohr nicht als offen");
            if (drive.portLink("primary_cold_in") != BigMachineBlockEntity.LINK_MISSING) throw new GameTestAssertException("Antrieb zeigt Eingang ohne Rohr nicht als offen");
            PipeLink.connect(h.getLevel(), pump, "primary_out", drive, "primary_cold_in", TransportTier.REINFORCED);
        });
        h.runAfterDelay(130, () -> {
            if ("no_reactor".equals(pump.stateKey())) throw new GameTestAssertException("Pumpe findet den Antrieb ueber das Rohr nicht");
            if (drive.pumpFlow() != pump.machine().port("primary_in").rate()) throw new GameTestAssertException("Antrieb bekommt " + drive.pumpFlow() + " mB/t ueber das Rohr");
            if (pump.portLink("primary_out") != BigMachineBlockEntity.LINK_OK) throw new GameTestAssertException("Pumpe zeigt Ausgang mit Rohr nicht als angeschlossen");
            if (drive.portLink("primary_cold_in") != BigMachineBlockEntity.LINK_OK) throw new GameTestAssertException("Antrieb zeigt Eingang mit Rohr nicht als angeschlossen");
            h.succeedWhen(() -> {
                if (drive.portFlow("primary_cold_in") <= 0) throw new GameTestAssertException("Antrieb zeigt keinen Durchfluss am Eingang (Pumpe Ausgang " + pump.tank("primary_out").getFluidAmount() + " mB, Fluss " + pump.portFlow("primary_out") + ")");
                for (long c : chunks) h.getLevel().setChunkForced(ChunkPos.getX(c), ChunkPos.getZ(c), false);
            });
        });
    }
}
