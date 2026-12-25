package com.sqc.nuclearsq.fauna.client;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.fauna.client.FaunaMotion.Clip;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

final class FaunaLibrary extends SimplePreparableReloadListener<Map<String, Object>> {
    private static Map<String, Object> files = Map.of();
    private static final Map<String, Object> OPENED = new HashMap<>();
    private static final Map<String, Shape> SHAPES = new HashMap<>();
    private static final java.util.Set<String> BROKEN = new java.util.HashSet<>();

    static final class Shape {
        final FaunaMesh mesh;
        final Map<String, Clip> clips;
        final ResourceLocation texture, glow, wool;
        final boolean[] upper, legs;

        private Shape(String name) {
            int cut = name.indexOf('#');
            String kind = name.substring(0, cut), rest = name.substring(cut + 1);
            int look = Integer.parseInt(rest.endsWith("s") ? rest.substring(0, rest.length() - 1) : rest);
            String file = kind + "_" + look + (rest.endsWith("s") ? "_s" : "");
            mesh = (FaunaMesh) files.get(file + ".mdl");
            clips = motion(kind).bind(mesh, look);
            texture = texture(file);
            glow = texture(kind + "_" + look + "_e");
            wool = texture(kind + "_" + look + "_w");
            upper = mesh.below("chest", "brust", "hals", "hals0", "leib", "s3_r", "s3_l", "oben");
            if (mesh.node("leib") >= 0) for (int i = 0; i < upper.length; i++) upper[i] |= mesh.names[i].equals("kopf") || mesh.parent[i] >= 0 && upper[mesh.parent[i]];
            legs = mesh.below("thigh_r", "thigh_l");
        }

        Clip clip(String name) {
            Clip c = clips.get(name);
            return c != null ? c : clips.get("steht0");
        }

        boolean has(String name) {
            return clips.containsKey(name);
        }
    }

    private static DataInputStream open(byte[] raw) throws IOException {
        return new DataInputStream(new BufferedInputStream(new GZIPInputStream(new ByteArrayInputStream(raw)), 1 << 16));
    }

    private static FaunaMotion motion(String kind) {
        return (FaunaMotion) OPENED.computeIfAbsent(kind + ".anim", k -> {
            try (DataInputStream in = open((byte[]) files.get(k))) {
                return new FaunaMotion(in);
            } catch (IOException x) {
                throw new java.io.UncheckedIOException(x);
            }
        });
    }

    static FaunaEffects.Clip effect(String kind, String clip) {
        String file = kind + ".fx";
        if (!files.containsKey(file)) return null;
        Object fx = OPENED.computeIfAbsent(file, k -> {
            try (DataInputStream in = open((byte[]) files.get(k))) {
                return new FaunaEffects(in);
            } catch (IOException | RuntimeException x) {
                NuclearSQ.LOGGER.error("Mob-Datei {} nicht lesbar", k, x);
                return Map.of();
            }
        });
        return fx instanceof FaunaEffects e ? e.clips.get(clip) : null;
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, path);
    }

    static ResourceLocation texture(String name) {
        return id("textures/entity/mobs/" + name + ".png");
    }

    static FaunaMesh mesh(String name) {
        return (FaunaMesh) files.get(name + ".mdl");
    }

    static Shape shape(String kind, int look, boolean shorn) {
        String key = kind + "#" + look + (shorn ? "s" : "");
        Shape s = SHAPES.get(key);
        if (s == null && !BROKEN.contains(kind)) {
            try {
                s = new Shape(key);
                SHAPES.put(key, s);
            } catch (RuntimeException x) {
                NuclearSQ.LOGGER.error("Mob-Modell {} nicht lesbar, Vanilla-Aussehen", key, x);
                BROKEN.add(kind);
            }
        }
        return s;
    }

    static boolean active(String kind) {
        return !BROKEN.contains(kind) && files.containsKey(kind + ".anim") && (!com.sqc.nuclearsq.NuclearClientConfig.SPEC.isLoaded() || com.sqc.nuclearsq.NuclearClientConfig.NEW_MOB_LOOKS.get());
    }

    @Override
    protected Map<String, Object> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<String, Object> out = new HashMap<>();
        manager.listResources("mobs", p -> p.getNamespace().equals(NuclearSQ.MODID)).entrySet().parallelStream().map(e -> {
            String name = e.getKey().getPath().substring("mobs/".length());
            try (InputStream file = e.getValue().open()) {
                byte[] raw = file.readAllBytes();
                if (!name.endsWith(".mdl")) return Map.entry(name, (Object) raw);
                try (DataInputStream in = open(raw)) {
                    return Map.entry(name, (Object) new FaunaMesh(in));
                }
            } catch (IOException | RuntimeException x) {
                NuclearSQ.LOGGER.error("Mob-Datei {} nicht lesbar", name, x);
                return null;
            }
        }).filter(java.util.Objects::nonNull).toList().forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    @Override
    protected void apply(Map<String, Object> loaded, ResourceManager manager, ProfilerFiller profiler) {
        files = loaded;
        OPENED.clear();
        SHAPES.clear();
        BROKEN.clear();
    }

    static boolean exists(ResourceLocation texture) {
        return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
    }
}
