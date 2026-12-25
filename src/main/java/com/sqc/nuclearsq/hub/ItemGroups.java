package com.sqc.nuclearsq.hub;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.DosimeterItem;
import com.sqc.nuclearsq.radiation.GeigerCounterItem;
import com.sqc.nuclearsq.radiation.IodineItem;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

public enum ItemGroups {
    TOOL, MATERIAL, TECH, FOOD, OTHER;

    public static ItemGroups of(ItemStack s) {
        Item i = s.getItem();
        if (s.has(DataComponents.FOOD) || i instanceof IodineItem) return FOOD;
        if (s.isDamageableItem() || s.has(DataComponents.TOOL) || s.is(Tags.Items.TOOLS) || s.is(Tags.Items.ARMORS) || s.is(ItemTags.ARROWS)
                || i instanceof GeigerCounterItem || i instanceof DosimeterItem) return TOOL;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(i);
        String p = id.getPath();
        if (s.is(Tags.Items.INGOTS) || s.is(Tags.Items.NUGGETS) || s.is(Tags.Items.GEMS) || s.is(Tags.Items.DUSTS) || s.is(Tags.Items.RAW_MATERIALS)
                || s.is(Tags.Items.ORES) || s.is(ItemTags.COALS) || i == Items.QUARTZ
                || p.matches(".*(_sheet|_plate|_dust|_ingot|_nugget|_powder|_crystal)(_sqc)?")) return MATERIAL;
        if (id.getNamespace().equals(NuclearSQ.MODID)) return p.matches(".*(wrench|counter|detector|_tool|sprayer).*") ? TOOL : TECH;
        return i instanceof BlockItem || id.getNamespace().equals("minecraft") ? OTHER : TECH;
    }
}
