package com.sqc.nuclearsq.quarry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public class QuarryMarkers extends SavedData {
    private static final String KEY = "nuclearsq_quarry_markers";
    private static final SavedData.Factory<QuarryMarkers> FACTORY = new SavedData.Factory<>(QuarryMarkers::new, QuarryMarkers::load, null);

    private final Set<Long> markers = new HashSet<>();

    public static QuarryMarkers get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public void add(BlockPos p) {
        if (markers.add(p.asLong())) setDirty();
    }

    public void remove(BlockPos p) {
        if (markers.remove(p.asLong())) setDirty();
    }

    public boolean has(BlockPos p) {
        return markers.contains(p.asLong());
    }

    public List<BlockPos> all() {
        List<BlockPos> out = new ArrayList<>();
        for (long l : markers) out.add(BlockPos.of(l));
        return out;
    }

    public List<BlockPos> onLine(BlockPos from, boolean alongX) {
        List<BlockPos> out = new ArrayList<>();
        for (long l : markers) {
            BlockPos p = BlockPos.of(l);
            if (p.equals(from) || p.getY() != from.getY()) continue;
            if (alongX ? p.getZ() == from.getZ() && Math.abs(p.getX() - from.getX()) >= 2 : p.getX() == from.getX() && Math.abs(p.getZ() - from.getZ()) >= 2) out.add(p);
        }
        out.sort(java.util.Comparator.comparingInt(p -> Math.abs(p.getX() - from.getX()) + Math.abs(p.getZ() - from.getZ())));
        return out;
    }

    private static QuarryMarkers load(CompoundTag tag, HolderLookup.Provider registries) {
        QuarryMarkers m = new QuarryMarkers();
        for (long l : tag.getLongArray("markers")) m.markers.add(l);
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("markers", markers.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
}
