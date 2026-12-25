package com.sqc.nuclearsq.weapon;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class WeaponRepairRecipe extends CustomRecipe {
    public WeaponRepairRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static ItemStack repaired(CraftingInput in) {
        ItemStack weapon = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (!(s.getItem() instanceof WeaponItem)) continue;
            if (!weapon.isEmpty()) return ItemStack.EMPTY;
            weapon = s;
        }
        if (!weapon.isDamaged()) return ItemStack.EMPTY;
        int units = in.ingredientCount() - 1, step = Math.max(1, weapon.getMaxDamage() / 4);
        for (ItemStack s : in.items()) if (!s.isEmpty() && s != weapon && !weapon.getItem().isValidRepairItem(weapon, s)) return ItemStack.EMPTY;
        if (units < 1 || (units - 1) * step >= weapon.getDamageValue()) return ItemStack.EMPTY;
        ItemStack out = weapon.copyWithCount(1);
        out.setDamageValue(weapon.getDamageValue() - units * step);
        return out;
    }

    @Override
    public boolean matches(CraftingInput in, Level level) {
        return !repaired(in).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput in, HolderLookup.Provider regs) {
        return repaired(in);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return WeaponRegistry.REPAIR.get();
    }
}
