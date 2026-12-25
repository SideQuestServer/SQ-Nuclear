package com.sqc.nuclearsq.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.crane.CraneRailBlock;
import com.sqc.nuclearsq.crane.CraneRegistry;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkInsert;
import com.sqc.nuclearsq.machine.big.RbmkInsertBlock;
import com.sqc.nuclearsq.machine.big.RbmkPlant;
import com.sqc.nuclearsq.machine.big.RbmkSites;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RbmkCraneListTests {
    private RbmkCraneListTests() {}

    private static final int SPAN = 24, Y = 30, CX = 12;

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m, BlockPos min, List<ChunkPos> forced) {
        BlockPos ctrl = h.absolutePos(min).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) {
            h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
            ChunkPos cp = new ChunkPos(c.pos());
            if (!forced.contains(cp) && h.getLevel().setChunkForced(cp.x, cp.z, true)) forced.add(cp);
        }
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein Controller");
        return be;
    }

    private static UUID crane(GameTestHelper h, int x0, int x1) {
        ServerLevel lv = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        BlockState rail = CraneRegistry.RAIL.get().defaultBlockState().setValue(CraneRailBlock.AXIS, Direction.Axis.X);
        for (int x = x0; x <= x1; x++) {
            lv.setBlockAndUpdate(o.offset(x, Y - 1, 0), rail);
            lv.setBlockAndUpdate(o.offset(x, Y - 1, SPAN), rail);
        }
        lv.setBlockAndUpdate(o.offset(CX, Y, 0), CraneRegistry.END.get().defaultBlockState());
        lv.setBlockAndUpdate(o.offset(CX, Y, SPAN), CraneRegistry.END.get().defaultBlockState());
        if (!(lv.getBlockEntity(o.offset(CX, Y, 0)) instanceof CraneEndBlockEntity a)) throw new GameTestAssertException("Kein Kranende");
        a.tryForm();
        CraneEndBlockEntity m = a.masterEnd();
        if (m == null || m.id() == null) throw new GameTestAssertException("Kran nicht aufgebaut: " + a.problem());
        UUID id = m.id();
        h.onEachTick(() -> {
            CraneEndBlockEntity c = CraneEndBlockEntity.find(lv, id);
            if (c != null) c.energyAccess().receiveEnergy(8000, false);
        });
        return id;
    }

    private static CraneEndBlockEntity find(GameTestHelper h, UUID id) {
        CraneEndBlockEntity c = CraneEndBlockEntity.find(h.getLevel(), id);
        if (c == null) throw new GameTestAssertException("Kran verschwunden");
        return c;
    }

    @GameTest(template = "floor", batch = "rbmk_crane_list", timeoutTicks = 3000, skyAccess = true)
    public static void craneListSwapsSpentInsertForFreshOne(GameTestHelper h) {
        List<ChunkPos> forced = new ArrayList<>();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = -2; x <= 40; x++)
            for (int z = -2; z <= SPAN + 2; z++) {
                ChunkPos cp = new ChunkPos(o.offset(x, 0, z));
                if (!forced.contains(cp) && h.getLevel().setChunkForced(cp.x, cp.z, true)) forced.add(cp);
                for (int y = 1; y <= Y + 8; y++) h.getLevel().setBlock(o.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        BigMachineBlockEntity rbmk = build(h, BigMachine.RBMK, new BlockPos(2, 1, 2), forced);
        BigMachineBlockEntity pool = build(h, BigMachine.RBMK_POOL, new BlockPos(25, 1, 2), forced);
        BigMachineBlockEntity plant = build(h, BigMachine.RBMK_ASSEMBLY_PLANT, new BlockPos(25, 1, 12), forced);
        UUID id = crane(h, 0, 38);
        int[] ch = new int[1];
        h.startSequence()
                .thenWaitUntil(() -> {
                    if (!rbmk.isFormed() || !pool.isFormed() || !plant.isFormed()) throw new GameTestAssertException("Anlagen nicht aufgebaut");
                })
                .thenExecute(() -> {
                    RbmkCore c = rbmk.rbmk();
                    ch[0] = c.index(0, 0);
                    RbmkInsert f = RbmkInsert.fresh(RbmkCore.FUEL);
                    c.put(ch[0], new RbmkInsert(f.kind(), 0, f.sort(), true, false, RbmkInsert.DECAY_TICKS));
                    rbmk.rbmkDesk().mark(c, c.L, ch[0], false);
                    BlockPos spot = RbmkPlant.spot(plant);
                    List<BlockState> col = RbmkInsertBlock.states(RbmkCore.FUEL);
                    for (int i = 0; i < col.size(); i++) h.getLevel().setBlockAndUpdate(spot.above(col.size() - 1 - i), col.get(i));
                    find(h, id).toggleList();
                    if (!find(h, id).listing()) throw new GameTestAssertException("Liste startet nicht: " + find(h, id).problem());
                })
                .thenWaitUntil(() -> {
                    RbmkCore c = rbmk.rbmk();
                    CraneEndBlockEntity k = find(h, id);
                    if (k.listing() || k.auto() != 0) throw new GameTestAssertException("Kran arbeitet noch: " + k.problem());
                    int inPool = 0;
                    for (int i = 0; i < RbmkSites.count(pool); i++) if (RbmkSites.full(h.getLevel(), pool, i)) inPool++;
                    if (inPool != 1) throw new GameTestAssertException("Ausgebrannter Einsatz nicht im Becken (" + inPool + ", " + k.problem() + ")");
                    RbmkInsert now = c.peek(ch[0]);
                    if (now == null || now.spent() || now.kind() != RbmkCore.FUEL) throw new GameTestAssertException("Frischer Einsatz nicht im Kanal: " + k.problem());
                    if (RbmkSites.full(h.getLevel(), plant, 0)) throw new GameTestAssertException("Einsatz noch an der Montage");
                })
                .thenExecute(() -> {
                    for (ChunkPos cp : forced) h.getLevel().setChunkForced(cp.x, cp.z, false);
                })
                .thenSucceed();
    }
}
