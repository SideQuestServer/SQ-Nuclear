package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.BigPortBlock;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class LegacyPorts {
    private LegacyPorts() {}

    private static final Map<BigMachine, List<String>> NEW = Map.ofEntries(
            Map.entry(BigMachine.BORIC_ACID_PLANT, List.of("boric_out")),
            Map.entry(BigMachine.UF6_CONVERTER, List.of("uf6_out")),
            Map.entry(BigMachine.ENRICHMENT_CENTRIFUGE, List.of("uf6_in")),
            Map.entry(BigMachine.ION_EXCHANGER, List.of("wastewater_in", "water_out")),
            Map.entry(BigMachine.EMERGENCY_COOLING, List.of("boric_in")),
            Map.entry(BigMachine.PRESSURIZER, List.of("boric_in")),
            Map.entry(BigMachine.DECON_DOCK, List.of("wastewater_out")),
            Map.entry(BigMachine.SPENT_FUEL_RACK, List.of("wastewater_out")),
            Map.entry(BigMachine.SPENT_FUEL_RACK_LARGE, List.of("wastewater_out")),
            Map.entry(BigMachine.STEAM_PURIFIER, List.of("wastewater_out")),
            Map.entry(BigMachine.DISTILLATION_COLUMN, List.of("gas_out")));

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    public static boolean handles(BigMachine m) {
        return NEW.containsKey(m);
    }

    public static void add(ServerLevel level, BlockPos pos) {
        JOBS.add(new Job(level, pos.immutable()));
    }

    static void tick() {
        int n = JOBS.size();
        while (n-- > 0) {
            Job j = JOBS.poll();
            if (j.level().isLoaded(j.pos())) convert(j.level(), j.pos());
        }
    }

    static void clear() {
        JOBS.clear();
    }

    public static int convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || !handles(be.machine())) return 0;
        BigMachine m = be.machine();
        MultiblockStructure s = m.structure;
        int rot = s.bestRot(level, pos);
        if (rot < 0) return 0;
        List<BlockPos> fresh = NEW.get(m).stream().map(m::port).filter(p -> p != null).map(p -> s.world(pos, rot, p.x(), p.y(), p.z())).toList();
        for (MultiblockStructure.Cell c : s.cells(pos, rot)) {
            if (!fresh.contains(c.pos()) && !c.ok(level.getBlockState(c.pos()))) return 0;
        }
        int placed = 0;
        for (MultiblockStructure.Cell c : s.cells(pos, rot)) {
            if (!fresh.contains(c.pos())) continue;
            BlockState st = level.getBlockState(c.pos());
            if (c.ok(st) || !(st.isAir() || st.is(m.shellBlock()) || st.getBlock() instanceof BigPortBlock)) continue;
            level.setBlock(c.pos(), c.block().defaultBlockState(), Block.UPDATE_ALL);
            placed++;
        }
        return placed;
    }
}
