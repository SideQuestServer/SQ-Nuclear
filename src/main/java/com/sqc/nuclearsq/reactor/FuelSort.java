package com.sqc.nuclearsq.reactor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum FuelSort {
    URANIUM("uranium", 1f, 1f, 1f, 1f, 1, "uranium_core_sqc", "spent_fuel_sqc"),
    NATURAL("natural_uranium", 0.6f, 0.8f, 0.4f, 1f, 1, "natural_uranium_core_sqc", "spent_natural_fuel_sqc"),
    REPROCESSED("reprocessed_uranium", 0.9f, 1f, 0.9f, 1f, 1, "reprocessed_uranium_core_sqc", "spent_fuel_sqc"),
    BORON("boron_uranium", 0.9f, 0.9f, 1.4f, 1f, 1, "boron_uranium_core_sqc", "spent_fuel_sqc"),
    THORIUM("thorium", 0.8f, 0.9f, 1.8f, 0.8f, 1, "thorium_core_sqc", "spent_thorium_fuel_sqc"),
    HALEU("haleu", 1.2f, 1.2f, 1.5f, 1.1f, 2, "haleu_core_sqc", "spent_fuel_sqc"),
    MOX("mox", 1.3f, 1.15f, 1.2f, 1f, 1, "mox_core_sqc", "spent_mox_fuel_sqc");

    public static final int CORES_PER_HULL = 15, RODS_PER_HULL = 9;
    public static final float WEAK_CONTROL = 0.2f;

    public final String id;
    public final float power, heat, runtime, xenon;
    public final int minTier;
    private final String core, spent;

    FuelSort(String id, float power, float heat, float runtime, float xenon, int minTier, String core, String spent) {
        this.id = id;
        this.power = power;
        this.heat = heat;
        this.runtime = runtime;
        this.xenon = xenon;
        this.minTier = minTier;
        this.core = core;
        this.spent = spent;
    }

    public boolean needsHeavyWater() {
        return this == NATURAL;
    }

    public boolean weakControl() {
        return this == MOX;
    }

    public Item core() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nuclearsq", core));
    }

    public Item spent() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nuclearsq", spent));
    }

    public String key() {
        return "fuel_sort.nuclearsq." + id;
    }

    public static FuelSort byId(String id) {
        for (FuelSort s : values()) if (s.id.equals(id)) return s;
        return URANIUM;
    }

    public static FuelSort ofCore(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (FuelSort s : values()) if (stack.is(s.core())) return s;
        return null;
    }

    public static boolean simpleRod(ItemStack stack) {
        return !stack.isEmpty() && stack.is(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nuclearsq", "fuel_rod_sqc")));
    }
}
