package com.sqc.nuclearsq.undead;

import java.util.Map;
import java.util.WeakHashMap;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class UndeadGrip {
    private UndeadGrip() {}

    public static final int LIE_TICKS = 10, DOWN_TICKS = 20;
    private static final ResourceLocation HELD = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "undead_held");
    private static final Map<Player, Integer> DOWN = new WeakHashMap<>(), HOLD = new WeakHashMap<>();

    static void knockDown(Player p) {
        if (DOWN.containsKey(p)) return;
        p.stopUsingItem();
        DOWN.put(p, DOWN_TICKS);
        p.setForcedPose(Pose.SLEEPING);
        send(p, DOWN_TICKS, true);
    }

    static void hold(Player p, int ticks) {
        if (!HOLD.containsKey(p)) {
            modify(p.getAttribute(Attributes.MOVEMENT_SPEED), -1);
            modify(p.getAttribute(Attributes.JUMP_STRENGTH), -0.6);
        }
        HOLD.put(p, ticks);
        send(p, ticks, false);
    }

    static void free(Player p) {
        if (HOLD.remove(p) == null) return;
        p.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(HELD);
        p.getAttribute(Attributes.JUMP_STRENGTH).removeModifier(HELD);
        send(p, 0, false);
    }

    public static boolean held(Player p) {
        return HOLD.containsKey(p);
    }

    public static boolean down(Player p) {
        return DOWN.containsKey(p);
    }

    private static void modify(AttributeInstance a, double by) {
        a.addOrUpdateTransientModifier(new AttributeModifier(HELD, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void send(Player p, int ticks, boolean down) {
        if (p instanceof ServerPlayer sp && sp.connection != null && sp.connection.hasChannel(HoldPayload.TYPE)) PacketDistributor.sendToPlayer(sp, new HoldPayload(ticks, down));
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide) return;
        Integer down = DOWN.get(p);
        if (down != null) {
            if (down <= 1 || !p.isAlive()) {
                DOWN.remove(p);
                p.setForcedPose(null);
            } else {
                DOWN.put(p, down - 1);
                if (down - 1 == DOWN_TICKS - LIE_TICKS) p.setForcedPose(Pose.CROUCHING);
            }
        }
        Integer hold = HOLD.get(p);
        if (hold == null) return;
        if (hold <= 1 || !p.isAlive()) free(p);
        else HOLD.put(p, hold - 1);
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.level().isClientSide) return;
        for (SeveredLimb l : p.level().getEntitiesOfClass(SeveredLimb.class, p.getBoundingBox().inflate(1.5))) l.shake(p);
        for (UndeadEntity e : p.level().getEntitiesOfClass(UndeadEntity.class, p.getBoundingBox().inflate(2))) e.shake(p);
    }
}
