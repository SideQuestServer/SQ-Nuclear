package com.sqc.nuclearsq.undead.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.HoldPayload;
import com.sqc.nuclearsq.undead.UndeadGrip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class UndeadHoldClient {
    private UndeadHoldClient() {}

    private static int held, down;

    public static void set(HoldPayload p) {
        if (p.down()) down = p.ticks();
        else held = p.ticks();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Pre event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            held = down = 0;
            return;
        }
        if (Minecraft.getInstance().isPaused()) return;
        if (held > 0) held--;
        if (down <= 0) return;
        down--;
        p.setForcedPose(down <= 0 || !p.isAlive() ? null : down > UndeadGrip.DOWN_TICKS - UndeadGrip.LIE_TICKS ? Pose.SLEEPING : Pose.CROUCHING);
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        if (held <= 0 && down <= 0) return;
        var in = event.getInput();
        in.forwardImpulse = 0;
        in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        if (down > 0) in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        if (down <= 0) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }
}
