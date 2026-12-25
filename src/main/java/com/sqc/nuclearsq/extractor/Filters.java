package com.sqc.nuclearsq.extractor;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

public final class Filters {
    private Filters() {}

    public static boolean matches(SimpleContainer filters, ItemStack stack) {
        boolean any = false;
        for (int i = 0; i < filters.getContainerSize(); i++) {
            ItemStack f = filters.getItem(i);
            if (f.isEmpty()) continue;
            any = true;
            if (ItemStack.isSameItem(f, stack)) return true;
        }
        return !any;
    }
}
