package com.sqc.nuclearsq.hub.client.map;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.FrustumIntersection;
import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.hub.client.map.MapThings.Look;
import com.sqc.nuclearsq.hub.client.map.MapThings.Thing;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

final class MapScene implements AutoCloseable {
    private static final long MB = 1 << 20, KEEP = 32 * MB, MOST = 48 * MB;
    private static final int MAX_JOBS = 6, STEPS = 16, WIRE = 0x23262B;
    private static final double SMALL = 0.002, THICK = 0.05;

    private static final class Shape {
        private VertexBuffer solid, glass;
        private float[] box = {-8, 0, -8, 8, 16, 8};
        private float unit, reach = 24;
        private ResourceLocation texture;
        private boolean ready, busy;
        private long size, used;

        private void drop() {
            if (solid != null) solid.close();
            if (glass != null) glass.close();
            solid = glass = null;
            ready = false;
            size = 0;
        }
    }

    private record Seen(Thing thing, Shape shape, float x, float y, float z, double dist) {}

    private final MapView view;
    private final Map<Look, Shape> shapes = new HashMap<>();
    private final List<Seen> seen = new ArrayList<>();
    private VertexBuffer ropes;
    private double ex, ey, ez;
    private long size;
    private int jobs;

    MapScene(MapView view) {
        this.view = view;
    }

    long size() {
        return size;
    }

    boolean prepare(double x, double y, double z, double far) {
        ex = x;
        ey = y;
        ez = z;
        long now = Util.getMillis();
        seen.clear();
        for (List<Thing> list : MapThings.all()) for (Thing t : list) {
            float dx = (float) (BlockPos.getX(t.at()) + 0.5 - x), dy = (float) (BlockPos.getY(t.at()) - y), dz = (float) (BlockPos.getZ(t.at()) + 0.5 - z);
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            Shape s = shapes.computeIfAbsent(t.look(), k -> new Shape());
            if (d - s.reach > far || s.reach < d * SMALL) continue;
            s.used = now;
            seen.add(new Seen(t, s, dx, dy, dz, d));
        }
        seen.sort(Comparator.comparingDouble(Seen::dist));
        boolean changed = false;
        if (size > KEEP) for (Shape s : shapes.values()) if (s.ready && s.used != now && size > KEEP) {
            size -= s.size;
            s.drop();
        }
        for (Seen s : seen) if (jobs < MAX_JOBS && !s.shape.ready && !s.shape.busy && size < MOST) changed |= load(s.thing.look(), s.shape);
        return changed;
    }

    private boolean load(Look look, Shape s) {
        boolean mast = look.id().startsWith(MapThings.MAST);
        MapModels.Skin skin = mast ? null : MapModels.skin(look.id());
        if (!mast && skin == null) {
            s.ready = true;
            return false;
        }
        s.busy = true;
        jobs++;
        Util.backgroundExecutor().execute(() -> {
            MapModels.Built made = null;
            try {
                made = mast ? MapModels.mast(look) : MapModels.machine(skin, look);
            } catch (RuntimeException e) {
                NuclearSQ.LOGGER.warn("Map model {} could not be built", look.id(), e);
            }
            MapModels.Built b = made;
            view.finish(() -> {
                jobs--;
                s.busy = false;
                s.ready = true;
                if (b == null) return;
                if (!view.closed() && shapes.get(look) == s) {
                    s.solid = MapView.put(s.solid, b.solid().mesh());
                    s.glass = MapView.put(s.glass, b.glass().mesh());
                    s.unit = b.unit();
                    s.box = b.box();
                    s.reach = 1;
                    for (float v : s.box) s.reach = Math.max(s.reach, Math.abs(v));
                    s.texture = b.texture();
                    s.size = b.size();
                    size += s.size;
                    view.redraw();
                }
                b.close();
            });
        });
        return false;
    }

    void atlas() {
        bind(InventoryMenu.BLOCK_ATLAS, true);
    }

    private static void bind(ResourceLocation id, boolean mipmap) {
        AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(id);
        t.setFilter(false, mipmap);
        RenderSystem.setShaderTexture(0, t.getId());
    }

    void solid(Matrix4f look, Matrix4f projection, FrustumIntersection frustum) {
        MapView.fine.safeGetUniform("Cut").set(0.4f);
        for (Seen s : seen) draw(s, s.shape.solid, look, projection, frustum);
    }

    void glass(Matrix4f look, Matrix4f projection, FrustumIntersection frustum) {
        MapView.fine.safeGetUniform("Cut").set(0.02f);
        for (int i = seen.size() - 1; i >= 0; i--) draw(seen.get(i), seen.get(i).shape.glass, look, projection, frustum);
    }

    private static void draw(Seen s, VertexBuffer b, Matrix4f look, Matrix4f projection, FrustumIntersection frustum) {
        float[] a = s.shape.box;
        if (b == null || !frustum.testAab(s.x + a[0], s.y + a[1], s.z + a[2], s.x + a[3], s.y + a[4], s.z + a[5])) return;
        bind(s.shape.texture == null ? InventoryMenu.BLOCK_ATLAS : s.shape.texture, s.shape.texture == null);
        MapView.fine.safeGetUniform("Unit").set(s.shape.unit);
        MapView.fine.CHUNK_OFFSET.set(s.x, s.y, s.z);
        b.bind();
        b.drawWithShader(look, projection, MapView.fine);
    }

    void wires(Matrix4f look, Matrix4f projection, FrustumIntersection frustum, float far, double pixel) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (List<Thing> list : MapThings.all()) for (Thing t : list) t.wires().forEach((o, e) -> {
            if (t.node() > o && MapThings.linked(o, t.node())) return;
            for (int i = 0; i + 6 <= e.size(); i += 6) wire(out, frustum, far, pixel, e.get(i) - ex, e.get(i + 1) - ey, e.get(i + 2) - ez, e.get(i + 3) - ex, e.get(i + 4) - ey, e.get(i + 5) - ez);
        });
        MeshData mesh = out.build();
        if (mesh == null) return;
        if (ropes == null) ropes = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        ropes.bind();
        ropes.upload(mesh);
        ropes.drawWithShader(look, projection, GameRenderer.getPositionColorShader());
    }

    private static void wire(BufferBuilder out, FrustumIntersection frustum, float far, double pixel, double ax, double ay, double az, double bx, double by, double bz) {
        double sag = 0.035 * Math.hypot(bx - ax, bz - az) + 0.15;
        if (!frustum.testAab((float) Math.min(ax, bx), (float) (Math.min(ay, by) - sag), (float) Math.min(az, bz), (float) Math.max(ax, bx), (float) Math.max(ay, by), (float) Math.max(az, bz))) return;
        double tx = bx - ax, ty = by - ay, tz = bz - az;
        float[] last = null;
        int before = 0;
        for (int i = 0; i <= STEPS; i++) {
            double k = i / (double) STEPS, x = ax + tx * k, y = ay + ty * k - sag * 4 * k * (1 - k), z = az + tz * k, d = Math.sqrt(x * x + y * y + z * z);
            double nx = ty * z - tz * y, ny = tz * x - tx * z, nz = tx * y - ty * x, n = Math.max(1e-6, Math.sqrt(nx * nx + ny * ny + nz * nz)), w = Math.max(THICK, d * pixel * 0.6) / n;
            float[] now = {(float) (x - nx * w), (float) (y - ny * w), (float) (z - nz * w), (float) (x + nx * w), (float) (y + ny * w), (float) (z + nz * w)};
            int color = MapView.fog(WIRE, d, far);
            if (last != null) {
                out.addVertex(last[0], last[1], last[2]).setColor(before);
                out.addVertex(last[3], last[4], last[5]).setColor(before);
                out.addVertex(now[3], now[4], now[5]).setColor(color);
                out.addVertex(now[0], now[1], now[2]).setColor(color);
            }
            last = now;
            before = color;
        }
    }

    @Override
    public void close() {
        shapes.values().forEach(Shape::drop);
        shapes.clear();
        seen.clear();
        size = 0;
        if (ropes != null) ropes.close();
        ropes = null;
    }
}
