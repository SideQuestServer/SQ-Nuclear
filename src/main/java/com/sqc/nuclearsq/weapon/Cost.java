package com.sqc.nuclearsq.weapon;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public record Cost(int count, List<String> from) {
    public static Cost of(int count, String... from) {
        return new Cost(count, List.of(from));
    }

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (String s : from) {
            if (s.charAt(0) == '#' ? stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(s.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(s)) return true;
        }
        return false;
    }

    public ItemStack icon() {
        for (String s : from) {
            if (s.charAt(0) == '#') continue;
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(s));
            if (item != Items.AIR) return new ItemStack(item, count);
        }
        return ItemStack.EMPTY;
    }
}
