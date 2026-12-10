package com.sqc.nuclearsq.command;

import java.util.Arrays;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.accelerator.AcceleratorMesh;
import com.sqc.nuclearsq.accelerator.AcceleratorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

public final class RingTestCommand {
    private RingTestCommand() {}

    static final int SEGMENTS = AcceleratorMesh.SEGMENTS;
    static final double STEP = AcceleratorMesh.STEP;
    static final int UNCHECKED = -1;
    static final int PARTIAL = -2;

    static final class Dim {
        final double scale, radius, half, halfY, centerY;
        final int frameDy;

        Dim(int diameter) {
            AcceleratorMesh m = AcceleratorMesh.get();
            scale = diameter / m.outer;
            radius = m.radius * scale;
            half = m.half * scale;
            halfY = m.halfY * scale;
            centerY = m.centerY * scale;
            frameDy = (int) Math.ceil(centerY + halfY);
        }
    }

    static int segment(double dx, double dz) {
        return AcceleratorMesh.segment(dx, dz);
    }

    static double segmentStart(int seg) {
        return seg * STEP - STEP / 2;
    }

    static boolean frame(int dx, int dy, int dz, Dim g) {
        if (dy < 0 || dy > g.frameDy) return false;
        double t = Math.sqrt((double) dx * dx + (double) dz * dz) - g.radius, h = dy + 0.5 - g.centerY;
        if (Math.abs(t) > g.half + 1) return false;
        if ((t / g.half) * (t / g.half) + (h / g.halfY) * (h / g.halfY) <= 1) return true;
        double y = dy + 0.5;
        for (AcceleratorMesh.Leg l : AcceleratorMesh.get().legs) {
            if (y <= l.top() * g.scale && dx >= l.x0() * g.scale && dx <= l.x1() * g.scale && dz >= l.z0() * g.scale && dz <= l.z1() * g.scale) return true;
        }
        return false;
    }

    @Nullable
    private static Stored ring(ServerLevel level, Player player) {
        Stored s = Stored.get(level);
        if (s.diameter == 0 || !s.dimension.equals(level.dimension().location().toString())) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.ring.none"), false);
            return null;
        }
        return s;
    }

    public static void checkSegment(ServerLevel level, BlockPos pos, Player player) {
        Stored s = ring(level, player);
        if (s == null) return;
        BlockPos c = s.center;
        int seg = segment(pos.getX() - c.getX(), pos.getZ() - c.getZ());
        Dim g = new Dim(s.diameter);
        double a0 = segmentStart(seg);
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i <= 32; i++) {
            double a = a0 + STEP * i / 32;
            for (double rr : new double[] { g.radius - g.half - 2, g.radius + g.half + 2 }) {
                int x = (int) Math.floor(Math.cos(a) * rr), z = (int) Math.floor(Math.sin(a) * rr);
                minX = Math.min(minX, x - 1);
                maxX = Math.max(maxX, x + 1);
                minZ = Math.min(minZ, z - 1);
                maxZ = Math.max(maxZ, z + 1);
            }
        }
        int missing = 0, unloaded = 0, total = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dz = minZ; dz <= maxZ; dz++) {
                if (segment(dx, dz) != seg) continue;
                for (int dy = 0; dy <= g.frameDy; dy++) {
                    if (!frame(dx, dy, dz, g)) continue;
                    total++;
                    p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!level.isLoaded(p)) {
                        unloaded++;
                        continue;
                    }
                    if (!AcceleratorRegistry.isPart(level.getBlockState(p).getBlock())) missing++;
                }
            }
        }
        s.states[seg] = missing == 0 && unloaded > 0 ? PARTIAL : missing;
        s.setDirty();
        int no = seg + 1, m = missing, u = unloaded, t = total;
        if (missing == 0 && unloaded == 0) player.displayClientMessage(Component.translatable("message.nuclearsq.ring.segment_ok", no, SEGMENTS, t), false);
        else if (missing == 0) player.displayClientMessage(Component.translatable("message.nuclearsq.ring.segment_partial", no, SEGMENTS, u), false);
        else player.displayClientMessage(Component.translatable("message.nuclearsq.ring.segment_missing", no, SEGMENTS, m), false);
    }

    public static void panelStatus(ServerLevel level, Player player) {
        Stored s = ring(level, player);
        if (s == null) return;
        int ok = 0;
        for (int v : s.states) if (v == 0) ok++;
        MutableComponent msg = Component.translatable("message.nuclearsq.ring.panel", s.diameter, ok, SEGMENTS);
        for (int k = 0; k < SEGMENTS; k++) {
            int v = s.states[k], no = k + 1;
            Component line = v == UNCHECKED ? Component.translatable("message.nuclearsq.ring.state_unchecked", no)
                    : v == PARTIAL ? Component.translatable("message.nuclearsq.ring.state_partial", no)
                    : v == 0 ? Component.translatable("message.nuclearsq.ring.state_ok", no)
                    : Component.translatable("message.nuclearsq.ring.state_missing", no, v);
            msg.append(Component.literal("\n")).append(line);
        }
        player.displayClientMessage(msg, false);
    }

    static final class Stored extends SavedData {
        private static final String KEY = "nuclearsq_ring_test";
        private static final SavedData.Factory<Stored> FACTORY = new SavedData.Factory<>(Stored::new, Stored::load, null);

        String dimension = "";
        BlockPos center = BlockPos.ZERO;
        int diameter;
        final int[] states = unchecked();

        private static int[] unchecked() {
            int[] a = new int[SEGMENTS];
            Arrays.fill(a, UNCHECKED);
            return a;
        }

        static Stored get(ServerLevel any) {
            return any.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
        }

        private static Stored load(CompoundTag tag, HolderLookup.Provider registries) {
            Stored s = new Stored();
            s.dimension = tag.getString("dimension");
            s.center = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
            s.diameter = tag.getInt("diameter");
            int[] st = tag.getIntArray("states");
            if (st.length == SEGMENTS) System.arraycopy(st, 0, s.states, 0, SEGMENTS);
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putString("dimension", dimension);
            tag.putInt("x", center.getX());
            tag.putInt("y", center.getY());
            tag.putInt("z", center.getZ());
            tag.putInt("diameter", diameter);
            tag.putIntArray("states", states);
            return tag;
        }
    }
}
