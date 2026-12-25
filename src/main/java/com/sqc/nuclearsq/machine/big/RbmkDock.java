package com.sqc.nuclearsq.machine.big;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkDock {
    private RbmkDock() {}

    @Nullable
    public static String take(Level level, BlockPos cell, List<BlockState> load, List<CompoundTag> tags) {
        RbmkShell.Hit hit = RbmkShell.find(level, cell);
        if (hit != null) {
            RbmkCore core = hit.hull().rbmk();
            if (core.started()) return "rbmk_running";
            if (core.sinking(hit.index(), level.getGameTime())) return "no_load";
            RbmkInsert ins = core.peek(hit.index());
            if (ins == null) return "no_load";
            core.clear(hit.index());
            hit.hull().setChanged();
            fill(ins, load, tags);
            return "";
        }
        RbmkPlant.PoolHit p = RbmkPlant.findPool(level, cell);
        if (p != null) {
            RbmkInsert ins = p.be().rbmkPlant().takeSlot(p.index());
            if (ins == null) return "no_load";
            sync(level, p.be());
            fill(ins, load, tags);
            return "";
        }
        return null;
    }

    @Nullable
    public static String give(Level level, BlockPos cell, List<BlockState> load, List<CompoundTag> tags) {
        RbmkShell.Hit hit = RbmkShell.find(level, cell);
        RbmkPlant.PoolHit p = hit == null ? RbmkPlant.findPool(level, cell) : null;
        if (hit == null && p == null) return null;
        if (!RbmkInsertBlock.column(load)) return "not_insert";
        RbmkInsert ins = tags.isEmpty() || !tags.get(0).contains("insert") ? RbmkInsert.fresh(load.get(0).getValue(RbmkInsertBlock.KIND))
                : RbmkInsert.load(tags.get(0).getCompound("insert"));
        if (hit != null) {
            RbmkCore core = hit.hull().rbmk();
            if (core.started()) return "rbmk_running";
            if (core.type(hit.index()) != RbmkCore.EMPTY) return "slot_full";
            return null;
        } else if (!p.be().rbmkPlant().giveSlot(p.index(), ins)) {
            return "slot_full";
        } else {
            sync(level, p.be());
        }
        load.clear();
        tags.clear();
        return "";
    }

    private static void fill(RbmkInsert ins, List<BlockState> load, List<CompoundTag> tags) {
        load.addAll(RbmkInsertBlock.states(ins.kind()));
        tags.add(RbmkInsertBlock.headTag(ins));
        for (int i = 1; i < RbmkInsert.CELLS; i++) tags.add(new CompoundTag());
    }

    public static boolean lower(Level level, BlockPos head) {
        if (!RbmkInsertBlock.column(level, head)) return false;
        RbmkShell.Hit hit = RbmkShell.find(level, head.below(RbmkInsert.CELLS));
        if (hit == null) return false;
        RbmkCore core = hit.hull().rbmk();
        if (core.started() || core.type(hit.index()) != RbmkCore.EMPTY) return false;
        RbmkInsert ins = RbmkInsertBlock.read(level, head);
        if (ins == null) ins = RbmkInsert.fresh(level.getBlockState(head).getValue(RbmkInsertBlock.KIND));
        RbmkInsertBlock.remove(level, head);
        core.sink(hit.index(), ins, level.getGameTime());
        sync(level, hit.hull());
        return true;
    }

    private static void sync(Level level, BigMachineBlockEntity be) {
        be.setChanged();
        level.sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 3);
    }
}
