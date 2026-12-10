package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.transport.ConduitBlock;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.ConduitSide;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class StackedCableTests {
    private StackedCableTests() {}

    private static final int DOWN = 1 << Direction.DOWN.ordinal();

    private static int hold(Level lv, BlockPos p) {
        return lv.getBlockEntity(p) instanceof ConduitBlockEntity be ? be.hold() : -1;
    }

    private static void fail(String msg) {
        throw new GameTestAssertException(msg);
    }

    private static final int RACK = ConduitBlock.RACK, RAISED = ConduitBlock.RAISED;

    @GameTest(template = "floor", batch = "stacked_cable_gap", timeoutTicks = 60)
    public static void upperPostStandsOnLowerCable(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockState power = TransportRegistry.CABLES.get(TransportTier.BASIC).get().defaultBlockState();
        BlockPos base = h.absolutePos(new BlockPos(6, 5, 7));
        BlockPos mid = (base.getX() & 3) != 0 ? base : base.east();
        for (int dx = -1; dx <= 1; dx++) lv.setBlockAndUpdate(mid.offset(dx, 0, 0), power);
        BlockPos top = mid.above(3);
        lv.setBlockAndUpdate(top, power);
        h.runAfterDelay(5, () -> {
            int t = hold(lv, top), m = hold(lv, mid);
            if ((t & DOWN) == 0 || t >>> 6 != RAISED + RACK + 16 + 2) fail("Oberes Kabel steht nicht im Gestell auf dem unteren: " + t);
            int mp = m >>> 6;
            if ((m & DOWN) == 0 || (mp & (RAISED | RACK | 64 | 32 | 16)) != (RAISED | RACK | 64 | 32 | 16) || (mp & 15) < 1)
                fail("Unteres Kabel traegt das Gestell nicht mit Fuessen zum Boden: " + m);
            lv.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
            h.runAfterDelay(3, () -> {
                if (hold(lv, mid) != 0) fail("Gestell bleibt ohne oberes Kabel: " + hold(lv, mid));
                h.succeed();
            });
        });
    }

    @GameTest(template = "floor", batch = "stacked_cable_direct", timeoutTicks = 60)
    public static void directlyStackedCables(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockPos low = h.absolutePos(new BlockPos(7, 5, 7)), up = low.above();
        lv.setBlockAndUpdate(low, TransportRegistry.CABLES.get(TransportTier.BASIC).get().defaultBlockState());
        lv.setBlockAndUpdate(up, DataRegistry.CABLE.get().defaultBlockState());
        h.runAfterDelay(5, () -> {
            int u = hold(lv, up), l = hold(lv, low);
            if ((u & DOWN) == 0 || u >>> 6 != RAISED + RACK) fail("Datenkabel steht nicht im Gestell auf dem Stromkabel: " + u);
            int lp = l >>> 6;
            if ((l & DOWN) == 0 || (lp & ~15) != RAISED + RACK + 64 + 32 || (lp & 15) < 1) fail("Stromkabel ohne Gestell zum Boden: " + l);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "stacked_cable_ground", timeoutTicks = 60)
    public static void groundCableStaysLow(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(4, 5, 4));
        lv.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        BlockPos on = floor.above(), air = h.absolutePos(new BlockPos(8, 5, 2));
        BlockState power = TransportRegistry.CABLES.get(TransportTier.BASIC).get().defaultBlockState();
        lv.setBlockAndUpdate(on, power);
        lv.setBlockAndUpdate(air, power);
        h.runAfterDelay(5, () -> {
            if (hold(lv, on) != 0) fail("Kabel auf dem Boden wird angehoben: " + hold(lv, on));
            if ((hold(lv, air) & DOWN) == 0 || (hold(lv, air) >>> 6 & RAISED) != 0) fail("Einzelnes schwebendes Kabel springt in die Mitte: " + hold(lv, air));
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "stacked_cable_step", timeoutTicks = 60)
    public static void lowCableNextToRackGetsBox(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockPos low = h.absolutePos(new BlockPos(7, 5, 7)), up = low.above(), side = up.east();
        BlockState data = DataRegistry.CABLE.get().defaultBlockState();
        lv.setBlockAndUpdate(low, TransportRegistry.CABLES.get(TransportTier.BASIC).get().defaultBlockState());
        lv.setBlockAndUpdate(up, data);
        lv.setBlockAndUpdate(side, data);
        h.runAfterDelay(5, () -> {
            if ((hold(lv, up) >>> 6 & RAISED) == 0) fail("Kabel im Gestell liegt nicht mittig: " + hold(lv, up));
            if ((hold(lv, side) >>> 6 & RAISED) != 0) fail("Kabel neben dem Gestell springt in die Mitte: " + hold(lv, side));
            Integer shown = lv.getBlockEntity(side) instanceof ConduitBlockEntity be ? be.getModelData().get(ConduitBlockEntity.CONN) : null;
            if (shown == null || ConduitSide.of(shown, Direction.WEST) != ConduitSide.PORT) fail("Kein Klemmenkasten am Uebergang zum Gestell: " + shown);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "stacked_cable_cross", timeoutTicks = 60)
    public static void crossingCablesStayLow(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockState power = TransportRegistry.CABLES.get(TransportTier.BASIC).get().defaultBlockState();
        BlockPos c = h.absolutePos(new BlockPos(3, 5, 3)), l = h.absolutePos(new BlockPos(6, 5, 7));
        for (int d = -1; d <= 1; d++) {
            lv.setBlockAndUpdate(c.offset(0, 0, d), power);
            lv.setBlockAndUpdate(c.offset(d, 2, 0), power);
            lv.setBlockAndUpdate(l.offset(d, 0, 0), power);
            lv.setBlockAndUpdate(l.offset(d, 1, 0), DataRegistry.CABLE.get().defaultBlockState());
        }
        h.runAfterDelay(5, () -> {
            if ((hold(lv, c) >>> 6 & RAISED) != 0) fail("Unteres Kabel an der Kreuzung springt in die Mitte: " + hold(lv, c));
            if ((hold(lv, c.above(2)) >>> 6 & RAISED) != 0) fail("Oberes Kabel an der Kreuzung springt in die Mitte: " + hold(lv, c.above(2)));
            if ((hold(lv, c.above(2)) >>> 6 & RACK) != 0) fail("Oberes Kabel an der Kreuzung bekommt ein Gestell ohne Mitte: " + hold(lv, c.above(2)));
            if ((hold(lv, l.above()) >>> 6 & RAISED) == 0) fail("Kabel in einer Linie uebereinander liegt nicht mittig: " + hold(lv, l.above()));
            h.succeed();
        });
    }
}
