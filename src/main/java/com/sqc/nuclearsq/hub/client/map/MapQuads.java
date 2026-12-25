package com.sqc.nuclearsq.hub.client.map;

import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

final class MapQuads {
    static final VertexFormat FORMAT = VertexFormat.builder().add("Ground", VertexFormatElement.UV1).add("Rise", VertexFormatElement.UV2).add("Color", VertexFormatElement.COLOR).build();
    static final int BYTES = 48;
    static final float PLAIN = -1;

    private final ByteBufferBuilder bytes;
    private final float unit;
    private int count;
    float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;

    record Built(ByteBufferBuilder bytes, MeshData mesh, int size) implements AutoCloseable {
        @Override
        public void close() {
            if (mesh != null) mesh.close();
            bytes.close();
        }
    }

    MapQuads(int start, float unit) {
        bytes = new ByteBufferBuilder(start);
        this.unit = unit;
    }

    static float light(float nx, float ny, float nz) {
        float x = nx * nx, y = ny * ny, z = nz * nz, t = x + y + z;
        return t < 1e-4f ? 1 : (x * (nx > 0 ? 0.62f : 0.72f) + y * (ny > 0 ? 1 : 0.5f) + z * (nz > 0 ? 0.84f : 0.55f)) / t;
    }

    void add(float[] p, float[] uv, float dx, float dy, float dz, int rgb, float light) {
        long to = bytes.reserve(BYTES);
        int r = clamp((rgb >> 16 & 255) * light * 31 / 255), g = clamp((rgb >> 8 & 255) * light * 63 / 255, 63), b = clamp((rgb & 255) * light * 31 / 255), c = r << 11 | g << 5 | b;
        for (int k = 0; k < 4; k++, to += 12) {
            float x = p[k * 3] + dx, y = p[k * 3 + 1] + dy, z = p[k * 3 + 2] + dz;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
            int u = uv == null ? 65535 : Math.min(65534, Math.round(uv[k * 2] * 65536)), v = uv == null ? 65535 : Math.min(65534, Math.round(uv[k * 2 + 1] * 65536));
            MemoryUtil.memPutShort(to, (short) Math.round(x * unit));
            MemoryUtil.memPutShort(to + 2, (short) Math.round(z * unit));
            MemoryUtil.memPutShort(to + 4, (short) Math.round(y * unit));
            MemoryUtil.memPutShort(to + 6, (short) u);
            MemoryUtil.memPutByte(to + 8, (byte) v);
            MemoryUtil.memPutByte(to + 9, (byte) (v >> 8));
            MemoryUtil.memPutByte(to + 10, (byte) c);
            MemoryUtil.memPutByte(to + 11, (byte) (c >> 8));
        }
        count++;
    }

    private static int clamp(float v) {
        return clamp(v, 31);
    }

    private static int clamp(float v, int max) {
        return Math.max(0, Math.min(max, Math.round(v)));
    }

    Built build() {
        ByteBufferBuilder.Result r = bytes.build();
        if (r == null) return new Built(bytes, null, 0);
        return new Built(bytes, new MeshData(r, new MeshData.DrawState(FORMAT, count * 4, count * 6, VertexFormat.Mode.QUADS, VertexFormat.IndexType.least(count * 4))), count * BYTES);
    }
}
