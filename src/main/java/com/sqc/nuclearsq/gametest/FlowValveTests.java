package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataSources;
import com.sqc.nuclearsq.registry.TestSourceRegistry;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.ConduitSide;
import com.sqc.nuclearsq.transport.FlowValveBlock;
import com.sqc.nuclearsq.transport.FlowValveBlockEntity;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class FlowValveTests {
    private FlowValveTests() {}

    private static final String FLOOR = "floor";
    private static final BlockPos P = new BlockPos(4, 2, 4);

    private static void fail(String msg) {
        throw new GameTestAssertException(msg);
    }

    private static FluidStack water(int n) {
        return new FluidStack(Fluids.WATER, n);
    }

    private static void pipe(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, TransportRegistry.PIPES.get(TransportTier.HARDENED).get().defaultBlockState());
    }

    private static ConduitBlockEntity conduit(GameTestHelper h, BlockPos rel) {
        if (!(h.getBlockEntity(rel) instanceof ConduitBlockEntity c)) throw new GameTestAssertException("Rohr fehlt");
        return c;
    }

    private static FlowValveBlockEntity valve(GameTestHelper h, Direction to) {
        h.setBlock(P, TransportRegistry.FLOW_VALVE.get().defaultBlockState().setValue(FlowValveBlock.FACING, to));
        if (!(h.getBlockEntity(P) instanceof FlowValveBlockEntity be)) throw new GameTestAssertException("Ventil fehlt");
        return be;
    }

    private static IFluidHandler cap(GameTestHelper h, Direction side) {
        return h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(P), side);
    }

    private static boolean open(GameTestHelper h) {
        return h.getBlockState(P).getValue(FlowValveBlock.OPEN);
    }

    @GameTest(template = FLOOR, batch = "flow_valve", timeoutTicks = 40)
    public static void valveOneWayAndLimit(GameTestHelper h) {
        pipe(h, P.west());
        pipe(h, P.east());
        FlowValveBlockEntity v = valve(h, Direction.EAST);
        IFluidHandler in = cap(h, Direction.WEST), out = cap(h, Direction.EAST);
        if (in == null || out == null) fail("Anschluss vorne oder hinten fehlt");
        for (Direction d : new Direction[] {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH}) if (cap(h, d) != null) fail("Anschluss an der Seite " + d);
        if (conduit(h, P.west()).side(Direction.EAST) != ConduitSide.ON || conduit(h, P.east()).side(Direction.WEST) != ConduitSide.ON) fail("Rohre docken nicht an");
        v.setLimit(300);
        if (out.fill(water(500), FluidAction.EXECUTE) != 0) fail("Fluss gegen den Pfeil");
        if (!in.drain(500, FluidAction.EXECUTE).isEmpty()) fail("Entnahme am Eingang");
        if (in.fill(water(500), FluidAction.SIMULATE) != 300) fail("Probe zaehlt nicht die Grenze");
        if (in.fill(water(500), FluidAction.EXECUTE) != 300) fail("Grenze nicht eingehalten");
        if (in.fill(water(500), FluidAction.EXECUTE) != 0) fail("Zweite Ladung im selben Tick");
        if (conduit(h, P.east()).fluid().getAmount() != 300) fail("Wasser fehlt hinter dem Ventil");
        conduit(h, P.west()).fluidSide(Direction.UP).fill(water(1000), FluidAction.EXECUTE);
        if (!out.drain(100, FluidAction.EXECUTE).isEmpty()) fail("Saugen umgeht die Grenze");
        v.setLimit(400);
        if (out.drain(500, FluidAction.EXECUTE).getAmount() != 100) fail("Rest der Grenze beim Saugen falsch");
        v.setLimit(-1);
        if (v.limit() != 0 || open(h)) fail("Grenze 0 gilt als offen");
        v.setLimit(Integer.MAX_VALUE);
        if (v.limit() != FlowValveBlockEntity.MAX_LIMIT || !open(h)) fail("Grenze nicht gedeckelt");
        FlowValveBlock.turn(h.getLevel(), h.absolutePos(P), Direction.EAST);
        if (h.getBlockState(P).getValue(FlowValveBlock.FACING) != Direction.WEST) fail("Schraubenschluessel dreht nicht um");
        FlowValveBlock.turn(h.getLevel(), h.absolutePos(P), Direction.UP);
        if (h.getBlockState(P).getValue(FlowValveBlock.FACING) != Direction.UP) fail("Schraubenschluessel setzt den Ausgang nicht");
        if (conduit(h, P.west()).side(Direction.EAST) != ConduitSide.NONE) fail("Rohr bleibt nach dem Drehen verbunden");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "flow_valve_line", timeoutTicks = 200)
    public static void valveHoldsAmountInALine(GameTestHelper h) {
        for (int i = 1; i <= 3; i++) pipe(h, P.west(i));
        FlowValveBlockEntity v = valve(h, Direction.EAST);
        for (int i = 1; i <= 2; i++) pipe(h, P.east(i));
        h.setBlock(P.east(3), TestSourceRegistry.FLUID_CONSUMER.get().defaultBlockState());
        v.setLimit(250);
        int[] t = {0};
        h.onEachTick(() -> {
            conduit(h, P.west(3)).fluidSide(Direction.UP).fill(water(4000), FluidAction.EXECUTE);
            t[0]++;
            if (t[0] == 70) {
                if (v.flow() != 250) fail("Durchfluss " + v.flow() + " statt 250");
                if (v.fluid().getFluid() != Fluids.WATER) fail("Fluessigkeit nicht erkannt");
                v.setEnabled(false);
            }
            if (t[0] == 125) {
                if (v.flow() != 0 || !conduit(h, P.east()).fluid().isEmpty()) fail("Geschlossenes Ventil laesst durch: " + v.flow());
                if (conduit(h, P.west()).side(Direction.EAST) != ConduitSide.ON) fail("Rohr loest sich vom geschlossenen Ventil");
                h.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "flow_valve_redstone", timeoutTicks = 60)
    public static void valveFollowsRedstone(GameTestHelper h) {
        FlowValveBlockEntity v = valve(h, Direction.EAST);
        BlockPos s = P.north();
        h.setBlock(s, Blocks.REDSTONE_BLOCK);
        if (v.signal() != 15 || !open(h)) fail("Signal ohne Wirkung falsch: " + v.signal());
        v.setMode(FlowValveBlockEntity.CLOSES);
        if (open(h)) fail("Signal schliesst nicht");
        v.setMode(FlowValveBlockEntity.OPENS);
        if (!open(h)) fail("Signal oeffnet nicht");
        h.setBlock(s, Blocks.AIR);
        if (v.signal() != 0 || open(h)) fail("Ohne Signal noch offen");
        v.setMode(FlowValveBlockEntity.ANALOG);
        v.setLimit(3000);
        if (v.allowed() != 0) fail("Signalstaerke 0 laesst durch");
        for (int i = 1; i <= 5; i++) h.setBlock(P.north(i), Blocks.REDSTONE_WIRE);
        h.setBlock(P.north(6), Blocks.REDSTONE_BLOCK);
        if (v.signal() != 11 || v.allowed() != 2200 || !open(h)) fail("Signalstaerke: " + v.signal() + ", erlaubt " + v.allowed());
        v.setEnabled(false);
        if (v.allowed() != 0 || open(h)) fail("Von Hand zu gilt nicht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "flow_valve_data", timeoutTicks = 40)
    public static void valveDataPortAndSave(GameTestHelper h) {
        FlowValveBlockEntity v = valve(h, Direction.SOUTH);
        BlockPos pos = h.absolutePos(P);
        DataSource d = DataSources.at(h.getLevel(), pos);
        if (d == null || !DataSources.isPort(h.getLevel(), pos)) throw new GameTestAssertException("Kein Datenanschluss");
        if (!d.settable().containsAll(java.util.List.of("enable", "limit", "mode"))) fail("Einstellbar: " + d.settable());
        if (d.set("limit", 1234) != null || v.limit() != 1234) fail("Menge nicht gesetzt");
        if (d.set("limit", 16001) == null || d.set("limit", -1) == null || d.set("limit", 1.5) == null || v.limit() != 1234) fail("Falsche Menge angenommen");
        if (d.set("mode", 4) == null || d.set("mode", 2) != null || v.mode() != 2) fail("Redstone-Art falsch gesetzt");
        if (d.set("enable", 0) != null || v.enabled() || open(h)) fail("Schliessen ueber das Netz geht nicht");
        var reg = h.getLevel().registryAccess();
        FlowValveBlockEntity copy = new FlowValveBlockEntity(pos, v.getBlockState());
        copy.loadWithComponents(v.saveWithoutMetadata(reg), reg);
        if (copy.limit() != 1234 || copy.mode() != 2 || copy.enabled()) fail("Einstellungen nicht gespeichert");
        if (FlowValveBlockEntity.through(h.getLevel(), pos, Direction.SOUTH) != null) fail("Leitungssuche geht durch das geschlossene Ventil");
        v.setEnabled(true);
        if (!pos.south().equals(FlowValveBlockEntity.through(h.getLevel(), pos, Direction.SOUTH))) fail("Leitungssuche endet am offenen Ventil");
        if (FlowValveBlockEntity.through(h.getLevel(), pos, Direction.EAST) != null) fail("Leitungssuche geht quer durch das Ventil");
        h.succeed();
    }
}
