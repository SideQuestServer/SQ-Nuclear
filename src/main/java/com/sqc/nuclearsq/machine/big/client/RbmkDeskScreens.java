package com.sqc.nuclearsq.machine.big.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.data.client.PanelDraw;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkDesk;
import com.sqc.nuclearsq.machine.big.RbmkLayout;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;

public final class RbmkDeskScreens {
    private static final java.util.Map<String, String> ANN = java.util.Map.ofEntries(
            java.util.Map.entry("rupture", "CHANNEL|RUPTURE"), java.util.Map.entry("az5", "AZ-5|SCRAM"), java.util.Map.entry("channel_hot", "CHANNEL|HOT"),
            java.util.Map.entry("lid_hot", "TOP LID|HOT"), java.util.Map.entry("overpower", "OVER|POWER"), java.util.Map.entry("period", "SHORT|PERIOD"),
            java.util.Map.entry("test_mode", "TEST|MODE"), java.util.Map.entry("incomplete", "CORE|INCOMPLETE"), java.util.Map.entry("rod_margin", "ROD|MARGIN"),
            java.util.Map.entry("channel_warm", "CHANNEL|WARM"), java.util.Map.entry("xenon", "XENON|HIGH"), java.util.Map.entry("power_high", "POWER|HIGH"),
            java.util.Map.entry("auto_off", "AUTO|OFF"), java.util.Map.entry("no_fuel", "NO|FUEL"), java.util.Map.entry("burnup", "BURNUP|HIGH"),
            java.util.Map.entry("no_water", "NO|WATER"), java.util.Map.entry("pumps_off", "PUMPS|OFF"), java.util.Map.entry("steam_blocked", "STEAM|BLOCKED"),
            java.util.Map.entry("eccs_active", "ECCS|ACTIVE"), java.util.Map.entry("turbine_trip", "TURBINE|TRIP"), java.util.Map.entry("no_link", "NO|LINK"),
            java.util.Map.entry("water_low", "WATER|LOW"), java.util.Map.entry("pumps_left", "PUMPS|LEFT"), java.util.Map.entry("pumps_right", "PUMPS|RIGHT"),
            java.util.Map.entry("feed_pumps", "FEED|PUMPS"), java.util.Map.entry("steam_dump", "STEAM|DUMP"), java.util.Map.entry("bypass", "BYPASS|OPEN"),
            java.util.Map.entry("eccs_unarmed", "ECCS|UNARMED"), java.util.Map.entry("diesel", "DIESEL|RUNNING"), java.util.Map.entry("generator_off", "GENERATOR|OFF"));
    private static final String P = "gui.nuclearsq.rbmk_desk.scr.";

    private RbmkDeskScreens() {}

    private static int color(RbmkDesk.View dv, int rgb) {
        float f = new float[] {0.55f, 0.8f, 1f}[Math.max(0, Math.min(2, dv.pos("rot.2.5")))];
        int r = (int) ((rgb >> 16 & 255) * f), g = (int) ((rgb >> 8 & 255) * f), b = (int) ((rgb & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    public static void render(RbmkLayout L, byte[] v, RbmkDesk.View dv, PoseStack pose, MultiBufferSource buffers, long time, boolean far) {
        float[] S = L.scr;
        for (int k = RbmkLayout.SCR_CRT0; k <= RbmkLayout.SCR_CRT1; k++) {
            if (!L.hasScreen(k)) continue;
            int o = k * 6;
            RbmkRender.region(L, pose, (int) S[o]);
            if (far) {
                FarPanels.screen(pose, S[o + 1], S[o + 2], S[o + 3], S[o + 4] / 16, S[o + 5] / 16);
                pose.popPose();
                continue;
            }
            PanelDraw d = PanelDraw.at(pose, buffers, S[o + 1], S[o + 2], S[o + 3], 180);
            d.fill(0, 0, S[o + 4] * 4, S[o + 5] * 4, 0xFF07130C);
            d.layer();
            List<Component> lines = dv.vals[RbmkDesk.V_STATE] < 0 ? List.of(Component.translatable(P + "no_link"))
                    : k == 0 ? monitor1(v, dv) : monitor2(v, dv);
            int col = color(dv, dv.vals[RbmkDesk.V_STATE] < 0 ? 0xFF5050 : 0x43E88D);
            float w = S[o + 4] * 4, h = S[o + 5] * 4, lh = Math.min(7.2f, (h - 4) / 11f), y = 3;
            for (Component c : lines) {
                if (y > h - lh) break;
                d.textFit(c, 3, y, lh / 9.6f, w - 6, col);
                y += lh;
            }
            d.end();
            pose.popPose();
        }
        if (L.hasScreen(RbmkLayout.SCR_LOG)) log(L, dv, pose, buffers);
        for (int k = 0; k < 2; k++) if (L.hasScreen(RbmkLayout.SCR_REC0 + k)) recorder(L, dv, k, pose, buffers);
        gauges(L, dv, pose, buffers);
        tags(L, pose, buffers);
        annunciators(L, pose, buffers);
    }

    private static void gauges(RbmkLayout L, RbmkDesk.View dv, PoseStack pose, MultiBufferSource buffers) {
        float[] S = L.scr;
        int col = color(dv, 0xB4FFC8);
        for (int g = 0; g < RbmkLayout.GAUGES; g++) {
            int k = RbmkLayout.SCR_G0 + g;
            if (!L.hasScreen(k)) continue;
            String txt = RbmkDesk.gaugeText(dv.vals, g);
            if (txt.isEmpty()) continue;
            int o = k * 6;
            RbmkRender.region(L, pose, (int) S[o]);
            PanelDraw d = PanelDraw.at(pose, buffers, S[o + 1], S[o + 2], S[o + 3], 180);
            float w = S[o + 4] * 4, h = S[o + 5] * 4;
            net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
            Component c = Component.literal(txt);
            float sc = Math.min((h - 1) / 8f, (w - 2) / Math.max(1, font.width(c)));
            d.text(c, (w - font.width(c) * sc) / 2, (h - 7 * sc) / 2, sc, col);
            d.end();
            pose.popPose();
        }
    }

    private static void recorder(RbmkLayout L, RbmkDesk.View dv, int k, PoseStack pose, MultiBufferSource buffers) {
        float[] S = L.scr;
        int o = (RbmkLayout.SCR_REC0 + k) * 6;
        byte[] r = dv.rec[k];
        float w = S[o + 4] * 4, h = S[o + 5] * 4;
        RbmkRender.region(L, pose, (int) S[o]);
        PanelDraw d = PanelDraw.at(pose, buffers, S[o + 1], S[o + 2], S[o + 3], 180);
        int n = r.length;
        float step = h / RbmkDesk.REC_N, px = -1;
        for (int j = 0; j < n; j++) {
            float x = 1 + (r[n - 1 - j] & 0xFF) / 250f * (w - 3), y = 4 + j * step;
            if (y > h - 1) break;
            d.fill(x, y, x + 1.2f, y + Math.max(1.2f, step), 0xFFC0201A);
            if (px >= 0) d.fill(Math.min(px, x), y - 0.3f, Math.max(px, x) + 1.2f, y + 0.6f, 0xFFC0201A);
            px = x;
        }
        float pen = n > 0 ? 1 + (r[n - 1] & 0xFF) / 250f * (w - 3) : 1;
        d.layer();
        d.fill(pen - 1.2f, 0.4f, pen + 2.4f, 4.4f, 0xFF2A2E33);
        d.end();
        pose.popPose();
    }

    private static void annunciators(RbmkLayout L, PoseStack pose, MultiBufferSource buffers) {
        float[] b = L.box;
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < 40; i++) {
                int c = L.local(RbmkDesk.index("ann." + row + "." + i));
                if (c < 0) continue;
                String key = RbmkDesk.ALARM_KEYS[row][i];
                String txt = key == null ? "SPARE" : ANN.getOrDefault(key, key.toUpperCase(java.util.Locale.ROOT));
                float x1 = b[c * 6 + 3], y1 = b[c * 6 + 4], z0 = b[c * 6 + 2];
                float w = (x1 - b[c * 6]) * 64, h = (y1 - b[c * 6 + 1]) * 64;
                RbmkRender.region(L, pose, L.region[c]);
                PanelDraw d = PanelDraw.at(pose, buffers, x1, y1, z0 - 0.003, 180);
                String[] ln = txt.split("\\|");
                float mw = 1;
                for (String l : ln) mw = Math.max(mw, d.width(Component.literal(l)));
                float sc = Math.min(h * 0.8f / (ln.length * 9 - 1), (w - 1.5f) / mw), lh = 9 * sc, y = (h - ln.length * lh + sc) / 2;
                for (String l : ln) {
                    Component t = Component.literal(l);
                    float tw = d.width(t) * sc;
                    d.text(t, (w - tw) / 2, y, sc, 0xFF15171A);
                    y += lh;
                }
                d.end();
                pose.popPose();
            }
        }
    }

    private static void tags(RbmkLayout L, PoseStack pose, MultiBufferSource buffers) {
        net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
        float[] t = L.tag;
        for (int i = 0; i < L.tags.length; i++) {
            float x = t[i * 7 + 1], y = t[i * 7 + 2], z = t[i * 7 + 3], w = t[i * 7 + 4] * 64, h = t[i * 7 + 5] * 64;
            RbmkRender.region(L, pose, (int) t[i * 7 + 6]);
            Component c = Component.literal(L.tags[i]);
            float tw = font.width(c);
            float sc = Math.min(h * 0.72f / 9f, (w - 2) / Math.max(1, tw));
            float ox = (w - tw * sc) / 2, oy = (h - 8 * sc) / 2;
            PanelDraw d;
            if (t[i * 7] == 0) {
                d = PanelDraw.at(pose, buffers, x, y, z - 0.003, 180);
                d.text(c, ox, oy, sc, 0xFFE6E6E6);
                d.end();
            } else {
                pose.pushPose();
                pose.translate(x, y + 0.003f, z);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                d = PanelDraw.at(pose, buffers, 0, 0, 0, 180);
                d.text(c, ox, oy, sc, 0xFFE6E6E6);
                d.end();
                pose.popPose();
            }
            pose.popPose();
        }
    }

    private static Component line(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    private static List<Component> monitor1(byte[] v, RbmkDesk.View dv) {
        int[] x = dv.vals;
        List<Component> l = new ArrayList<>();
        int page = dv.pos("rot.1.1");
        l.add(line("title1." + page));
        if (page == 0) {
            l.add(line("state", Component.translatable("gui.nuclearsq.rbmk_desk.state." + x[RbmkDesk.V_STATE])));
            l.add(line("power", x[RbmkDesk.V_POWER] / 10f, Math.round(x[RbmkDesk.V_POWER] * 3.2f)));
            l.add(line("temp", x[RbmkDesk.V_MAXT], x[RbmkDesk.V_AVGT]));
            l.add(line("steam", x[RbmkDesk.V_STEAM]));
            l.add(line("feed", x[RbmkDesk.V_FEED]));
            l.add(line("xenon", x[RbmkDesk.V_XENON] / 10f));
            l.add(line("react", String.format("%+.3f", x[RbmkDesk.V_REACT] / 1000f)));
            l.add(line("period", x[RbmkDesk.V_PERIOD] >= 9999 ? "--" : String.valueOf(x[RbmkDesk.V_PERIOD])));
            l.add(line("rods", x[RbmkDesk.V_RODS]));
        } else if (page == 1) {
            int target = v.length > RbmkCore.forView(v.length).N * 3 + 3 ? v[RbmkCore.forView(v.length).N * 3 + 3] & 0xFF : 0;
            l.add(line("auto", RbmkDesk.value(RbmkDesk.index("rot.0.1"), dv.pos("rot.0.1"))));
            l.add(line("target", target));
            l.add(line("rods", x[RbmkDesk.V_RODS]));
            l.add(line("drive", RbmkDesk.value(RbmkDesk.index("rot.0.3"), dv.pos("rot.0.3")), RbmkDesk.value(RbmkDesk.index("rot.0.0"), dv.pos("rot.0.0"))));
            l.add(line("speed", RbmkDesk.value(RbmkDesk.index("rot.0.2"), dv.pos("rot.0.2"))));
            StringBuilder a = new StringBuilder(), m = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                a.append(dv.pos("ksw.0." + i) != 0 ? (char) ('1' + i) : '-');
                m.append(dv.pos("ksw.1." + i) != 0 ? (char) ('1' + i) : '-');
            }
            l.add(line("groups", a.toString(), m.toString()));
            l.add(line("selected", dv.sel.cardinality()));
        } else {
            int left = 0, right = 0, feeds = 0, valves = 0;
            for (int i = 0; i < 4; i++) {
                left += dv.pos("pump." + i);
                right += dv.pos("pump." + (i + 4));
                feeds += dv.pos("ktg." + i);
            }
            for (int i = 0; i < 8; i++) valves += dv.pos("tog." + i);
            l.add(line("pumps", left, dv.pos("sl.2") * 10, right, dv.pos("sl.3") * 10));
            l.add(line("feeds", feeds, dv.pos("sl.1") * 10));
            l.add(line("feed", x[RbmkDesk.V_FEED]));
            l.add(line("valves", valves));
            l.add(line("steam", x[RbmkDesk.V_STEAM]));
            l.add(line("dump", x[RbmkDesk.V_DUMP]));
            l.add(line("eccs", RbmkDesk.value(RbmkDesk.index("ksw.2.4"), dv.pos("ksw.2.4"))));
        }
        return l;
    }

    private static List<Component> monitor2(byte[] v, RbmkDesk.View dv) {
        List<Component> l = new ArrayList<>();
        int page = dv.pos("rot.1.2");
        l.add(line("title2." + page));
        if (page == 0) {
            int skip = dv.crt[3 + 2] * 4, n = 0;
            for (int k = 0; k < RbmkDesk.ANN; k++) {
                int li = RbmkDesk.lampIndex("ann_" + k / 40 + "_" + k % 40);
                if (li < 0 || !dv.lamps.get(li)) continue;
                String key = RbmkDesk.ALARM_KEYS[k / 40][k % 40];
                if (key == null) continue;
                if (n++ < skip) continue;
                l.add(Component.translatable("gui.nuclearsq.rbmk_desk.alarm." + key));
            }
            if (n == 0) l.add(line("no_alarms"));
        } else if (page == 1) {
            for (int j = 0; j + 3 < dv.log.length; j += 4) l.add(RbmkDesk.logLine(dv.log[j], dv.log[j + 1], dv.log[j + 2], dv.log[j + 3]));
            if (dv.log.length == 0) l.add(line("no_log"));
        } else {
            List<Integer> sel = new ArrayList<>();
            for (int i = dv.sel.nextSetBit(0); i >= 0 && i < RbmkCore.forView(v.length).N; i = dv.sel.nextSetBit(i + 1)) sel.add(i);
            if (sel.isEmpty()) {
                l.add(line("no_sel"));
                return l;
            }
            int i = sel.get(Math.floorMod(dv.crt[3 + 1], sel.size()));
            int type = v.length > i * 3 ? v[i * 3] & 7 : 0;
            l.add(line("channel", RbmkCore.forView(v.length).DX[i], RbmkCore.forView(v.length).DZ[i], Component.translatable("gui.nuclearsq.rbmk_desk.type." + type)));
            if (v.length > i * 3 + 2) {
                l.add(line("ch_temp", (v[i * 3 + 1] & 0xFF) * 8));
                if (type == RbmkCore.CONTROL || type == RbmkCore.SCRAM) l.add(line("ch_rod", v[i * 3 + 2] & 0xFF, RbmkCore.forView(v.length).GROUP[i] + 1));
                if (type == RbmkCore.FUEL) l.add(line("ch_fuel", i < dv.burn.length ? dv.burn[i] : 0));
            }
        }
        return l;
    }

    private static void log(RbmkLayout L, RbmkDesk.View dv, PoseStack pose, MultiBufferSource buffers) {
        float[] S = L.scr;
        RbmkRender.region(L, pose, (int) S[12]);
        pose.pushPose();
        pose.translate(S[13], S[14], S[15]);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        PanelDraw d = PanelDraw.at(pose, buffers, 0, 0, 0, 180);
        float y = 2, w = S[16] * 4 - 4, h = S[17] * 4 - 4;
        for (int j = 0; j + 3 < dv.log.length; j += 4) {
            if (y > h - 2) break;
            d.textFit(RbmkDesk.logLine(dv.log[j], dv.log[j + 1], dv.log[j + 2], dv.log[j + 3]), 2, y, 0.42f, w, 0xFFFFFFFF);
            y += 8.6f;
        }
        d.end();
        pose.popPose();
        pose.popPose();
    }
}
