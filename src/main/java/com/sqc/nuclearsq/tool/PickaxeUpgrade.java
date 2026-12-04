package com.sqc.nuclearsq.tool;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public enum PickaxeUpgrade {
    VEIN("vein", 3),
    FORTUNE("fortune", 3),
    SPEED("speed", 3),
    MAGNET("magnet", 1),
    AREA("area", 1);

    private static final String[] ROMAN = {"I", "II", "III"};

    public final String id;
    public final int max;

    PickaxeUpgrade(String id, int max) {
        this.id = id;
        this.max = max;
    }

    public String itemId() {
        return itemId(1);
    }

    public String itemId(int tier) {
        return tier <= 1 ? "pickaxe_upgrade_" + id + "_sqc" : "pickaxe_upgrade_" + id + "_" + tier + "_sqc";
    }

    public static String roman(int tier) {
        return tier >= 1 && tier <= ROMAN.length ? ROMAN[tier - 1] : String.valueOf(tier);
    }

    public int level(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : Math.min(max, data.copyTag().getInt("sq_" + id));
    }

    public void set(ItemStack stack, int level) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("sq_" + id, level));
    }
}
