package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

public final class LegacyPump {
    private LegacyPump() {}

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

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
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || be.machine() != BigMachine.MAIN_COOLANT_PUMP) return false;
        MachineKits.Placement pl = KitMarks.at(level, pos);
        if (pl == null) {
            MachineKits.Def def = MachineKits.def(BigMachine.MAIN_COOLANT_PUMP.id);
            int saved = LegacyAssembler.saved(be);
            if (def == null || saved < 0) return false;
            pl = new MachineKits.Placement(def, pos, saved);
        }
        KitRefund.dismantle(level, pl, new ItemStack(KitRegistry.KITS.get(BigMachine.MAIN_COOLANT_PUMP.id).get()), () -> {}, () -> {});
        return true;
    }
}
