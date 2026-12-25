package com.sqc.nuclearsq.robotics.pet;

import java.util.Arrays;

public final class RoboPetPose {
    private RoboPetPose() {}

    public static final int Y = 0, Z = 1, PITCH = 2, YAW = 3, ROLL = 4, HX = 5, HY = 6, HZ = 7, FREE = 8, TX = 9, TY = 10, CURL = 11, HOOK = 12, WRAP = 13,
            SWAY = 14, WAG = 15, TIP = 16, EAR = 17, FLAP = 18, EYE = 19, STAND = 20, SPIN = 21, PX = 22, PZ = 23, LEG = 24, FX = 0, FZ = 1, LIFT = 2, PLANT = 3, UP = 4, LOW = 5, OUT = 6, N = LEG + 28;
    private static final float[] WALK = {0f, 0.5f, 0.75f, 0.25f};
    private static final float LAPS = 7f;

    private static float sin(float x) {
        return (float) Math.sin(x);
    }

    private static float hz(float t, float perSecond) {
        return sin(t * perSecond * 0.314159f);
    }

    private static float noise(float x) {
        return (sin(x) + sin(1.7f * x + 1.3f)) * 0.5f;
    }

    public static float ease(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return x * x * (3f - 2f * x);
    }

    private static float bump(float x) {
        return sin(3.141593f * Math.max(0f, Math.min(1f, x)));
    }

    private static float turn(float laps) {
        float x = Math.max(0f, Math.min(1f, (laps - 0.6f) / LAPS)), e = Math.min(x, 1f - x), v = e < 0.25f ? e * e / 0.375f : (e - 0.125f) / 0.75f;
        return 6.283185f * (x < 0.5f ? v : 1f - v);
    }

    private static float win(float t, float from, float to, float fade) {
        return ease((t - from) / fade) * ease((to - t) / fade);
    }

    private static void leg(float[] p, int i, float plant, float up, float low) {
        int o = LEG + 7 * i;
        p[o + UP] += (up - p[o + UP]) * (1f - plant);
        p[o + LOW] += (low - p[o + LOW]) * (1f - plant);
        p[o + PLANT] *= plant;
    }

    private static void leg(float[] p, int i, float plant, float up, float low, float out) {
        leg(p, i, plant, up, low);
        p[LEG + 7 * i + OUT] = out * (1f - plant);
    }

    private static void step(float[] p, int i, float z, float lift) {
        p[LEG + 7 * i + FZ] += z;
        p[LEG + 7 * i + LIFT] += lift;
    }

    private static void stride(float[] p, int i, float z, float t, float to) {
        float a = (t - 2f - 5f * i) / 9f, b = (to - 7f - t + 5f * i) / 9f;
        step(p, i, z * ease(a) * ease(b), 1.3f * (bump(a) + bump(b)));
    }

    public static void eval(float[] p, boolean cat, RoboPetAct act, RoboPetAct posture, int seed, float t, float age, float calm) {
        Arrays.fill(p, 0f);
        p[FREE] = p[EYE] = 1f;
        for (int i = 0; i < 4; i++) p[LEG + 7 * i + PLANT] = 1f;
        base(p, cat, posture, seed & 15, (seed & 1) == 0 ? 1f : -1f, age, calm);
        if (act != posture) gesture(p, cat, act, posture, seed >> 4, (seed & 16) == 0 ? 1f : -1f, t);
    }

    private static void base(float[] p, boolean cat, RoboPetAct posture, int seed, float s, float age, float calm) {
        boolean asleep = posture == RoboPetAct.SLEEP, alt = (seed & 2) != 0;
        float b = sin(age * (asleep ? cat ? 0.11f : 0.082f : cat ? 0.126f : 0.105f));
        p[TX] = cat ? 1.2f : 0.4f;
        p[CURL] = cat ? 0.1f : 0.3f;
        p[HOOK] = cat ? 0.25f : 0f;
        p[SWAY] = cat ? 0.2f : 0.12f;
        p[HX] = 0.025f * b;
        switch (posture) {
            case STAND -> {
                p[STAND] = 1f;
                p[Y] = (0.1f + 0.06f * b) * calm;
                p[Z] = 0.5f * noise(age * 0.013f) * calm;
                p[ROLL] = 0.03f * noise(age * 0.011f + 4f) * calm;
                p[YAW] = 0.035f * noise(age * 0.017f + 2f) * calm;
            }
            case SIT -> {
                p[Y] = (cat ? 3f : 3.5f) + 0.08f * b;
                p[PITCH] = -0.5f;
                p[HX] += 0.45f;
                p[ROLL] = alt ? 0.03f * s : 0f;
                p[YAW] = alt ? 0.1f * s : 0f;
                step(p, 0, 0.3f, 0f);
                step(p, 1, 0.3f, 0f);
                for (int i = 2; i < 4; i++) step(p, i, cat ? -4.3f : -6.8f, 0f);
                p[TX] = cat ? -0.1f : -0.15f;
                p[CURL] = cat ? 0.25f : 0.3f;
                p[HOOK] = 0f;
                p[WRAP] = cat ? 0.75f * s : 0f;
                p[SWAY] = cat ? 0.05f : 0.15f;
            }
            default -> {
                p[Y] = (cat ? 6.3f : 7.8f) + 0.15f * b;
                if (!cat || alt) for (int i = 0; i < 2; i++) step(p, i, cat ? -7.7f : -9.6f, 2f);
                p[TX] = cat ? -0.7f : -0.75f;
                p[CURL] = cat ? 0.3f : 0.35f;
                p[HOOK] = 0f;
                p[WRAP] = cat ? 0.75f * s : 0.15f * s;
                p[SWAY] = cat ? 0.04f : 0.08f;
                p[YAW] = alt && !cat ? 0.12f * s : 0f;
                if (posture == RoboPetAct.LIE) return;
                p[EYE] = p[FREE] = p[SWAY] = 0f;
                p[EAR] = -0.3f;
                p[HX] = cat ? 0.45f : 0.27f;
                if (!asleep) {
                    p[Y] = cat ? 6.3f : 8f;
                    return;
                }
                p[Y] += 0.1f * b;
                if (alt) {
                    p[ROLL] = 1.5f * s;
                    p[Y] = (cat ? 2.8f : 2.1f) - 0.15f * b;
                    p[PITCH] = p[YAW] = 0f;
                    p[HX] = cat ? 0.6f : 0.1f;
                    p[TX] = cat ? 0f : -0.2f;
                    p[WRAP] = 0f;
                    p[CURL] = cat ? -0.35f : 0.1f;
                    for (int i = 0; i < 4; i++) {
                        boolean top = (i % 2 == 0) == s > 0f;
                        leg(p, i, 0f, i < 2 ? top ? -0.7f : -0.4f : top ? -0.1f : 0.15f, i < 2 ? top ? 0.7f : 0.3f : top ? 0.5f : 0.2f);
                    }
                }
                float dream = win((age + seed * 37f) % 420f, 0f, 26f, 6f) * sin(age * 1.9f);
                p[LEG + 7 * (seed >> 2 & 3) + LOW] += 0.16f * dream;
                p[EAR] += 0.25f * dream;
            }
        }
    }

    private static void gesture(float[] p, boolean cat, RoboPetAct act, RoboPetAct posture, int seed, float s, float t) {
        int near = s > 0f ? 0 : 1, d = act.ticks;
        boolean up = posture == RoboPetAct.STAND;
        float w = win(t, 0f, d, 9f);
        switch (act) {
            case LOOK -> {
                float a = s * (0.5f + 0.1f * (seed >> 1 & 3)), yaw = a * ease((t - 4f) / 5f) - 1.7f * a * ease((t - 34f) / 7f) + 0.7f * a * ease((t - 68f) / 7f);
                p[FREE] = 1f - w;
                look(p, yaw);
                p[HX] += -0.14f * w + (cat ? 0f : 0.035f * hz(t, 4f) * win(t, 40f, 66f, 5f) - 0.2f * win(t, 40f, 66f, 6f));
                p[EAR] = 0.2f * w;
                p[FLAP] = 0.3f * a * ease((t - 1f) / 3f) - 0.51f * a * ease((t - 30f) / 3f) + 0.21f * a * ease((t - 65f) / 4f);
            }
            case YAWN -> {
                float y = ease(t / 14f) * ease((d - 4f - t) / 9f);
                p[HX] -= 0.6f * y;
                p[HZ] += 0.03f * hz(t, 6f) * win(t, 14f, 32f, 4f) + 0.12f * s * y;
                p[EYE] = 1f - 0.95f * y;
                p[EAR] = -0.55f * y;
                p[FREE] = 1f - w;
                p[Y] -= up ? 0.35f * y : 0f;
            }
            case PANT -> {
                float q = win(t, 0f, d, 12f), h = hz(t, 5f);
                p[HX] += (-0.12f + 0.035f * h) * q;
                p[Y] += 0.18f * h * q;
                p[EAR] = -0.2f * q;
            }
            case TILT -> {
                float q = ease((t - 2f) / 5f) - 0.75f * ease((t - 34f) / 5f) + 0.75f * ease((t - 42f) / 5f) - ease((t - 57f) / 6f);
                p[HZ] += 0.45f * s * q;
                p[HX] -= 0.08f * q;
                p[EAR] = 0.25f * q;
            }
            case WAG -> {
                p[WAG] = 0.6f * w;
                p[YAW] += (up ? 0.08f : 0.03f) * hz(t, 2.5f) * w;
                p[HX] -= 0.12f * w;
                p[EAR] = -0.3f * w;
            }
            case SHAKE -> {
                float f = cat ? 6f : 4.5f, ph = f * 0.314159f, h = win(t, 1f, 25f, 5f), m = cat ? 0f : win(t, 5f, 30f, 6f), l = win(t, 9f, d, 6f);
                p[HZ] += (cat ? 0.35f : 0.5f) * h * sin(t * ph);
                p[HX] += 0.2f * h;
                p[ROLL] += 0.2f * m * sin(t * ph - 0.9f);
                p[TY] += (cat ? 0f : 0.5f) * l * sin(t * ph - 1.8f);
                p[WRAP] += (cat ? 0f : 0.35f) * l * sin(t * ph - 2.5f);
                p[FLAP] = 0.7f * h * sin(t * ph - 0.6f);
                p[EYE] = 1f - 0.85f * h;
                p[FREE] = 1f - w;
            }
            case SNIFF -> {
                p[HX] += (0.72f + 0.04f * hz(t, 5f) * win(t, 12f, 84f, 6f)) * w;
                p[HY] += 0.38f * s * sin((t - 8f) * 0.085f) * w;
                p[PITCH] += 0.07f * w;
                p[Y] += 0.2f * w;
                p[EAR] = 0.2f * w;
                p[FREE] = 1f - w;
            }
            case BOW -> {
                float q = win(t, 0f, d, 17f);
                p[Y] += (cat ? 2.4f : 2.8f) * q;
                p[Z] += 2f * q;
                p[PITCH] += (cat ? 0.36f : 0.4f) * q;
                stride(p, 0, cat ? -4.5f : -5.5f, t, d);
                stride(p, 1, cat ? -4.5f : -5.5f, t, d);
                p[HX] -= 0.6f * q;
                p[TX] += (cat ? 0.15f : 0.45f) * q;
                p[EAR] = -0.45f * q;
                p[EYE] = 1f - 0.75f * q;
                p[FREE] = 1f - w;
            }
            case REACH -> {
                float a = win(t, 2f, 38f, 10f), b = win(t, 38f, d, 10f);
                p[Z] -= 1.3f * (a + b);
                p[HX] -= 0.22f * (a + b);
                p[ROLL] += 0.05f * s * (a - b);
                leg(p, 2 + near, 1f - a, 0.8f + 0.02f * hz(t, 5f), 0.12f);
                leg(p, 3 - near, 1f - b, 0.8f + 0.02f * hz(t, 5f), 0.12f);
                p[EYE] = 1f - 0.5f * (a + b);
                p[FREE] = 1f - w;
            }
            case CIRCLE -> {
                float laps = t / d * (LAPS + 0.9f), at = turn(laps), q = ease(t / 10f), low = ease(laps / LAPS * 4f - 3f), r = 2.5f;
                p[SPIN] = s * at;
                p[PX] = s * r * ((float) Math.cos(at) - 1f);
                p[PZ] = -r * sin(at);
                for (int i = 0; i < 4; i++) {
                    float u = laps - WALK[i], k = (float) Math.floor(u), air = (u - k - 0.65f) / 0.35f, from = turn(k + WALK[i] + 0.325f), to = turn(k + WALK[i] + 1.325f);
                    float a = s * (from + (to - from) * ease(air) - at), x = (i % 2 == 0 ? -4.5f : 4.5f) + s * r, z = i < 2 ? -7f : 7f, c = (float) Math.cos(a);
                    p[LEG + 7 * i + FX] = x * c + z * sin(a) - x;
                    step(p, i, z * c - x * sin(a) - z, Math.min(1.3f, 1.8f * (to - from)) * bump(air));
                }
                p[Y] += 0.7f * q + 1.8f * low + 0.12f * sin(laps * 12.566371f) * q * (1f - low);
                p[ROLL] -= 0.05f * s * q;
                p[YAW] += 0.1f * s * q;
                p[HY] += 0.6f * s * q;
                p[HX] += (0.35f + 0.25f * low) * q;
                p[TY] += 0.4f * s * q;
                p[WRAP] += 0.15f * s * q;
                p[FREE] = 1f - q;
            }
            case SCRATCH -> {
                float beat = hz(t, cat ? 5.5f : 5f) * (win(t, 10f, 44f, 4f) + win(t, 50f, 66f, 4f));
                leg(p, 2 + near, 1f - w, (cat ? -2.35f : -2.3f) + 0.24f * beat, 0.35f - 0.3f * beat, 0.6f * s);
                p[ROLL] += 0.1f * s * w;
                p[HY] += 0.55f * s * w;
                p[HZ] -= (0.42f - 0.05f * beat) * s * w;
                p[HX] += (0.12f + 0.03f * beat) * w;
                p[EYE] = 1f - 0.7f * w;
                p[EAR] = -0.3f * w;
                p[FREE] = 1f - w;
            }
            case PAWS -> {
                float lick = hz(t, 2f) * win(t, 10f, d - 8f, 6f);
                leg(p, near, 1f - w, -1.75f, 0.3f);
                p[HX] += (0.2f + 0.05f * lick) * w;
                p[HY] += (0.3f + 0.05f * lick) * s * w;
                p[HZ] -= 0.12f * s * w;
                p[EYE] = 1f - 0.45f * w;
                p[FREE] = 1f - w;
            }
            case FACE -> {
                float c = t % 43f, wipe = t > 150f ? 0f : win(c, 23f, 43f, 4f), pull = 0.5f - 0.5f * (float) Math.cos((c - 23f) * 0.314159f * 2f), lick = hz(t, 1.5f) * (1f - wipe);
                leg(p, near, 1f - w, -1.85f - (0.65f - 0.5f * pull) * wipe, -0.1f - 0.5f * wipe, (0.75f * wipe - 0.25f) * s);
                p[HX] += (0.75f + 0.08f * lick - (0.3f - 0.3f * pull) * wipe) * w;
                p[HY] += (0.1f + 0.2f * wipe) * s * w;
                p[HZ] -= (0.05f + 0.25f * wipe) * s * w;
                p[EYE] = 1f - (0.5f + 0.4f * wipe) * w;
                p[EAR] = -0.45f * wipe * pull;
                p[FREE] = 1f - w;
            }
            case SIDE -> {
                float lick = hz(t, 1.5f) * win(t, 10f, d - 6f, 6f), low = ease((t - 55f) / 14f);
                p[HY] += (1.15f + 0.35f * low + 0.06f * lick) * s * w;
                p[HX] += (0.15f + 0.3f * low + 0.12f * lick) * w;
                p[HZ] -= 0.3f * s * w;
                p[YAW] += 0.12f * s * w;
                p[EYE] = 1f - 0.5f * w;
                p[FREE] = 1f - w;
            }
            case LEG -> {
                float lick = hz(t, 1.5f) * win(t, 14f, d - 8f, 6f);
                leg(p, 2 + near, 1f - w, -2.75f, 0.15f, 0.35f * s);
                p[ROLL] += 0.12f * s * w;
                p[HY] += 0.5f * s * w;
                p[HX] += (0.65f + 0.1f * lick) * w;
                p[HZ] -= 0.15f * s * w;
                p[EYE] = 1f - 0.5f * w;
                p[FREE] = 1f - w;
            }
            case KNEAD -> {
                float q = win(t, 6f, d - 4f, 8f), k = hz(t, 1.1f);
                w = ease(t / 9f);
                p[Y] += 0.4f * w + 0.6f * ease(t / d * 3f - 2f);
                p[PITCH] += 0.08f * w;
                p[ROLL] += 0.045f * k * q;
                step(p, 0, -0.8f * w, 1.7f * Math.max(0f, k) * q);
                step(p, 1, -0.8f * w, 1.7f * Math.max(0f, -k) * q);
                p[HX] += 0.25f * w;
                p[EYE] = 1f - 0.6f * w;
                p[TX] += 0.2f * w;
                p[FREE] = 1f - w;
            }
            case BLINK -> {
                p[EYE] = 1f - 0.5f * win(t, 4f, 14f, 4f) - 0.55f * win(t, 17f, 28f, 4f) - 0.95f * win(t, 32f, 66f, 9f);
                p[HX] += 0.07f * win(t, 28f, d, 12f);
                p[EAR] = -0.1f * w;
            }
            case TAIL -> {
                p[TIP] = 0.65f * w;
                p[SWAY] += (up ? 0.12f : 0.03f) * w;
                p[EAR] = 0.2f * w;
                p[HX] += 0.06f * w;
            }
            case ROLL -> {
                float q = win(t, 0f, d, 16f), f = win(t, 12f, d - 12f, 9f), k = hz(t, 0.55f);
                p[ROLL] += (1.7f + 0.2f * k) * s * q;
                float c = (float) Math.cos(p[ROLL]);
                p[Y] += (8f - 5f * Math.abs(sin(p[ROLL])) - Math.max(c, -9f * c) - p[Y]) * w;
                p[HZ] -= (0.35f + 0.25f * k) * s * q;
                p[WRAP] *= 1f - q;
                p[SWAY] *= 1f - q;
                p[HX] += -0.35f * q;
                p[EYE] = 1f - 0.55f * q;
                p[TX] += 0.5f * q;
                for (int i = 0; i < 4; i++) leg(p, i, 1f - f, i < 2 ? -0.8f + 0.35f * hz(t + 9f * i, 1.1f) : -0.5f + 0.15f * k, i < 2 ? 1.1f : 0.9f);
                p[FREE] = 1f - w;
            }
            default -> {}
        }
    }

    public static void look(float[] p, float yaw) {
        double a = p[PITCH], s = Math.sin(yaw), c = Math.cos(yaw);
        p[HX] += (float) (Math.atan2(-Math.sin(a), c * Math.cos(a)) + a);
        p[HY] += (float) Math.asin(s * Math.cos(a));
        p[HZ] -= (float) Math.atan2(s * Math.sin(a), c);
    }

    public static void blend(float[] now, float[] from, boolean cat, float u) {
        float w = ease(u), z = cat ? 6f : 7f, side = Math.abs(now[ROLL]) - Math.abs(from[ROLL]), late = Math.min(1f, Math.abs(side)), tip = ease((1f + 0.4f * late) * u - (side < 0f ? 0.4f * late : 0f));
        float sink = Math.max(-1f, Math.min(1f, (now[Y] - from[Y]) / 3f)) * (1f - late), run = (1f + 0.4f * Math.abs(sink)) * u, fore = run - 0.4f * Math.max(0f, sink), hind = run + 0.4f * Math.min(0f, sink);
        float a0 = from[Y] + z * sin(from[PITCH]), a1 = now[Y] + z * sin(now[PITCH]), b0 = from[Y] - z * sin(from[PITCH]), b1 = now[Y] - z * sin(now[PITCH]);
        float a = a0 + (a1 - a0) * (ease(fore) + (tip - ease(fore)) * late), b = b0 + (b1 - b0) * (ease(hind) + (tip - ease(hind)) * late), level = from[PITCH] + (now[PITCH] - from[PITCH]) * w;
        for (int i = 0; i < LEG; i++) now[i] = from[i] + (now[i] - from[i]) * (i == ROLL ? tip : w);
        now[Y] = (a + b) * 0.5f - 3f * late * bump(tip);
        now[PITCH] = (float) Math.asin(Math.max(-0.9f, Math.min(0.9f, (a - b) * 0.5f / z)));
        level -= now[PITCH];
        now[HX] += 0.8f * level;
        now[TX] += level;
        for (int o = LEG; o < N; o += 7) {
            int i = (o - LEG) / 7;
            float off = (from[o + PLANT] - now[o + PLANT]) * (1f + 0.7f * late), v = (1.3f + Math.abs(off)) * (i < 2 ? fore : hind) - Math.max(0f, off) - 0.3f * (i & 1);
            float far = (float) Math.hypot(now[o + FX] - from[o + FX], now[o + FZ] - from[o + FZ]) * now[o + PLANT] * from[o + PLANT];
            for (int k = o; k < o + 7; k++) now[k] = from[k] + (now[k] - from[k]) * ease(v);
            now[o + LIFT] += Math.min(1.5f, 0.3f * far) * bump(v);
        }
    }

    public static void ground(float[] p, boolean cat, float[] out) {
        float y0 = cat ? 16f : 14f, x0 = cat ? 3f : 4.5f, z0 = cat ? 6f : 7f, a = cat ? 4f : 6f, b = 4f;
        float cx = (float) Math.cos(p[PITCH]), sx = sin(p[PITCH]), cy = (float) Math.cos(p[YAW]), sy = sin(p[YAW]), cz = (float) Math.cos(p[ROLL]), sz = sin(p[ROLL]);
        for (int i = 0; i < 4; i++) {
            int o = LEG + 7 * i, q = 7 * i;
            float x = i % 2 == 0 ? -x0 : x0, z = i < 2 ? -z0 : z0, y1 = -z * sx, z1 = z * cx, x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
            float hx = x2 * cz - y1 * sz, hy = y0 + p[Y] + x2 * sz + y1 * cz, hz = z2 + p[Z], plant = p[o + PLANT];
            float dx = x + p[o + FX] - hx, down = 24f - p[o + LIFT] - hy, dy = (float) Math.hypot(dx, down), dz = z + p[o + FZ] - hz;
            float toe = ease((a + b - (float) Math.hypot(dy, dz) - 0.6f) / 2.4f), up = 0f, low = 0f;
            for (int k = 0; k < 2; k++) {
                float l = b + k, w = k == 0 ? 1f - toe : toe, g = dz - 3f * k, r = Math.max(Math.abs(a - l) + 0.6f, Math.min(a + l, (float) Math.hypot(dy, g)));
                up += w * (float) (Math.atan2(g, dy) - Math.acos((a * a + r * r - l * l) / (2f * a * r)));
                low += w * (float) (Math.acos((r * r - a * a - l * l) / (2f * a * l)) + 0.6435 * k);
            }
            out[q] = hx;
            out[q + 1] = hy;
            out[q + 2] = hz;
            out[q + 3] = p[o + UP] + up * plant;
            out[q + 4] = p[o + LOW] + low * plant;
            out[q + 5] = p[YAW] * (1f - plant) + p[o + OUT];
            out[q + 6] = p[ROLL] * (1f - plant) - (float) Math.atan2(dx, Math.max(down, 4f)) * plant;
        }
    }
}
