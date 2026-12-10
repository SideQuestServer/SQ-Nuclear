package com.sqc.nuclearsq.gametest;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.transport.ConduitBlock;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.world.level.Level;

final class PipeLink {
    private PipeLink() {}

    private static final int MAX = 120000;

    static int connect(Level level, BigMachineBlockEntity a, String portA, BigMachineBlockEntity b, String portB, TransportTier tier) {
        return lay(level, a, portA, b.portPos(b.machine().port(portB)), portB, tier);
    }

    static int join(Level level, BigMachineBlockEntity a, String portA, TransportTier tier) {
        return lay(level, a, portA, null, "Rohrnetz", tier);
    }

    private static int lay(Level level, BigMachineBlockEntity a, String portA, BlockPos to, String portB, TransportTier tier) {
        BlockPos from = a.portPos(a.machine().port(portA));
        if (from == null || to == null && !"Rohrnetz".equals(portB)) throw new GameTestAssertException("Anschluss " + portA + " oder " + portB + " noch nicht aufgebaut");
        Map<BlockPos, BlockPos> prev = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (Direction d : Direction.values()) {
            BlockPos n = from.relative(d);
            if (free(level, n) && n.getY() >= from.getY() - 1 && prev.putIfAbsent(n, n) == null) queue.add(n);
        }
        BlockPos end = null;
        while (!queue.isEmpty() && prev.size() < MAX) {
            BlockPos p = queue.poll();
            if (to != null ? p.distManhattan(to) == 1 : pipeNear(level, p)) {
                end = p;
                break;
            }
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (n.getY() < Math.min(from.getY(), to == null ? from.getY() : to.getY()) - 1 || !free(level, n) || prev.containsKey(n)) continue;
                prev.put(n, p);
                queue.add(n);
            }
        }
        if (end == null) throw new GameTestAssertException("Kein Rohrweg von " + portA + " nach " + portB);
        java.util.List<BlockPos> path = new java.util.ArrayList<>();
        for (BlockPos p = end; ; p = prev.get(p)) {
            path.add(p);
            level.setBlockAndUpdate(p, TransportRegistry.PIPES.get(tier).get().defaultBlockState());
            if (prev.get(p).equals(p)) break;
        }
        for (BlockPos p : path) if (level.getBlockState(p).getBlock() instanceof ConduitBlock c) c.refresh(level, p);
        return path.size();
    }

    private static boolean pipeNear(Level level, BlockPos p) {
        for (Direction d : Direction.values()) if (level.getBlockState(p.relative(d)).getBlock() instanceof ConduitBlock) return true;
        return false;
    }

    private static boolean free(Level level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p).isAir();
    }
}
