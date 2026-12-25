package com.sqc.nuclearsq.data.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataPayloads;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ScreenClick {
    private ScreenClick() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND || !Screen.hasControlDown()) return;
        if (!ScreenGrid.screen(e.getLevel().getBlockState(e.getPos())) || !ScreenGrid.sharp(e.getLevel().getBlockState(e.getPos()))) return;
        PacketDistributor.sendToServer(new DataPayloads.ScreenRes(e.getPos()));
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
