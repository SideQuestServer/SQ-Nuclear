package com.sqc.nuclearsq.hub.client.map;

import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

final class MapMesh {
    static final VertexFormat FORMAT = VertexFormat.builder().add("Ground", VertexFormatElement.UV1).add("Side", VertexFormatElement.UV2).build();
    private static final int SIZE = MapRegion.SIZE, TILE = MapRegion.TILE, EDGE = 40, EARTH = 0xFF3C4F63, SHADOW = 70;
    private static final short EMPTY = MapRegion.EMPTY;
    private static final int[] DX = {1, -1, 0, 0}, DZ = {0, 0, 1, -1};

    record Built(ByteBufferBuilder bytes, MeshData mesh, int minY, int maxY) implements AutoCloseable {
        @Override
        public void close() {
            if (mesh != null) mesh.close();
            bytes.close();
        }
    }

    private MapMesh() {}

    static int at(MapRegion[] near, int x, int z) {
        MapRegion r = near[((z >> 9) + 1) * 3 + (x >> 9) + 1];
        return r == null ? EMPTY : r.height[(z & 511) * SIZE + (x & 511)];
    }

    static NativeImage texture(MapRegion[] near, int shift) {
        MapRegion r = near[4];
        int step = 1 << shift, n = SIZE >> shift, top = EMPTY;
        for (MapRegion m : near) if (m != null) for (short h : m.height) top = Math.max(top, h);
        NativeImage img = new NativeImage(n, n, false);
        for (int pz = 0; pz < n; pz++) for (int px = 0; px < n; px++) {
            int red = 0, green = 0, blue = 0, count = 0, water = 0;
            for (int z = pz << shift; z < pz + 1 << shift; z++) for (int x = px << shift; x < px + 1 << shift; x++) {
                int i = z * SIZE + x, c = r.color[i];
                if (r.height[i] == EMPTY) continue;
                red += c >> 16 & 255;
                green += c >> 8 & 255;
                blue += c & 255;
                water += c >> 24;
                count++;
            }
            if (count == 0) {
                img.setPixelRGBA(px, pz, EARTH);
                continue;
            }
            float light = light(near, (px << shift) + step / 2, (pz << shift) + step / 2, top);
            if (water * 2 > count) light = light * 0.5f + 0.5f;
            light *= 1.12f / count;
            img.setPixelRGBA(px, pz, 0xFF000000 | clamp(blue * light) << 16 | clamp(green * light) << 8 | clamp(red * light));
        }
        return img;
    }

    private static int clamp(float v) {
        return Math.min(255, (int) v);
    }

    static float light(MapRegion[] near, int x, int z, int top) {
        int h = at(near, x, z), sum = 0;
        if (h == EMPTY) return 1;
        float shade = 0;
        for (int d = 1; d < SHADOW && h + d < top && shade < 1; d++) shade = Math.max(shade, at(near, x - Math.round(d * 0.8f), z - Math.round(d * 0.6f)) - (h + d));
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) sum += Math.max(0, Math.min(4, at(near, x + dx, z + dz) - h));
        return 1 - 0.33f * Math.min(1, shade) - Math.min(0.3f, sum / 100f);
    }

    static Built tile(MapRegion[] near, int tx, int tz, int shift) {
        int step = 1 << shift, n = TILE >> shift, w = n + 2, ox = tx * TILE, oz = tz * TILE, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        int[] top = new int[w * w];
        for (int z = -1; z <= n; z++) for (int x = -1; x <= n; x++) {
            boolean edge = x < 0 || z < 0 || x == n || z == n;
            int h = edge ? (x < 0 || x == n) && (z < 0 || z == n) ? EMPTY : below(near, ox, oz, x, z, n, shift) : mean(near, ox + (x << shift), oz + (z << shift), step);
            top[(z + 1) * w + x + 1] = h;
            if (h == EMPTY || edge) continue;
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        Quads out = new Quads();
        boolean[] done = new boolean[n * n];
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
            int h = top[(z + 1) * w + x + 1];
            if (h == EMPTY || done[z * n + x]) continue;
            int a = 1, b = 1;
            while (x + a < n && !done[z * n + x + a] && top[(z + 1) * w + x + a + 1] == h) a++;
            grow:
            for (; z + b < n; b++) for (int k = 0; k < a; k++) if (done[(z + b) * n + x + k] || top[(z + b + 1) * w + x + k + 1] != h) break grow;
            for (int j = 0; j < b; j++) for (int k = 0; k < a; k++) done[(z + j) * n + x + k] = true;
            int x0 = ox + (x << shift), z0 = oz + (z << shift), x1 = x0 + (a << shift), z1 = z0 + (b << shift);
            out.add(x0, h + 1, z0, x0, h + 1, z1, x1, h + 1, z1, x1, h + 1, z0, 0);
        }
        for (int s = 0; s < 4; s++) for (int u = 0; u < n; u++) for (int v = 0; v < n;) {
            int h = side(top, w, s, u, v, false), g = side(top, w, s, u, v, true), end = v + 1;
            if (h == EMPTY || g >= h) {
                v = end;
                continue;
            }
            while (end < n && side(top, w, s, u, end, false) == h && side(top, w, s, u, end, true) == g) end++;
            int bottom = g == EMPTY ? Math.min(h - 3, EDGE) : g + 1, f = u + (DX[s] + DZ[s] > 0 ? 1 : 0) << shift, v0 = v << shift, v1 = end << shift;
            low = Math.min(low, bottom);
            if (DX[s] != 0) out.add(ox + f, h + 1, oz + v0, ox + f, bottom, oz + v0, ox + f, bottom, oz + v1, ox + f, h + 1, oz + v1, s + 1);
            else out.add(ox + v0, h + 1, oz + f, ox + v0, bottom, oz + f, ox + v1, bottom, oz + f, ox + v1, h + 1, oz + f, s + 1);
            v = end;
        }
        return out.build(low, high + 1);
    }

    private static int side(int[] top, int w, int s, int u, int v, boolean next) {
        int x = DX[s] != 0 ? u : v, z = DX[s] != 0 ? v : u;
        if (next) {
            x += DX[s];
            z += DZ[s];
        }
        return top[(z + 1) * w + x + 1];
    }

    private static int mean(MapRegion[] near, int x0, int z0, int step) {
        int sum = 0, count = 0;
        for (int z = 0; z < step; z++) for (int x = 0; x < step; x++) {
            int h = at(near, x0 + x, z0 + z);
            if (h == EMPTY) continue;
            sum += h;
            count++;
        }
        return count * 2 < step * step ? EMPTY : Math.round(sum / (float) count);
    }

    private static int below(MapRegion[] near, int ox, int oz, int x, int z, int n, int shift) {
        int x0 = x < 0 ? -8 : x == n ? TILE : x << shift & ~7, z0 = z < 0 ? -8 : z == n ? TILE : z << shift & ~7, min = Integer.MAX_VALUE;
        for (int b = 0; b < 8; b++) for (int a = 0; a < 8; a++) {
            int h = at(near, ox + x0 + a, oz + z0 + b);
            if (h == EMPTY) return EMPTY;
            min = Math.min(min, h);
        }
        return min;
    }

    private static final class Quads {
        private final ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 16);
        private int count;

        void add(int x0, int y0, int z0, int x1, int y1, int z1, int x2, int y2, int z2, int x3, int y3, int z3, int side) {
            long p = bytes.reserve(32);
            put(p, x0, y0, z0, side);
            put(p + 8, x1, y1, z1, side);
            put(p + 16, x2, y2, z2, side);
            put(p + 24, x3, y3, z3, side);
            count++;
        }

        private static void put(long p, int x, int y, int z, int side) {
            MemoryUtil.memPutShort(p, (short) x);
            MemoryUtil.memPutShort(p + 2, (short) z);
            MemoryUtil.memPutShort(p + 4, (short) y);
            MemoryUtil.memPutShort(p + 6, (short) side);
        }

        Built build(int minY, int maxY) {
            ByteBufferBuilder.Result r = bytes.build();
            if (r == null) return new Built(bytes, null, 0, 0);
            return new Built(bytes, new MeshData(r, new MeshData.DrawState(FORMAT, count * 4, count * 6, VertexFormat.Mode.QUADS, VertexFormat.IndexType.least(count * 4))), minY, maxY);
        }
    }
}
