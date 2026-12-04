package com.sqc.nuclearsq.portal;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class PortalNetwork extends SavedData {
    public static final int SYMBOLS = 36, LENGTH = 5;
    private static final String NAME = "nuclearsq_portals";
    public static final long TUNNEL = encode(new int[] {0, 1, 2, 3, 4});
    public static final long METEOR = encode(new int[] {31, 32, 33, 34, 35});
    private final Map<Long, GlobalPos> portals = new HashMap<>();
    private final Map<ResourceKey<Level>, GlobalPos> bases = new HashMap<>();

    public static PortalNetwork get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PortalNetwork::new, PortalNetwork::load, null), NAME);
    }

    private static PortalNetwork load(CompoundTag tag, HolderLookup.Provider reg) {
        PortalNetwork n = new PortalNetwork();
        ListTag list = tag.getList("portals", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(e.getString("dim"));
            if (dim == null || !validCode(e.getLong("code")) || fixed(e.getLong("code"))) continue;
            n.portals.put(e.getLong("code"), GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(e.getLong("pos"))));
        }
        ResourceLocation bd = tag.contains("base_dim") ? ResourceLocation.tryParse(tag.getString("base_dim")) : null;
        if (bd != null) n.putBase(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, bd), BlockPos.of(tag.getLong("base_pos"))));
        ListTag bl = tag.getList("bases", Tag.TAG_COMPOUND);
        for (int i = 0; i < bl.size(); i++) {
            CompoundTag e = bl.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(e.getString("dim"));
            if (dim != null) n.putBase(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(e.getLong("pos"))));
        }
        return n;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, GlobalPos> e : portals.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putLong("code", e.getKey());
            c.putString("dim", e.getValue().dimension().location().toString());
            c.putLong("pos", e.getValue().pos().asLong());
            list.add(c);
        }
        tag.put("portals", list);
        ListTag bl = new ListTag();
        for (GlobalPos b : bases.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("dim", b.dimension().location().toString());
            c.putLong("pos", b.pos().asLong());
            bl.add(c);
        }
        tag.put("bases", bl);
        return tag;
    }

    public static long encode(int[] s) {
        long code = 0;
        for (int i = LENGTH - 1; i >= 0; i--) code = code * SYMBOLS + s[i];
        return code;
    }

    public static int[] decode(long code) {
        int[] s = new int[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            s[i] = (int) (code % SYMBOLS);
            code /= SYMBOLS;
        }
        return s;
    }

    public static final long CODES = (long) Math.pow(SYMBOLS, LENGTH);

    public static boolean fixed(long code) {
        return code == TUNNEL || code == METEOR;
    }

    public static boolean validCode(long code) {
        return code >= 0 && code < CODES && valid(decode(code));
    }

    public static boolean valid(int[] s) {
        if (s == null || s.length != LENGTH) return false;
        boolean[] seen = new boolean[SYMBOLS];
        for (int v : s) {
            if (v < 0 || v >= SYMBOLS || seen[v]) return false;
            seen[v] = true;
        }
        return true;
    }

    public long assign(GlobalPos at, RandomSource rnd) {
        while (true) {
            int[] s = new int[LENGTH];
            boolean[] used = new boolean[SYMBOLS];
            for (int i = 0; i < LENGTH; i++) {
                int v;
                do v = rnd.nextInt(SYMBOLS); while (used[v]);
                used[v] = true;
                s[i] = v;
            }
            long code = encode(s);
            if (!fixed(code) && !portals.containsKey(code)) {
                portals.put(code, at);
                setDirty();
                return code;
            }
        }
    }

    public void put(long code, GlobalPos at) {
        if (!at.equals(portals.get(code))) {
            portals.put(code, at);
            setDirty();
        }
    }

    public void remove(long code, GlobalPos at) {
        if (at.equals(portals.get(code))) {
            portals.remove(code);
            setDirty();
        }
    }

    @Nullable
    public GlobalPos find(long code) {
        return portals.get(code);
    }

    @Nullable
    public GlobalPos base(ResourceKey<Level> dim) {
        return bases.get(dim);
    }

    private void putBase(GlobalPos at) {
        bases.put(at.dimension(), at);
    }

    public void setBase(GlobalPos at) {
        putBase(at);
        setDirty();
    }
}
