package com.sqc.nuclearsq.radiation;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class YellowcakeItem extends Item {
    public YellowcakeItem(Properties props) {
        super(props.food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.1f).build()));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof Player p && !RadiationManager.immune(p)) {
            RadiationManager.setDose(p, RadiationManager.doseOf(p) + RadiationValues.YELLOWCAKE_SV);
            Contamination.setBody(p, Contamination.BODY_MAX);
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.nuclearsq.yellowcake").withStyle(ChatFormatting.RED));
    }
}
