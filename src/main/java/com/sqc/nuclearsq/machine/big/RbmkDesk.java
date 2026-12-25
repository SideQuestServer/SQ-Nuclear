package com.sqc.nuclearsq.machine.big;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.MonitorTerminal;
import com.sqc.nuclearsq.registry.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class RbmkDesk {
    public static final String[] IDS = RbmkDeskLayout.IDS;
    public static final int N = IDS.length, LAMP_N = RbmkDeskLayout.LAMPS.length;
    public static final String[] KIND = new String[N];
    public static final int[] A = new int[N], B = new int[N], STOPS = new int[N];
    private static final Map<String, Integer> INDEX = new HashMap<>(), LAMP = new HashMap<>();
    public static final int ANN = 80, VALS = 12, LOG_SHOWN = 5, LOG_MAX = 50;
    public static final int V_POWER = 0, V_MAXT = 1, V_AVGT = 2, V_STEAM = 3, V_XENON = 4, V_REACT = 5, V_FEED = 6, V_OUT = 7, V_RODS = 8, V_PERIOD = 9, V_DUMP = 10, V_STATE = 11;

    static {
        for (int i = 0; i < N; i++) {
            String[] p = IDS[i].split("\\.");
            KIND[i] = p[0];
            A[i] = p.length > 1 ? Integer.parseInt(p[1]) : 0;
            B[i] = p.length > 2 ? Integer.parseInt(p[2]) : 0;
            STOPS[i] = switch (p[0]) {
                case "pump", "ktg", "ksw", "rtg", "tog" -> 2;
                case "sl" -> 11;
                case "rot" -> 3;
                default -> 0;
            };
            INDEX.put(IDS[i], i);
        }
        for (int i = 0; i < LAMP_N; i++) LAMP.put(RbmkDeskLayout.LAMPS[i], i);
    }

    public static int index(String id) {
        Integer i = INDEX.get(id);
        return i == null ? -1 : i;
    }

    public static int lampIndex(String id) {
        Integer i = LAMP.get(id);
        return i == null ? -1 : i;
    }

    public static final String[][] ALARM_KEYS = new String[2][40];

    static {
        String[] r0 = {"rupture", "az5", "channel_hot", "lid_hot", "overpower", "period", "test_mode", "incomplete", "rod_margin"};
        String[] r1 = {"channel_warm", "xenon", "power_high", "auto_off", "no_fuel", "burnup"};
        String[] c0 = {"no_water", "pumps_off", "steam_blocked", "eccs_active", "turbine_trip", "no_link"};
        String[] c1 = {"water_low", "pumps_left", "pumps_right", "feed_pumps", "steam_dump", "bypass", "eccs_unarmed", "diesel", "generator_off"};
        for (int i = 0; i < r0.length; i++) ALARM_KEYS[0][i] = r0[i];
        for (int i = 0; i < r1.length; i++) ALARM_KEYS[1][i] = r1[i];
        for (int i = 0; i < c0.length; i++) ALARM_KEYS[0][20 + i] = c0[i];
        for (int i = 0; i < c1.length; i++) ALARM_KEYS[1][20 + i] = c1[i];
    }

    public static final String[] STATUS_KEYS = {"running", "auto", "az5", "test_mode", "eccs_armed", "eccs_active", "pumps_left", "pumps_right", "feed_ok", "turbine", "generator", "link",
            "steam_dump", "bypass", "diesel", "light", "vent", "crane", "refuel", "cover_gas", "drain", "sample", "radiation", "clock"};

    private final byte[] pos = new byte[N];
    private final BitSet selected = new BitSet();
    private final boolean[] active = new boolean[ANN], acked = new boolean[ANN];
    private final BitSet lamps = new BitSet(LAMP_N), blink = new BitSet(ANN);
    private final int[] vals = new int[VALS];
    private final byte[] burn;
    private final float[] peak = new float[6];
    public static final int REC_N = 64;
    private final byte[][] rec = {new byte[0], new byte[0]};
    private final int[] recAcc = new int[2];
    private final ArrayDeque<int[]> log = new ArrayDeque<>();
    private int lampTest, az1Flash, az3Flash, siren;
    private boolean emergencyPump, linked, dirty = true;
    private int tick, version;

    public RbmkDesk(int n) {
        burn = new byte[n];
        for (int i = 0; i < N; i++) pos[i] = (byte) defaultPos(i);
    }

    private static int defaultPos(int i) {
        int a = A[i], b = B[i];
        return switch (KIND[i]) {
            case "pump" -> 1;
            case "ktg" -> a < 4 || a == 6 || a == 7 || a == 9 || a == 11 ? 1 : 0;
            case "sl" -> a == 0 ? 5 : 10;
            case "ksw" -> a < 2 ? 1 : b == 1 || b == 2 || b == 3 || b == 4 || b == 6 ? 1 : 0;
            case "rtg" -> a < 5 || a == 7 || a == 10 ? 1 : 0;
            case "rot" -> a == 0 && b == 2 || a == 0 && b == 3 ? 1 : a == 2 && b >= 4 ? 1 : 0;
            case "tog" -> a < 8 || a == 10 || a == 11 || a == 12 || a == 15 ? 1 : 0;
            default -> 0;
        };
    }

    public int pos(String id) {
        int i = index(id);
        return i < 0 ? 0 : pos[i];
    }

    private boolean on(String id) {
        return pos(id) != 0;
    }

    private void set(String id, int v) {
        int i = index(id);
        if (i >= 0 && pos[i] != v) {
            pos[i] = (byte) v;
            mark();
        }
    }

    private void mark() {
        dirty = true;
        version++;
    }

    public int version() {
        return version;
    }

    public boolean takeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    public void tick(BigMachineBlockEntity console, @Nullable BigMachineBlockEntity hull) {
        if (!(console.getLevel() instanceof ServerLevel level)) return;
        tick++;
        linked = hull != null;
        if (lampTest > 0 && --lampTest == 0) mark();
        if (az1Flash > 0) az1Flash--;
        if (az3Flash > 0) az3Flash--;
        RbmkCore c = hull == null ? null : hull.rbmk();
        if (tick % 10 != 0) return;
        if (c != null) push(c);
        boolean was = lamps.get(0);
        refresh(c);
        record();
        if (tick % 20 == 0) sounds(level, console.getBlockPos());
        if (was != lamps.get(0) || tick % 20 == 0) mark();
    }

    private int pumpsOn(int from) {
        int n = 0;
        for (int i = from; i < from + 4; i++) if (on("pump." + i)) n++;
        return n;
    }

    private boolean eccsActive(@Nullable RbmkCore c) {
        if (on("tog.14")) return true;
        return c != null && on("ksw.2.4") && !on("ksw.2.7") && c.started() && c.waterRatio() < 0.5f && c.power() > 0.05f;
    }

    private void push(RbmkCore c) {
        RbmkCore.Desk d = new RbmkCore.Desk();
        float left = pumpsOn(0) * pos("sl.2") / 10f, right = pumpsOn(4) * pos("sl.3") / 10f;
        float circ = (left + right) / 8f;
        int feedOn = 0;
        for (int i = 0; i < 4; i++) if (on("ktg." + i)) feedOn++;
        float feed = feedOn / 4f * (on("ksw.2.2") ? 1f : pos("sl.1") / 10f);
        float water = Math.min(circ, feed);
        if (eccsActive(c)) {
            int strands = (on("rtg.0") ? 1 : 0) + (on("rtg.1") ? 1 : 0) + (on("rtg.2") ? 1 : 0);
            water = Math.max(water, strands / 3f);
        }
        if (emergencyPump) water = Math.max(water, 0.5f);
        d.feed = Mth.clamp(water, 0f, 1f);
        int valves = 0;
        for (int i = 0; i < 8; i++) if (on("tog." + i)) valves++;
        boolean turbine = on("ksw.2.1") && (on("tog.10") || on("tog.11"));
        d.out = turbine ? valves / 8f : 0f;
        float dump = (on("tog.8") ? 0.5f : 0f) + (on("tog.9") ? pos("rot.2.3") / 2f : 0f);
        d.dump = Mth.clamp(dump, 0f, 1f);
        d.autoDump = on("ksw.2.6");
        int auto = 0, manual = 0;
        for (int i = 0; i < 8; i++) {
            if (on("ksw.0." + i)) auto |= 1 << i;
            if (on("ksw.1." + i)) manual |= 1 << i;
        }
        d.autoMask = auto;
        d.manualMask = manual;
        d.drive = pos("rot.0.3") - 1;
        d.scope = pos("rot.0.0");
        d.speed = new float[] {0.02f, 0.05f, 0.1f}[Mth.clamp(pos("rot.0.2"), 0, 2)];
        d.gain = pos("rot.0.1") == 2 ? 0.8f : 0.4f;
        d.selected.or(selected);
        c.desk(d);
        set("ksw.2.0", c.started() ? 1 : 0);
        if (!c.auto() && pos("rot.0.1") != 0) set("rot.0.1", 0);
        if (c.auto() && pos("rot.0.1") == 0) set("rot.0.1", 1);
        set("sl.0", Mth.clamp(Math.round(c.powerTarget() / 10f), 0, 10));
    }

    private void refresh(@Nullable RbmkCore c) {
        boolean[] now = new boolean[ANN];
        float maxT = c == null ? 0 : c.maxTemp(), avgT = c == null ? 0 : c.avgTemp();
        boolean run = c != null && c.started();
        int valves = 0;
        for (int i = 0; i < 8; i++) if (on("tog." + i)) valves++;
        boolean turbine = on("ksw.2.1") && (on("tog.10") || on("tog.11"));
        if (c != null) {
            now[0] = c.count(RbmkCore.BROKEN) > 0;
            now[1] = c.az5();
            now[2] = maxT > 900;
            now[3] = avgT > 1200;
            now[4] = c.power() > 1.1f;
            now[5] = run && c.reactivity() > 0.01f;
            now[6] = on("ksw.2.7");
            now[7] = c.filled() < c.N;
            now[8] = run && c.rodSum() < 15;
            now[40] = maxT > 600;
            now[41] = c.xenon() > 0.5f;
            now[42] = run && c.power() * 100 > c.powerTarget() + 10;
            now[43] = run && !c.auto();
            now[44] = c.count(RbmkCore.FUEL) > 0 && c.fueled() == 0;
            boolean burn = false;
            for (int i = 0; i < c.N; i++) if (c.type(i) == RbmkCore.FUEL && c.fuel(i) > 0 && c.fuel(i) < RbmkCore.FUEL_UNIT / 10) burn = true;
            now[45] = burn;
            now[20] = run && c.waterRatio() < 0.5f;
            now[21] = run && pumpsOn(0) + pumpsOn(4) == 0;
            now[22] = run && (!turbine || valves == 0) && !on("tog.8") && !on("tog.9") && !on("ksw.2.6");
            now[24] = run && !turbine;
            now[60] = run && c.waterRatio() < 0.9f;
        }
        now[23] = eccsActive(c);
        now[25] = !linked;
        now[61] = pumpsOn(0) < 4;
        now[62] = pumpsOn(4) < 4;
        boolean feeds = true;
        for (int i = 0; i < 4; i++) feeds &= on("ktg." + i);
        now[63] = !feeds;
        now[64] = on("tog.9") && pos("rot.2.3") > 0 || c != null && c.dumped() > 0;
        now[65] = on("tog.8");
        now[66] = !on("ksw.2.4");
        now[67] = on("ktg.4") || on("ktg.5") || on("tog.13");
        now[68] = !on("tog.12");
        for (int k = 0; k < ANN; k++) {
            if (now[k] && !active[k]) {
                acked[k] = false;
                if (c != null) note(k < 40 ? 1 : 2, 100 + k, 0);
            }
            if (!now[k]) acked[k] = false;
            active[k] = now[k];
        }
        if (c != null) {
            vals[V_POWER] = Math.round(c.power() * 1000);
            vals[V_MAXT] = Math.round(maxT);
            vals[V_AVGT] = Math.round(avgT);
            vals[V_STEAM] = c.steamRate();
            vals[V_XENON] = Math.round(c.xenon() * 1000);
            vals[V_REACT] = Math.round(c.reactivity() * 100000);
            vals[V_FEED] = Math.round(c.waterRatio() * 100);
            vals[V_OUT] = valves * 100 / 8;
            vals[V_RODS] = Math.round(c.rodSum());
            vals[V_PERIOD] = c.reactivity() > 0.0001f ? Math.min(9999, Math.round(1f / (float) Math.log(1 + 3 * c.reactivity()))) : 9999;
            vals[V_DUMP] = c.dumped();
            vals[V_STATE] = c.state();
            for (int i = 0; i < Math.min(c.N, burn.length); i++) burn[i] = (byte) (c.type(i) == RbmkCore.FUEL ? Math.round(c.fuel(i) * 100f / RbmkCore.FUEL_UNIT) : 0);
        } else {
            java.util.Arrays.fill(vals, 0);
            vals[V_STATE] = -1;
        }
        float[] cur = counters();
        for (int k = 0; k < 6; k++) peak[k] = k == 5 ? (peak[k] == 0 ? cur[k] : Math.min(peak[k], cur[k])) : Math.max(peak[k], cur[k]);
        lamps.clear();
        blink.clear();
        boolean test = lampTest > 0;
        for (int i = 0; i < 8; i++) {
            boolean p = on("pump." + i), flow = !run || c.waterRatio() > 0.5f;
            lamp("pump_on_" + i, p && flow && linked);
            lamp("pump_off_" + i, !p || !flow);
        }
        for (int i = 0; i < 12; i++) lamp("ktg_" + i, on("ktg." + i));
        for (int i = 0; i < 4; i++) lamp("sd_sl_" + i, pos("sl." + i) > 0);
        lamp("btn_0", az1Flash > 0);
        lamp("btn_1", az3Flash > 0);
        lamp("btn_2", !on("tog.10") && !on("tog.11"));
        lamp("btn_3", emergencyPump);
        lamp("btn_4", test);
        for (int r = 0; r < 3; r++) for (int i = 0; i < 8; i++) lamp("ksw_" + r + "_" + i, on("ksw." + r + "." + i));
        for (int i = 0; i < 16; i++) lamp("tog_" + i, on("tog." + i));
        for (int k = 0; k < 2; k++) {
            lamp("crt_pw_" + k, linked);
            lamp("rec_pw_" + k, run && !on("rtg.11"));
        }
        for (int k = 0; k < ANN; k++) {
            lamp("ann_" + (k / 40) + "_" + (k % 40), active[k]);
            if (active[k] && !acked[k]) blink.set(k);
        }
        boolean[] st = status(c);
        for (int k = 0; k < 24; k++) lamp("st_" + (k / 12) + "_" + (k % 12), st[k]);
        for (int k = 0; k < 6; k++) digits(k, c == null ? -1 : Math.round(cur[k]));
        if (test) {
            lamps.set(0, LAMP_N);
            blink.clear();
        }
    }

    private void record() {
        int base = new int[] {1200, 12000, 72000}[Mth.clamp(pos("rot.1.5"), 0, 2)];
        for (int k = 0; k < 2; k++) {
            int li = lampIndex("rec_pw_" + k);
            if (li < 0 || !lamps.get(li) || vals[V_STATE] < 0) continue;
            int interval = Math.max(10, Math.round(base / (float) REC_N / new float[] {0.5f, 1f, 2f}[Mth.clamp(knob("rec", k, 0), 0, 2)]));
            recAcc[k] += 10;
            if (recAcc[k] < interval) continue;
            recAcc[k] = 0;
            int ch = Mth.clamp(pos("rot.1." + (3 + k)), 0, 2), range = Mth.clamp(knob("rec", k, 1), 0, 2);
            float v = switch (ch) {
                case 0 -> vals[V_POWER] / 10f / new float[] {50f, 100f, 200f}[range];
                case 1 -> vals[V_MAXT] / new float[] {300f, 600f, 1200f}[range];
                default -> vals[V_STEAM] / new float[] {2000f, 10000f, 50000f}[range];
            };
            byte[] old = rec[k];
            int n = Math.min(REC_N, old.length + 1);
            byte[] nw = new byte[n];
            System.arraycopy(old, old.length + 1 - n, nw, 0, n - 1);
            nw[n - 1] = (byte) Mth.clamp(Math.round(v * 250), 0, 250);
            rec[k] = nw;
        }
    }

    private float[] counters() {
        float p = vals[V_POWER] / 1000f;
        return new float[] {p * 3200f, vals[V_MAXT], Mth.clamp((vals[V_AVGT] - 100f) / 185f, 0f, 1.4f) * 70f, vals[V_STEAM], vals[V_RODS], vals[V_PERIOD]};
    }

    private static final String SEGS = "abcdefg";
    private static final String[] DIG = {"abcdef", "bc", "abged", "abgcd", "fgbc", "afgcd", "afgedc", "abc", "abcdefg", "abcfgd"};

    private void digits(int k, int v) {
        String s = v < 0 ? "" : String.valueOf(Math.min(9999, v));
        for (int j = 0; j < 4; j++) {
            int at = j - (4 - s.length());
            String seg = at < 0 ? "" : DIG[s.charAt(at) - '0'];
            for (char ch : SEGS.toCharArray()) lamp("seg_" + k + "_" + j + "_" + ch, seg.indexOf(ch) >= 0);
        }
    }

    private boolean[] status(@Nullable RbmkCore c) {
        boolean run = c != null && c.started();
        boolean turbine = on("ksw.2.1") && (on("tog.10") || on("tog.11"));
        return new boolean[] {run, c != null && c.auto(), c != null && c.az5(), on("ksw.2.7"), on("ksw.2.4"), eccsActive(c), pumpsOn(0) > 0, pumpsOn(4) > 0,
                c != null && (!run || c.waterRatio() > 0.9f), turbine, on("tog.12"), linked,
                on("tog.9") && pos("rot.2.3") > 0, on("tog.8"), on("ktg.4") || on("ktg.5") || on("tog.13"), on("ktg.6"), on("ktg.9") || on("tog.15"), on("ktg.8"), on("ksw.2.5"),
                on("rtg.7"), on("rtg.8"), on("rtg.9"), on("rtg.10"), on("rtg.11")};
    }

    private void lamp(String id, boolean v) {
        int i = lampIndex(id);
        if (i >= 0 && v) lamps.set(i);
    }

    private void sounds(ServerLevel level, BlockPos at) {
        boolean red = false, fresh = false;
        for (int k = 0; k < ANN; k++) {
            if (active[k] && !acked[k]) {
                fresh = true;
                if (k / 40 == 0) red = true;
            }
        }
        float vol = 0.4f + 0.5f * pos("rot.2.4");
        if (fresh && on("ktg.11")) level.playSound(null, at, ModSounds.get("rbmk_bell"), SoundSource.BLOCKS, vol, 1f);
        if (red && on("ktg.7") && siren++ % 2 == 0) level.playSound(null, at, ModSounds.get("rbmk_siren"), SoundSource.BLOCKS, vol, 1f);
    }

    private void note(int color, int code, int arg) {
        log.addFirst(new int[] {color, code, arg, tick});
        while (log.size() > LOG_MAX) log.removeLast();
        mark();
    }

    public BitSet marked() {
        return selected;
    }

    public Component mark(@Nullable RbmkCore c, RbmkCore.Layout cl, int ch, boolean group) {
        mark();
        if (group) {
            int g = cl.GROUP[ch], n = 0;
            boolean all = true;
            for (int j = 0; j < cl.N; j++)
                if (cl.GROUP[j] == g && (c == null || c.type(j) == RbmkCore.CONTROL) && !selected.get(j)) all = false;
            for (int j = 0; j < cl.N; j++)
                if (cl.GROUP[j] == g && (c == null || c.type(j) == RbmkCore.CONTROL)) {
                    selected.set(j, !all);
                    n++;
                }
            return Component.translatable(all ? "gui.nuclearsq.rbmk_desk.group_off" : "gui.nuclearsq.rbmk_desk.group_on", g + 1, n, selected.cardinality());
        }
        selected.flip(ch);
        return Component.translatable(selected.get(ch) ? "gui.nuclearsq.rbmk_desk.sel_on" : "gui.nuclearsq.rbmk_desk.sel_off",
                Component.translatable("gui.nuclearsq.rbmk_desk.channel", cl.DX[ch], cl.DZ[ch]), selected.cardinality());
    }

    public static Component label(int i) {
        String k = KIND[i];
        return switch (k) {
            case "pump", "crt", "rec" -> Component.translatable("gui.nuclearsq.rbmk_desk." + k, A[i] + 1);
            case "mk" -> Component.translatable("gui.nuclearsq.rbmk_desk.channel", RbmkCore.SMALL.DX[A[i]], RbmkCore.SMALL.DZ[A[i]]);
            case "ksw" -> A[i] < 2 ? Component.translatable("gui.nuclearsq.rbmk_desk.ksw." + A[i], B[i] + 1) : Component.translatable("gui.nuclearsq.rbmk_desk.ksw.2." + B[i]);
            case "tog" -> A[i] < 8 ? Component.translatable("gui.nuclearsq.rbmk_desk.valve", A[i] + 1) : Component.translatable("gui.nuclearsq.rbmk_desk.tog." + A[i]);
            case "ktg", "rtg", "sl", "btn", "cntr" -> Component.translatable("gui.nuclearsq.rbmk_desk." + k + "." + A[i]);
            case "rot" -> Component.translatable("gui.nuclearsq.rbmk_desk.rot." + A[i] + "." + B[i]);
            case "ann" -> Component.translatable("gui.nuclearsq.rbmk_desk.ann");
            case "st" -> Component.translatable("gui.nuclearsq.rbmk_desk.status." + STATUS_KEYS[A[i] * 12 + B[i]]);
            default -> Component.translatable("gui.nuclearsq.rbmk_desk." + k);
        };
    }

    public static final String[][] ROT_VALUES = {
            {"groups", "selected", "all"}, {"off", "slow", "fast"}, {"slow", "normal", "fast"}, {"in", "halt", "out"}, {"all", "selected", "rods_only"}, {"all", "reactor", "cooling"},
            {"heat", "rods", "burnup"}, {"overview", "rods", "cooling"}, {"alarms", "log", "channel"}, {"power", "temp", "steam"}, {"power", "temp", "steam"}, {"min1", "min10", "min60"},
            {"low", "mid", "high"}, {"low", "mid", "high"}, {"low", "mid", "high"}, {"closed", "half", "open"}, {"low", "mid", "high"}, {"low", "mid", "high"}};

    public static Component value(int i, int p) {
        String k = KIND[i];
        if (k.equals("sl")) return Component.literal(p * 10 + " %");
        if (k.equals("rot")) return Component.translatable("gui.nuclearsq.rbmk_desk.v." + ROT_VALUES[A[i] * 6 + B[i]][Mth.clamp(p, 0, 2)]);
        return Component.translatable(p != 0 ? "gui.nuclearsq.rbmk_desk.v.on" : "gui.nuclearsq.rbmk_desk.v.off");
    }

    public record Hit(double[][] from, double[][] dir, int part, int region, double t) {}

    public static Hit cast(RbmkLayout L, double[] e, double[] f) {
        int best = -1;
        double bt = 2;
        float[] bx = L.sub;
        int[] so = L.subStart;
        int nr = L.aff.length / 12;
        double[][] fo = new double[nr][], fv = new double[nr][];
        for (int r = 0; r < nr; r++) {
            fo[r] = flat(L, r, e[0], e[1], e[2]);
            double[] q = flat(L, r, f[0], f[1], f[2]);
            fv[r] = new double[] {q[0] - fo[r][0], q[1] - fo[r][1], q[2] - fo[r][2]};
        }
        int br = 0;
        for (double m : new double[] {0, 0.01}) {
            for (int i = 0; i < L.size(); i++) {
                int rg = Math.max(0, L.region[i]);
                double[] o = fo[rg], v = fv[rg];
                for (int s = so[i]; s < so[i + 1]; s++) {
                    double t0 = 0, t1 = 1;
                    boolean ok = true;
                    for (int k = 0; k < 3 && ok; k++) {
                        double lo = bx[s * 6 + k] - m, hi = bx[s * 6 + 3 + k] + m;
                        if (Math.abs(v[k]) < 1e-9) {
                            if (o[k] < lo || o[k] > hi) ok = false;
                        } else {
                            double a = (lo - o[k]) / v[k], b = (hi - o[k]) / v[k];
                            t0 = Math.max(t0, Math.min(a, b));
                            t1 = Math.min(t1, Math.max(a, b));
                            if (t0 > t1) ok = false;
                        }
                    }
                    if (ok && t0 < bt) {
                        bt = t0;
                        best = i;
                        br = rg;
                    }
                }
            }
            if (best >= 0) break;
        }
        return new Hit(fo, fv, best, br, bt);
    }

    public static int pick(BigMachineBlockEntity be, Vec3 eye, Vec3 hit, @Nullable double[] at) {
        RbmkLayout L = RbmkLayout.of(be.machine());
        int rot = be.formedRot();
        if (rot < 0 || L == null) return -1;
        BlockPos c = be.getBlockPos();
        Vec3 d = hit.subtract(eye);
        double len = d.length();
        if (len < 1e-6) return -1;
        Vec3 end = hit.add(d.scale(0.4 / len));
        double[] e = local(eye, c, rot), f = local(end, c, rot);
        Hit first = cast(L, e, f);
        double[][] fo = first.from(), fv = first.dir();
        int best = first.part(), br = first.region();
        double bt = first.t();
        float[] bx = L.sub;
        int[] so = L.subStart;
        int m0 = L.local(index("mk.0"));
        BigMachineBlockEntity hull = m0 < 0 || best >= 0 && !KIND[L.ids[best]].equals("mk") ? null : be.rbmkHull();
        if (hull != null && hull.rbmk() != null && hull.rbmk().L != RbmkCore.SMALL) {
            double[] lo = {1e9, 1e9, 1e9}, hi = {-1e9, -1e9, -1e9};
            for (int ch = 0; ch < RbmkCore.SMALL.N; ch++) {
                int li = L.local(index("mk." + ch));
                if (li < 0) continue;
                for (int s = so[li]; s < so[li + 1]; s++)
                    for (int k = 0; k < 3; k++) {
                        lo[k] = Math.min(lo[k], bx[s * 6 + k]);
                        hi[k] = Math.max(hi[k], bx[s * 6 + 3 + k]);
                    }
            }
            int rg = Math.max(0, L.region[m0]);
            double[] o = fo[rg], v = fv[rg];
            double t0 = 0, t1 = 1;
            boolean ok = true;
            for (int k = 0; k < 3 && ok; k++) {
                double a0 = lo[k] - 0.01, a1 = hi[k] + 0.01;
                if (Math.abs(v[k]) < 1e-9) {
                    if (o[k] < a0 || o[k] > a1) ok = false;
                } else {
                    double a = (a0 - o[k]) / v[k], b = (a1 - o[k]) / v[k];
                    t0 = Math.max(t0, Math.min(a, b));
                    t1 = Math.min(t1, Math.max(a, b));
                    if (t0 > t1) ok = false;
                }
            }
            if (ok && (best < 0 || t0 <= bt)) {
                best = m0;
                bt = t0;
                br = rg;
            }
        }
        if (best >= 0 && at != null) {
            at[0] = fo[br][0] + fv[br][0] * bt;
            at[1] = fo[br][1] + fv[br][1] * bt;
            at[2] = fo[br][2] + fv[br][2] * bt;
        }
        return best < 0 ? -1 : L.ids[best];
    }

    private static double[] keyCenter(RbmkLayout L, int ch) {
        int li = L == null ? -1 : L.local(index("mk." + ch));
        if (li < 0) return null;
        double[] m = new double[3];
        int n = L.subStart[li + 1] - L.subStart[li];
        for (int s = L.subStart[li]; s < L.subStart[li + 1]; s++)
            for (int k = 0; k < 3; k++) m[k] += (L.sub[s * 6 + k] + L.sub[s * 6 + 3 + k]) / 2.0 / n;
        return m;
    }

    public static int mapChannel(RbmkLayout L, RbmkCore.Layout cl, double[] at) {
        double[] o = keyCenter(L, RbmkCore.SMALL.index(0, 0)), x = keyCenter(L, RbmkCore.SMALL.index(1, 0)), z = keyCenter(L, RbmkCore.SMALL.index(0, 1));
        if (o == null || x == null || z == null || at == null) return -1;
        double k = cl.HALF / (double) RbmkCore.SMALL.HALF, ax = 0, az = 0, xx = 0, zz = 0;
        for (int j = 0; j < 3; j++) {
            double a = at[j] - o[j], sx = x[j] - o[j], sz = z[j] - o[j];
            ax += a * sx;
            az += a * sz;
            xx += sx * sx;
            zz += sz * sz;
        }
        if (xx < 1e-9 || zz < 1e-9) return -1;
        return cl.index((int) Math.round(ax / xx * k), (int) Math.round(az / zz * k));
    }

    public static double[] flat(RbmkLayout l, int r, double x, double y, double z) {
        float[] a = l.aff;
        int o = r * 12;
        double px = x - a[o + 9], py = y - a[o + 10], pz = z - a[o + 11];
        return new double[] {a[o] * px + a[o + 3] * py + a[o + 6] * pz, a[o + 1] * px + a[o + 4] * py + a[o + 7] * pz, a[o + 2] * px + a[o + 5] * py + a[o + 8] * pz};
    }

    public static double[] tilted(RbmkLayout l, int r, double x, double y, double z) {
        float[] a = l.aff;
        int o = r * 12;
        return new double[] {a[o] * x + a[o + 1] * y + a[o + 2] * z + a[o + 9], a[o + 3] * x + a[o + 4] * y + a[o + 5] * z + a[o + 10], a[o + 6] * x + a[o + 7] * y + a[o + 8] * z + a[o + 11]};
    }

    private static double[] local(Vec3 w, BlockPos c, int rot) {
        double[] r = MonitorTerminal.rotate(w.x - c.getX(), w.z - c.getZ(), (4 - rot) % 4);
        return new double[] {r[0], w.y - c.getY(), r[1]};
    }

    public void click(ServerPlayer sp, BigMachineBlockEntity console, int i, boolean sneak, double[] at) {
        BigMachineBlockEntity hull = console.rbmkHull();
        RbmkCore c = hull == null ? null : hull.rbmk();
        ServerLevel level = sp.serverLevel();
        BlockPos p = console.getBlockPos();
        String k = KIND[i], id = IDS[i];
        Component msg = null;
        int stops = STOPS[i];
        if (stops > 0) {
            int old = pos[i], v;
            if (k.equals("sl")) {
                RbmkLayout L = RbmkLayout.of(console.machine());
                int li = L == null ? -1 : L.local(i);
                float z0 = li < 0 ? 0 : L.extra[li * 2], z1 = li < 0 ? 1 : L.extra[li * 2 + 1];
                v = sneak ? Math.max(0, old - 1) : Mth.clamp(Math.round((float) ((at[2] - z0) / (z1 - z0) * 10)), 0, 10);
            } else if (stops == 2) v = sneak ? 0 : 1 - old;
            else v = Math.floorMod(old + (sneak ? -1 : 1), stops);
            if (id.equals("ksw.2.0") && v == 1 && c != null) {
                Component err = c.start();
                if (err != null) {
                    sp.displayClientMessage(err, true);
                    v = 0;
                } else note(0, 1, 0);
            }
            if (id.equals("ksw.2.0") && v == 0 && c != null && c.started()) {
                c.stop();
                note(0, 2, 0);
            }
            if (id.equals("rot.0.1") && c != null) c.setAuto(v > 0);
            if (id.equals("sl.0") && c != null) c.setPowerTarget(v * 10);
            if (id.equals("ksw.2.7") && v == 1) note(1, 3, 0);
            if (k.equals("rot") && A[i] == 0 && B[i] == 3 && v != 1) note(0, 4, v);
            if (id.equals("ktg.10") && v == 1) radio(level, p, c);
            pos[i] = (byte) v;
            msg = Component.translatable("gui.nuclearsq.rbmk_desk.set", label(i), value(i, v));
            level.playSound(null, p, k.equals("sl") ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 1.4f);
        } else {
            level.playSound(null, p, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.2f);
            switch (k) {
                case "az5" -> {
                    if (c != null) {
                        c.scram();
                        note(1, 5, 0);
                        msg = Component.translatable("gui.nuclearsq.rbmk_desk.az5_done").withStyle(ChatFormatting.RED);
                    }
                }
                case "btn" -> msg = button(A[i], c);
                case "mk" -> {
                    RbmkCore.Layout cl = c == null ? RbmkCore.SMALL : c.L;
                    int ch = cl == RbmkCore.SMALL ? A[i] : mapChannel(RbmkLayout.of(console.machine()), cl, at);
                    if (ch < 0) break;
                    Component name = Component.translatable("gui.nuclearsq.rbmk_desk.channel", cl.DX[ch], cl.DZ[ch]);
                    if (!sneak && hull != null && RbmkDock.lower(level, hull.rbmkCell(ch).above(RbmkInsert.CELLS))) {
                        msg = Component.translatable("gui.nuclearsq.rbmk_desk.lowering", name);
                    } else if (!sneak && hull != null && c != null && c.started() && RbmkInsertBlock.column(level, hull.rbmkCell(ch).above(RbmkInsert.CELLS))) {
                        msg = Component.translatable("message.nuclearsq.rbmk.running");
                    } else msg = mark(c, cl, ch, sneak);
                }
                case "ann" -> {
                    String key = ALARM_KEYS[A[i]][B[i]];
                    for (int a = 0; a < ANN; a++) if (active[a]) acked[a] = true;
                    msg = Component.translatable("gui.nuclearsq.rbmk_desk.acked", key == null ? Component.translatable("gui.nuclearsq.rbmk_desk.spare")
                            : Component.translatable("gui.nuclearsq.rbmk_desk.alarm." + key));
                }
                case "st" -> msg = Component.translatable("gui.nuclearsq.rbmk_desk.status_is", label(i), value(i, status(c)[A[i] * 12 + B[i]] ? 1 : 0));
                case "cntr" -> {
                    msg = Component.translatable("gui.nuclearsq.rbmk_desk.peak", label(i), Math.round(peak[A[i]]));
                    peak[A[i]] = 0;
                }
                case "crt", "rec" -> {
                    int v = Math.floorMod(knob(k, A[i], B[i]) + (sneak ? -1 : 1), 3);
                    knobs.put(k + A[i] + B[i], v);
                    msg = Component.translatable("gui.nuclearsq.rbmk_desk.knob." + k + "." + B[i], A[i] + 1, v + 1);
                }
                case "log" -> {
                    showLog(sp, sneak ? LOG_MAX : 10);
                    return;
                }
                case "key" -> {
                    RbmkMenu.open(sp, console);
                    return;
                }
                default -> { }
            }
        }
        if (c != null) {
            push(c);
            hull.setChanged();
        }
        refresh(c);
        mark();
        console.setChanged();
        if (hull != null) hull.setChanged();
        if (msg != null) sp.displayClientMessage(msg, true);
    }

    private final Map<String, Integer> knobs = new HashMap<>();

    public int knob(String k, int a, int b) {
        return knobs.getOrDefault(k + a + b, 0);
    }

    private Component button(int b, @Nullable RbmkCore c) {
        boolean test = on("ksw.2.7");
        switch (b) {
            case 0, 1 -> {
                if (test) return Component.translatable("gui.nuclearsq.rbmk_desk.blocked_test").withStyle(ChatFormatting.YELLOW);
                if (c == null) return null;
                c.reduce(b == 0 ? 20 : 50);
                if (b == 0) az1Flash = 40;
                else az3Flash = 40;
                note(1, b == 0 ? 6 : 7, 0);
                return Component.translatable("gui.nuclearsq.rbmk_desk.btn_done." + b);
            }
            case 2 -> {
                set("tog.10", 0);
                set("tog.11", 0);
                note(1, 8, 0);
                return Component.translatable("gui.nuclearsq.rbmk_desk.btn_done.2").withStyle(ChatFormatting.RED);
            }
            case 3 -> {
                emergencyPump = !emergencyPump;
                note(emergencyPump ? 1 : 0, 9, emergencyPump ? 1 : 0);
                return Component.translatable("gui.nuclearsq.rbmk_desk.set", label(index("btn.3")), value(index("btn.3"), emergencyPump ? 1 : 0));
            }
            default -> {
                lampTest = 60;
                return Component.translatable("gui.nuclearsq.rbmk_desk.btn_done.4");
            }
        }
    }

    private void radio(ServerLevel level, BlockPos at, @Nullable RbmkCore c) {
        Component m = c == null ? Component.translatable("gui.nuclearsq.rbmk_desk.radio_none")
                : Component.translatable("gui.nuclearsq.rbmk_desk.radio", Component.translatable("gui.nuclearsq.rbmk_desk.state." + c.state()), Math.round(c.power() * 100), Math.round(c.maxTemp()));
        for (ServerPlayer pl : level.players()) if (pl.blockPosition().distSqr(at) < 256 * 256) pl.sendSystemMessage(m);
    }

    private void showLog(ServerPlayer sp, int max) {
        sp.sendSystemMessage(Component.translatable("gui.nuclearsq.rbmk_desk.log_head").withStyle(ChatFormatting.GOLD));
        int n = 0;
        for (int[] e : log) {
            if (n++ >= max) break;
            sp.sendSystemMessage(logLine(e[0], e[1], e[2], Math.max(0, (tick - e[3]) / 20)));
        }
        if (log.isEmpty()) sp.sendSystemMessage(Component.translatable("gui.nuclearsq.rbmk_desk.log_empty"));
    }

    public static Component logText(int code, int arg) {
        if (code >= 100) {
            int k = code - 100;
            String key = ALARM_KEYS[k / 40][k % 40];
            return Component.translatable("gui.nuclearsq.rbmk_desk.alarm." + (key == null ? "spare" : key));
        }
        return Component.translatable("gui.nuclearsq.rbmk_desk.log." + code + (code == 4 || code == 9 ? "." + arg : ""));
    }

    public static String ago(int sec) {
        return String.format("-%02d:%02d", Math.min(99, sec / 60), sec % 60);
    }

    public static Component logLine(int color, int code, int arg, int sec) {
        ChatFormatting col = color == 2 ? ChatFormatting.YELLOW : color == 1 ? ChatFormatting.RED : ChatFormatting.GREEN;
        return Component.literal(ago(sec) + " ").withStyle(ChatFormatting.GRAY).append(logText(code, arg).copy().withStyle(col));
    }

    public static float gauge(int[] x, int g) {
        if (x[V_STATE] < 0) return 0f;
        float p = x[V_POWER] / 1000f, hall = p * 20f, grid = Math.max(0, x[V_STEAM] - x[V_DUMP]) * (float) RbmkCore.STEAM_FE;
        float v = switch (g) {
            case 0 -> p / 1.2f;
            case 1 -> 0.5f + x[V_REACT] / 100000f / 0.04f;
            case 2 -> x[V_PERIOD] >= 9999 ? 0f : 1f - x[V_PERIOD] / 120f;
            case 3 -> x[V_MAXT] / 1200f;
            case 4, 5 -> x[V_AVGT] / 1200f;
            case 6, 7 -> pressure(x) / 100f;
            case 8, 9 -> x[V_FEED] / 100f;
            case 10 -> x[V_STEAM] / 4000f;
            case 11 -> x[V_OUT] / 100f;
            case 12 -> x[V_XENON] / 1000f;
            case 13 -> hall / 30f;
            case 14 -> hall * x[V_FEED] / 100f / 30f;
            default -> grid / 3000000f;
        };
        return Mth.clamp(v, 0f, 1f);
    }

    public static String gaugeText(int[] x, int g) {
        if (x[V_STATE] < 0) return "";
        float p = x[V_POWER] / 1000f, hall = p * 20f;
        return switch (g) {
            case 0 -> String.valueOf(Math.round(p * 100));
            case 1 -> String.format(java.util.Locale.ROOT, "%+.1f", x[V_REACT] / 100f);
            case 2 -> x[V_PERIOD] >= 9999 ? "--" : String.valueOf(x[V_PERIOD]);
            case 3 -> String.valueOf(x[V_MAXT]);
            case 4, 5 -> String.valueOf(x[V_AVGT]);
            case 6, 7 -> String.valueOf(Math.round(pressure(x)));
            case 8, 9 -> String.valueOf(x[V_FEED]);
            case 10 -> String.valueOf(x[V_STEAM]);
            case 11 -> String.valueOf(x[V_OUT]);
            case 12 -> String.format(java.util.Locale.ROOT, "%.1f", x[V_XENON] / 10f);
            case 13 -> String.format(java.util.Locale.ROOT, "%.1f", hall);
            case 14 -> String.format(java.util.Locale.ROOT, "%.1f", hall * x[V_FEED] / 100f);
            default -> String.valueOf(Math.round(Math.max(0, x[V_STEAM] - x[V_DUMP]) * RbmkCore.STEAM_FE / 1000f));
        };
    }

    private static float pressure(int[] x) {
        return Mth.clamp((x[V_AVGT] - 100f) / 185f, 0f, 1.4f) * 70f;
    }

    public static final class View {
        public final byte[] pos;
        public final BitSet sel, lamps, blink;
        public final int[] vals, crt, log;
        public final byte[] burn;
        public final byte[][] rec;

        public View(CompoundTag t) {
            byte[] p = t.getByteArray("pos");
            pos = p.length == N ? p : new byte[N];
            sel = BitSet.valueOf(t.getLongArray("sel"));
            lamps = BitSet.valueOf(t.getLongArray("lamps"));
            blink = BitSet.valueOf(t.getLongArray("blink"));
            int[] v = t.getIntArray("vals");
            vals = v.length == VALS ? v : new int[VALS];
            int[] c = t.getIntArray("crt");
            crt = c.length == 6 ? c : new int[6];
            log = t.getIntArray("log");
            byte[] b = t.getByteArray("burn");
            burn = b;
            rec = new byte[][] {t.getByteArray("rec0"), t.getByteArray("rec1")};
        }

        public int pos(String id) {
            int i = index(id);
            return i < 0 ? 0 : pos[i];
        }
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putByteArray("pos", pos.clone());
        t.putLongArray("sel", selected.toLongArray());
        t.putBoolean("epump", emergencyPump);
        t.putByteArray("rec0", rec[0].clone());
        t.putByteArray("rec1", rec[1].clone());
        CompoundTag kn = new CompoundTag();
        knobs.forEach(kn::putInt);
        t.put("knobs", kn);
        return t;
    }

    public void load(CompoundTag t) {
        byte[] p = t.getByteArray("pos");
        for (int i = 0; i < N && i < p.length; i++) pos[i] = (byte) Mth.clamp(p[i], 0, Math.max(1, STOPS[i]) - 1);
        selected.clear();
        selected.or(BitSet.valueOf(t.getLongArray("sel")));
        emergencyPump = t.getBoolean("epump");
        for (int k = 0; k < 2; k++) {
            byte[] b = t.getByteArray("rec" + k);
            rec[k] = b.length > REC_N ? java.util.Arrays.copyOfRange(b, b.length - REC_N, b.length) : b;
        }
        knobs.clear();
        CompoundTag kn = t.getCompound("knobs");
        for (String k : kn.getAllKeys()) knobs.put(k, kn.getInt(k));
        mark();
    }

    public CompoundTag syncTag() {
        CompoundTag t = new CompoundTag();
        t.putByteArray("pos", pos.clone());
        t.putLongArray("sel", selected.toLongArray());
        t.putLongArray("lamps", lamps.toLongArray());
        t.putLongArray("blink", blink.toLongArray());
        t.putIntArray("vals", vals.clone());
        t.putByteArray("burn", burn.clone());
        t.putByteArray("rec0", rec[0].clone());
        t.putByteArray("rec1", rec[1].clone());
        int[] kn = new int[6];
        for (int a = 0; a < 2; a++) for (int b = 0; b < 3; b++) kn[a * 3 + b] = knob("crt", a, b);
        t.putIntArray("crt", kn);
        int n = Math.min(LOG_SHOWN, log.size()), j = 0;
        int[] lg = new int[n * 4];
        for (int[] e : log) {
            if (j >= n) break;
            lg[j * 4] = e[0];
            lg[j * 4 + 1] = e[1];
            lg[j * 4 + 2] = e[2];
            lg[j * 4 + 3] = (tick - e[3]) / 20;
            j++;
        }
        t.putIntArray("log", lg);
        return t;
    }
}
