package com.sqc.nuclearsq.radiation;

import java.util.List;

import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class RespiratorFilterItem extends Item {
    private final boolean combo;

    public RespiratorFilterItem(Properties props, boolean combo) {
        super(props);
        this.combo = combo;
    }

    public boolean combo() {
        return combo;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack filter = player.getItemInHand(hand);
        ItemStack helmet = HelmetFilter.worn(player);
        if (helmet.isEmpty()) {
            if (!level.isClientSide()) HelmetFilter.message(player, "message.nuclearsq.filter_no_mask");
            return InteractionResultHolder.fail(filter);
        }
        if (level.isClientSide()) return InteractionResultHolder.sidedSuccess(filter, true);
        return HelmetFilter.insert(player, helmet, filter) ? InteractionResultHolder.sidedSuccess(filter, false) : InteractionResultHolder.fail(filter);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide()) return;
        if (stack.has(ModDataComponents.FILTER_LEFT.get())) stack.remove(ModDataComponents.FILTER_LEFT.get());
        if (stack.has(ModDataComponents.FILTER_COMBO.get())) stack.remove(ModDataComponents.FILTER_COMBO.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(combo ? "tooltip.nuclearsq.respirator_filter_iodine" : "tooltip.nuclearsq.respirator_filter", HelmetFilter.FILTER_SECONDS / 60).withStyle(ChatFormatting.GRAY));
    }
}
