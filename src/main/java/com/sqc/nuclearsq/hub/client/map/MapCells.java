package com.sqc.nuclearsq.hub.client.map;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.conveyor.ConveyorBlockEntity;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

final class MapCells {
    static final int CHUNKS = 32, COUNT = CHUNKS * CHUNKS, PLACE = (1 << 20) - 1, SURFACE = 1 << 26;
    private static final int MAGIC = 0x4E534432, NONE = Integer.MIN_VALUE;

    record Look(BlockState state, int tint, int conn, int post, int filters, int belt, BlockState camo) {
        static Look of(BlockState state) {
            return new Look(state, NONE, NONE, NONE, NONE, NONE, null);
        }

        static Look of(BlockState state, int tint, ModelData d) {
            return new Look(state, tint, or(d.get(ConduitBlockEntity.CONN)), or(d.get(ConduitBlockEntity.POST)), or(d.get(ConduitBlockEntity.FILTERS)),
                    or(d.get(ConveyorBlockEntity.LOOK)), d.get(ConduitBlockEntity.CAMO));
        }

        private static int or(Integer i) {
            return i == null ? NONE : i;
        }

        boolean tinted() {
            return tint != NONE;
        }

        ModelData data() {
            ModelData.Builder b = ModelData.builder();
            if (conn != NONE) b.with(ConduitBlockEntity.CONN, conn);
            if (post != NONE) b.with(ConduitBlockEntity.POST, post);
            if (filters != NONE) b.with(ConduitBlockEntity.FILTERS, filters);
            if (belt != NONE) b.with(ConveyorBlockEntity.LOOK, belt);
            if (camo != null) b.with(ConduitBlockEntity.CAMO, camo);
            return b.build();
        }

        CompoundTag save() {
            CompoundTag c = new CompoundTag();
            c.put("state", NbtUtils.writeBlockState(state));
            int[] v = {tint, conn, post, filters, belt};
            if (Arrays.stream(v).anyMatch(i -> i != NONE)) c.putIntArray("look", v);
            if (camo != null) c.put("camo", NbtUtils.writeBlockState(camo));
            return c;
        }

        static Look load(CompoundTag c) {
            BlockState s = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), c.getCompound("state"));
            int[] v = c.getIntArray("look");
            if (v.length != 5) return of(s);
            return new Look(s, v[0], v[1], v[2], v[3], v[4], c.contains("camo") ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), c.getCompound("camo")) : null);
        }
    }

    record Chunk(int[] at, short[] what, Look[] looks, ResourceLocation[] biomes) {
        boolean same(Chunk c) {
            return c != null && Arrays.equals(at, c.at) && Arrays.equals(what, c.what) && Arrays.equals(looks, c.looks) && Arrays.equals(biomes, c.biomes);
        }
    }

    final int rx, rz, minY;
    final Chunk[] chunks = new Chunk[COUNT];
    final int[] version = new int[MapRegion.TILES * MapRegion.TILES];
    volatile boolean loaded, dirty;
    long used;

    MapCells(int rx, int rz, int minY) {
        this.rx = rx;
        this.rz = rz;
        this.minY = minY;
    }

    void put(int cx, int cz, Chunk c) {
        int i = (cz & 31) * CHUNKS + (cx & 31);
        if (c.same(chunks[i])) return;
        chunks[i] = c;
        dirty = true;
        version[(cz & 31) / 8 * MapRegion.TILES + (cx & 31) / 8]++;
    }

    boolean any(int tile) {
        int x0 = tile % MapRegion.TILES * 8, z0 = tile / MapRegion.TILES * 8;
        for (int i = 0; i < 64; i++) if (chunks[(z0 + (i >> 3)) * CHUNKS + x0 + (i & 7)] != null) return true;
        return false;
    }

    void merge(MapCells disk) {
        if (disk != null && disk.minY == minY) for (int i = 0; i < COUNT; i++) if (chunks[i] == null) chunks[i] = disk.chunks[i];
        for (int i = 0; i < version.length; i++) version[i]++;
        loaded = true;
    }

    static Holder<Biome> biome(Registry<Biome> all, ResourceLocation id) {
        return all.getHolder(id).<Holder<Biome>>map(Function.identity()).orElse(null);
    }

    synchronized void write(Path file) throws IOException {
        dirty = false;
        Chunk[] now = chunks.clone();
        Map<Look, Integer> looks = new LinkedHashMap<>();
        Map<ResourceLocation, Integer> biomes = new LinkedHashMap<>();
        for (Chunk c : now) if (c != null) {
            for (Look l : c.looks) looks.putIfAbsent(l, looks.size());
            for (ResourceLocation b : c.biomes) biomes.putIfAbsent(b, biomes.size());
        }
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.createDirectories(file.getParent());
        Deflater deflater = new Deflater(5);
        try (var out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(tmp), deflater, 8192), 1 << 16))) {
            out.writeInt(MAGIC);
            out.writeInt(minY);
            out.writeInt(looks.size());
            for (Look l : looks.keySet()) NbtIo.write(l.save(), out);
            out.writeInt(biomes.size());
            for (ResourceLocation b : biomes.keySet()) out.writeUTF(b.toString());
            for (Chunk c : now) {
                out.writeInt(c == null ? -1 : c.at.length);
                if (c == null) continue;
                for (ResourceLocation b : c.biomes) number(out, biomes.get(b));
                int last = 0;
                for (int v : c.at) {
                    number(out, (v & PLACE) - last);
                    last = v & PLACE;
                }
                for (int v : c.at) out.writeByte(v >>> 20);
                for (short w : c.what) number(out, looks.get(c.looks[w]));
            }
        } finally {
            deflater.end();
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    static MapCells read(Path file, int rx, int rz) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file)), 1 << 16))) {
            if (in.readInt() != MAGIC) throw new IOException("bad map file " + file);
            MapCells r = new MapCells(rx, rz, in.readInt());
            Look[] looks = new Look[in.readInt()];
            for (int i = 0; i < looks.length; i++) looks[i] = Look.load(NbtIo.read(in));
            ResourceLocation[] biomes = new ResourceLocation[in.readInt()];
            for (int i = 0; i < biomes.length; i++) biomes[i] = ResourceLocation.parse(in.readUTF());
            int[] local = new int[looks.length];
            for (int k = 0; k < COUNT; k++) {
                int n = in.readInt();
                if (n < 0) continue;
                ResourceLocation[] b = new ResourceLocation[16];
                for (int i = 0; i < 16; i++) b[i] = biomes[number(in)];
                int[] at = new int[n];
                int last = 0;
                for (int i = 0; i < n; i++) at[i] = last += number(in);
                for (int i = 0; i < n; i++) at[i] |= in.readUnsignedByte() << 20;
                short[] what = new short[n];
                List<Look> own = new ArrayList<>();
                Arrays.fill(local, -1);
                for (int i = 0; i < n; i++) {
                    int l = number(in);
                    if (local[l] < 0) {
                        local[l] = own.size();
                        own.add(looks[l]);
                    }
                    what[i] = (short) local[l];
                }
                r.chunks[k] = new Chunk(at, what, own.toArray(new Look[0]), b);
            }
            return r;
        } catch (IndexOutOfBoundsException | NegativeArraySizeException e) {
            throw new IOException("bad map file " + file, e);
        }
    }

    private static void number(DataOutputStream out, int v) throws IOException {
        while ((v & ~127) != 0) {
            out.writeByte(v & 127 | 128);
            v >>>= 7;
        }
        out.writeByte(v);
    }

    private static int number(DataInputStream in) throws IOException {
        int v = 0;
        for (int s = 0; s < 35; s += 7) {
            int b = in.readUnsignedByte();
            v |= (b & 127) << s;
            if (b < 128) return v;
        }
        throw new IOException("bad number");
    }
}
