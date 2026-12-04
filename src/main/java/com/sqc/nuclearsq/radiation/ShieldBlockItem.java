package com.sqc.nuclearsq.radiation;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;

public class ShieldBlockItem extends BlockItem {
    public ShieldBlockItem(Block block, Item.Properties props) {
        super(block, props);
    }

    public static boolean sealed(ItemStack stack) {
        return Boolean.TRUE.equals(stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(ShieldBlock.SEALED));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tip, flag);
        if (sealed(stack)) tip.add(Component.translatable("tooltip.nuclearsq.shield.sealed").withStyle(ChatFormatting.AQUA));
        else tip.add(Component.translatable("tooltip.nuclearsq.shield.open").withStyle(ChatFormatting.GRAY));
    }
}
