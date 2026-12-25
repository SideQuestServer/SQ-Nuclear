package com.sqc.nuclearsq.tool;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public class BuildingStore extends SavedData {
    private static final String KEY = "nuclearsq_building_templates";
    private static final SavedData.Factory<BuildingStore> FACTORY = new SavedData.Factory<>(BuildingStore::new, BuildingStore::load, null);

    private final Map<UUID, BuildingTemplate> templates = new HashMap<>();

    public static BuildingStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    @Nullable
    public BuildingTemplate get(UUID id) {
        return templates.get(id);
    }

    public void put(UUID id, BuildingTemplate t) {
        templates.put(id, t);
        setDirty();
    }

    public void remove(UUID id) {
        if (templates.remove(id) != null) setDirty();
    }

    private static BuildingStore load(CompoundTag tag, HolderLookup.Provider registries) {
        BuildingStore s = new BuildingStore();
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (String k : tag.getAllKeys()) {
            BuildingTemplate t = BuildingTemplate.load(tag.getCompound(k), blocks);
            if (t != null) s.templates.put(UUID.fromString(k), t);
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        templates.forEach((id, t) -> tag.put(id.toString(), t.save()));
        return tag;
    }
}
