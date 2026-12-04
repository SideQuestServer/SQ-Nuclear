package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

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
            if (def == null || be.formedRot() < 0) return false;
            pl = new MachineKits.Placement(def, pos, be.formedRot());
        }
        MachineKits.dismantle(level, pl, false);
        ItemStack stack = new ItemStack(KitRegistry.KITS.get(BigMachine.MAIN_COOLANT_PUMP.id).get());
        BlockPos at = KitRefund.spot(level, pos);
        if (at != null && level.setBlock(at, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL)
                && level.getBlockEntity(at) instanceof ChestBlockEntity box) {
            box.setItem(0, stack);
            box.setChanged();
        } else {
            Block.popResource(level, pos, stack);
        }
        return true;
    }
}
