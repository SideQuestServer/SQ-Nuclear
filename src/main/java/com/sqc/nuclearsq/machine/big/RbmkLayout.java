package com.sqc.nuclearsq.machine.big;

public final class RbmkLayout {
    public static final int SCR_CRT0 = 0, SCR_CRT1 = 1, SCR_LOG = 2, SCR_MAP = 3, SCR_REC0 = 4, SCR_REC1 = 5, SCR_KEYS = 6, SCR_G0 = 7, GAUGES = 16;

    public final String name;
    public final int[] ids;
    public final float[] box, extra, sub, aff, scr, mapg, tag;
    public final int[] subStart, region;
    public final String[] tags;
    public final int[] lamps;
    public final String[] lampNames;
    private final int[] local;

    public RbmkLayout(String name, String[] ids, float[] box, float[] extra, int[] subStart, float[] sub, float[] scr, float[] mapg, int[] region,
            float[] aff, String[] tags, float[] tag, String[] lampNames) {
        this.name = name;
        this.box = box;
        this.extra = extra;
        this.subStart = subStart;
        this.sub = sub;
        this.scr = scr;
        this.mapg = mapg;
        this.region = region;
        this.aff = aff;
        this.tags = tags;
        this.tag = tag;
        this.lampNames = lampNames;
        this.ids = new int[ids.length];
        this.local = new int[RbmkDesk.N];
        java.util.Arrays.fill(local, -1);
        for (int i = 0; i < ids.length; i++) {
            int g = RbmkDesk.index(ids[i]);
            if (g < 0) throw new IllegalStateException(name + ": unbekannte Steuerung " + ids[i]);
            this.ids[i] = g;
            local[g] = i;
        }
        this.lamps = new int[lampNames.length];
        for (int i = 0; i < lampNames.length; i++) {
            lamps[i] = RbmkDesk.lampIndex(lampNames[i]);
            if (lamps[i] < 0) throw new IllegalStateException(name + ": unbekannte Lampe " + lampNames[i]);
        }
    }

    public int size() {
        return ids.length;
    }

    public int local(int global) {
        return global < 0 || global >= local.length ? -1 : local[global];
    }

    public boolean hasScreen(int k) {
        return scr != null && k * 6 + 5 < scr.length && scr[k * 6] >= 0;
    }

    public int screenRegion(int k) {
        return (int) scr[k * 6];
    }

    public static RbmkLayout of(BigMachine m) {
        return RbmkModuleLayouts.of(m);
    }
}
