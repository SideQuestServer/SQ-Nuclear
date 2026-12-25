package com.sqc.nuclearsq.hub.client.map;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class MapView implements AutoCloseable {
    public static final float FOV = 0.84f, MIN_DIST = 40, MAX_DIST = 2500;
    private static final int SIZE = MapRegion.SIZE, TILE = MapRegion.TILE, TILES = MapRegion.TILES, REACH = 2048, MAX_JOBS = 6, UPLOADS = 8, MAX_PIXELS = 2560, REFRESH_MS = 1000, SHARP = 700, SHARP_MS = 2000;
    private static final long MB = 1 << 20, BUDGET = 192 * MB, LEAST = 40 * MB, GUESS = 3 * MB, UPLOAD_NS = 4_000_000;
    private static final float[] SKY = {0.56f, 0.71f, 0.85f};
    static ShaderInstance shader, fine;
    private static int reloads;

    public static final class Camera {
        public double x, y, z, yaw, pitch, dist;

        public void set(Camera c) {
            x = c.x;
            y = c.y;
            z = c.z;
            yaw = c.yaw;
            pitch = c.pitch;
            dist = c.dist;
        }

        boolean near(Camera c) {
            double e = dist * 1e-4;
            return Math.abs(x - c.x) < e && Math.abs(y - c.y) < e && Math.abs(z - c.z) < e && Math.abs(yaw - c.yaw) < 1e-4 && Math.abs(pitch - c.pitch) < 1e-4 && Math.abs(dist - c.dist) < e;
        }

        public boolean follow(Camera to, float seconds) {
            if (near(to)) {
                set(to);
                return false;
            }
            double k = 1 - Math.exp(-seconds * 14);
            x += (to.x - x) * k;
            y += (to.y - y) * k;
            z += (to.z - z) * k;
            yaw += (to.yaw - yaw) * k;
            pitch += (to.pitch - pitch) * k;
            dist += (to.dist - dist) * k;
            return true;
        }
    }

    private static final class Tile {
        private VertexBuffer buffer;
        private int shift = -1, version = -1, minY, maxY;
        private boolean busy, wanted, sharp;
        private VertexBuffer solid, glass;
        private int seen, size, bytes;
        private long built;
        private float low, high;

        private void blur() {
            if (solid != null) solid.close();
            if (glass != null) glass.close();
            solid = glass = null;
            sharp = false;
        }

        private void drop() {
            if (buffer != null) buffer.close();
            buffer = null;
            shift = -1;
        }
    }

    private record Near(Land land, int tile, double dist) {}

    private static final class Land {
        private final MapRegion region;
        private final Tile[] tiles = new Tile[TILES * TILES];
        private int texture = -1, shift = -1, changes = -1;
        private boolean busy;
        private long painted;

        private Land(MapRegion region) {
            this.region = region;
            for (int i = 0; i < tiles.length; i++) tiles[i] = new Tile();
        }

        private void close() {
            if (texture >= 0) TextureUtil.releaseTextureId(texture);
            for (Tile t : tiles) {
                t.drop();
                t.blur();
            }
        }
    }

    private final Map<Long, Land> lands = new HashMap<>();
    private final ConcurrentLinkedQueue<Runnable> done = new ConcurrentLinkedQueue<>();
    private final Matrix4f view = new Matrix4f(), projection = new Matrix4f(), all = new Matrix4f();
    private final Camera drawn = new Camera();
    private double ex, ey, ez;
    private final MapScene scene = new MapScene(this);
    private TextureTarget target;
    private int jobs, reload = reloads, things = -1;
    private volatile boolean closed;
    private boolean fresh = true;

    @SubscribeEvent
    public static void onShaders(RegisterShadersEvent e) {
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "map"), MapMesh.FORMAT), s -> shader = s);
        } catch (IOException | RuntimeException ex) {
            shader = null;
            NuclearSQ.LOGGER.warn("Map shader could not be loaded", ex);
        }
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "map_fine"), MapQuads.FORMAT), s -> fine = s);
        } catch (IOException | RuntimeException ex) {
            fine = null;
            NuclearSQ.LOGGER.warn("Map detail shader could not be loaded", ex);
        }
        reloads++;
    }

    public MapView() {
        MapStore.open();
    }

    public int render(Camera cam, int width, int height) {
        float scale = Math.max(1, Math.min(2, MAX_PIXELS / (float) width));
        int w = Math.round(width * scale), h = Math.round(height * scale);
        if (target == null || target.width != w || target.height != h) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_LINEAR);
            fresh = true;
        }
        if (reload != reloads) reset();
        long end = System.nanoTime() + UPLOAD_NS;
        for (int i = 0; i < UPLOADS && !done.isEmpty() && System.nanoTime() < end; i++) done.poll().run();
        boolean moved = !drawn.near(cam);
        aim(cam, w / (float) h);
        List<Land> order = choose(cam);
        if (fine != null && scene.prepare(ex, ey, ez, far(cam))) fresh = true;
        if (things != MapThings.version) {
            things = MapThings.version;
            fresh = true;
        }
        if (moved || fresh) {
            drawn.set(cam);
            fresh = false;
            draw(order, (float) far(cam));
        }
        return target.getColorTextureId();
    }

    private void reset() {
        reload = reloads;
        lands.values().forEach(Land::close);
        lands.clear();
        scene.close();
        MapModels.clear();
        fresh = true;
    }

    private static double far(Camera cam) {
        return cam.dist * 2 + 900;
    }

    private void aim(Camera cam, float aspect) {
        double cp = Math.cos(cam.pitch), dx = cp * Math.sin(cam.yaw), dy = Math.sin(cam.pitch), dz = cp * Math.cos(cam.yaw);
        ex = cam.x + cam.dist * dx;
        ey = cam.y + cam.dist * dy;
        ez = cam.z + cam.dist * dz;
        view.setLookAt(0, 0, 0, (float) -dx, (float) -dy, (float) -dz, 0, 1, 0);
        projection.setPerspective(FOV, aspect, (float) cam.dist * 0.05f, (float) far(cam));
        projection.mul(view, all);
    }

    public Vector3f project(double x, double y, double z) {
        Vector4f v = all.transform(new Vector4f((float) (x - ex), (float) (y - ey), (float) (z - ez), 1));
        return v.w <= 0 || Math.abs(v.x) > v.w || Math.abs(v.y) > v.w ? null : new Vector3f(v.x / v.w * 0.5f + 0.5f, 0.5f - v.y / v.w * 0.5f, v.w);
    }

    private List<Land> choose(Camera cam) {
        double reach = Math.min(REACH, cam.dist * 1.6 + 500);
        Map<Long, Double> want = new HashMap<>();
        int cx = Mth.floor(cam.x / SIZE), cz = Mth.floor(cam.z / SIZE), n = Mth.ceil(reach / SIZE);
        for (int z = cz - n; z <= cz + n; z++) for (int x = cx - n; x <= cx + n; x++) {
            double dx = Math.max(0, Math.max(x * SIZE - cam.x, cam.x - (x + 1) * SIZE)), dz = Math.max(0, Math.max(z * SIZE - cam.z, cam.z - (z + 1) * SIZE)), d = Math.sqrt(dx * dx + dz * dz);
            if (d <= reach && MapStore.known().contains(MapStore.key(x, z))) want.put(MapStore.key(x, z), d);
        }
        lands.entrySet().removeIf(e -> {
            if (want.containsKey(e.getKey())) return false;
            e.getValue().close();
            return true;
        });
        List<Long> keys = new ArrayList<>(want.keySet());
        keys.sort(Comparator.comparingDouble(want::get));
        List<Land> out = new ArrayList<>();
        for (long k : keys) {
            MapRegion r = MapStore.region(ChunkPos.getX(k), ChunkPos.getZ(k));
            Land l = lands.get(k);
            if (l == null || l.region != r) {
                if (l != null) l.close();
                lands.put(k, l = new Land(r));
            }
            out.add(l);
        }
        sharpen(out);
        for (Land l : out) if (l.region.loaded) work(l, want);
        return out;
    }

    private void sharpen(List<Land> all) {
        long left = BUDGET - target.width * (long) target.height * 8 - scene.size();
        List<Near> near = new ArrayList<>();
        for (Land l : all) {
            if (l.shift >= 0) left -= (SIZE >> l.shift) * (long) (SIZE >> l.shift) * 16 / 3;
            for (Tile t : l.tiles) {
                t.wanted = false;
                if (t.buffer != null) left -= t.bytes;
            }
            if (fine == null || distance(l.region.rx * SIZE, l.region.rz * SIZE, SIZE, 64) > SHARP) continue;
            MapCells cells = MapStore.cells(l.region.rx, l.region.rz);
            if (!cells.loaded) continue;
            for (int i = 0; i < l.tiles.length; i++) {
                double d = distance(l.region.rx * SIZE + i % TILES * TILE, l.region.rz * SIZE + i / TILES * TILE, TILE, 64);
                if (d <= SHARP && cells.any(i)) near.add(new Near(l, i, l.tiles[i].sharp ? d * 0.85 : d));
            }
        }
        near.sort(Comparator.comparingDouble(Near::dist));
        left = Math.max(LEAST, left);
        for (Near n : near) {
            Tile t = n.land.tiles[n.tile];
            left -= t.size > 0 ? t.size : GUESS;
            if (left < 0) break;
            t.wanted = true;
        }
    }

    private void work(Land l, Map<Long, Double> want) {
        MapRegion r = l.region;
        MapRegion[] near = new MapRegion[9];
        for (int i = 0; i < 9; i++) {
            int x = r.rx + i % 3 - 1, z = r.rz + i / 3 - 1;
            near[i] = MapStore.loaded(x, z);
            if (near[i] == null && want.containsKey(MapStore.key(x, z))) return;
        }
        double d = distance(r.rx * SIZE, r.rz * SIZE, SIZE, 64);
        int shift = level(d, l.shift, 2);
        long now = Util.getMillis();
        if (!l.busy && jobs < MAX_JOBS && (l.shift != shift || l.changes != r.changes && now - l.painted > REFRESH_MS)) {
            int changes = r.changes;
            l.busy = true;
            l.painted = now;
            jobs++;
            Util.backgroundExecutor().execute(() -> {
                NativeImage img = MapMesh.texture(near, shift);
                finish(() -> {
                    jobs--;
                    l.busy = false;
                    if (closed || lands.get(MapStore.key(r.rx, r.rz)) != l) {
                        img.close();
                        return;
                    }
                    paint(l, img);
                    l.shift = shift;
                    l.changes = changes;
                    fresh = true;
                });
            });
        }
        for (int i = 0; i < l.tiles.length; i++) {
            Tile t = l.tiles[i];
            if (t.sharp && t.wanted) t.drop();
            else if (t.sharp && t.shift >= 0) t.blur();
            if (t.busy || jobs >= MAX_JOBS) continue;
            if (t.wanted && (t.sharp || t.shift >= 0)) {
                MapCells cells = MapStore.cells(r.rx, r.rz);
                int seen = cells.version[i] + r.version[i];
                if (!t.sharp || t.seen != seen && now - t.built > SHARP_MS) sharpen(l, t, near, cells, i, seen);
                continue;
            }
            int tx = i % TILES, tz = i / TILES, detail = level(distance(r.rx * SIZE + tx * TILE, r.rz * SIZE + tz * TILE, TILE, 64), t.shift, 3), version = r.version[i];
            if (t.shift == detail && t.version == version) continue;
            t.busy = true;
            jobs++;
            Util.backgroundExecutor().execute(() -> {
                MapMesh.Built b = MapMesh.tile(near, tx, tz, detail);
                finish(() -> {
                    jobs--;
                    t.busy = false;
                    if (!closed && lands.get(MapStore.key(r.rx, r.rz)) == l) {
                        t.shift = detail;
                        t.version = version;
                        t.minY = b.minY();
                        t.maxY = b.maxY();
                        t.bytes = b.mesh() == null ? 0 : b.mesh().vertexBuffer().remaining();
                        t.buffer = put(t.buffer, b.mesh());
                        fresh = true;
                    }
                    b.close();
                });
            });
        }
    }

    private void sharpen(Land l, Tile t, MapRegion[] near, MapCells cells, int tile, int seen) {
        var biomes = MapStore.biomes();
        t.busy = true;
        jobs++;
        Util.backgroundExecutor().execute(() -> {
            MapFine.Built made = null;
            try {
                made = MapFine.build(near, cells, biomes, tile);
            } catch (RuntimeException e) {
                NuclearSQ.LOGGER.warn("Map detail could not be built", e);
            }
            MapFine.Built b = made;
            finish(() -> {
                jobs--;
                t.busy = false;
                t.built = Util.getMillis();
                t.seen = seen;
                if (b == null) return;
                if (!closed && lands.get(MapStore.key(l.region.rx, l.region.rz)) == l) {
                    t.solid = put(t.solid, b.solid().mesh());
                    t.glass = put(t.glass, b.glass().mesh());
                    t.low = b.minY();
                    t.high = b.maxY();
                    t.size = Math.max(1, b.size());
                    t.sharp = true;
                    fresh = true;
                }
                b.close();
            });
        });
    }

    private double distance(double x, double z, int size, double y) {
        double dx = Math.max(0, Math.max(x - ex, ex - x - size)), dz = Math.max(0, Math.max(z - ez, ez - z - size)), dy = ey - y;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static int level(double d, int now, int max) {
        int far = Mth.clamp((int) Math.ceil(Math.log(d * 1.1 / 450) / Math.log(2)), 0, max), near = Mth.clamp((int) Math.ceil(Math.log(d * 0.9 / 450) / Math.log(2)), 0, max);
        return now >= near && now <= far ? now : near;
    }

    private static void paint(Land l, NativeImage img) {
        if (l.texture >= 0) TextureUtil.releaseTextureId(l.texture);
        l.texture = TextureUtil.generateTextureId();
        TextureUtil.prepareImage(l.texture, 5, img.getWidth(), img.getHeight());
        img.upload(0, 0, 0, 0, 0, img.getWidth(), img.getHeight(), false, true, true, true);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    static VertexBuffer put(VertexBuffer to, MeshData mesh) {
        if (mesh == null) {
            if (to != null) to.close();
            return null;
        }
        if (to == null) to = new VertexBuffer(VertexBuffer.Usage.STATIC);
        to.bind();
        to.upload(mesh);
        VertexBuffer.unbind();
        return to;
    }

    private void draw(List<Land> order, float far) {
        if (shader == null) return;
        target.setClearColor(SKY[0], SKY[1], SKY[2], 1);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        shader.safeGetUniform("Far").set(far);
        FrustumIntersection frustum = new FrustumIntersection(all);
        for (Land l : order) {
            if (l.texture < 0) continue;
            float ox = (float) (l.region.rx * (double) SIZE - ex), oy = (float) -ey, oz = (float) (l.region.rz * (double) SIZE - ez);
            RenderSystem.setShaderTexture(0, l.texture);
            shader.CHUNK_OFFSET.set(ox, oy, oz);
            for (int i = 0; i < l.tiles.length; i++) {
                Tile t = l.tiles[i];
                float x = ox + i % TILES * TILE, z = oz + i / TILES * TILE;
                if (t.buffer == null || !frustum.testAab(x, oy + t.minY, z, x + TILE, oy + t.maxY, z + TILE)) continue;
                t.buffer.bind();
                t.buffer.drawWithShader(view, projection, shader);
            }
        }
        if (fine != null) {
            fine.safeGetUniform("Far").set(far);
            scene.atlas();
            pass(order, frustum, false);
            scene.solid(view, projection, frustum);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
            RenderSystem.depthMask(false);
            scene.atlas();
            pass(order, frustum, true);
            scene.glass(view, projection, frustum);
            scene.wires(view, projection, frustum, far, FOV / target.height);
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
        }
        VertexBuffer.unbind();
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    private void pass(List<Land> order, FrustumIntersection frustum, boolean glass) {
        fine.safeGetUniform("Unit").set(MapFine.UNIT);
        fine.safeGetUniform("Cut").set(glass ? 0.02f : 0.4f);
        List<Near> tiles = new ArrayList<>();
        for (Land l : order) for (int i = 0; i < l.tiles.length; i++) {
            Tile t = l.tiles[i];
            if ((glass ? t.glass : t.solid) != null) tiles.add(new Near(l, i, distance(l.region.rx * SIZE + i % TILES * TILE, l.region.rz * SIZE + i / TILES * TILE, TILE, 64)));
        }
        tiles.sort(glass ? Comparator.comparingDouble(Near::dist).reversed() : Comparator.comparingDouble(Near::dist));
        for (Near n : tiles) {
            Tile t = n.land.tiles[n.tile];
            float x = (float) (n.land.region.rx * (double) SIZE + n.tile % TILES * TILE - ex), y = (float) (MapFine.BASE - ey), z = (float) (n.land.region.rz * (double) SIZE + n.tile / TILES * TILE - ez);
            if (!frustum.testAab(x, y + t.low, z, x + TILE, y + t.high, z + TILE)) continue;
            VertexBuffer b = glass ? t.glass : t.solid;
            fine.CHUNK_OFFSET.set(x, y, z);
            b.bind();
            b.drawWithShader(view, projection, fine);
        }
    }

    static int fog(int rgb, double dist, float far) {
        float k = Mth.clamp((float) (dist / far - 0.55) / 0.45f, 0, 1);
        k = k * k * (3 - 2 * k);
        int out = 255;
        for (int i = 0; i < 3; i++) out = out << 8 | Math.round(Mth.lerp(k, rgb >> 16 - i * 8 & 255, SKY[i] * 255));
        return out;
    }

    void redraw() {
        fresh = true;
    }

    boolean closed() {
        return closed;
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        MapStore.shut();
        scene.close();
        MapModels.clear();
        lands.values().forEach(Land::close);
        lands.clear();
        if (target != null) target.destroyBuffers();
        drain();
    }

    void finish(Runnable r) {
        done.add(r);
        if (closed) drain();
    }

    private void drain() {
        for (Runnable r; (r = done.poll()) != null;) r.run();
    }
}
