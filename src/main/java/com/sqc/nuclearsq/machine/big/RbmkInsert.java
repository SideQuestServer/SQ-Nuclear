package com.sqc.nuclearsq.machine.big;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.reactor.FuelSort;
import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public record RbmkInsert(int kind, int fuel, FuelSort sort, boolean spent, boolean broken, int decay) {
    public static final int CELLS = 8;
    public static final int DECAY_TICKS = 12000;

    public static RbmkInsert fresh(int kind) {
        return new RbmkInsert(kind, 0, FuelSort.URANIUM, false, false, 0);
    }

    public boolean fuelKind() {
        return kind == RbmkCore.FUEL;
    }

    public boolean hot() {
        return decay > 0;
    }

    public RbmkInsert withDecay(int d) {
        return new RbmkInsert(kind, fuel, sort, spent, broken, Math.max(0, d));
    }

    public int coolSeconds() {
        return (decay + 19) / 20;
    }

    @Nullable
    public static RbmkInsert of(ItemStack st) {
        int k = RbmkCore.typeOf(st);
        if (k == RbmkCore.EMPTY) return null;
        int flags = st.getOrDefault(ModDataComponents.RBMK_STATE.get(), 0);
        int fuel = k == RbmkCore.FUEL ? Mth.clamp(st.getOrDefault(ModDataComponents.FUEL_CHARGE.get(), 0), 0, RbmkCore.FUEL_UNIT) : 0;
        String sort = st.get(ModDataComponents.FUEL_SORT.get());
        return new RbmkInsert(k, fuel, sort == null ? FuelSort.URANIUM : FuelSort.byId(sort), (flags & 1) != 0, (flags & 2) != 0,
                st.getOrDefault(ModDataComponents.RBMK_DECAY.get(), 0));
    }

    public ItemStack item() {
        ItemStack st = new ItemStack(RbmkCore.item(kind));
        if (fuel > 0) st.set(ModDataComponents.FUEL_CHARGE.get(), fuel);
        if (fuelKind() && sort != FuelSort.URANIUM && (fuel > 0 || spent)) st.set(ModDataComponents.FUEL_SORT.get(), sort.id);
        int flags = (spent ? 1 : 0) | (broken ? 2 : 0);
        if (flags != 0) st.set(ModDataComponents.RBMK_STATE.get(), flags);
        if (decay > 0) st.set(ModDataComponents.RBMK_DECAY.get(), decay);
        return st;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("kind", kind);
        t.putInt("fuel", fuel);
        t.putString("sort", sort.id);
        t.putBoolean("spent", spent);
        t.putBoolean("broken", broken);
        t.putInt("decay", decay);
        return t;
    }

    public static RbmkInsert load(CompoundTag t) {
        int k = Mth.clamp(t.getInt("kind"), RbmkCore.GRAPHITE, RbmkCore.SENSOR);
        return new RbmkInsert(k, Mth.clamp(t.getInt("fuel"), 0, RbmkCore.FUEL_UNIT), FuelSort.byId(t.getString("sort")), t.getBoolean("spent"),
                t.getBoolean("broken"), Math.max(0, t.getInt("decay")));
    }
}
