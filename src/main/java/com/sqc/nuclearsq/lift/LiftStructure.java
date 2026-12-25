package com.sqc.nuclearsq.lift;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public record LiftStructure(List<BlockPos> parts, Set<BlockPos> own, @Nullable Component error) {
    public static final int MAX_SIZE = 9, MAX_HEIGHT = 16, MAX_BLOCKS = 512;

    static LiftStructure error(Component c) {
        return new LiftStructure(List.of(), Set.of(), c);
    }

    public boolean noFloor() {
        return parts.isEmpty() && error != null && error.getContents() instanceof TranslatableContents t && t.getKey().equals("message.nuclearsq.lift.no_floor");
    }

    public static LiftStructure collect(Level level, BlockPos anchor) {
        Set<BlockPos> floor = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos top = anchor.above();
        if (level.getBlockState(top).is(LiftRegistry.FLOOR.get()) && floor.add(top)) queue.add(top);
        if (floor.isEmpty()) return error(Component.translatable("message.nuclearsq.lift.no_floor"));
        BlockPos first = queue.peek();
        int minX = first.getX(), maxX = minX, minZ = first.getZ(), maxZ = minZ;
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            minX = Math.min(minX, p.getX());
            maxX = Math.max(maxX, p.getX());
            minZ = Math.min(minZ, p.getZ());
            maxZ = Math.max(maxZ, p.getZ());
            if (maxX - minX >= MAX_SIZE || maxZ - minZ >= MAX_SIZE) return error(Component.translatable("message.nuclearsq.lift.too_big", MAX_SIZE, MAX_SIZE));
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (floor.contains(q)) continue;
                BlockState s = level.getBlockState(q);
                if (!s.is(LiftRegistry.FLOOR.get())) continue;
                floor.add(q);
                queue.add(q);
            }
        }
        Set<Long> columns = new HashSet<>();
        for (BlockPos f : floor) columns.add(BlockPos.asLong(f.getX(), 0, f.getZ()));
        Set<BlockPos> own = new HashSet<>(floor);
        List<BlockPos> parts = new ArrayList<>(floor);
        for (BlockPos f : floor) queue.add(f);
        int y0 = anchor.getY() + 1;
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (q.getY() <= y0 || q.getY() > y0 + MAX_HEIGHT || own.contains(q)) continue;
                BlockState s = level.getBlockState(q);
                if (s.isAir() || s.getBlock() instanceof LiftStopBlock || s.getBlock() instanceof LiftDriveBlock) continue;
                if (!columns.contains(BlockPos.asLong(q.getX(), 0, q.getZ()))) {
                    if (!(level.getBlockEntity(q) == null || level.getBlockEntity(q) instanceof Container) || s.getDestroySpeed(level, q) < 0 || s.getBlock() instanceof LiquidBlock) continue;
                    if (!own.contains(q.below()) && !free(level.getBlockState(q.below()))) continue;
                    minX = Math.min(minX, q.getX());
                    maxX = Math.max(maxX, q.getX());
                    minZ = Math.min(minZ, q.getZ());
                    maxZ = Math.max(maxZ, q.getZ());
                    if (maxX - minX >= MAX_SIZE || maxZ - minZ >= MAX_SIZE) return error(Component.translatable("message.nuclearsq.lift.too_big", MAX_SIZE, MAX_SIZE));
                }
                if (!movable(level, q, s)) return error(Component.translatable("message.nuclearsq.lift.immovable", s.getBlock().getName(), q.getX(), q.getY(), q.getZ()));
                own.add(q);
                parts.add(q);
                queue.add(q);
                if (parts.size() > MAX_BLOCKS) return error(Component.translatable("message.nuclearsq.lift.too_many", MAX_BLOCKS));
            }
        }
        return new LiftStructure(parts, own, null);
    }

    static boolean movable(Level level, BlockPos pos, BlockState s) {
        if (s.getDestroySpeed(level, pos) < 0 || s.getBlock() instanceof LiquidBlock || s.getBlock() instanceof LiftStopBlock || s.getBlock() instanceof LiftDriveBlock)
            return false;
        if (level instanceof net.minecraft.server.level.ServerLevel sl && com.sqc.nuclearsq.kit.MachineKits.isPart(s) && com.sqc.nuclearsq.kit.MachineKits.owner(sl, pos) != null) return false;
        BlockEntity be = level.getBlockEntity(pos);
        return be == null || be instanceof Container;
    }

    static boolean free(BlockState s) {
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    @Nullable
    public BlockPos blocker(Level level, List<BlockPos> path, Set<BlockPos> rail) {
        LongOpenHashSet cells = new LongOpenHashSet();
        double e = 1.0e-3;
        for (int leg = 1; leg < path.size(); leg++) {
            BlockPos from = path.get(leg - 1), to = path.get(leg);
            double len = Math.sqrt(to.distSqr(from));
            int steps = Math.max(1, (int) Math.ceil(len / 0.25));
            for (int i = 1; i <= steps; i++) {
                double t = Math.min(1.0, i * 0.25 / Math.max(len, 1.0e-6));
                double ox = from.getX() + (to.getX() - from.getX()) * t, oy = from.getY() + (to.getY() - from.getY()) * t, oz = from.getZ() + (to.getZ() - from.getZ()) * t;
                for (BlockPos p : parts) {
                    int x0 = (int) Math.floor(p.getX() + ox + e), x1 = (int) Math.floor(p.getX() + ox + 1 - e);
                    int y0 = (int) Math.floor(p.getY() + oy + e), y1 = (int) Math.floor(p.getY() + oy + 1 - e);
                    int z0 = (int) Math.floor(p.getZ() + oz + e), z1 = (int) Math.floor(p.getZ() + oz + 1 - e);
                    for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) cells.add(BlockPos.asLong(x, y, z));
                }
            }
        }
        BlockPos end = path.get(path.size() - 1);
        for (BlockPos p : parts) if (rail.contains(p.offset(end))) return p.offset(end);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (long c : cells) {
            m.set(c);
            if (own.contains(m) || rail.contains(m)) continue;
            if (!level.isInWorldBounds(m) || !level.isLoaded(m) || !free(level.getBlockState(m))) return m.immutable();
        }
        return null;
    }

    @Nullable
    public static LiftDriveBlockEntity driveFor(Level level, BlockPos from) {
        LiftDriveBlockEntity best = null;
        double bd = (double) (MAX_SIZE + MAX_HEIGHT) * (MAX_SIZE + MAX_HEIGHT);
        for (LiftDriveBlockEntity be : List.copyOf(LiftDriveBlockEntity.LOADED.values())) {
            if (be.getLevel() != level || be.isRemoved()) continue;
            BlockPos at = be.locate();
            if (at == null) continue;
            double d = at.distSqr(from);
            if (d > bd) continue;
            if (collect(level, at).own().contains(from)) {
                bd = d;
                best = be;
            }
        }
        return best;
    }

    @Nullable
    public static LiftDriveBlockEntity nearest(Level level, BlockPos from, double range) {
        LiftDriveBlockEntity best = null;
        double bd = range * range;
        for (LiftDriveBlockEntity be : List.copyOf(LiftDriveBlockEntity.LOADED.values())) {
            if (be.getLevel() != level || be.isRemoved()) continue;
            for (BlockPos n : be.chain()) {
                double d = n.distSqr(from);
                if (d <= bd) {
                    bd = d;
                    best = be;
                }
            }
        }
        return best;
    }
}
