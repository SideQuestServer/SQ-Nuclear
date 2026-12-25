package com.sqc.nuclearsq.hub.client.map;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

final class MapRegion {
    static final int SIZE = 512, TILE = 128, TILES = SIZE / TILE, AREA = SIZE * SIZE;
    static final short EMPTY = Short.MIN_VALUE;
    static final int WATER = 1 << 24;
    private static final int MAGIC = 0x4E534D31, BYTES = 4 + AREA * 6;

    final int rx, rz;
    final short[] height = new short[AREA];
    final int[] color = new int[AREA];
    final int[] version = new int[TILES * TILES];
    volatile boolean loaded, dirty;
    int changes;
    long used;

    MapRegion(int rx, int rz) {
        this.rx = rx;
        this.rz = rz;
        Arrays.fill(height, EMPTY);
    }

    void touch(int x, int z) {
        version[z / TILE * TILES + x / TILE]++;
        changes++;
    }

    void merge(MapRegion disk) {
        if (disk != null) for (int i = 0; i < AREA; i++) {
            if (height[i] != EMPTY || disk.height[i] == EMPTY) continue;
            color[i] = disk.color[i];
            height[i] = disk.height[i];
        }
        for (int i = 0; i < version.length; i++) version[i]++;
        changes++;
        loaded = true;
    }

    synchronized void write(Path file) throws IOException {
        dirty = false;
        byte[] raw = new byte[BYTES];
        ByteBuffer.wrap(raw).putInt(MAGIC);
        int last = 0;
        int[] prev = new int[4];
        for (int i = 0; i < AREA; i++) {
            int h = height[i], d = h - last;
            last = h;
            raw[4 + i] = (byte) (d >> 8);
            raw[4 + AREA + i] = (byte) d;
            for (int k = 0; k < 4; k++) {
                int c = color[i] >> k * 8 & 255;
                raw[4 + AREA * (2 + k) + i] = (byte) (c - prev[k]);
                prev[k] = c;
            }
        }
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.createDirectories(file.getParent());
        Deflater deflater = new Deflater(5);
        try (var out = new DeflaterOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)), deflater, 8192)) {
            out.write(raw);
        } finally {
            deflater.end();
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    static MapRegion read(Path file, int rx, int rz) throws IOException {
        byte[] raw;
        try (var in = new InflaterInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            raw = in.readNBytes(BYTES);
        }
        if (raw.length != BYTES || ByteBuffer.wrap(raw).getInt() != MAGIC) throw new IOException("bad map file " + file);
        MapRegion r = new MapRegion(rx, rz);
        int last = 0;
        int[] prev = new int[4];
        for (int i = 0; i < AREA; i++) {
            last = (short) (last + (raw[4 + i] << 8 | raw[4 + AREA + i] & 255));
            r.height[i] = (short) last;
            int c = 0;
            for (int k = 0; k < 4; k++) {
                prev[k] = prev[k] + raw[4 + AREA * (2 + k) + i] & 255;
                c |= prev[k] << k * 8;
            }
            r.color[i] = c;
        }
        return r;
    }
}
