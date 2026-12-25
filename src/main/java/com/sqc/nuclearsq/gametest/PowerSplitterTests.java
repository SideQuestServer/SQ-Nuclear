package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.transport.PowerSplitterBlock;
import com.sqc.nuclearsq.transport.PowerSplitterBlock.Mode;
import com.sqc.nuclearsq.transport.PowerSplitterBlockEntity;
import com.sqc.nuclearsq.transport.TransportRegistry;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PowerSplitterTests {
    private PowerSplitterTests() {}

    private static final String FLOOR = "floor";

    private static void fail(String msg) {
        throw new GameTestAssertException(msg);
    }

    private static PowerSplitterBlockEntity splitter(GameTestHelper h, BlockPos rel, Map<Direction, Mode> modes) {
        BlockState s = TransportRegistry.POWER_SPLITTER.get().defaultBlockState();
        for (Map.Entry<Direction, Mode> e : modes.entrySet()) s = s.setValue(PowerSplitterBlock.SIDES.get(e.getKey()), e.getValue());
        h.setBlock(rel, s);
        if (!(h.getBlockEntity(rel) instanceof PowerSplitterBlockEntity be)) throw new GameTestAssertException("kein Stromverteiler-Block-Entity");
        return be;
    }

    private static IEnergyStorage cap(GameTestHelper h, BlockPos rel, Direction side) {
        return h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(rel), side);
    }

    @GameTest(template = FLOOR, batch = "power_splitter", timeoutTicks = 40)
    public static void splitterSidesAndLimit(GameTestHelper h) {
        BlockPos p = new BlockPos(3, 2, 3);
        PowerSplitterBlockEntity be = splitter(h, p, Map.of(Direction.WEST, Mode.IN, Direction.EAST, Mode.OUT));
        IEnergyStorage in = cap(h, p, Direction.WEST), out = cap(h, p, Direction.EAST);
        if (in == null || !in.canReceive()) fail("Eingang fehlt");
        if (out == null || out.canReceive() || out.receiveEnergy(1000, true) != 0) fail("Ausgang nimmt Strom an");
        if (cap(h, p, Direction.NORTH) != null || cap(h, p, Direction.UP) != null) fail("Seite aus hat einen Anschluss");
        if (be.limit() != PowerSplitterBlockEntity.MAX_LIMIT) fail("Grenze ab Werk " + be.limit());
        be.setLimit(1000);
        if (in.receiveEnergy(5000, false) != 1000) fail("Eingang ueber der Grenze");
        if (in.receiveEnergy(1, false) != 0) fail("Zweite Aufnahme im selben Tick");
        be.setLimit(-5);
        if (be.limit() != 0 || in.canReceive()) fail("Grenze 0 nimmt noch an");
        be.setLimit(Integer.MAX_VALUE);
        if (be.limit() != PowerSplitterBlockEntity.MAX_LIMIT) fail("Grenze nicht gedeckelt");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "power_splitter", timeoutTicks = 40)
    public static void splitterEvenAndOrdered(GameTestHelper h) {
        BlockPos p = new BlockPos(3, 2, 3);
        PowerSplitterBlockEntity src = splitter(h, p, Map.of(Direction.WEST, Mode.IN, Direction.NORTH, Mode.OUT, Direction.EAST, Mode.OUT));
        PowerSplitterBlockEntity n = splitter(h, p.north(), Map.of(Direction.SOUTH, Mode.IN));
        PowerSplitterBlockEntity e = splitter(h, p.east(), Map.of(Direction.WEST, Mode.IN));
        src.setLimit(1000);
        IEnergyStorage in = cap(h, p, Direction.WEST);
        in.receiveEnergy(1000, false);
        src.serverTick();
        if (src.lastMoved() != 0) fail("Strom aus demselben Tick weitergegeben");
        src.serverTick();
        if (n.stored() != 500 || e.stored() != 500) fail("Nicht gleichmaessig: " + n.stored() + " / " + e.stored());
        if (src.sideMoved(Direction.NORTH) != 500 || src.sideMoved(Direction.EAST) != 500) fail("Seitenanzeige falsch");
        n.setLimit(600);
        e.setLimit(PowerSplitterBlockEntity.MAX_LIMIT);
        in.receiveEnergy(1000, false);
        src.serverTick();
        src.serverTick();
        if (n.stored() != 600 || e.stored() != 1400) fail("Rest nicht weitergegeben: " + n.stored() + " / " + e.stored());
        n.setLimit(PowerSplitterBlockEntity.MAX_LIMIT);
        src.setOrdered(true);
        in.receiveEnergy(1000, false);
        src.serverTick();
        src.serverTick();
        if (n.stored() != 1600 || e.stored() != 1400) fail("Reihenfolge nicht Norden zuerst: " + n.stored() + " / " + e.stored());
        if (src.stored() != 0) fail("Rest im Puffer " + src.stored());
        net.minecraft.nbt.CompoundTag tag = src.saveWithoutMetadata(h.getLevel().registryAccess());
        if (tag.getInt("Limit") != 1000 || !tag.getBoolean("Ordered")) fail("Speichern unvollstaendig");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "power_splitter", timeoutTicks = 40)
    public static void splitterModeCycle(GameTestHelper h) {
        BlockPos p = new BlockPos(3, 2, 3);
        splitter(h, p, Map.of());
        PowerSplitterBlock.setMode(h.getLevel(), h.absolutePos(p), Direction.UP, Mode.OUT);
        if (PowerSplitterBlock.mode(h.getBlockState(p), Direction.UP) != Mode.OUT) fail("Modus nicht gesetzt");
        IEnergyStorage up = cap(h, p, Direction.UP);
        if (up == null || up.canReceive()) fail("Ausgang oben fehlt");
        if (Mode.IN.next() != Mode.OUT || Mode.OUT.next() != Mode.OFF || Mode.OFF.next() != Mode.IN) fail("Reihenfolge Wrench");
        h.succeed();
    }
}
