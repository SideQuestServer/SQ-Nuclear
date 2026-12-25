package com.sqc.nuclearsq.door;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.resources.ResourceLocation;

public final class DoorPaint {
    public static final int COUNT = 12;
    private static final Set<String> KEEP = Set.of("hazard", "lock_lamp", "screen", "pane", "lock_glass", "trefoil", "window", "rubber", "pvc",
            "vault_hazard", "vault_red", "vault_amber", "vault_dial", "vault_brass", "wheel_red");
    private static final String DIR = "textures/entity/door/";
    private static final Map<ResourceLocation, ResourceLocation[]> CACHE = new HashMap<>();

    private DoorPaint() {
    }

    public static ResourceLocation tex(ResourceLocation base, int paint) {
        if (paint <= 0 || paint >= COUNT) return base;
        return CACHE.computeIfAbsent(base, DoorPaint::variants)[paint];
    }

    private static ResourceLocation[] variants(ResourceLocation base) {
        ResourceLocation[] out = new ResourceLocation[COUNT];
        String path = base.getPath();
        String name = path.startsWith(DIR) && path.endsWith(".png") ? path.substring(DIR.length(), path.length() - 4) : null;
        for (int i = 0; i < COUNT; i++) {
            out[i] = i == 0 || name == null || name.contains("/") || KEEP.contains(name) ? base
                    : ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, DIR + "paint/" + i + "/" + name + ".png");
        }
        return out;
    }
}
