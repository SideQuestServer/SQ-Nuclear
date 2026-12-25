package com.sqc.nuclearsq.fauna;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;

public final class CraterShape {
    private CraterShape() {}

    public static final int SPORES = 0, SHRAPNEL = 1, GORE = 2, FLASH = 3;
    public static final float CHARGED = 1.35f;
    private static final int REACH = 6, DEPTH = 4;

    static float noise(int x, int y, int z, int seed) {
        int h = x * 0x2C1B3C6D ^ y * 0x297A2D39 ^ z * 0x5A6B7C8D ^ seed * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return ((h ^ h >>> 16) >>> 8) / 8388608f - 1;
    }

    private static boolean inside(int look, double x, double y, double z, float n) {
        double flat = Math.hypot(x, z);
        return switch (look) {
            case SPORES -> flat * flat / 15 + y * y / 3.2 + n * 0.25 < 1;
            case SHRAPNEL -> flat < 2.5 + 0.33 * y + n * 0.45;
            case GORE -> flat / (2.1 + 1.5 * Math.abs(Math.sin(Math.atan2(z, x) * 2.5 + 0.6)) + n * 0.4) - y * 0.3 < 1.02;
            default -> flat * flat + y * y * 1.05 < 18.6;
        };
    }

    public static Set<BlockPos> of(BlockPos ground, int look, float scale, int seed) {
        Set<BlockPos> out = new LinkedHashSet<>();
        int reach = Math.round(REACH * scale), depth = Math.round(DEPTH * scale);
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            int low = -1;
            for (int k = 0; k < depth; k++) if (inside(look, x / scale, (-k - 0.5 + (look == FLASH ? 0.3 : 0)) / scale, z / scale, noise(x, k, z, seed))) low = k;
            for (int k = 0; k <= low; k++) out.add(ground.offset(x, -k, z));
        }
        return out;
    }
}
