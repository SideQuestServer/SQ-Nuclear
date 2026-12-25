package com.sqc.nuclearsq.door;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class KeypadPins extends SavedData {
    private static final String KEY = "nuclearsq_keypad_pins";
    private static final SavedData.Factory<KeypadPins> FACTORY = new SavedData.Factory<>(KeypadPins::new, KeypadPins::load, null);

    private final Map<UUID, String> pins = new HashMap<>();

    public static KeypadPins get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    @Nullable
    public String pin(UUID id) {
        return pins.get(id);
    }

    public void put(UUID id, String pin) {
        if (pin.equals(pins.put(id, pin))) return;
        setDirty();
    }

    private static KeypadPins load(CompoundTag tag, HolderLookup.Provider reg) {
        KeypadPins p = new KeypadPins();
        for (String k : tag.getAllKeys()) {
            try {
                p.pins.put(UUID.fromString(k), tag.getString(k));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        pins.forEach((k, v) -> tag.putString(k.toString(), v));
        return tag;
    }
}
