package com.sqc.nuclearsq.hub.client.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.sqc.nuclearsq.NuclearSQ;

import it.unimi.dsi.fastutil.longs.Long2LongLinkedOpenHashMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class MapStore {
    private static final long BUDGET_NS = 1_000_000, KEEP_MS = 30_000;
    private static final int SAVE_EVERY = 1200, RESCAN = 7, MAX_DEPTH = 20, SETTLE = 10, MAX_SCANS = 4, DEEP = 4;
    private static final Pattern FILE = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.map");

    private static final Map<Long, MapRegion> REGIONS = new HashMap<>();
    private static final Set<Long> KNOWN = new HashSet<>();
    private static final Map<Long, String> PLANTS = new HashMap<>();
    private static final Map<Long, MapCells> CELLS = new HashMap<>();
    private static final Long2LongLinkedOpenHashMap QUEUE = new Long2LongLinkedOpenHashMap();
    private static ClientLevel level;
    private static Path dir;
    private static boolean plantsDirty;
    private static int ticks, scan, pass, scans, views;

    private MapStore() {}

    static long key(int x, int z) {
        return ChunkPos.asLong(x, z);
    }

    static Set<Long> known() {
        return KNOWN;
    }

    static MapRegion loaded(int rx, int rz) {
        MapRegion r = REGIONS.get(key(rx, rz));
        return r != null && r.loaded ? r : null;
    }

    static MapRegion region(int rx, int rz) {
        long k = key(rx, rz);
        MapRegion r = REGIONS.get(k);
        if (r == null) {
            REGIONS.put(k, r = new MapRegion(rx, rz));
            if (KNOWN.add(k)) r.loaded = true;
            else load(r);
        }
        r.used = Util.getMillis();
        return r;
    }

    private static void load(MapRegion r) {
        Path file = file(r);
        Util.ioPool().execute(() -> {
            MapRegion disk = null;
            try {
                if (Files.exists(file)) disk = MapRegion.read(file, r.rx, r.rz);
            } catch (IOException e) {
                NuclearSQ.LOGGER.warn("Map region could not be read", e);
            }
            MapRegion found = disk;
            Minecraft.getInstance().execute(() -> r.merge(found));
        });
    }

    static MapCells cells(int rx, int rz) {
        MapCells c = CELLS.computeIfAbsent(key(rx, rz), k -> {
            MapCells made = new MapCells(rx, rz, level.getMinBuildHeight());
            Path file = file(made);
            Util.ioPool().execute(() -> {
                MapCells disk = null;
                try {
                    if (Files.exists(file)) disk = MapCells.read(file, rx, rz);
                } catch (IOException | RuntimeException e) {
                    NuclearSQ.LOGGER.warn("Map detail could not be read", e);
                }
                MapCells found = disk;
                Minecraft.getInstance().execute(() -> made.merge(found));
            });
            return made;
        });
        c.used = Util.getMillis();
        return c;
    }

    static Registry<Biome> biomes() {
        return level.registryAccess().registryOrThrow(Registries.BIOME);
    }

    static void open() {
        views++;
        Minecraft mc = Minecraft.getInstance();
        if (level == null || mc.player == null) return;
        ChunkPos me = mc.player.chunkPosition();
        for (int r = 0; r <= RESCAN; r++) for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) if (Math.max(Math.abs(x), Math.abs(z)) == r) QUEUE.putIfAbsent(key(me.x + x, me.z + z), ticks);
    }

    static void shut() {
        views--;
    }

    private static Path file(MapCells c) {
        return dir.resolve("d." + c.rx + "." + c.rz + ".map");
    }

    private static Path file(MapRegion r) {
        return dir.resolve("r." + r.rx + "." + r.rz + ".map");
    }

    public static int height(double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        MapRegion r = loaded(bx >> 9, bz >> 9);
        return r == null ? MapRegion.EMPTY : r.height[(bz & 511) * 512 + (bx & 511)];
    }

    public static boolean visited(double x, double z) {
        return KNOWN.contains(key((int) Math.floor(x) >> 9, (int) Math.floor(z) >> 9));
    }

    public static int[] bounds() {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (long k : KNOWN) {
            int x = ChunkPos.getX(k), z = ChunkPos.getZ(k);
            MapRegion r = loaded(x, z);
            if (r != null) for (int i = 0; i < 1024; i++) {
                if (r.height[(i >> 5) * 16 * 512 + (i & 31) * 16] != MapRegion.EMPTY) grow(b, x * 512 + (i & 31) * 16, z * 512 + (i >> 5) * 16, 16);
            }
            else grow(b, x * 512, z * 512, 512);
        }
        return b[0] > b[2] ? null : b;
    }

    private static void grow(int[] b, int x, int z, int size) {
        b[0] = Math.min(b[0], x);
        b[1] = Math.min(b[1], z);
        b[2] = Math.max(b[2], x + size);
        b[3] = Math.max(b[3], z + size);
    }

    public static Map<Long, String> plants() {
        return PLANTS;
    }

    public static void plants(ListTag list) {
        if (level == null) return;
        String dim = level.dimension().location().toString();
        Map<Long, String> now = new HashMap<>();
        for (Tag t : list) {
            CompoundTag c = (CompoundTag) t;
            if (c.getString("dim").equals(dim)) now.put(c.getLong("at"), c.getString("id"));
        }
        plantsDirty |= PLANTS.keySet().removeIf(k -> !now.containsKey(k) && level.getChunkSource().hasChunk(BlockPos.getX(k) >> 4, BlockPos.getZ(k) >> 4));
        now.forEach((k, v) -> plantsDirty |= !v.equals(PLANTS.put(k, v)));
    }

    private static void use(ClientLevel to) {
        if (to == level) return;
        close();
        level = to;
        if (to == null) return;
        Minecraft mc = Minecraft.getInstance();
        Path root = mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().resolve("nuclearsq_map")
                : mc.gameDirectory.toPath().resolve("nuclearsq_map").resolve(mc.getCurrentServer() == null ? "server" : java.util.UUID.nameUUIDFromBytes(mc.getCurrentServer().ip.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
        dir = root.resolve(to.dimension().location().toString().replaceAll("[^A-Za-z0-9.-]", "_"));
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> files = Files.list(dir)) {
            files.forEach(f -> {
                Matcher m = FILE.matcher(f.getFileName().toString());
                if (m.matches()) KNOWN.add(key(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))));
            });
            Path plants = dir.resolve("plants.dat");
            CompoundTag c = Files.exists(plants) ? NbtIo.read(plants) : null;
            if (c != null) for (String k : c.getAllKeys()) PLANTS.put(Long.parseLong(k), c.getString(k));
            MapThings.load(dir.resolve("things.dat"));
        } catch (IOException | RuntimeException e) {
            NuclearSQ.LOGGER.warn("Map could not be listed", e);
        }
    }

    private static void close() {
        save();
        REGIONS.clear();
        CELLS.clear();
        MapThings.clear();
        KNOWN.clear();
        PLANTS.clear();
        QUEUE.clear();
        MapColors.clear();
        level = null;
        dir = null;
    }

    private static void save() {
        for (MapRegion r : REGIONS.values()) if (r.dirty && r.loaded) {
            Path file = file(r);
            Util.ioPool().execute(() -> {
                try {
                    r.write(file);
                } catch (IOException e) {
                    NuclearSQ.LOGGER.warn("Map region could not be saved", e);
                }
            });
        }
        for (MapCells c : CELLS.values()) if (c.dirty && c.loaded) {
            Path file = file(c);
            Util.ioPool().execute(() -> {
                try {
                    c.write(file);
                } catch (IOException e) {
                    NuclearSQ.LOGGER.warn("Map detail could not be saved", e);
                }
            });
        }
        if (dir == null) return;
        try {
            MapThings.save(dir.resolve("things.dat"));
        } catch (IOException e) {
            NuclearSQ.LOGGER.warn("Map machines could not be saved", e);
        }
        if (!plantsDirty) return;
        plantsDirty = false;
        CompoundTag c = new CompoundTag();
        PLANTS.forEach((k, v) -> c.putString(Long.toString(k), v));
        try {
            Files.createDirectories(dir);
            NbtIo.write(c, dir.resolve("plants.dat"));
        } catch (IOException e) {
            NuclearSQ.LOGGER.warn("Map plants could not be saved", e);
        }
    }

    @SubscribeEvent
    public static void onChunk(ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ClientLevel l)) return;
        use(l);
        ChunkPos p = e.getChunk().getPos();
        settle(p.x, p.z);
        int[][] near = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] n : near) if (l.getChunkSource().hasChunk(p.x + n[0], p.z + n[1])) settle(p.x + n[0], p.z + n[1]);
    }

    private static void settle(int x, int z) {
        QUEUE.putAndMoveToLast(key(x, z), ticks + SETTLE);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        close();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        use(mc.level);
        long end = System.nanoTime() + BUDGET_NS;
        ChunkPos me = mc.player.chunkPosition();
        ticks++;
        if (QUEUE.isEmpty() && ticks % 2 == 0) {
            int side = RESCAN * 2 + 1;
            scan = (scan + 1) % (side * side);
            if (scan == 0) pass++;
            capture(me.x + scan % side - RESCAN, me.z + scan / side - RESCAN, views > 0 || pass % DEEP == 0, true);
        }
        while (!QUEUE.isEmpty() && scans < MAX_SCANS && System.nanoTime() < end && QUEUE.get(QUEUE.firstLongKey()) <= ticks) {
            long k = QUEUE.firstLongKey();
            QUEUE.removeFirstLong();
            capture(ChunkPos.getX(k), ChunkPos.getZ(k), true, false);
        }
        if (level.getGameTime() % SAVE_EVERY != 0) return;
        save();
        long old = Util.getMillis() - KEEP_MS;
        for (Iterator<MapRegion> it = REGIONS.values().iterator(); it.hasNext();) {
            MapRegion r = it.next();
            if (r.loaded && !r.dirty && r.used < old) it.remove();
        }
        CELLS.values().removeIf(c -> c.loaded && !c.dirty && c.used < old);
    }

    private static void capture(int x, int z, boolean deep, boolean settled) {
        if (!(level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk c) || c.isEmpty()) return;
        boolean changed = capture(c);
        MapThings.scan(level, c, settled);
        if (!deep && !changed) return;
        ClientLevel in = level;
        MapScan snapshot = new MapScan(level, c);
        MapCells cells = cells(x >> 5, z >> 5);
        scans++;
        Util.backgroundExecutor().execute(() -> {
            MapCells.Chunk found = null;
            try {
                found = snapshot.run();
            } catch (RuntimeException e) {
                NuclearSQ.LOGGER.warn("Map chunk could not be read", e);
            }
            MapCells.Chunk made = found;
            Minecraft.getInstance().execute(() -> {
                scans--;
                if (made != null && in == level) cells.put(x, z, made);
            });
        });
    }

    private static boolean capture(LevelChunk chunk) {
        ChunkPos cp = chunk.getPos();
        MapRegion r = region(cp.x >> 5, cp.z >> 5);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int min = level.getMinBuildHeight();
        boolean ceiling = level.dimensionType().hasCeiling(), changed = false;
        for (int i = 0; i < 256; i++) {
            int x = cp.getMinBlockX() + (i & 15), z = cp.getMinBlockZ() + (i >> 4), y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (ceiling) {
                y = Math.min(y, min + level.dimensionType().logicalHeight() - 1);
                while (y > min && MapScan.shown(chunk.getBlockState(pos.set(x, y, z))) != null) y--;
            }
            int cover = -1;
            float part = 0;
            BlockState s = null;
            for (; y >= min; y--) {
                s = chunk.getBlockState(pos.set(x, y, z));
                if (MapScan.shown(s) == null) continue;
                if (!s.getFluidState().isEmpty() || !s.getCollisionShape(level, pos).isEmpty()) break;
                if (cover >= 0) continue;
                VoxelShape shape = s.getShape(level, pos);
                cover = MapColors.of(s, level, pos);
                part = !shape.isEmpty() && shape.bounds().getXsize() > 0.99 && shape.bounds().getZsize() > 0.99 ? 1 : 0.35f;
            }
            if (y < min) continue;
            int c, at = y;
            if (s.getFluidState().is(FluidTags.WATER)) {
                int depth = 0;
                while (depth < MAX_DEPTH && y > min && !(s = chunk.getBlockState(pos.set(x, --y, z))).getFluidState().isEmpty()) depth++;
                int water = MapColors.multiply(BiomeColors.getAverageWaterColor(level, pos.set(x, at, z)), 0xD1D1D1);
                c = MapColors.mix(s.isAir() ? water : MapColors.of(s, level, pos.set(x, y, z)), water, 0.55f + 0.035f * Math.min(depth, 10)) | MapRegion.WATER;
            } else c = MapColors.of(s, level, pos);
            if (cover >= 0) c = MapColors.mix(c & 0xFFFFFF, cover, part);
            int j = (z & 511) * 512 + (x & 511);
            if (r.height[j] == at && r.color[j] == c) continue;
            r.height[j] = (short) at;
            r.color[j] = c;
            changed = true;
        }
        if (!changed) return false;
        r.dirty = true;
        r.touch(cp.getMinBlockX() & 511, cp.getMinBlockZ() & 511);
        return true;
    }
}
