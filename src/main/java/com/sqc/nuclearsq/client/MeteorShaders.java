package com.sqc.nuclearsq.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.portal.PortalMeteor;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class MeteorShaders {
    private static boolean off, broken;
    private static Object config;
    private static Class<?> cfg;

    private MeteorShaders() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean in = mc.level != null && mc.level.dimension().equals(PortalMeteor.DIM);
        if (in && !off) {
            if (enabled()) {
                set(false);
                off = true;
            }
        } else if (!in && off) restore();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (off) restore();
    }

    private static void restore() {
        off = false;
        set(true);
    }

    private static Object config() throws ReflectiveOperationException {
        if (config == null) {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            cfg = Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            config = api.getMethod("getConfig").invoke(inst);
        }
        return config;
    }

    private static boolean enabled() {
        if (broken) return false;
        try {
            Object c = config();
            return (Boolean) cfg.getMethod("areShadersEnabled").invoke(c);
        } catch (Throwable t) {
            broken = true;
            return false;
        }
    }

    private static void set(boolean on) {
        try {
            Object c = config();
            cfg.getMethod("setShadersEnabledAndApply", boolean.class).invoke(c, on);
        } catch (Throwable t) {
            broken = true;
        }
    }
}
