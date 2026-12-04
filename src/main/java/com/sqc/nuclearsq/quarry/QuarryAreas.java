package com.sqc.nuclearsq.quarry;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public class QuarryAreas extends SavedData {
    private static final String KEY = "nuclearsq_quarry_areas";
    private static final SavedData.Factory<QuarryAreas> FACTORY = new SavedData.Factory<>(QuarryAreas::new, QuarryAreas::load, null);

    private final Map<Long, int[]> areas = new HashMap<>();

    public static QuarryAreas get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public void put(BlockPos ctrl, BlockPos min, BlockPos max, int top) {
        int[] area = {min.getX(), min.getY(), min.getZ(), max.getX(), max.getZ(), top};
        int[] old = areas.put(ctrl.asLong(), area);
        if (old == null || !java.util.Arrays.equals(old, area)) setDirty();
    }

    public void remove(BlockPos ctrl) {
        if (areas.remove(ctrl.asLong()) != null) setDirty();
    }

    public boolean holds(ServerLevel level, BlockPos p) {
        boolean held = false;
        for (Iterator<Map.Entry<Long, int[]>> it = areas.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, int[]> e = it.next();
            int[] a = e.getValue();
            if (p.getX() < a[0] || p.getX() > a[3] || p.getZ() < a[2] || p.getZ() > a[4] || p.getY() < a[1] || p.getY() > a[5]) continue;
            BlockPos ctrl = BlockPos.of(e.getKey());
            if (!level.isLoaded(ctrl) || level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be && be.quarry() != null
                    && be.quarry().min() != null && be.quarry().min().getX() == a[0] && be.quarry().min().getZ() == a[2]) {
                held = true;
                continue;
            }
            it.remove();
            setDirty();
        }
        return held;
    }

    private static QuarryAreas load(CompoundTag tag, HolderLookup.Provider registries) {
        QuarryAreas q = new QuarryAreas();
        for (String k : tag.getAllKeys()) {
            int[] a = tag.getIntArray(k);
            if (a.length == 6) q.areas.put(Long.parseLong(k), a);
        }
        return q;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        areas.forEach((k, a) -> tag.putIntArray(Long.toString(k), a));
        return tag;
    }
}
