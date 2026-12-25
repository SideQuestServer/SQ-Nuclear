package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.MonitorClick;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class RbmkDeskClick {
    private RbmkDeskClick() {}

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || p.isSpectator()) return;
        Vec3 eye = p.getEyePosition(), hit = e.getHitVec().getLocation();
        if (!(MonitorClick.find(e.getLevel(), e.getPos(), eye, hit) instanceof BigMachineBlockEntity be) || be.rbmkPanelDesk() == null) return;
        double[] at = new double[3];
        int i = RbmkDesk.pick(be, eye, hit, at);
        if (i < 0) return;
        if (p instanceof ServerPlayer sp) {
            if (!e.getLevel().mayInteract(sp, be.getBlockPos())) return;
            if (!be.access().can(sp, be.owner(), com.sqc.nuclearsq.machine.MachineAccess.USE)) {
                sp.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
            } else {
                be.rbmkPanelDesk().click(sp, be, i, p.isSecondaryUseActive(), at);
            }
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
    }
}
