package com.sqc.nuclearsq.tool;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;

public class SteelPickaxeItem extends PickaxeItem {
    public static final float SPEED_STEP = 0.3f;

    public SteelPickaxeItem(Tier tier, Properties props) {
        super(tier, props);
    }

    public static int veinSize(ItemStack stack) {
        int level = PickaxeUpgrade.VEIN.level(stack);
        return level <= 0 ? 0 : 4 << level;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        float speed = super.getDestroySpeed(stack, state);
        return speed > 1.0f ? speed * (1.0f + SPEED_STEP * PickaxeUpgrade.SPEED.level(stack)) : speed;
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        int level = super.getEnchantmentLevel(stack, enchantment);
        return enchantment.is(Enchantments.FORTUNE) ? Math.max(level, PickaxeUpgrade.FORTUNE.level(stack)) : level;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        for (PickaxeUpgrade u : PickaxeUpgrade.values()) {
            int level = u.level(stack);
            if (level > 0) {
                tip.add(Component.translatable("gui.nuclearsq.toolbench." + u.id).append(" " + level + "/" + u.max).withStyle(ChatFormatting.GOLD));
            }
        }
    }
}
