package com.sqc.nuclearsq.machine.big.client;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkInsert;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class RbmkInsertTooltip {
    private RbmkInsertTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        RbmkInsert ins = RbmkInsert.of(e.getItemStack());
        if (ins == null) return;
        List<Component> tip = e.getToolTip();
        int at = Math.min(1, tip.size());
        if (ins.broken()) tip.add(at++, Component.translatable("tooltip.nuclearsq.rbmk.broken").withStyle(ChatFormatting.DARK_RED));
        if (ins.fuelKind() && (ins.fuel() > 0 || ins.spent())) {
            tip.add(at++, Component.translatable("tooltip.nuclearsq.rbmk.sort", Component.translatable(ins.sort().key())).withStyle(ChatFormatting.GRAY));
            tip.add(at++, Component.translatable("tooltip.nuclearsq.rbmk.fuel", ins.fuel() * 100 / RbmkCore.FUEL_UNIT).withStyle(ChatFormatting.GRAY));
        }
        if (ins.hot()) tip.add(at++, Component.translatable("tooltip.nuclearsq.rbmk.hot", ins.coolSeconds() / 60, String.format("%02d", ins.coolSeconds() % 60)).withStyle(ChatFormatting.RED));
        else if (ins.spent()) tip.add(at, Component.translatable("tooltip.nuclearsq.rbmk.cooled").withStyle(ChatFormatting.GREEN));
    }
}
