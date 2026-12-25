package com.sqc.nuclearsq.isotope;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class IsotopeItem extends Item {
    public static final int MAX_STAGE = 4;
    private static final int[] PERCENT = {20, 45, 70, 95};

    public IsotopeItem(Properties props) {
        super(props);
    }

    public static int stage(ItemStack stack) {
        return Math.max(1, Math.min(MAX_STAGE, stack.getOrDefault(IsotopeRegistry.PURITY.get(), 1)));
    }

    public static int percent(int stage) {
        return PERCENT[Math.max(1, Math.min(MAX_STAGE, stage)) - 1];
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        int s = stage(stack);
        lines.add(Component.translatable("tooltip.nuclearsq.isotope_purity", s, MAX_STAGE, percent(s))
                .withStyle(s == MAX_STAGE ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }
}
