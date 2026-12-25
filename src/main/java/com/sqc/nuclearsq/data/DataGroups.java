package com.sqc.nuclearsq.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class DataGroups extends SavedData {
    public static final int MAX_NAME = 24;
    private static final String KEY = "nuclearsq_data_groups";
    private static final SavedData.Factory<DataGroups> FACTORY = new SavedData.Factory<>(DataGroups::new, DataGroups::load, null);

    private final Map<Long, String> names = new HashMap<>();

    public static DataGroups get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public static String of(Level level, BlockPos pos) {
        return level instanceof ServerLevel sl ? get(sl).names.getOrDefault(pos.asLong(), "") : "";
    }

    public static String clean(String name) {
        String s = StringUtil.filterText(name).strip();
        return s.length() > MAX_NAME ? s.substring(0, MAX_NAME).strip() : s;
    }

    public static void set(ServerLevel level, BlockPos terminal, String old, String name, Set<BlockPos> members, @Nullable ServerPlayer player) {
        DataGroups g = get(level);
        String to = clean(name);
        g.names.keySet().removeIf(l -> ChunkGuard.loaded(level, BlockPos.of(l)) && DataSources.at(level, BlockPos.of(l)) == null);
        for (DataSource s : DataNet.scan(level, terminal)) {
            long at = s.pos().asLong();
            boolean in = members.contains(s.pos());
            if (!in && (old.isEmpty() || !old.equals(g.names.get(at))) || player != null && !s.mayControl(player)) continue;
            if (in && !to.isEmpty()) g.names.put(at, to);
            else g.names.remove(at);
        }
        g.setDirty();
    }

    public static void move(ServerLevel level, Map<Long, Long> to) {
        DataGroups g = get(level);
        Map<Long, String> moved = new HashMap<>();
        to.forEach((a, b) -> {
            String name = g.names.remove(a);
            if (name != null) moved.put(b, name);
        });
        if (moved.isEmpty()) return;
        g.names.putAll(moved);
        g.setDirty();
    }

    public static DataGroups load(CompoundTag tag, HolderLookup.Provider reg) {
        DataGroups g = new DataGroups();
        for (String k : tag.getAllKeys()) {
            if (tag.contains(k, Tag.TAG_LONG_ARRAY)) for (long l : tag.getLongArray(k)) g.names.put(l, k);
        }
        return g;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        Map<String, List<Long>> by = new HashMap<>();
        names.forEach((at, name) -> by.computeIfAbsent(name, k -> new ArrayList<>()).add(at));
        by.forEach((name, at) -> tag.put(name, new LongArrayTag(at)));
        return tag;
    }
}
