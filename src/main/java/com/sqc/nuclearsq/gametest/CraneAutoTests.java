package com.sqc.nuclearsq.gametest;

import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.crane.CraneRailBlock;
import com.sqc.nuclearsq.crane.CraneRegistry;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reactor.FuelRodBlock;
import com.sqc.nuclearsq.reactor.FuelRodBlockEntity;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;
import com.sqc.nuclearsq.reactor.ReactorProps;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class CraneAutoTests {
    private CraneAutoTests() {}

    private static final int SPAN = 14, LIFT = 6;

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m, BlockPos min, int water) {
        BlockPos ctrl = h.absolutePos(min).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein Controller");
        BlockPos top = h.absolutePos(min.above(m.structure.height()));
        for (int x = 0; x < m.structure.width(); x++)
            for (int z = 0; z < m.structure.depth(); z++)
                for (int y = 0; y < water; y++) h.getLevel().setBlock(top.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
        return be;
    }

    private static void placeRod(GameTestHelper h, BlockPos head, boolean wet) {
        ServerLevel lv = h.getLevel();
        for (int i = 1; i <= FuelRodHeadBlock.ROD_BLOCKS; i++) {
            lv.setBlockAndUpdate(head.below(i), ReactorRegistry.FUEL_ROD_BLOCK.get().defaultBlockState()
                    .setValue(ReactorProps.ROD_FORMED, true).setValue(com.sqc.nuclearsq.multiblock.Waterlog.WATERLOGGED, wet));
            if (lv.getBlockEntity(head.below(i)) instanceof FuelRodBlockEntity f) f.setRemaining(0);
        }
        lv.setBlockAndUpdate(head, ReactorRegistry.FUEL_ROD_HEAD.get().defaultBlockState()
                .setValue(ReactorProps.ROD_FORMED, true).setValue(com.sqc.nuclearsq.multiblock.Waterlog.WATERLOGGED, wet));
    }

    private static UUID crane(GameTestHelper h, int x, int y, int z0) {
        ServerLevel lv = h.getLevel();
        BlockState rail = CraneRegistry.RAIL.get().defaultBlockState().setValue(CraneRailBlock.AXIS, Direction.Axis.X);
        for (int i = -2; i <= 2; i++) {
            lv.setBlockAndUpdate(new BlockPos(x + i, y - 1, z0), rail);
            lv.setBlockAndUpdate(new BlockPos(x + i, y - 1, z0 + SPAN), rail);
        }
        lv.setBlockAndUpdate(new BlockPos(x, y, z0), CraneRegistry.END.get().defaultBlockState());
        lv.setBlockAndUpdate(new BlockPos(x, y, z0 + SPAN), CraneRegistry.END.get().defaultBlockState());
        if (!(lv.getBlockEntity(new BlockPos(x, y, z0)) instanceof CraneEndBlockEntity a)) throw new GameTestAssertException("Kein Kranende");
        a.tryForm();
        CraneEndBlockEntity m = a.masterEnd();
        if (m == null || m.id() == null || !m.getBlockPos().equals(new BlockPos(x, y, z0))) throw new GameTestAssertException("Kran nicht aufgebaut: " + a.problem());
        UUID id = m.id();
        h.onEachTick(() -> {
            CraneEndBlockEntity c = CraneEndBlockEntity.find(lv, id);
            if (c != null) c.energyAccess().receiveEnergy(4000, false);
        });
        return id;
    }

    private static CraneEndBlockEntity find(GameTestHelper h, UUID id) {
        CraneEndBlockEntity c = CraneEndBlockEntity.find(h.getLevel(), id);
        if (c == null) throw new GameTestAssertException("Kran verschwunden");
        return c;
    }

    private static void parked(GameTestHelper h, UUID id, int t) {
        CraneEndBlockEntity c = find(h, id);
        if (c.trolley() != t || c.velAxis() >= 0 || c.motionValue(CraneEndBlockEntity.TROLLEY) != t) throw new GameTestAssertException("Katze noch unterwegs");
    }

    private static void seated(GameTestHelper h, BlockPos head) {
        ServerLevel lv = h.getLevel();
        if (!(lv.getBlockState(head).getBlock() instanceof FuelRodHeadBlock)) throw new GameTestAssertException("Kein Stabkopf bei " + head.toShortString());
        for (int i = 1; i <= FuelRodHeadBlock.ROD_BLOCKS; i++)
            if (!(lv.getBlockState(head.below(i)).getBlock() instanceof FuelRodBlock)) throw new GameTestAssertException("Stab unvollstaendig");
        if (lv.getBlockState(head.above()).getBlock() instanceof FuelRodBlock) throw new GameTestAssertException("Stab zu tief");
    }

    private static int[] pair(BigMachineBlockEntity be) {
        for (int i = 0; i < be.shafts().length; i++)
            for (int j = be.shafts().length - 1; j > i; j--) {
                BlockPos a = be.rodBase(be.shafts()[i]), b = be.rodBase(be.shafts()[j]);
                if (a.getX() == b.getX() && a.getZ() != b.getZ()) return new int[] {i, j};
            }
        throw new GameTestAssertException("Keine zwei Schaechte in einer Reihe");
    }

    private static void rackSwap(GameTestHelper h, BigMachine m) {
        BigMachineBlockEntity be = build(h, m, new BlockPos(2, 1, 2), 5);
        int[] p = pair(be);
        int from = p[0], to = p[1];
        BlockPos a = be.rodBase(be.shafts()[from]), b = be.rodBase(be.shafts()[to]);
        int seat = be.inletY() + FuelRodHeadBlock.ROD_BLOCKS;
        placeRod(h, a.above(seat), true);
        int z0 = h.absolutePos(BlockPos.ZERO).getZ();
        UUID id = crane(h, a.getX(), a.getY() + seat + LIFT, z0);
        int ta = a.getZ() - z0, tb = b.getZ() - z0;
        h.startSequence()
                .thenWaitUntil(() -> {
                    if (be.shafts()[from].headY() != seat || !be.rackInPlace(from)) throw new GameTestAssertException("Stab im Gestell nicht eingefahren");
                })
                .thenExecute(() -> {
                    be.setRackReleased(from, true);
                    find(h, id).setTarget(CraneEndBlockEntity.TROLLEY, ta);
                })
                .thenWaitUntil(() -> {
                    parked(h, id, ta);
                    if (be.shafts()[from].locked() || h.getLevel().getBlockState(a.above(seat)).getValue(ReactorProps.DRIVEN)) throw new GameTestAssertException("Stab noch geklemmt");
                })
                .thenExecute(() -> grabAuto(h, id, CraneEndBlockEntity.AUTO_GRAB))
                .thenWaitUntil(() -> idle(h, id, true))
                .thenExecute(() -> {
                    if (!h.getLevel().getBlockState(a.above(seat)).isAir() && !h.getLevel().getBlockState(a.above(seat)).is(Blocks.WATER))
                        throw new GameTestAssertException("Stab nicht aus dem Schacht geholt");
                    find(h, id).setTarget(CraneEndBlockEntity.TROLLEY, tb);
                })
                .thenWaitUntil(() -> parked(h, id, tb))
                .thenExecute(() -> grabAuto(h, id, CraneEndBlockEntity.AUTO_DROP))
                .thenWaitUntil(() -> idle(h, id, false))
                .thenWaitUntil(() -> {
                    seated(h, b.above(seat));
                    if (be.shafts()[to].headY() != seat) throw new GameTestAssertException("Ziel erkennt Stab nicht: " + be.shafts()[to].headY());
                    if (!be.rackInPlace(to)) throw new GameTestAssertException("Stab im Ziel nicht eingefahren");
                    if (be.shafts()[from].headY() >= 0) throw new GameTestAssertException("Alter Schacht noch belegt");
                })
                .thenSucceed();
    }

    private static void grabAuto(GameTestHelper h, UUID id, int want) {
        CraneEndBlockEntity c = find(h, id);
        c.command(CraneEndBlockEntity.GRAB, 1);
        if (c.auto() != want) throw new GameTestAssertException("Automatik startet nicht (" + c.auto() + ", " + c.problem() + ")");
        int t = c.trolley();
        c.setTarget(CraneEndBlockEntity.TROLLEY, t + 1);
        c.command(CraneEndBlockEntity.HOOK, -1);
        if (c.trolley() != t || c.auto() != want) throw new GameTestAssertException("Bedienung waehrend der Automatik nicht gesperrt");
    }

    private static void idle(GameTestHelper h, UUID id, boolean holding) {
        CraneEndBlockEntity c = find(h, id);
        if (c.auto() != 0 || c.depth() != 0 || c.motionValue(CraneEndBlockEntity.HOOK) != 0) throw new GameTestAssertException("Haken noch unterwegs");
        if (c.holding() != holding) throw new GameTestAssertException((holding ? "Nichts gegriffen: " : "Nicht abgesetzt: ") + c.problem());
        if (!c.problem().isEmpty()) throw new GameTestAssertException("Problem " + c.problem());
    }

    @GameTest(template = "floor", batch = "crane_auto", timeoutTicks = 1600, skyAccess = true)
    public static void autoGrabAndSeatInSmallRack(GameTestHelper h) {
        rackSwap(h, BigMachine.SPENT_FUEL_RACK);
    }

    @GameTest(template = "floor", batch = "crane_auto", timeoutTicks = 1600, skyAccess = true)
    public static void autoGrabAndSeatInLargeRack(GameTestHelper h) {
        rackSwap(h, BigMachine.SPENT_FUEL_RACK_LARGE);
    }

    @GameTest(template = "floor", batch = "crane_auto", timeoutTicks = 1600, skyAccess = true)
    public static void autoSeatInDrive(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.CONTROL_ROD_DRIVE, new BlockPos(2, 4, 2), 0);
        int shaft = 4;
        BlockPos b = be.rodBase(be.shafts()[shaft]);
        int seat = be.inletY() + FuelRodHeadBlock.ROD_BLOCKS;
        int z0 = h.absolutePos(BlockPos.ZERO).getZ();
        BlockPos pickup = new BlockPos(b.getX(), b.getY() + seat, z0 + 11);
        for (int y = h.absolutePos(BlockPos.ZERO).getY() + 1; y < pickup.getY() - FuelRodHeadBlock.ROD_BLOCKS; y++)
            h.getLevel().setBlockAndUpdate(new BlockPos(pickup.getX(), y, pickup.getZ()), Blocks.STONE.defaultBlockState());
        placeRod(h, pickup, false);
        UUID id = crane(h, b.getX(), b.getY() + seat + LIFT + 2, z0);
        int ta = pickup.getZ() - z0, tb = b.getZ() - z0;
        h.startSequence()
                .thenWaitUntil(() -> {
                    if (!be.isFormed()) throw new GameTestAssertException("Antrieb nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
                })
                .thenExecute(() -> find(h, id).setTarget(CraneEndBlockEntity.TROLLEY, ta))
                .thenWaitUntil(() -> parked(h, id, ta))
                .thenExecute(() -> grabAuto(h, id, CraneEndBlockEntity.AUTO_GRAB))
                .thenWaitUntil(() -> idle(h, id, true))
                .thenExecute(() -> find(h, id).setTarget(CraneEndBlockEntity.TROLLEY, tb))
                .thenWaitUntil(() -> parked(h, id, tb))
                .thenExecute(() -> grabAuto(h, id, CraneEndBlockEntity.AUTO_DROP))
                .thenWaitUntil(() -> idle(h, id, false))
                .thenWaitUntil(() -> {
                    seated(h, b.above(seat));
                    if (be.shafts()[shaft].headY() != seat) throw new GameTestAssertException("Antrieb erkennt Stab nicht: " + be.shafts()[shaft].headY());
                })
                .thenSucceed();
    }
}
