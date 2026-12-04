package com.sqc.nuclearsq.radiation.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.GeigerCounterItem;
import com.sqc.nuclearsq.registry.ModSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class GeigerClicks {
    private GeigerClicks() {}

    private static final long STALE_MS = 2000L;
    private static final int MAX_PER_FRAME = 3;
    private static final RandomSource RND = RandomSource.create();

    private static volatile float rate;
    private static volatile long lastMs;
    private static double next = -1, lastN;

    public static void receive(float r) {
        rate = r;
        lastMs = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused() || System.currentTimeMillis() - lastMs > STALE_MS) {
            next = -1;
            return;
        }
        ItemStack active = GeigerCounterItem.activeCounter(p);
        double n = Math.max(0, rate) * 1e6 * GeigerCounterItem.CPS_PER_USV_H;
        if (active == null || n <= 0) {
            next = -1;
            return;
        }
        double now = System.nanoTime() / 1e9;
        if (next < 0 || next < now - 0.25) next = now + gap(n);
        else if (n > lastN * 2) next = Math.min(next, now + gap(n));
        lastN = n;
        float base = p.getMainHandItem() == active || p.getOffhandItem() == active ? 0.45f : 0.22f;
        for (int k = 0; next <= now && k < MAX_PER_FRAME; k++) {
            mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.GEIGER.get(), SoundSource.PLAYERS, base * (0.85f + RND.nextFloat() * 0.3f),
                    0.9f + RND.nextFloat() * 0.2f, RND, p.getX(), p.getY() + 1, p.getZ()));
            next += gap(n);
        }
    }

    private static double gap(double n) {
        return GeigerCounterItem.TAU - Math.log(1 - RND.nextDouble()) / n;
    }
}
