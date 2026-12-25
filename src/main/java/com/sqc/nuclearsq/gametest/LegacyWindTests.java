package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.LegacyWind;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyWindTests {
    private LegacyWindTests() {}

    private static final String FLOOR = "floor";

    private static void load(ServerLevel level, BlockPos at, int r) {
        for (int cx = at.getX() - r >> 4; cx <= at.getX() + r >> 4; cx++)
            for (int cz = at.getZ() - r >> 4; cz <= at.getZ() + r >> 4; cz++) level.getChunk(cx, cz);
    }

    private static MachineKits.Placement old(ServerLevel level, BigMachine m, BlockPos at) {
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def(m.id), at, 0);
        if (!MachineKits.blocked(level, pl, null).isEmpty()) throw new GameTestAssertException(m.id + " passt nicht hin");
        MachineKits.place(level, pl);
        reload(level, pl, true);
        if (!turbine(level, pl).legacyWind()) throw new GameTestAssertException("Altes Windrad nicht erkannt");
        return pl;
    }

    private static void reload(ServerLevel level, MachineKits.Placement pl, boolean old) {
        BigMachineBlockEntity be = turbine(level, pl);
        CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        if (old) tag.remove("windGap");
        be.loadWithComponents(tag, level.registryAccess());
    }

    private static BigMachineBlockEntity turbine(ServerLevel level, MachineKits.Placement pl) {
        if (level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be) return be;
        throw new GameTestAssertException("Windrad fehlt bei " + pl.anchor());
    }

    private static void stays(ServerLevel level, MachineKits.Placement pl) {
        if (turbine(level, pl).legacyWind()) throw new GameTestAssertException("Windrad noch nicht entschieden");
        for (MultiblockStructure.Cell c : pl.cells()) {
            if (!c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException("Bauteil fehlt bei " + c.pos());
        }
    }

    private static void inChest(ServerLevel level, MachineKits.Placement pl) {
        for (BlockPos p : pl.footprint()) {
            if (!p.equals(pl.anchor()) && !level.getBlockState(p).isAir()) throw new GameTestAssertException("Rest bei " + p);
        }
        if (!(level.getBlockEntity(pl.anchor()) instanceof ChestBlockEntity chest)) throw new GameTestAssertException("Keine Kiste bei " + pl.anchor());
        if (chest.countItem(KitRegistry.KITS.get(pl.def().id()).get()) != 1) throw new GameTestAssertException("Falscher Inhalt der Kiste");
    }

    private static void clean(ServerLevel level, MachineKits.Placement... all) {
        for (MachineKits.Placement pl : all) {
            if (level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity) MachineKits.dismantle(level, pl, false);
            else {
                level.removeBlockEntity(pl.anchor());
                level.setBlockAndUpdate(pl.anchor(), Blocks.AIR.defaultBlockState());
            }
        }
    }

    @GameTest(template = FLOOR, batch = "legacy_wind", timeoutTicks = 60)
    public static void closeWindTurbinesGoToChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3000, 60, 0));
        load(level, at, 160);
        int step = BigMachine.WIND_TURBINE_SMALL.w + 3;
        for (int[] order : new int[][] {{0, 1, 2}, {2, 1, 0}, {1, 2, 0}}) {
            MachineKits.Placement[] row = new MachineKits.Placement[3];
            for (int i = 0; i < 3; i++) row[i] = old(level, BigMachine.WIND_TURBINE_SMALL, at.east(step * i));
            BlockPos stone = row[1].anchor().north();
            level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            for (int round = 0; round < 3; round++) for (int i : order) LegacyWind.convert(level, row[i].anchor());
            stays(level, row[0]);
            inChest(level, row[1]);
            stays(level, row[2]);
            if (!level.getBlockState(stone).is(Blocks.STONE)) throw new GameTestAssertException("Fremder Block ersetzt");
            reload(level, row[0], false);
            reload(level, row[2], false);
            for (int i : order) LegacyWind.convert(level, row[i].anchor());
            stays(level, row[0]);
            inChest(level, row[1]);
            stays(level, row[2]);
            level.setBlockAndUpdate(stone, Blocks.AIR.defaultBlockState());
            clean(level, row);
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "legacy_wind", timeoutTicks = 60)
    public static void largerWindTurbineStays(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4000, 60, 0));
        load(level, at, 160);
        MachineKits.Placement small = old(level, BigMachine.WIND_TURBINE_SMALL, at);
        MachineKits.Placement medium = old(level, BigMachine.WIND_TURBINE_MEDIUM, at.east(20));
        MachineKits.Placement far = old(level, BigMachine.WIND_TURBINE_SMALL, at.west(2 * BigMachine.WIND_TURBINE_SMALL.w));
        for (int round = 0; round < 2; round++) for (MachineKits.Placement pl : new MachineKits.Placement[] {small, far, medium}) LegacyWind.convert(level, pl.anchor());
        inChest(level, small);
        stays(level, medium);
        stays(level, far);
        clean(level, small, medium, far);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "legacy_wind", timeoutTicks = 60)
    public static void windTurbineWaitsForNeighbourChunks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5000, 60, 0));
        load(level, at, 16);
        MachineKits.Placement a = old(level, BigMachine.WIND_TURBINE_SMALL, at);
        int before = level.getChunkSource().getLoadedChunksCount();
        if (LegacyWind.convert(level, a.anchor()) || !turbine(level, a).legacyWind()) throw new GameTestAssertException("Ohne Nachbar-Chunks entschieden");
        if (level.getChunkSource().getLoadedChunksCount() != before) throw new GameTestAssertException("Chunks nachgeladen");
        reload(level, a, false);
        if (!turbine(level, a).legacyWind()) throw new GameTestAssertException("Offene Pruefung geht beim Speichern verloren");
        load(level, at, 160);
        if (!LegacyWind.convert(level, a.anchor())) throw new GameTestAssertException("Mit allen Chunks nicht entschieden");
        stays(level, a);
        clean(level, a);
        h.succeed();
    }
}
