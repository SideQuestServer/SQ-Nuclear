package com.sqc.nuclearsq.exo;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class ExoJetpack {
    private ExoJetpack() {}

    public static final int UP = 1, DOWN = 2, HOVER = 4, CLAW = 8, BOOST = 16, CRUISE = 32, COST = 100;
    private static final double[] UP_MAX = {0, 0.45, 0.6, 0.8, 1.0, 1.25};
    private static final double[] CRUISE_MAX = {0, 0.35, 0.45, 0.55, 0.65, 0.8};
    private static final double[] BOOST_MAX = {0, 0.7, 0.9, 1.15, 1.4, 1.7};
    private static final double GLIDE = -0.1, DIVE = -0.45, EASE = 0.3, BOOST_EASE = 0.12, WATER_MAX = 0.6;
    public static final int NORMAL = 50;

    private static final Map<UUID, long[]> INPUT = new ConcurrentHashMap<>();
    private static final Field FLYING_TICKS = flyingTicks();

    private static Field flyingTicks() {
        try {
            Field f = ServerGamePacketListenerImpl.class.getDeclaredField("aboveGroundTickCount");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    public static int level(Player p) {
        return Math.min(ExoModule.MAX_LEVEL, ExoEvents.level(p, ExoModule.Kind.JETPACK));
    }

    public static boolean touchesWall(Player p) {
        return !p.level().noCollision(p, p.getBoundingBox().inflate(0.1, 0, 0.1));
    }

    public static boolean hasEnergy(Player p, int fe) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack c = inv.getItem(i);
            if (c.getItem() instanceof ExoCoreItem && ExoCoreItem.energy(c) >= fe) return true;
        }
        return false;
    }

    public static Object[] speeds(int level) {
        return new Object[] {Math.round(UP_MAX[level] * 20), Math.round(CRUISE_MAX[level] * 20), Math.round(BOOST_MAX[level] * 20)};
    }

    private static double strength(double base, int setting) {
        return base * Math.pow(2, (setting - NORMAL) / 50.0);
    }

    public static double climb(double v, double target, int setting) {
        double k = strength(EASE, setting), max = Math.max(k / 3, Math.abs(v) * k);
        return Math.abs(target - v) < 0.005 ? target : v + Math.clamp((target - v) * k, -max, max);
    }

    public static double steer(double v, double target, int setting) {
        return Mth.lerp(strength(BOOST_EASE, setting), v, target);
    }

    private static double ease(double y, double target, int setting) {
        return climb(y / 0.98 + 0.08, target, setting);
    }

    public static void apply(Player p, int level, int bits) {
        apply(p, level, bits, NORMAL, NORMAL);
    }

    public static void apply(Player p, int level, int bits, int climb, int steer) {
        Vec3 v = p.getDeltaMovement();
        double y = v.y;
        if ((bits & UP) != 0) y = ease(y, UP_MAX[level], climb);
        else if ((bits & HOVER) != 0 && level >= 2) y = ease(y, 0, climb);
        else if ((bits & DOWN) != 0) y = Math.min(y, ease(y, DIVE, climb));
        else if (y < GLIDE) y = ease(y, GLIDE, climb);
        double x = v.x, z = v.z;
        Vec3 dir = new Vec3(p.xxa, 0, p.zza);
        boolean go = dir.lengthSqr() > 1e-4;
        if (!p.onGround() && ((bits & CRUISE) != 0 || (bits & BOOST) != 0 && go)) {
            double max = ((bits & BOOST) != 0 ? BOOST_MAX : CRUISE_MAX)[level], own = p.isSprinting() ? 0.026 : 0.02;
            if (p.isInWater() || p.isInLava()) max = Math.min(max, WATER_MAX);
            if (go) dir = dir.normalize().yRot((float) Math.toRadians(-p.getYRot()));
            else dir = Vec3.ZERO;
            for (int i = 0; i < (go ? 1 : 2); i++) {
                x = steer(i == 0 ? x / 0.91 - dir.x * own : x, dir.x * max, steer);
                z = steer(i == 0 ? z / 0.91 - dir.z * own : z, dir.z * max, steer);
            }
        }
        p.setDeltaMovement(x, y, z);
        p.resetFallDistance();
    }

    public static void setInput(ServerPlayer p, int bits) {
        INPUT.put(p.getUUID(), new long[] {bits, p.level().getGameTime()});
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        int lvl = level(sp);
        boolean claws = ExoEvents.level(sp, ExoModule.Kind.CLAWS) > 0;
        if (lvl == 0 && !claws) return;
        long[] in = INPUT.get(sp.getUUID());
        int bits = in != null && sp.level().getGameTime() - in[1] <= 2 ? (int) in[0] : 0;
        if (lvl > 0) {
            if ((bits & (UP | HOVER)) != 0 && !ExoCoreItem.drain(sp, COST)) bits &= ~(UP | HOVER);
            if ((bits & BOOST) != 0 && !hasEnergy(sp, COST)) bits &= ~BOOST;
            apply(sp, lvl, bits);
        }
        if (claws && (bits & CLAW) != 0) {
            Vec3 v = sp.getDeltaMovement();
            sp.setDeltaMovement(v.x, 0, v.z);
            sp.resetFallDistance();
        } else bits &= ~CLAW;
        if ((bits & (UP | HOVER | CLAW)) != 0 && FLYING_TICKS != null) {
            try {
                FLYING_TICKS.setInt(sp.connection, 0);
            } catch (ReflectiveOperationException | RuntimeException ex) {
            }
        }
    }
}
