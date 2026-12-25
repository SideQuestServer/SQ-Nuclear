package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

public final class LegacyFoundry {
    private LegacyFoundry() {}

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    private static final int[][] CELLS = {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 1}, {0, 1, 2}, {0, 2, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 1}, {1, 1, 2}, {1, 2, 2}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 2}, {2, 2, 2}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 2, 2}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 2, 2}};

    private static MachineKits.Def old;

    public static synchronized MachineKits.Def oldDef() {
        if (old == null) {
            Map<String, String> legend = Map.of("@", "nuclearsq:foundry_controller_sqc", "R", "nuclearsq:reactor_casing_sqc",
                    "i", "nuclearsq:machine_port_item_sqc", "e", "nuclearsq:machine_port_energy_sqc", "t", "nuclearsq:machine_port_terminal_sqc");
            List<List<String>> layers = List.of(List.of("RR@RR", "RRRRR", "iReRi"), List.of("RRRRR", "RRRRR", "RRtRR"),
                    List.of("RRRRR", "RRRRR", "RRRRR"));
            MultiblockStructure.Data data = new MultiblockStructure.Data(List.of(5, 3, 3), List.of(), legend, layers);
            old = new MachineKits.Def(BigMachine.FOUNDRY.id, MultiblockStructure.fixed("foundry_legacy3", data), CELLS,
                    BigMachine.FOUNDRY.shellBlock());
        }
        return old;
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

    public static boolean convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || be.machine() != BigMachine.FOUNDRY) return false;
        MachineKits.Placement pl = KitMarks.at(level, pos);
        MachineKits.Def legacy = oldDef();
        MultiblockStructure s = legacy.structure();
        int saved = LegacyAssembler.saved(be);
        if (pl == null && saved < 0) return false;
        int rot = pl != null ? pl.rot() : saved;
        if (pl == null && s.matched(level, pos, rot) * 2 < s.size) return false;
        var kit = KitRegistry.KITS.get(BigMachine.FOUNDRY.id);
        if (kit == null) return false;
        KitRefund.dismantle(level, new MachineKits.Placement(legacy, pos, rot), new ItemStack(kit.get()), () -> {}, () -> {});
        return true;
    }
}
