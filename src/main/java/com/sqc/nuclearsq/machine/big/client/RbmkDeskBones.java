package com.sqc.nuclearsq.machine.big.client;

import java.util.Map;
import java.util.WeakHashMap;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkDesk;
import com.sqc.nuclearsq.machine.big.RbmkDeskLayout;
import com.sqc.nuclearsq.machine.big.RbmkLayout;

import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

public final class RbmkDeskBones {
    private static final Map<BakedGeoModel, Bones> CACHE = new WeakHashMap<>();

    private record Bones(RbmkLayout layout, GeoBone[][] acts, GeoBone[] on, GeoBone[] off, int[] ann, GeoBone[] needles) {}

    private RbmkDeskBones() {}

    private static Bones build(AnimationProcessor<?> ap, RbmkLayout L) {
        GeoBone[][] acts = new GeoBone[L.size()][];
        for (int k = 0; k < L.size(); k++) {
            int i = L.ids[k], n = RbmkDesk.STOPS[i];
            acts[k] = new GeoBone[n];
            String base = "act_" + RbmkDesk.IDS[i].replace('.', '_') + "_";
            for (int s = 0; s < n; s++) acts[k][s] = (GeoBone) ap.getBone(base + s);
        }
        int n = L.lamps.length;
        int[] ann = new int[n];
        GeoBone[] on = new GeoBone[n], off = new GeoBone[n];
        for (int j = 0; j < n; j++) {
            String name = RbmkDeskLayout.LAMPS[L.lamps[j]];
            String[] s = name.split("_");
            ann[j] = s[0].equals("ann") ? Integer.parseInt(s[1]) * 40 + Integer.parseInt(s[2]) : -1;
            on[j] = (GeoBone) ap.getBone("led_" + name);
            off[j] = (GeoBone) ap.getBone("led_" + name + "_x");
        }
        GeoBone[] needles = new GeoBone[RbmkLayout.GAUGES];
        for (int g = 0; g < needles.length; g++) needles[g] = (GeoBone) ap.getBone("act_ndl_" + g / 4 + "_" + g % 4);
        return new Bones(L, acts, on, off, ann, needles);
    }

    public static long variant(BigMachineBlockEntity be) {
        RbmkLayout L = RbmkLayout.of(be.machine());
        if (L == null || be.machine() == com.sqc.nuclearsq.machine.big.BigMachine.RBMK_GAUGE_PANEL) return 0L;
        RbmkDesk.View v = be.rbmkDeskView();
        long t = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        boolean phase = (t / 8) % 2 == 0;
        int[] ann = ANN.computeIfAbsent(L, RbmkDeskBones::ann);
        long h = 0xCBF29CE484222325L;
        for (int k = 0; k < L.size(); k++) h = (h ^ (v == null ? 0 : v.pos[L.ids[k]])) * 0x100000001B3L;
        for (int j = 0; j < L.lamps.length; j++) {
            boolean lit = v != null && v.lamps.get(L.lamps[j]);
            if (lit && !phase && ann[j] >= 0 && v.blink.get(ann[j])) lit = false;
            h = (h ^ (lit ? 1 : 2)) * 0x100000001B3L;
        }
        return h == 0 ? 1 : h;
    }

    private static final Map<RbmkLayout, int[]> ANN = new java.util.IdentityHashMap<>();

    private static int[] ann(RbmkLayout L) {
        int[] ann = new int[L.lamps.length];
        for (int j = 0; j < ann.length; j++) {
            String[] s = RbmkDeskLayout.LAMPS[L.lamps[j]].split("_");
            ann[j] = s[0].equals("ann") ? Integer.parseInt(s[1]) * 40 + Integer.parseInt(s[2]) : -1;
        }
        return ann;
    }

    public static void apply(AnimationProcessor<?> ap, BakedGeoModel model, BigMachineBlockEntity be) {
        RbmkLayout L = RbmkLayout.of(be.machine());
        if (L == null) return;
        Bones c = CACHE.get(model);
        if (c == null || c.layout != L) CACHE.put(model, c = build(ap, L));
        RbmkDesk.View v = be.rbmkDeskView();
        long t = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        boolean phase = (t / 8) % 2 == 0;
        for (int k = 0; k < c.acts.length; k++) {
            GeoBone[] b = c.acts[k];
            int p = v == null ? 0 : v.pos[L.ids[k]];
            for (int s = 0; s < b.length; s++) if (b[s] != null) b[s].setHidden(s != p);
        }
        for (int g = 0; g < c.needles.length; g++) {
            if (c.needles[g] == null) continue;
            float f = v == null ? 0f : RbmkDesk.gauge(v.vals, g);
            c.needles[g].setRotZ((float) Math.toRadians(f * 270f - 135f));
        }
        for (int j = 0; j < c.on.length; j++) {
            boolean lit = v != null && v.lamps.get(L.lamps[j]);
            if (lit && !phase && c.ann[j] >= 0 && v.blink.get(c.ann[j])) lit = false;
            if (c.on[j] != null) c.on[j].setHidden(!lit);
            if (c.off[j] != null) c.off[j].setHidden(lit);
        }
    }
}
