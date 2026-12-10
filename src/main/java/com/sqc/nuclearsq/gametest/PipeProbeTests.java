package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PipeProbeTests {
    private PipeProbeTests() {}

    @GameTest(template = "floor", batch = "pipe_probe", timeoutTicks = 400)
    public static void conduitReportsAmountAndDirection(GameTestHelper h) {
        BlockPos b = h.absolutePos(new BlockPos(1, 2, 1));
        for (int i = 0; i < 6; i++) h.getLevel().setBlockAndUpdate(b.east(i), TransportRegistry.CABLES.get(TransportTier.HARDENED).get().defaultBlockState());
        BigMachineBlockEntity sink = TestSinks.batteryAt(h, b.east(6), Direction.WEST);
        int[] t = {0};
        h.onEachTick(() -> {
            if (h.getLevel().getBlockEntity(b) instanceof ConduitBlockEntity c) c.energySide(Direction.UP).receiveEnergy(1000, false);
            if (sink.isFormed()) sink.energy().drain(sink.energy().getEnergyStored());
            if (++t[0] < 200) return;
            if (!(h.getLevel().getBlockEntity(b.east(3)) instanceof ConduitBlockEntity mid)) throw new GameTestAssertException("Kabel fehlt");
            if (mid.kind() != 2) throw new GameTestAssertException("Kabel nicht als Energie erkannt: " + mid.kind());
            if (mid.movedLast() < 20 * 500) throw new GameTestAssertException("Menge zu klein: " + mid.movedLast() + " FE in 20 Ticks");
            if ((mid.flow() & 1 << Direction.WEST.ordinal()) == 0 || (mid.flow() & 1 << (Direction.EAST.ordinal() + 6)) == 0) {
                throw new GameTestAssertException("Richtung falsch: " + Integer.toBinaryString(mid.flow()));
            }
            if (!BigMachine.INTAKE_PUMP.showsFlow() || !BigMachine.FEEDWATER_PUMP.showsFlow() || !BigMachine.MAIN_COOLANT_PUMP.showsFlow()) {
                throw new GameTestAssertException("Pumpen zeigen keinen Durchfluss");
            }
            h.succeed();
        });
    }
}
