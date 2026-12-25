package com.sqc.nuclearsq.camera.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.camera.CameraConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CameraFeeds {
    private static final long KEEP_NS = 5_000_000_000L;
    private static final int SHARE = 6;
    private static final Map<BlockPos, CameraFeed> FEEDS = new LinkedHashMap<>();
    private static final Map<BlockPos, Double> REQUESTS = new HashMap<>();
    private static final Map<BlockPos, Integer> HEIGHTS = new HashMap<>();
    private static final List<CameraFeed> ACTIVE = new ArrayList<>();
    @Nullable
    private static ClientLevel level;
    private static int turn;
    private static long lastFrameAt, frameNs, lastRenderAt, lastCost;

    private CameraFeeds() {}

    @Nullable
    static CameraFeed request(BlockPos camera, double distSq, int height) {
        REQUESTS.merge(camera.immutable(), distSq, Math::min);
        HEIGHTS.merge(camera.immutable(), height, Math::max);
        return FEEDS.get(camera);
    }

    @Nullable
    static CameraFeed peek(BlockPos camera) {
        return FEEDS.get(camera);
    }

    public static void blockChanged(BlockPos pos) {
        if (FEEDS.isEmpty()) return;
        for (CameraFeed f : FEEDS.values()) f.volume().markDirty(pos);
    }

    static long frameNs() {
        return frameNs;
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            clear();
            level = mc.level;
        }
        if (level == null || !CameraConfig.enabled() || FeedShader.failed()) {
            REQUESTS.clear();
            HEIGHTS.clear();
            if (!FEEDS.isEmpty()) clear();
            return;
        }
        long now = System.nanoTime();
        if (lastFrameAt != 0) {
            long d = Math.min(now - lastFrameAt, 250_000_000L);
            frameNs = frameNs == 0 ? d : (frameNs * 7 + d) / 8;
        }
        lastFrameAt = now;
        List<Map.Entry<BlockPos, Double>> wanted = new ArrayList<>(REQUESTS.entrySet());
        REQUESTS.clear();
        Map<BlockPos, Integer> heights = new HashMap<>(HEIGHTS);
        HEIGHTS.clear();
        wanted.sort(Map.Entry.comparingByValue());
        ACTIVE.clear();
        for (int i = 0; i < wanted.size() && ACTIVE.size() < CameraConfig.maxFeeds(); i++) {
            BlockPos cam = wanted.get(i).getKey();
            if (!level.isLoaded(cam)) continue;
            CameraFeed f = FEEDS.computeIfAbsent(cam, CameraFeed::new);
            f.want(wanted.get(i).getValue(), heights.getOrDefault(cam, CameraConfig.height()));
            ACTIVE.add(f);
        }
        Iterator<CameraFeed> it = FEEDS.values().iterator();
        while (it.hasNext()) {
            CameraFeed f = it.next();
            if (now - f.lastWanted() > KEEP_NS) {
                f.free();
                it.remove();
            }
        }
        if (ACTIVE.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long deadline = now + CameraConfig.budgetMicros() * 1000L;
        int n = ACTIVE.size();
        turn = (turn + 1) % n;
        for (int i = 0; i < n && System.nanoTime() < deadline; i++) {
            CameraFeed f = ACTIVE.get((turn + i) % n);
            f.volume().work(level, deadline, f.due(now));
        }
        CameraFeed next = null;
        for (CameraFeed f : ACTIVE) {
            if (!f.due(now)) continue;
            if (CameraHold.active(f.camera)) {
                f.render(level, partial, now);
                lastRenderAt = now;
            } else if (next == null || f.lastFrame() < next.lastFrame()) next = f;
        }
        if (next != null && now - lastRenderAt >= Math.max(Math.max(1_000_000_000L / Math.max(1, CameraConfig.fps()), 2 * frameNs), SHARE * lastCost)) {
            next.render(level, partial, now);
            lastRenderAt = now;
            lastCost = next.cost();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RenderSystem.recordRenderCall(CameraFeeds::clear);
    }

    static void clear() {
        for (CameraFeed f : FEEDS.values()) f.free();
        FEEDS.clear();
        ACTIVE.clear();
        REQUESTS.clear();
        HEIGHTS.clear();
    }

    static void reload() {
        clear();
        SpriteTable.reset();
        FeedShader.reset();
        VoxelVolume.clearCache();
    }
}
