package com.sqc.nuclearsq.machine.big;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.ConduitSide;
import com.sqc.nuclearsq.transport.FlowValveBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class PrimaryPipes {
    private PrimaryPipes() {}

    public static final int MAX_PIPES = 8192;

    public static List<BigMachineBlockEntity> drives(Level level, BigMachineBlockEntity from) {
        List<BigMachineBlockEntity> found = new ArrayList<>();
        if (level == null || !from.isFormed()) return found;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BigMachine.Port p : from.machine().ports) if (p.kind() == BigPortKind.PRIMARY) enter(level, from.portPos(p), seen, queue, false);
        while (!queue.isEmpty() && seen.size() <= MAX_PIPES) {
            BlockPos pos = queue.poll();
            if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity c)) continue;
            for (Direction d : Direction.values()) {
                if (c.side(d) == ConduitSide.NONE || c.fluidSide(d) == null) continue;
                BlockPos n = FlowValveBlockEntity.through(level, pos.relative(d), d);
                if (n == null) continue;
                BlockEntity be = level.getBlockEntity(n);
                if (be instanceof ConduitBlockEntity o) {
                    if (o.fluidSide(d.getOpposite()) != null && seen.add(n)) queue.add(n);
                    continue;
                }
                if (!(be instanceof BigPortBlockEntity pe)) continue;
                BigMachineBlockEntity m = pe.findController();
                if (m == null || !m.isFormed()) continue;
                if (m.machine() == BigMachine.CONTROL_ROD_DRIVE) {
                    if (!found.contains(m)) found.add(m);
                    continue;
                }
                for (BigMachine.Port p : passes(m, pe.portName())) enter(level, m.portPos(p), seen, queue, false);
            }
        }
        return found;
    }

    @javax.annotation.Nullable
    public static BigMachineBlockEntity ventStack(Level level, BigMachineBlockEntity from) {
        if (!from.isFormed()) return null;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BigMachine.Port p : from.machine().ports) if (p.kind() == BigPortKind.WET_STEAM && p.out()) enter(level, from.portPos(p), seen, queue, true);
        while (!queue.isEmpty() && seen.size() <= MAX_PIPES) {
            BlockPos pos = queue.poll();
            if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity c)) continue;
            for (Direction d : Direction.values()) {
                if (c.side(d) == ConduitSide.NONE || c.fluidSide(d) == null) continue;
                BlockPos n = FlowValveBlockEntity.through(level, pos.relative(d), d, true);
                if (n == null) continue;
                BlockEntity be = level.getBlockEntity(n);
                if (be instanceof ConduitBlockEntity o) {
                    if (o.fluidSide(d.getOpposite()) != null && seen.add(n)) queue.add(n);
                    continue;
                }
                if (!(be instanceof BigPortBlockEntity pe)) continue;
                BigMachineBlockEntity m = pe.findController();
                if (m == null || !m.isFormed()) continue;
                BigMachine.Port in = m.machine().port(pe.portName());
                if (in == null) continue;
                if (m.machine() == BigMachine.VENT_STACK) {
                    if (in.kind() == BigPortKind.WET_STEAM) return m;
                } else if (m.machine() == BigMachine.CONTAINMENT) {
                    BigMachine.Port out = in.name().equals("wet_steam_in") ? m.machine().port("wet_steam_out") : null;
                    if (out != null) enter(level, m.portPos(out), seen, queue, true);
                } else if (m.machine().isStorageTank()) {
                    for (BigMachine.Port p : m.machine().ports) if (p.kind().isFluid() && p.out() && p != in) enter(level, m.portPos(p), seen, queue, true);
                }
            }
        }
        return null;
    }

    private static List<BigMachine.Port> passes(BigMachineBlockEntity m, String port) {
        BigMachine mm = m.machine();
        List<BigMachine.Port> out = new ArrayList<>();
        if (mm == BigMachine.CONTAINMENT) {
            String other = port.endsWith("_in") ? port.substring(0, port.length() - 3) + "_out"
                    : port.endsWith("_out") ? port.substring(0, port.length() - 4) + "_in" : null;
            BigMachine.Port p = other == null ? null : mm.port(other);
            if (p != null && p.kind() == BigPortKind.PRIMARY) out.add(p);
            return out;
        }
        if (!(mm.isPump() || mm == BigMachine.STEAM_GENERATOR || mm == BigMachine.ION_EXCHANGER || mm.isStorageTank())) return out;
        for (BigMachine.Port p : mm.ports) if (p.kind().isFluid() && (p.kind() == BigPortKind.PRIMARY || mm.isStorageTank()) && !p.name().equals(port)) out.add(p);
        return out;
    }

    private static void enter(Level level, BlockPos port, Set<BlockPos> seen, ArrayDeque<BlockPos> queue, boolean downstream) {
        if (port == null) return;
        for (Direction d : Direction.values()) {
            BlockPos n = FlowValveBlockEntity.through(level, port.relative(d), d, downstream);
            if (n == null) continue;
            if (level.getBlockEntity(n) instanceof ConduitBlockEntity c && c.fluidSide(d.getOpposite()) != null
                    && c.side(d.getOpposite()) != ConduitSide.NONE && seen.add(n)) queue.add(n);
        }
    }
}
