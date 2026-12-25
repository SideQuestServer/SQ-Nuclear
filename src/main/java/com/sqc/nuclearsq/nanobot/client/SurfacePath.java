package com.sqc.nuclearsq.nanobot.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class SurfacePath {
    record Node(BlockPos cell, Direction n) {}

    record Point(Surface f, Vec3 at, int node) {}

    private static final class Step {
        final Node node;
        @Nullable Step from;
        double cost;
        boolean done;

        Step(Node node) {
            this.node = node;
        }
    }

    private record Open(Step step, double cost, double rank) {}

    private static final byte FREE = 0, LOW = 1, BLOCKED = 2;
    private static final int REACH = 60, MAX_STEPS = 4000;

    final BlockPos goal;
    final boolean reached;
    final List<Node> nodes = new ArrayList<>();
    final List<Point> points = new ArrayList<>();
    final double[] rest;

    private SurfacePath(Grid grid, BlockPos goal, boolean reached, List<Node> way, Vec3 shift, double lift, double half) {
        this.goal = goal;
        this.reached = reached;
        for (int i = 0; i < way.size(); i++) {
            nodes.add(way.get(i));
            int far = i;
            while (far + 1 < way.size() && far - i < 24 && grid.straight(way.get(i), way.get(far + 1))) far++;
            if (far > i + 1) i = far - 1;
        }
        for (int i = 0; i < nodes.size(); i++) {
            Node a = nodes.get(i);
            Surface f = Surface.of(a.n);
            double top = grid.top(a);
            Vec3 at = onPlane(Vec3.atCenterOf(a.cell).add(shift), a.n, top + lift);
            if (i > 0 || nodes.size() == 1) points.add(new Point(f, f.toLocal(at), i));
            if (i + 1 == nodes.size()) break;
            Node b = nodes.get(i + 1);
            double next = grid.top(b);
            if (a.n == b.n) {
                if (Math.abs(next - top) > 0.01) {
                    Vec3 mid = at.add(Vec3.atLowerCornerOf(b.cell.subtract(a.cell)).scale(0.5));
                    points.add(new Point(f, f.toLocal(onPlane(mid, a.n, top + lift)), i));
                    points.add(new Point(f, f.toLocal(onPlane(mid, a.n, next + lift)), i + 1));
                }
            } else {
                double gap = a.cell.equals(b.cell) ? half : 0;
                points.add(new Point(f, f.toLocal(onPlane(at, b.n, next + gap)), i));
                Surface g = Surface.of(b.n);
                points.add(new Point(g, g.toLocal(onPlane(onPlane(at, a.n, top + gap), b.n, next + lift)), i + 1));
            }
        }
        rest = new double[points.size()];
        for (int i = points.size() - 2; i >= 0; i--) {
            Point a = points.get(i), b = points.get(i + 1);
            rest[i] = rest[i + 1] + (a.f == b.f ? a.at.distanceTo(b.at) : 0);
        }
    }

    private static Vec3 onPlane(Vec3 p, Direction n, double height) {
        Vec3 v = Vec3.atLowerCornerOf(n.getNormal());
        return p.add(v.scale(height - p.dot(v)));
    }

    static boolean holds(Level level, Node n) {
        Grid g = new Grid(level);
        return g.kind(n.cell) != BLOCKED && g.holds(n.cell, n.n);
    }

    @Nullable
    static Node nearest(Level level, Vec3 at, double max, @Nullable Vec3 toward) {
        Grid g = new Grid(level);
        BlockPos base = BlockPos.containing(at);
        Node best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos c : BlockPos.betweenClosed(base.offset(-1, -1, -1), base.offset(1, 1, 1))) {
            if (g.kind(c) == BLOCKED) continue;
            for (Direction n : Direction.values()) {
                if (!g.holds(c, n)) continue;
                Vec3 p = Vec3.atCenterOf(c).relative(n, -0.4);
                double d = p.distanceTo(at);
                if (d > max) continue;
                if (toward != null) d += p.distanceTo(toward) * 0.5;
                if (d < bestD) {
                    bestD = d;
                    best = new Node(c.immutable(), n);
                }
            }
        }
        return best;
    }

    static double top(Level level, Node n) {
        return new Grid(level).top(n);
    }

    @Nullable
    static BlockPos floorBelow(Level level, Vec3 at) {
        Grid g = new Grid(level);
        BlockPos.MutableBlockPos m = BlockPos.containing(at).mutable();
        for (int k = 0; k < 3 && g.kind(m) == BLOCKED; k++) m.move(Direction.UP);
        for (int k = 0; k < 32 && g.kind(m) != BLOCKED; k++, m.move(Direction.DOWN)) {
            if (g.holds(m, Direction.UP)) return m.immutable();
        }
        return null;
    }

    @Nullable
    static SurfacePath find(Level level, Node start, BlockPos goal, boolean block, Vec3 shift, double lift, double half) {
        Grid g = new Grid(level);
        Int2ObjectOpenHashMap<Step> seen = new Int2ObjectOpenHashMap<>();
        PriorityQueue<Open> open = new PriorityQueue<>(java.util.Comparator.comparingDouble(Open::rank));
        Step first = new Step(start), best = first;
        seen.put(key(start, start), first);
        open.add(new Open(first, 0, 0));
        double bestD = Double.MAX_VALUE;
        boolean reached = false;
        for (int n = 0; n < MAX_STEPS && !open.isEmpty();) {
            Open o = open.poll();
            Step s = o.step;
            if (s.done || o.cost > s.cost) continue;
            s.done = true;
            n++;
            Node a = s.node;
            double d = Math.sqrt(a.cell.distSqr(goal));
            if (d < bestD - 0.01) {
                bestD = d;
                best = s;
            }
            if (block ? a.cell.relative(a.n.getOpposite()).equals(goal) : a.n == Direction.UP && a.cell.equals(goal)) {
                best = s;
                reached = true;
                break;
            }
            for (Direction dir : Direction.values()) {
                if (dir.getAxis() == a.n.getAxis()) continue;
                Node b = g.next(a, dir);
                if (b == null) continue;
                BlockPos r = b.cell.subtract(start.cell);
                if (Math.abs(r.getX()) > REACH || Math.abs(r.getY()) > REACH || Math.abs(r.getZ()) > REACH) continue;
                Step t = seen.computeIfAbsent(key(start, b), k -> new Step(b));
                double cost = s.cost + (a.n != b.n ? 1.1 : a.n == Direction.UP ? 1 : a.n == Direction.DOWN ? 1.8 : dir.getAxis().isVertical() ? 1.05 : 1.6);
                if (block && b.n == Direction.DOWN && b.cell.above().equals(goal)) cost += 3;
                if (t.done || t.from != null && t.cost <= cost || t == first) continue;
                t.from = s;
                t.cost = cost;
                open.add(new Open(t, cost, cost + 1.1 * b.cell.distManhattan(goal)));
            }
        }
        if (best == first && !reached) return null;
        List<Node> way = new ArrayList<>();
        for (Step s = best; s != null; s = s.from) way.add(s.node);
        Collections.reverse(way);
        return new SurfacePath(g, goal, reached, way, shift, lift, half);
    }

    private static int key(Node start, Node n) {
        BlockPos r = n.cell.subtract(start.cell);
        return (((r.getX() + 64) << 14 | (r.getY() + 64) << 7 | r.getZ() + 64) << 3) + n.n.ordinal();
    }

    private static final class Grid {
        private final Level level;
        private final Long2ByteOpenHashMap kinds = new Long2ByteOpenHashMap();

        Grid(Level level) {
            this.level = level;
            kinds.defaultReturnValue((byte) -1);
        }

        byte kind(BlockPos p) {
            byte k = kinds.get(p.asLong());
            if (k >= 0) return k;
            k = BLOCKED;
            if (level.hasChunkAt(p)) {
                var shape = level.getBlockState(p).getCollisionShape(level, p);
                k = shape.isEmpty() ? FREE : shape.max(Direction.Axis.Y) <= 0.6 ? LOW : BLOCKED;
            }
            kinds.put(p.asLong(), k);
            return k;
        }

        boolean holds(BlockPos cell, Direction n) {
            BlockPos under = cell.relative(n.getOpposite());
            return n == Direction.UP && kind(cell) == LOW || kind(under) == BLOCKED && level.hasChunkAt(under);
        }

        double top(Node a) {
            Direction.Axis axis = a.n.getAxis();
            BlockPos p = a.n == Direction.UP && kind(a.cell) == LOW ? a.cell : a.cell.relative(a.n.getOpposite());
            var shape = level.getBlockState(p).getCollisionShape(level, p);
            int s = a.n.getAxisDirection().getStep();
            return shape.isEmpty() ? s * (p.get(axis) + 0.5) + 0.5 : s * (p.get(axis) + (s > 0 ? Math.min(1, shape.max(axis)) : shape.min(axis)));
        }

        @Nullable
        Node next(Node a, Direction d) {
            BlockPos c = a.cell, side = c.relative(d), down = side.relative(a.n.getOpposite());
            boolean floor = a.n == Direction.UP;
            if (kind(side) == BLOCKED) {
                if (floor && kind(c) == LOW && kind(c.above()) == FREE && kind(side.above()) == FREE && holds(side.above(), a.n)) return new Node(side.above(), a.n);
                return holds(c, d.getOpposite()) ? new Node(c, d.getOpposite()) : null;
            }
            if (holds(side, a.n)) return new Node(side, a.n);
            if (floor && kind(down) == LOW) return new Node(down, a.n);
            return kind(down) != BLOCKED && holds(down, d) ? new Node(down, d) : null;
        }

        boolean straight(Node a, Node b) {
            if (a.n != Direction.UP || b.n != Direction.UP || a.cell.getY() != b.cell.getY()) return false;
            double top = top(a);
            Vec3 from = Vec3.atCenterOf(a.cell), way = Vec3.atCenterOf(b.cell).subtract(from);
            int n = (int) Math.ceil(way.length() * 4);
            for (int k = 0; k <= n; k++) {
                Vec3 p = from.add(way.scale(k / (double) n));
                for (int q = 0; q < 4; q++) {
                    BlockPos c = BlockPos.containing(p.x + (q % 2 == 0 ? 0.35 : -0.35), p.y, p.z + (q < 2 ? 0.35 : -0.35));
                    if (kind(c) == BLOCKED || !holds(c, Direction.UP) || Math.abs(top(new Node(c, Direction.UP)) - top) > 0.01) return false;
                }
            }
            return true;
        }
    }
}
