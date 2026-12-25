package com.sqc.nuclearsq.machine.big.client;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.client.PerfProbe;
import com.sqc.nuclearsq.compat.iris.IrisCompat;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;

final class HullCache {
    private HullCache() {}

    private static final int CHECK_TICKS = 10;
    private static final WeakHashMap<BigMachineBlockEntity, Entry> CACHE = new WeakHashMap<>();
    private static long lastBuild = Long.MIN_VALUE;

    private static final class Entry {
        Map<RenderType, BakedMachines.Rec> recs;
        Map<RenderType, VertexBuffer> vbos;
        WeakReference<BigMachineBlockEntity> owner;
        long[] keys;
        int[] values;
        int cursor;
        Level level;
        int rot;
        long checked;
        boolean stale, failed;

        void close() {
            if (vbos != null) for (VertexBuffer v : vbos.values()) v.close();
            vbos = null;
        }
    }

    private static final ArrayList<Entry> BUFFERED = new ArrayList<>();

    private static void sweep() {
        BUFFERED.removeIf(x -> {
            BigMachineBlockEntity b = x.owner.get();
            if (b != null && !b.isRemoved() && CACHE.get(b) == x) return false;
            x.close();
            return true;
        });
    }

    static void clear() {
        for (Entry e : BUFFERED) e.close();
        BUFFERED.clear();
        CACHE.clear();
    }

    private static void upload(Entry e) {
        if (e.vbos != null) return;
        e.vbos = new IdentityHashMap<>();
        BUFFERED.add(e);
        PoseStack id = new PoseStack();
        for (Map.Entry<RenderType, BakedMachines.Rec> en : e.recs.entrySet()) {
            RenderType t = en.getKey();
            try (ByteBufferBuilder mem = new ByteBufferBuilder(1 << 18)) {
                BufferBuilder bb = new BufferBuilder(mem, t.mode(), t.format());
                en.getValue().replay(bb, id.last(), false, -1, 0, 0f);
                MeshData md = bb.build();
                if (md == null) continue;
                VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                vb.bind();
                vb.upload(md);
                VertexBuffer.unbind();
                e.vbos.put(t, vb);
            }
        }
    }

    static boolean handles(BigMachineBlockEntity be) {
        return be.machine() == BigMachine.CONTAINMENT || be.machine() == BigMachine.CONTROL_ROD_DRIVE;
    }

    static boolean draw(BigMachineBlockEntity be, int rot, PoseStack pose, MultiBufferSource buffers, RenderType glow, BakedMachines.Painter painter) {
        Level level = be.getLevel();
        if (level == null || !BakedMachines.active()) return false;
        long now = level.getGameTime();
        boolean shadow = IrisCompat.shadowPass();
        Entry e = CACHE.get(be);
        if (e != null && (e.rot != rot || e.level != level)) {
            CACHE.remove(be);
            e = null;
        }
        if (e != null && e.failed) return false;
        if (!shadow && e != null && !e.stale && e.checked != now) {
            e.checked = now;
            int n = e.keys.length, step = Math.max(1, (n + CHECK_TICKS - 1) / CHECK_TICKS), to = Math.min(n, e.cursor + step);
            if (!FaceLitBuffer.same(level, e.keys, e.values, e.cursor, to)) e.stale = true;
            e.cursor = to >= n ? 0 : to;
        }
        if (!shadow && (e == null || e.stale) && lastBuild != now) {
            lastBuild = now;
            sweep();
            Entry n = build(be, painter, level, rot, now);
            n.owner = new WeakReference<>(be);
            CACHE.put(be, n);
            if (n.failed) return false;
            e = n;
        }
        if (e == null) return false;
        if (!shadow) BakedMachines.view();
        boolean cull = !shadow && !BakedMachines.offscreen;
        int sent = 0;
        if (!IrisCompat.shaderPackInUse() && !RtxBatchBufferSource.isRtxBuffer(buffers)) {
            upload(e);
            for (Map.Entry<RenderType, VertexBuffer> en : e.vbos.entrySet()) {
                RenderType type = en.getKey();
                if (BakedMachines.isGlow(type)) {
                    if (glow == null) continue;
                    type = glow;
                }
                BakedMachines.drawPart(type, en.getValue(), pose);
            }
            return true;
        }
        for (Map.Entry<RenderType, BakedMachines.Rec> en : e.recs.entrySet()) {
            RenderType type = en.getKey();
            if (BakedMachines.isGlow(type)) {
                if (glow == null || shadow) continue;
                type = glow;
            }
            sent += en.getValue().replay(buffers.getBuffer(type), pose.last(), cull, -1, 0, 0f);
        }
        if (PerfProbe.on) {
            PerfProbe.sentVertices += sent;
            PerfProbe.kind(be.machine(), sent);
        }
        return true;
    }

    private static Entry build(BigMachineBlockEntity be, BakedMachines.Painter painter, Level level, int rot, long now) {
        Entry e = new Entry();
        e.level = level;
        e.rot = rot;
        e.checked = now;
        Long2IntOpenHashMap seen = new Long2IntOpenHashMap();
        FaceLitBuffer.track = seen;
        try {
            e.recs = BakedMachines.record(painter, false);
            e.keys = seen.keySet().toLongArray();
            e.values = new int[e.keys.length];
            for (int i = 0; i < e.keys.length; i++) e.values[i] = seen.get(e.keys[i]);
            if (PerfProbe.on) PerfProbe.bakes++;
        } catch (RuntimeException ex) {
            NuclearSQ.LOGGER.warn("Maschine {} nicht aufgezeichnet, zeichne wie bisher", be.machine(), ex);
            e.failed = true;
        } finally {
            FaceLitBuffer.track = null;
        }
        return e;
    }
}
