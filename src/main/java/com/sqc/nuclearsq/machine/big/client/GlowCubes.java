package com.sqc.nuclearsq.machine.big.client;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GlowCubes {
    private static final int FRAMES = 8;
    private static final Map<String, Sheet> SHEETS = new HashMap<>();

    private record Sheet(BakedGeoModel model, Map<GeoCube, GeoCube> cubes) {}

    private record Rect(int x, int y, int w, int h) {}

    private static final class Packed extends AbstractTexture {
        Packed(NativeImage img) {
            TextureUtil.prepareImage(getId(), img.getWidth(), img.getHeight());
            img.upload(0, 0, 0, false);
        }

        @Override
        public void load(ResourceManager manager) {}
    }

    private GlowCubes() {}

    static String pass;
    private static Map<GeoCube, GeoCube> cubes;

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> clear());
    }

    private static void clear() {
        SHEETS.clear();
        BakedMachines.clear();
        HullCache.clear();
    }

    public static ResourceLocation texture(String id, int frame) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "glow/" + id + "_" + frame);
    }

    private static ResourceLocation source(String id, int frame) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/" + id + "_glow_" + frame + ".png");
    }

    public static void begin(String id, BakedGeoModel model) {
        Sheet s = SHEETS.get(id);
        if (s == null || s.model != model) {
            if (s != null) clear();
            SHEETS.put(id, s = load(id, model));
        }
        pass = id;
        cubes = s.cubes;
    }

    public static void end() {
        pass = null;
        cubes = null;
    }

    public static GeoCube map(GeoCube cube) {
        return cubes == null ? cube : cubes.get(cube);
    }

    private static Sheet load(String id, BakedGeoModel model) {
        NativeImage[] img = new NativeImage[FRAMES];
        try {
            for (int k = 0; k < FRAMES; k++) {
                try (InputStream in = Minecraft.getInstance().getResourceManager().open(source(id, k))) {
                    img[k] = NativeImage.read(in);
                }
            }
            Map<GeoCube, GeoCube> map = pack(id, model, img);
            if (map != null) return new Sheet(model, map);
        } catch (Exception | LinkageError e) {
            NuclearSQ.LOGGER.warn("Leuchtbilder von {} nicht lesbar, Leucht-Durchgang zeichnet alles", id, e);
        } finally {
            for (NativeImage i : img) if (i != null) i.close();
        }
        for (int k = 0; k < FRAMES; k++) Minecraft.getInstance().getTextureManager().register(texture(id, k), new SimpleTexture(source(id, k)));
        return new Sheet(model, null);
    }

    private static Map<GeoCube, GeoCube> pack(String id, BakedGeoModel model, NativeImage[] img) {
        int w = img[0].getWidth(), h = img[0].getHeight();
        boolean[] on = new boolean[w * h];
        for (NativeImage i : img) {
            if (i.getWidth() != w || i.getHeight() != h) return null;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) if ((i.getPixelRGBA(x, y) >>> 24) != 0) on[y * w + x] = true;
            }
        }
        List<GeoCube> all = new ArrayList<>();
        for (GeoBone b : model.topLevelBones()) collect(b, all);
        Map<Rect, int[]> place = new LinkedHashMap<>();
        for (GeoCube c : all) {
            for (GeoQuad q : c.quads()) {
                Rect r = q == null ? null : rect(q, w, h);
                if (r == null || !lit(on, w, h, r)) continue;
                place.putIfAbsent(r, new int[2]);
            }
        }
        List<Rect> order = new ArrayList<>(place.keySet());
        order.sort(Comparator.comparingInt((Rect r) -> -r.h).thenComparingInt(r -> -r.w));
        long area = 0;
        int pw = 1;
        for (Rect r : order) {
            area += (r.w + 1L) * (r.h + 1L);
            pw = Math.max(pw, r.w + 1);
        }
        pw = Math.max(pw, (int) Math.ceil(Math.sqrt(area)));
        int x = 0, y = 0, row = 0;
        for (Rect r : order) {
            if (x + r.w + 1 > pw) {
                x = 0;
                y += row;
                row = 0;
            }
            int[] p = place.get(r);
            p[0] = x;
            p[1] = y;
            x += r.w + 1;
            row = Math.max(row, r.h + 1);
        }
        int ph = Math.max(1, y + row);
        if ((long) pw * ph >= (long) w * h) return null;
        for (int k = 0; k < FRAMES; k++) {
            try (NativeImage out = new NativeImage(pw, ph, true)) {
                for (Rect r : order) {
                    int[] p = place.get(r);
                    for (int j = 0; j < r.h; j++) {
                        for (int i = 0; i < r.w; i++) out.setPixelRGBA(p[0] + i, p[1] + j, img[k].getPixelRGBA(Math.floorMod(r.x + i, w), Math.floorMod(r.y + j, h)));
                    }
                }
                Minecraft.getInstance().getTextureManager().register(texture(id, k), new Packed(out));
            }
        }
        Map<GeoCube, GeoCube> map = new IdentityHashMap<>();
        for (GeoCube c : all) {
            GeoQuad[] quads = new GeoQuad[c.quads().length];
            boolean any = false;
            for (int i = 0; i < quads.length; i++) {
                GeoQuad q = c.quads()[i];
                Rect r = q == null ? null : rect(q, w, h);
                int[] p = r == null ? null : place.get(r);
                if (p == null) continue;
                GeoVertex[] v = new GeoVertex[q.vertices().length];
                for (int n = 0; n < v.length; n++) {
                    GeoVertex o = q.vertices()[n];
                    v[n] = o.withUVs((float) (((double) o.texU() * w - r.x + p[0]) / pw), (float) (((double) o.texV() * h - r.y + p[1]) / ph));
                }
                quads[i] = new GeoQuad(v, q.normal(), q.direction());
                any = true;
            }
            if (any) map.put(c, new GeoCube(quads, c.pivot(), c.rotation(), c.size(), c.inflate(), c.mirror()));
        }
        return map;
    }

    private static Rect rect(GeoQuad q, int w, int h) {
        float u0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v0 = Float.MAX_VALUE, v1 = -Float.MAX_VALUE;
        for (GeoVertex v : q.vertices()) {
            u0 = Math.min(u0, v.texU());
            u1 = Math.max(u1, v.texU());
            v0 = Math.min(v0, v.texV());
            v1 = Math.max(v1, v.texV());
        }
        int x = (int) Math.floor(u0 * w - 0.01f), y = (int) Math.floor(v0 * h - 0.01f);
        return new Rect(x, y, (int) Math.ceil(u1 * w + 0.01f) - x, (int) Math.ceil(v1 * h + 0.01f) - y);
    }

    private static boolean lit(boolean[] on, int w, int h, Rect r) {
        for (int y = r.y; y < r.y + r.h; y++) {
            int row = Math.floorMod(y, h) * w;
            for (int x = r.x; x < r.x + r.w; x++) if (on[row + Math.floorMod(x, w)]) return true;
        }
        return false;
    }

    private static void collect(GeoBone b, List<GeoCube> out) {
        out.addAll(b.getCubes());
        for (GeoBone c : b.getChildBones()) collect(c, out);
    }
}
