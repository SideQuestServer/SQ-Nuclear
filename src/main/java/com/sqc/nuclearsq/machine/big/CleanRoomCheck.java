package com.sqc.nuclearsq.machine.big;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.sqc.nuclearsq.door.AirlockBlockEntity;
import com.sqc.nuclearsq.door.DoorBlockEntity;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class CleanRoomCheck {
    private CleanRoomCheck() {}

    public static final int MAX_AIR = 4096;

    public static int state(Level level, BlockPos ctrl, MultiblockStructure s, int rot) {
        return state(level, ctrl, s, rot, MAX_AIR);
    }

    public static int state(Level level, BlockPos ctrl, MultiblockStructure s, int rot, int maxAir) {
        if (level == null || rot < 0) return BigCrafter.INCOMPLETE;
        Set<BlockPos> seen = new HashSet<>();
        for (MultiblockStructure.Cell c : s.cells(ctrl, rot)) seen.add(c.pos());
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        for (BlockPos p : new java.util.ArrayList<>(seen)) next(p, seen, todo);
        int air = 0;
        boolean lock = false;
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            if (!level.isLoaded(p)) return BigCrafter.NOT_SEALED;
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof DoorPanelBlock) {
                lock |= airlock(level, p);
                continue;
            }
            if (st.isCollisionShapeFullBlock(level, p)) continue;
            if (++air > maxAir) return BigCrafter.NOT_SEALED;
            next(p, seen, todo);
        }
        return lock ? BigCrafter.OK : BigCrafter.NO_AIRLOCK;
    }

    private static void next(BlockPos p, Set<BlockPos> seen, ArrayDeque<BlockPos> todo) {
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (seen.add(n)) todo.add(n);
        }
    }

    private static boolean airlock(Level level, BlockPos panel) {
        DoorBlockEntity d = DoorBlockEntity.controllerOf(level, panel);
        return d != null && d.airlock() != null && level.getBlockEntity(d.airlock()) instanceof AirlockBlockEntity a
                && a.door(0) != null && a.door(1) != null;
    }
}
