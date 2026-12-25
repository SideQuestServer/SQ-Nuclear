package com.sqc.nuclearsq.door.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.door.DoorPaintPayload;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.tool.BuildingToolItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class DoorPaintClient {
    private DoorPaintClient() {
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || !Screen.hasAltDown() || event.getHand() != InteractionHand.MAIN_HAND || mc.player == null || mc.level == null
                || mc.player.getMainHandItem().getItem() instanceof BuildingToolItem
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof DoorPanelBlock)) return;
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new DoorPaintPayload(hit.getBlockPos()));
    }
}
