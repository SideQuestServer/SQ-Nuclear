package com.sqc.nuclearsq.tool;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class PickaxeUpgradeItem extends Item {
    public final PickaxeUpgrade upgrade;
    public final int tier;

    public PickaxeUpgradeItem(Properties props, PickaxeUpgrade upgrade, int tier) {
        super(props);
        this.upgrade = upgrade;
        this.tier = tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack self = player.getItemInHand(hand);
        ItemStack tool = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(tool.getItem() instanceof SteelPickaxeItem)) return InteractionResultHolder.pass(self);
        int now = upgrade.level(tool);
        if (now != tier - 1) {
            if (level.isClientSide) {
                Component msg = now >= upgrade.max ? Component.translatable("message.nuclearsq.pickaxe_upgrade.full")
                        : now >= tier ? Component.translatable("message.nuclearsq.pickaxe_upgrade.have")
                        : Component.translatable("message.nuclearsq.pickaxe_upgrade.order", PickaxeUpgrade.roman(now + 1));
                player.displayClientMessage(msg, true);
            }
            return InteractionResultHolder.fail(self);
        }
        if (!level.isClientSide) {
            upgrade.set(tool, now + 1);
            self.consume(1, player);
            level.playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
        return InteractionResultHolder.sidedSuccess(self, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.nuclearsq.pickaxe_upgrade.tip").withStyle(ChatFormatting.GRAY));
    }
}
