package com.sqc.nuclearsq.client;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ChatImagePreview {
    private ChatImagePreview() {}

    private record Frame(NativeImage image, int millis) {}

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "chat_image");
    private static final int MAX_CACHED = 6;
    private static final Map<String, CompletableFuture<List<Frame>>> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static DynamicTexture texture;
    private static NativeImage shown;
    private static String current;
    private static long started;

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof ChatScreen)) return;
        Style style = Minecraft.getInstance().gui.getChat().getClickedComponentStyleAt(e.getMouseX(), e.getMouseY());
        ClickEvent click = style == null ? null : style.getClickEvent();
        if (click == null || click.getAction() != ClickEvent.Action.OPEN_URL) {
            current = null;
            return;
        }
        String url = click.getValue();
        CompletableFuture<List<Frame>> job = CACHE.get(url);
        if (job == null) {
            job = start(url);
            CACHE.put(url, job);
            trim();
        }
        List<Frame> frames = job.getNow(null);
        if (frames == null) {
            box(e.getGuiGraphics(), e.getMouseX(), e.getMouseY(), 16, 10);
            e.getGuiGraphics().drawString(Minecraft.getInstance().font, ".".repeat((int) (Util.getMillis() / 300 % 3) + 1), 5, 1, 0xFFFFFFFF);
            e.getGuiGraphics().pose().popPose();
        } else if (!frames.isEmpty()) {
            if (!url.equals(current)) started = Util.getMillis();
            draw(e.getGuiGraphics(), e.getMouseX(), e.getMouseY(), frame(frames));
        }
        current = url;
    }

    private static CompletableFuture<List<Frame>> start(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException ex) {
            return CompletableFuture.completedFuture(List.of());
        }
        if (!ChatImages.allowed(uri)) return CompletableFuture.completedFuture(List.of());
        return CompletableFuture.supplyAsync(() -> {
            try {
                List<Frame> out = new ArrayList<>();
                for (ChatImages.Frame f : ChatImages.load(uri)) {
                    int w = f.image().getWidth(), h = f.image().getHeight();
                    int[] px = f.image().getRGB(0, 0, w, h, null, 0, w);
                    NativeImage img = new NativeImage(w, h, false);
                    for (int i = 0; i < px.length; i++) img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.fromArgb32(px[i]));
                    out.add(new Frame(img, f.millis()));
                }
                return out;
            } catch (Exception ex) {
                NuclearSQ.LOGGER.warn("Chat image not loaded: {}", ex.toString());
                return List.of();
            }
        }, Util.nonCriticalIoPool());
    }

    private static void trim() {
        var it = CACHE.values().iterator();
        while (CACHE.size() > MAX_CACHED) {
            it.next().thenAcceptAsync(l -> l.forEach(f -> f.image().close()), Minecraft.getInstance());
            it.remove();
        }
    }

    private static NativeImage frame(List<Frame> frames) {
        int total = 0;
        for (Frame f : frames) total += f.millis();
        int t = total == 0 ? 0 : (int) ((Util.getMillis() - started) % total);
        for (Frame f : frames) {
            if (t < f.millis() || total == 0) return f.image();
            t -= f.millis();
        }
        return frames.getLast().image();
    }

    private static void draw(GuiGraphics g, int mx, int my, NativeImage img) {
        int w = img.getWidth(), h = img.getHeight();
        if (shown != img) {
            if (texture == null || texture.getPixels().getWidth() != w || texture.getPixels().getHeight() != h) {
                texture = new DynamicTexture(w, h, false);
                Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
            }
            texture.getPixels().copyFrom(img);
            texture.upload();
            shown = img;
        }
        float s = Math.min(1f, Math.min(g.guiWidth() / 4.5f / w, g.guiHeight() / 3f / h));
        int dw = Math.max(1, Math.round(w * s)), dh = Math.max(1, Math.round(h * s));
        box(g, mx, my, dw, dh);
        RenderSystem.enableBlend();
        g.blit(TEXTURE, 0, 0, dw, dh, 0f, 0f, w, h, w, h);
        g.pose().popPose();
    }

    private static void box(GuiGraphics g, int mx, int my, int w, int h) {
        g.pose().pushPose();
        g.pose().translate(Math.clamp(mx + 8, 3, Math.max(3, g.guiWidth() - w - 3)), Math.max(3, my - h - 8), 400f);
        g.fill(-2, -2, w + 2, h + 2, 0xFF5A5A5A);
        g.fill(-1, -1, w + 1, h + 1, 0xFF101010);
    }
}
