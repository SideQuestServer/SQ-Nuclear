package com.sqc.nuclearsq.machine.big;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GreenhouseJoin {
    private GreenhouseJoin() {}

    public static final int MAX = 5;

    private static final Map<BigMachine, boolean[]> WALL = new ConcurrentHashMap<>();

    private static boolean[] wall(BigMachine m) {
        return WALL.computeIfAbsent(m, k -> {
            boolean[] ok = new boolean[Math.max(1, k.boxes.length)];
            boolean[] bad = new boolean[ok.length];
            for (int[] c : k.cells) {
                if (c[3] < 0 || c[3] >= ok.length) continue;
                boolean side = (c[0] == 0 || c[0] == k.w - 1) && c[2] > 0 && c[2] < k.d - 1 && c[1] >= 1;
                if (side) ok[c[3]] = true;
                else bad[c[3]] = true;
            }
            for (int i = 0; i < ok.length; i++) ok[i] &= !bad[i];
            return ok;
        });
    }

    private static BlockPos dir(BigMachine m, int rot, int x, int z) {
        return m.structure.world(BlockPos.ZERO, rot, x, 0, z).subtract(m.structure.world(BlockPos.ZERO, rot, 0, 0, 0));
    }

    private static boolean wallAt(BlockGetter level, BlockPos p, BigMachine m, int rot) {
        BlockState st = level.getBlockState(p);
        if (!(st.getBlock() instanceof BigShellBlock sb) || sb.machine() != m || st.getValue(BigShellBlock.ROT) != rot) return false;
        int idx = sb.shapeIndex(st);
        boolean[] w = wall(m);
        return idx >= 0 && idx < w.length && w[idx];
    }

    public static boolean open(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BigShellBlock sb) || !sb.machine().isGreenhouse()) return false;
        BigMachine m = sb.machine();
        int rot = state.getValue(BigShellBlock.ROT);
        if (!wallAt(level, pos, m, rot)) return false;
        BlockPos x = dir(m, rot, 1, 0);
        boolean east = wallAt(level, pos.offset(x), m, rot), west = wallAt(level, pos.subtract(x), m, rot);
        if (east == west) return false;
        BlockPos step = new BlockPos(x.getX() * m.w, 0, x.getZ() * m.w);
        int count = east ? 1 : 0;
        BlockPos p = pos;
        for (int k = 0; k < 20; k++) {
            p = p.subtract(step);
            if (!wallAt(level, p, m, rot)) break;
            count++;
        }
        return count % MAX != 0;
    }

    public static boolean openSide(BlockGetter level, BigMachineBlockEntity be, boolean east) {
        BigMachine m = be.machine();
        if (level == null || !m.isGreenhouse() || !be.isFormed()) return false;
        BlockPos p = m.structure.world(be.getBlockPos(), be.formedRot(), east ? m.w - 1 : 0, 1, 1);
        return open(level, p, level.getBlockState(p));
    }
}
