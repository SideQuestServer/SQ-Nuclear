package com.sqc.nuclearsq.weapon;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public enum WeaponMoves {
    CLUB("keule", new Arc(35, 2, false), new Arc(55, 3, false)),
    AXE("axt", new Arc(55, 3, false), new Arc(35, 2, false)),
    HAMMER("hammer", new Arc(25, 1, false), new Arc(50, 3, true)),
    BLADE("klinge", new Arc(40, 2, false), new Arc(55, 3, false)),
    SPEAR("speer", new Arc(10, 2, false), new Arc(14, 1, false)),
    KNIFE("messer", new Arc(14, 1, false), new Arc(16, 1, false)),
    FLAIL("flegel", new Arc(55, 4, false), new Arc(40, 3, false));

    public static final int SIZE = 19;

    public record Arc(float angle, int targets, boolean low) {}

    public static final class Swing {
        public final float hit, end;
        public final String kind;
        private final float[] t;
        private final float[][] p, d;

        private Swing(JsonObject o) {
            hit = o.get("hit").getAsFloat();
            end = o.get("end").getAsFloat();
            kind = o.get("art").getAsString();
            t = row(o.getAsJsonArray("t"));
            JsonArray rows = o.getAsJsonArray("p");
            int n = t.length;
            p = new float[n][];
            d = new float[n][SIZE];
            for (int i = 0; i < n; i++) p[i] = row(rows.get(i).getAsJsonArray());
            for (int j = 0; j < SIZE; j++) for (int i = 1; i < n - 1; i++) {
                float h0 = t[i] - t[i - 1], h1 = t[i + 1] - t[i], a = (p[i][j] - p[i - 1][j]) / h0, b = (p[i + 1][j] - p[i][j]) / h1;
                if (a * b <= 0) continue;
                float w1 = 2 * h1 + h0, w2 = h1 + 2 * h0;
                d[i][j] = (w1 + w2) / (w1 / a + w2 / b);
            }
        }

        public void sample(float time, float[] out, int from, int count) {
            float x = Math.max(0, Math.min(end, time));
            int i = 0;
            while (i < t.length - 2 && x > t[i + 1]) i++;
            float h = t[i + 1] - t[i], s = (x - t[i]) / h, s2 = s * s, s3 = s2 * s;
            for (int j = from; j < from + count; j++) {
                out[j] = (2 * s3 - 3 * s2 + 1) * p[i][j] + (s3 - 2 * s2 + s) * h * d[i][j] + (3 * s2 - 2 * s3) * p[i + 1][j] + (s3 - s2) * h * d[i + 1][j];
            }
        }
    }

    public record Set(float[] rest, boolean both, float stop, Swing[] swings) {}

    private static Map<WeaponMoves, Set> sets;
    private final String id;
    private final Arc[] arcs;

    WeaponMoves(String id, Arc first, Arc second) {
        this.id = id;
        this.arcs = new Arc[] {first, second};
    }

    public String id() {
        return id;
    }

    public Arc arc(int i) {
        return arcs[i];
    }

    public Set set() {
        if (sets == null) load();
        return sets.get(this);
    }

    public static WeaponMoves of(WeaponParts p) {
        if (p.head() == Head.CHAIN) return FLAIL;
        boolean small = p.handle() == Handle.SHORT;
        if (p.head() == Head.TIP || p.head() == Head.SHARD) return small ? KNIFE : SPEAR;
        if (small) return BLADE;
        return switch (p.head()) {
            case CONCRETE -> HAMMER;
            case SAW, BLADE -> AXE;
            default -> CLUB;
        };
    }

    private static float[] row(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    private static synchronized void load() {
        if (sets != null) return;
        try (var in = WeaponMoves.class.getResourceAsStream("/assets/nuclearsq/weapon/swings.json")) {
            JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<WeaponMoves, Set> out = new EnumMap<>(WeaponMoves.class);
            for (WeaponMoves m : values()) {
                JsonObject o = all.getAsJsonObject(m.id);
                JsonArray s = o.getAsJsonArray("folge");
                out.put(m, new Set(row(o.getAsJsonArray("halt")), o.get("zwei").getAsBoolean(), o.get("stopp").getAsFloat(),
                        new Swing[] {new Swing(s.get(0).getAsJsonObject()), new Swing(s.get(1).getAsJsonObject())}));
            }
            sets = out;
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }
}
