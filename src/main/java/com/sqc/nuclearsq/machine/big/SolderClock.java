package com.sqc.nuclearsq.machine.big;

import net.minecraft.nbt.CompoundTag;

public final class SolderClock {
    public static final float LENGTH = 80f;
    private static final float IN = 36f, PASS = 36f, OUT = 8f;
    private static final int RESYNC = 10;

    private long at = -1;
    private int progress, max, speed = 100;
    private boolean working;

    boolean update(long now, int progress, int max, int speed, boolean working) {
        boolean same = at >= 0 && max == this.max;
        if (same && now - at < RESYNC) return false;
        if (same && speed == this.speed && working == this.working && near(progress, now)) return false;
        at = now;
        this.progress = progress;
        this.max = max;
        this.speed = speed;
        this.working = working;
        return true;
    }

    private boolean near(int progress, long now) {
        if (max <= 0) return true;
        float d = Math.abs(progress(now, 0f) - progress);
        return Math.min(d, max - d) <= 2 + speed / 50f;
    }

    public boolean synced() { return at >= 0; }

    public float progress(long now, float partialTick) {
        if (max <= 0) return 0f;
        double run = working ? Math.max(0, now - at + (double) partialTick) * speed / 100.0 : 0.0;
        return (float) ((progress + run) % max);
    }

    public float tick(long now, float partialTick) {
        return max <= 0 ? 0f : tick(progress(now, partialTick) / max, max * 100f / Math.max(1, speed));
    }

    public static float tick(float phase, float duration) {
        float k = Math.min(1f, duration / LENGTH), in = IN * k, out = OUT * k, work = duration - in - out, t = phase * duration;
        if (t < in) return t / k;
        if (t >= in + work) return Math.min(LENGTH - 0.01f, IN + PASS + (t - in - work) / k);
        int passes = Math.max(1, 2 * Math.round((work / (PASS * k) - 1f) / 2f) + 1);
        float p = (t - in) / work * passes % 2f;
        return IN + PASS * (p <= 1f ? p : 2f - p);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("at", at);
        t.putInt("p", progress);
        t.putInt("max", max);
        t.putInt("speed", speed);
        t.putBoolean("on", working);
        return t;
    }

    void load(CompoundTag t) {
        at = t.getLong("at");
        progress = t.getInt("p");
        max = t.getInt("max");
        speed = t.getInt("speed");
        working = t.getBoolean("on");
    }
}
