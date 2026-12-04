package com.sqc.nuclearsq.camera.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.camera.MonitorBlock;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class MonitorClick {
    private MonitorClick() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND || e.getEntity().isSecondaryUseActive()) return;
        if (!(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof MonitorBlock)) return;
        if (!MonitorRenderer.click(e.getPos(), e.getHitVec().getLocation())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
