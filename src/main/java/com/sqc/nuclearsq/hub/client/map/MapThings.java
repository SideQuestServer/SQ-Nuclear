package com.sqc.nuclearsq.hub.client.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.accelerator.AcceleratorSegmentBlockEntity;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.transport.GridNode;
import com.sqc.nuclearsq.transport.GridNodeBlockEntity;
import com.sqc.nuclearsq.transport.PowerMastBlock;
import com.sqc.nuclearsq.transport.client.GridWireRenderer;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

final class MapThings {
    static final String MAST = "mast/";
    private static final int RED = 0xFFC23A34;

    record Look(String id, float yaw, int tint) {}

    record Thing(long node, long at, Look look, Map<Long, List<Double>> wires) {}

    private static final Map<Long, List<Thing>> CHUNKS = new HashMap<>();
    private static final Map<Long, Thing> NODES = new HashMap<>();
    private static boolean dirty;
    static int version;

    private MapThings() {}

    static Iterable<List<Thing>> all() {
        return CHUNKS.values();
    }

    static boolean linked(long node, long other) {
        Thing t = NODES.get(node);
        return t != null && t.wires.containsKey(other);
    }

    static void clear() {
        CHUNKS.clear();
        NODES.clear();
        dirty = false;
        version++;
    }

    static void scan(ClientLevel level, LevelChunk chunk, boolean settled) {
        List<Thing> now = new ArrayList<>();
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            Thing t = of(level, be);
            if (t == null && !settled && (be instanceof BigMachineBlockEntity || be instanceof TurbineControllerBlockEntity)) t = NODES.get(be.getBlockPos().asLong());
            if (t != null) now.add(t);
        }
        long key = chunk.getPos().toLong();
        List<Thing> old = CHUNKS.getOrDefault(key, List.of());
        if (now.equals(old)) return;
        put(key, now);
        dirty = true;
    }

    private static void put(long key, List<Thing> now) {
        for (Thing t : CHUNKS.getOrDefault(key, List.of())) NODES.remove(t.node);
        for (Thing t : now) NODES.put(t.node, t);
        if (now.isEmpty()) CHUNKS.remove(key);
        else CHUNKS.put(key, now);
        version++;
    }

    private static Thing of(ClientLevel level, BlockEntity be) {
        BlockPos pos = be.getBlockPos();
        if (be instanceof BigMachineBlockEntity b && b.formedRot() >= 0) {
            BigMachine m = b.machine();
            return new Thing(pos.asLong(), m.structure.world(pos, b.formedRot(), m.ax, m.ay, m.az).asLong(),
                    new Look(m.id, b.formedRot() * 90, m == BigMachine.VENT_STACK ? b.bands() < 0 ? RED : 0xFF000000 | DyeColor.byId(b.bands()).getTextureDiffuseColor() : -1), wires(level, b.substation()));
        }
        if (be instanceof TurbineControllerBlockEntity t && t.formedRot() >= 0) return new Thing(pos.asLong(), pos.asLong(), new Look("turbine", t.formedRot() * 90, -1), Map.of());
        if (be instanceof AcceleratorSegmentBlockEntity a && a.diameter() != 0)
            return new Thing(pos.asLong(), pos.asLong(), new Look("accelerator_segment", (float) Math.toDegrees(a.angle()) - 90, a.panel() ? -1 : 0), Map.of());
        if (be instanceof GridNodeBlockEntity n && be.getBlockState().getBlock() instanceof PowerMastBlock m && be.getBlockState().getValue(m.part()) == 0)
            return new Thing(pos.asLong(), pos.asLong(), new Look(MAST + BuiltInRegistries.BLOCK.getKey(m), be.getBlockState().getValue(PowerMastBlock.AXIS) == Direction.Axis.Z ? 90 : 0, -1), wires(level, n));
        return null;
    }

    private static Map<Long, List<Double>> wires(ClientLevel level, GridNode node) {
        if (node == null || node.links().isEmpty()) return Map.of();
        Map<Long, List<Double>> out = new HashMap<>();
        Thing old = NODES.get(node.nodePos().asLong());
        for (BlockPos o : node.links()) {
            GridNode other = level.getChunkSource().hasChunk(o.getX() >> 4, o.getZ() >> 4) ? GridNode.node(level, o) : null;
            List<Double> ends = new ArrayList<>();
            if (other != null) {
                for (Vec3[] p : GridWireRenderer.pairs(node.attachPoints(), other.attachPoints())) add(ends, p[0], p[1]);
                Vec3 a = node.earthPoint(), b = other.earthPoint();
                if (a != null && b != null) add(ends, a, b);
            } else if (old != null) ends = old.wires.getOrDefault(o.asLong(), ends);
            out.put(o.asLong(), ends);
        }
        return out;
    }

    private static void add(List<Double> to, Vec3 a, Vec3 b) {
        for (double v : new double[] {a.x, a.y, a.z, b.x, b.y, b.z}) to.add(v);
    }

    static void load(Path file) throws IOException {
        CompoundTag all = Files.exists(file) ? NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()) : null;
        if (all == null) return;
        for (String k : all.getAllKeys()) {
            List<Thing> list = new ArrayList<>();
            for (Tag t : all.getList(k, Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t, w = c.getCompound("wires");
                Map<Long, List<Double>> wires = new HashMap<>();
                for (String o : w.getAllKeys()) {
                    List<Double> ends = new ArrayList<>();
                    for (Tag d : w.getList(o, Tag.TAG_DOUBLE)) ends.add(((net.minecraft.nbt.DoubleTag) d).getAsDouble());
                    wires.put(Long.parseLong(o), ends);
                }
                list.add(new Thing(c.getLong("node"), c.getLong("at"), new Look(c.getString("id"), c.getFloat("yaw"), c.getInt("tint")), wires));
            }
            put(Long.parseLong(k), list);
        }
    }

    static void save(Path file) throws IOException {
        if (!dirty) return;
        dirty = false;
        CompoundTag all = new CompoundTag();
        CHUNKS.forEach((k, things) -> {
            ListTag list = new ListTag();
            for (Thing t : things) {
                CompoundTag c = new CompoundTag(), w = new CompoundTag();
                c.putLong("node", t.node);
                c.putLong("at", t.at);
                c.putString("id", t.look.id);
                c.putFloat("yaw", t.look.yaw);
                c.putInt("tint", t.look.tint);
                t.wires.forEach((o, ends) -> {
                    ListTag l = new ListTag();
                    for (double d : ends) l.add(net.minecraft.nbt.DoubleTag.valueOf(d));
                    w.put(Long.toString(o), l);
                });
                if (!w.isEmpty()) c.put("wires", w);
                list.add(c);
            }
            all.put(Long.toString(k), list);
        });
        Files.createDirectories(file.getParent());
        NbtIo.writeCompressed(all, file);
    }
}
