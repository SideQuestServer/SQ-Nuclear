package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.transport.BigPipeBlock;
import com.sqc.nuclearsq.transport.BigPipeBlockEntity;
import com.sqc.nuclearsq.transport.CableBlock;
import com.sqc.nuclearsq.transport.ConduitBlock;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PipeHoldTests {
    private PipeHoldTests() {}

    private static final int DOWN = 1 << Direction.DOWN.ordinal();

    private static int hold(Level lv, BlockPos p) {
        return lv.getBlockEntity(p) instanceof ConduitBlockEntity be ? be.hold() : -1;
    }

    private static void fail(String msg) {
        throw new GameTestAssertException(msg);
    }

    private static boolean rack(int h) {
        return (h & DOWN) != 0 && (h >>> 6 & ConduitBlock.RACK) != 0;
    }

    @GameTest(template = "floor", batch = "pipe_hold", timeoutTicks = 60)
    public static void pipeInAirGetsPostAndStacks(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockState pipe = TransportRegistry.PIPES.get(TransportTier.BASIC).get().defaultBlockState();
        BlockState cable = TransportRegistry.CABLES.get(TransportTier.BASIC).get().defaultBlockState();
        BlockPos a = h.absolutePos(new BlockPos(2, 5, 2));
        lv.setBlockAndUpdate(a, pipe);
        BlockPos low = h.absolutePos(new BlockPos(5, 5, 5)), up = low.above();
        lv.setBlockAndUpdate(low, cable);
        lv.setBlockAndUpdate(up, pipe);
        BlockPos p = h.absolutePos(new BlockPos(8, 5, 8)), c = p.above(2);
        lv.setBlockAndUpdate(p, pipe);
        lv.setBlockAndUpdate(c, cable);
        h.runAfterDelay(5, () -> {
            int ha = hold(lv, a);
            if ((ha & DOWN) == 0 || ha >>> 6 < 1 || ha >>> 6 > CableBlock.POST_MAX) fail("Rohr in der Luft ohne Stiel zum Boden: " + ha);
            if (!rack(hold(lv, up))) fail("Rohr steht nicht im Gestell ueber dem Kabel: " + hold(lv, up));
            if (!rack(hold(lv, c))) fail("Kabel steht nicht im Gestell ueber dem Rohr: " + hold(lv, c));
            if (!rack(hold(lv, low)) || (hold(lv, low) >>> 6 & 64 + 32) != 64 + 32) fail("Unterstes Kabel ohne Gestellfuesse: " + hold(lv, low));
            if (!rack(hold(lv, p)) || (hold(lv, c) >>> 6 & ConduitBlock.RAISED) == 0) fail("Gestell unter dem Kabel ueber dem Rohr fehlt: " + hold(lv, p) + " " + hold(lv, c));
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "pipe_hold_corner", timeoutTicks = 60)
    public static void pipeCornerKeepsSpacing(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockState pipe = TransportRegistry.PIPES.get(TransportTier.BASIC).get().defaultBlockState();
        BlockPos o = h.absolutePos(new BlockPos(0, 5, 3));
        BlockPos c = o.east(Math.floorMod(-(o.getX() + 1), 4));
        lv.setBlockAndUpdate(c.south(), pipe);
        for (int x = 0; x <= 5; x++) lv.setBlockAndUpdate(c.east(x), pipe);
        h.runAfterDelay(5, () -> {
            if ((hold(lv, c) & DOWN) == 0) fail("Rohr-Ecke ohne Stuetze: " + hold(lv, c));
            if (hold(lv, c.east()) != 0) fail("Stuetze direkt neben der Ecke: " + hold(lv, c.east()));
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "pipe_hold_big", timeoutTicks = 60)
    public static void bigPipeBendsAndStands(GameTestHelper h) {
        Level lv = h.getLevel();
        BlockState big = TransportRegistry.BIG_PIPE.get().defaultBlockState();
        BlockPos base = h.absolutePos(new BlockPos(3, 5, 2));
        for (int z = 0; z < 6; z++) {
            for (int q = 0; q < 4; q++) {
                lv.setBlockAndUpdate(BigPipeBlock.cell(base.south(z), Direction.Axis.Z, q),
                        big.setValue(BigPipeBlock.AXIS, Direction.Axis.Z).setValue(BigPipeBlock.QUAD, q));
            }
        }
        BlockPos side = base.south(4).east(2);
        for (int q = 0; q < 4; q++) {
            lv.setBlockAndUpdate(BigPipeBlock.cell(side, Direction.Axis.X, q), big.setValue(BigPipeBlock.AXIS, Direction.Axis.X).setValue(BigPipeBlock.QUAD, q));
        }
        h.runAfterDelay(5, () -> {
            int lo = lv.getBlockState(base.south(4)).getValue(BigPipeBlock.BEND), hi = lv.getBlockState(base.south(5)).getValue(BigPipeBlock.BEND);
            int want = Direction.EAST.get3DDataValue() * 2 + 1;
            if (lo != want || hi != want + 1) fail("Bogen nicht erkannt: " + lo + " " + hi);
            if (lv.getBlockState(base.south(3)).getValue(BigPipeBlock.BEND) != 0) fail("Gerades Stueck als Bogen markiert");
            boolean foot = false;
            for (int z = 0; z < 4; z++) {
                BlockPos o = base.south(z);
                int post = lv.getBlockEntity(o) instanceof BigPipeBlockEntity be ? be.post() : -1;
                if ((o.getZ() & 3) == 0) foot = post >= 1;
                else if (post != 0) fail("Fuss an falscher Stelle: " + o + " " + post);
            }
            if (!foot) fail("Grossrohr ohne Fuss");
            h.succeed();
        });
    }

    private static void slice(java.util.List<BlockPos[]> out, BlockPos origin, Direction.Axis axis) {
        BlockPos[] c = new BlockPos[4];
        for (int q = 0; q < 4; q++) c[q] = BigPipeBlock.cell(origin, axis, q);
        out.add(c);
    }

    private static void riser(GameTestHelper h, boolean fromTop, boolean flowDown, int every) {
        Level lv = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(3, 5, 1));
        java.util.List<BlockPos[]> run = new java.util.ArrayList<>();
        java.util.List<Direction.Axis> axes = new java.util.ArrayList<>();
        for (int z = 0; z < 6; z++) slice(run, base.south(z), Direction.Axis.Z);
        for (int y = 2; y < 10; y++) slice(run, base.offset(0, y, 4), Direction.Axis.Y);
        for (int z = 6; z < 11; z++) slice(run, base.offset(0, 8, z), Direction.Axis.Z);
        for (int i = 0; i < run.size(); i++) axes.add(i < 6 || i >= 14 ? Direction.Axis.Z : Direction.Axis.Y);
        BlockState big = TransportRegistry.BIG_PIPE.get().defaultBlockState();
        for (int k = 0; k < run.size(); k++) {
            int i = fromTop ? run.size() - 1 - k : k;
            for (int q = 0; q < 4; q++) {
                lv.setBlockAndUpdate(run.get(i)[q], big.setValue(BigPipeBlock.AXIS, axes.get(i)).setValue(BigPipeBlock.QUAD, q));
            }
        }
        BlockPos[] in = run.get(flowDown ? run.size() - 1 : 0), end = run.get(flowDown ? 0 : run.size() - 1);
        int[] sum = new int[2];
        for (int t = 5; t <= 205; t++) {
            int now = t;
            h.runAfterDelay(t, () -> {
                for (int q = 0; q < 4; q++) {
                    var src = ((BigPipeBlockEntity) lv.getBlockEntity(in[q])).tank();
                    var dst = ((BigPipeBlockEntity) lv.getBlockEntity(end[q])).tank();
                    int f = src.fill(new FluidStack(Fluids.WATER, BigPipeBlockEntity.RATE), IFluidHandler.FluidAction.EXECUTE);
                    int d = now % every == 0 ? dst.drain(BigPipeBlockEntity.RATE, IFluidHandler.FluidAction.EXECUTE).getAmount() : 0;
                    if (now > 105) {
                        sum[0] += f;
                        sum[1] += d;
                    }
                }
            });
        }
        h.runAfterDelay(206, () -> {
            int want = 100 / every * 4 * BigPipeBlockEntity.RATE * 7 / 10;
            if (sum[0] < want || sum[1] < want) fail("Steigrohr: rein " + sum[0] + ", raus " + sum[1] + ", erwartet " + want);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "big_riser_1", timeoutTicks = 260)
    public static void bigPipeRiserBottomToTop(GameTestHelper h) {
        riser(h, false, false, 1);
    }

    @GameTest(template = "floor", batch = "big_riser_2", timeoutTicks = 260)
    public static void bigPipeRiserTopToBottom(GameTestHelper h) {
        riser(h, true, false, 1);
    }

    @GameTest(template = "floor", batch = "big_riser_3", timeoutTicks = 260)
    public static void bigPipeRiserFlowsDown(GameTestHelper h) {
        riser(h, false, true, 1);
    }

    @GameTest(template = "floor", batch = "big_riser_4", timeoutTicks = 260)
    public static void bigPipeRiserFlowsDownTopPlaced(GameTestHelper h) {
        riser(h, true, true, 1);
    }

    @GameTest(template = "floor", batch = "big_riser_5", timeoutTicks = 260)
    public static void bigPipeRiserSlowConsumer(GameTestHelper h) {
        riser(h, false, false, 5);
    }
}
