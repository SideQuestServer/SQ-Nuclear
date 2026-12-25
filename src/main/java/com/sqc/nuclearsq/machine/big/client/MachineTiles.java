package com.sqc.nuclearsq.machine.big.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.serialization.MapCodec;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.GsonHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MachineTiles {
    private static final String DIR = "machine_tiles";
    private static SpriteSourceType type;

    private MachineTiles() {}

    @SubscribeEvent
    public static void onSources(RegisterSpriteSourceTypesEvent event) {
        type = event.register(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, DIR), Source.CODEC);
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            for (ResourceLocation list : lists(manager).keySet())
                Minecraft.getInstance().getTextureManager().register(texture(name(list)), new Tiled(list));
        });
    }

    private static Map<ResourceLocation, Resource> lists(ResourceManager manager) {
        return manager.listResources(DIR, id -> id.getNamespace().equals(NuclearSQ.MODID) && id.getPath().endsWith(".json"));
    }

    private static String name(ResourceLocation list) {
        return list.getPath().substring(DIR.length() + 1, list.getPath().length() - 5);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/" + name + ".png");
    }

    private static NativeImage read(ResourceManager manager, ResourceLocation id) throws IOException {
        try (InputStream in = manager.open(id)) {
            return NativeImage.read(in);
        }
    }

    public static NativeImage compose(ResourceManager manager, ResourceLocation list) throws IOException {
        NativeImage img = read(manager, texture(name(list)));
        try (Reader in = manager.openAsReader(list)) {
            JsonObject json = GsonHelper.parse(in);
            int scale = GsonHelper.getAsInt(json, "scale"), gutter = GsonHelper.getAsInt(json, "gutter");
            for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json, "tiles").entrySet()) {
                try (NativeImage tile = read(manager, SpriteSource.TEXTURE_ID_CONVERTER.idToFile(ResourceLocation.parse(e.getKey())))) {
                    for (JsonElement r : e.getValue().getAsJsonArray()) fill(img, tile, r.getAsJsonArray(), scale, gutter);
                }
            }
        } catch (IOException | RuntimeException e) {
            NuclearSQ.LOGGER.warn("Minecraft-Texturen fuer {} nicht lesbar, eigene Textur bleibt", list, e);
        }
        return img;
    }

    private static void fill(NativeImage img, NativeImage tile, JsonArray rect, int scale, int gutter) {
        int n = tile.getWidth(), x0 = rect.get(0).getAsInt(), y0 = rect.get(1).getAsInt();
        int x1 = Math.min(img.getWidth(), x0 + rect.get(2).getAsInt() + gutter), y1 = Math.min(img.getHeight(), y0 + rect.get(3).getAsInt() + gutter);
        for (int y = Math.max(0, y0 - gutter); y < y1; y++)
            for (int x = Math.max(0, x0 - gutter); x < x1; x++)
                img.setPixelRGBA(x, y, tile.getPixelRGBA(x * n / (16 * scale) % n, y * n / (16 * scale) % n) | 0xFF000000);
    }

    private static final class Tiled extends AbstractTexture {
        private final ResourceLocation list;

        Tiled(ResourceLocation list) {
            this.list = list;
        }

        @Override
        public void load(ResourceManager manager) throws IOException {
            try (NativeImage img = compose(manager, list)) {
                TextureUtil.prepareImage(getId(), img.getWidth(), img.getHeight());
                img.upload(0, 0, 0, false);
            }
        }
    }

    private record Source() implements SpriteSource {
        static final MapCodec<Source> CODEC = MapCodec.unit(Source::new);

        @Override
        public void run(ResourceManager manager, Output output) {
            for (ResourceLocation list : lists(manager).keySet()) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block/" + name(list));
                output.add(id, loader -> {
                    try {
                        NativeImage img = compose(manager, list);
                        return new SpriteContents(id, new FrameSize(img.getWidth(), img.getHeight()), img, ResourceMetadata.EMPTY);
                    } catch (IOException e) {
                        NuclearSQ.LOGGER.warn("Textur {} nicht lesbar", id, e);
                        return null;
                    }
                });
            }
        }

        @Override
        public SpriteSourceType type() {
            return type;
        }
    }
}
