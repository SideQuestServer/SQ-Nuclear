package com.sqc.nuclearsq.data;

import net.minecraft.nbt.CompoundTag;

public record CoreMap(int side, int[] x, int[] z, byte[] type, float[] heat, float[] rod, float[] fuel, boolean fuelRods) {
    public static final int EMPTY = 0, GRAPHITE = 1, FUEL = 2, CONTROL = 3, SCRAM = 4, SENSOR = 5, BROKEN = 6;

    public int size() {
        return type.length;
    }

    public CompoundTag write() {
        CompoundTag t = new CompoundTag();
        int n = size();
        int[] h = new int[n], r = new int[n], f = new int[n];
        for (int i = 0; i < n; i++) {
            h[i] = Math.round(heat[i] * 1000);
            r[i] = Math.round(rod[i] * 1000);
            f[i] = Math.round(fuel[i] * 1000);
        }
        t.putInt("side", side);
        t.putBoolean("fuelRods", fuelRods);
        t.putIntArray("x", x);
        t.putIntArray("z", z);
        t.putByteArray("type", type);
        t.putIntArray("heat", h);
        t.putIntArray("rod", r);
        t.putIntArray("fuel", f);
        return t;
    }

    public static CoreMap read(CompoundTag t) {
        int[] x = t.getIntArray("x"), z = t.getIntArray("z"), h = t.getIntArray("heat"), r = t.getIntArray("rod"), f = t.getIntArray("fuel");
        byte[] type = t.getByteArray("type");
        int n = Math.min(Math.min(x.length, z.length), Math.min(type.length, Math.min(h.length, Math.min(r.length, f.length))));
        float[] heat = new float[n], rod = new float[n], fuel = new float[n];
        int[] xx = new int[n], zz = new int[n];
        byte[] ty = new byte[n];
        for (int i = 0; i < n; i++) {
            xx[i] = x[i];
            zz[i] = z[i];
            ty[i] = type[i];
            heat[i] = h[i] / 1000f;
            rod[i] = r[i] / 1000f;
            fuel[i] = f[i] / 1000f;
        }
        return new CoreMap(Math.max(1, t.getInt("side")), xx, zz, ty, heat, rod, fuel, t.getBoolean("fuelRods"));
    }
}
