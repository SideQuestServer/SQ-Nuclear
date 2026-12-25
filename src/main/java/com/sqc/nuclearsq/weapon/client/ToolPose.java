package com.sqc.nuclearsq.weapon.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.sqc.nuclearsq.weapon.WeaponMoves;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

final class ToolPose extends Stance {
    static final Matrix4f HELD = sprite(0, 4, 0.5f, 55, 0.85f), HELD_BACK = new Matrix4f(HELD).invert(), VIEW_BACK = sprite(1.13f, 3.2f, 1.13f, 25, 0.68f).invert();
    private static final int QUEUE = 5;

    private static Matrix4f sprite(float x, float y, float z, float roll, float scale) {
        float d = Mth.SQRT_OF_TWO / 2;
        return new Matrix4f().translation(x / 16, y / 16, z / 16).rotate(new Quaternionf().rotationXYZ(0, -90 * Mth.DEG_TO_RAD, roll * Mth.DEG_TO_RAD)).scale(scale / 16)
                .mul(new Matrix4f(-d, d, 0, 0, d, d, 0, 0, 0, 0, -1, 0, -6, -6, 0, 1));
    }

    final String kind;
    final HandMotion.Style style;
    final HandMotion.Track view, figure;
    final boolean sword;
    float shown;
    Matrix4f drawn;
    private final RandomSource random = RandomSource.create();
    private final float[] before = new float[WeaponMoves.SIZE];
    private HandMotion.Strike strike;
    private float time, hit, next, stop;
    private double seen = -1;
    private int last = -1, older = -1, side = 1, want, swung = -1;
    private boolean struck;

    ToolPose(String kind) {
        this.kind = kind;
        style = HandMotion.style(kind);
        view = new HandMotion.Track(style.rest());
        figure = new HandMotion.Track(style.body());
        sword = kind.equals("sword");
    }

    void tick(boolean swinging, int swingTime) {
        if (want > 0) want--;
        if (swinging && (swingTime == 0 || swung < 0 || swingTime < swung)) want = QUEUE;
        swung = swinging ? swingTime : -1;
    }

    boolean active() {
        return strike != null || shown > 0 || want > 0 || !view.resting();
    }

    private int choose() {
        if (last < 0) return 0;
        List<Integer> open = new ArrayList<>(), fresh = new ArrayList<>();
        for (int i = 0; i < style.strikes().length; i++) {
            int from = style.strikes()[i].from();
            if (i == last || from != 0 && from != side) continue;
            open.add(i);
            if (i != older) fresh.add(i);
        }
        List<Integer> from = !fresh.isEmpty() && random.nextFloat() < 0.6f ? fresh : open;
        return from.isEmpty() ? 0 : from.get(random.nextInt(from.size()));
    }

    private float jitter(float size) {
        return (random.nextFloat() - 0.5f) * size;
    }

    private void start() {
        boolean first = strike == null && shown < 0.3f;
        if (first) {
            side = 1;
            figure.reset();
        }
        int i = choose();
        older = last;
        last = i;
        HandMotion.Strike s = strike = style.strikes()[i];
        if (s.to() != 0) side = s.to();
        float pace = sword ? 1 : 1 + jitter(0.16f), hx = jitter(0.06f), hy = jitter(0.05f), hz = jitter(0.03f), bx = jitter(1.4f), by = jitter(1.2f);
        float[] t = s.times().clone();
        for (int k = 0; k < t.length; k++) t[k] *= pace;
        float[][] a = HandMotion.copy(s.hand()), b = HandMotion.copy(s.body());
        for (float[] r : a) {
            r[0] += hx;
            r[1] += hy;
            r[2] += hz;
        }
        for (float[] r : b) {
            r[0] += bx;
            r[1] += by;
        }
        if (style.flip()) {
            HandMotion.flip(a, view.now);
            HandMotion.flip(b, figure.now);
        }
        int hard = s.smooth() ? -1 : s.hit() + 1;
        view.start(t, a, hard, style.back());
        figure.start(t, b, hard, style.back());
        hit = t[s.hit()];
        next = s.next() * pace;
        time = 0;
        struck = false;
        want = 0;
    }

    void advance(double seconds, boolean contact) {
        float real = seen < 0 ? 0 : (float) Mth.clamp(seconds - seen, 0, 0.1), dt = real;
        if (seen >= 0 && real <= 0) return;
        seen = seconds;
        if (stop > 0) {
            stop -= real;
            dt *= 0.06f;
        }
        if (want > 0 && (strike == null || time >= next)) start();
        System.arraycopy(figure.now, 0, before, 0, before.length);
        if (strike != null) {
            time += dt;
            view.at(time, dt);
            figure.at(time, dt);
            if (!struck && time >= hit) {
                struck = true;
                if (contact) stop = style.stop();
            }
            shown = Math.min(1, shown + dt / 0.1f);
            if (time > next + style.pause()) {
                strike = null;
                view.release(style.flip());
            }
        } else if (!view.resting()) {
            view.settle(dt, 0.38f);
            shown = Math.min(shown, view.left());
            if (view.resting()) {
                shown = 0;
                figure.reset();
            }
        }
        if (real > 0) for (int i = 0; i < 2; i++) lift[i] = Math.min(1.8f, Math.abs(figure.now[LEFT_FOOT + i] - before[LEFT_FOOT + i]) / real * 0.06f);
    }

    float blend() {
        return shown * shown * (3 - 2 * shown);
    }

    void stand(boolean free, boolean walking, boolean crouching) {
        float g = sword ? 2.8f : 4 + figure.now[GRIP] * 5.5f;
        solve(figure.now, !sword && free, g, 1.2f - g, 0, walking, crouching);
    }

    Matrix4f place(Matrix4f rest) {
        Matrix4f to = new Matrix4f().scaling(1 / 16f).translate(0, 24, 0).scale(1, -1, -1).translate(hand.x, hand.y, hand.z).rotate(weapon).translate(0, -grip, 0).scale(0.85f);
        float q = blend();
        Vector3f at = rest.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), q);
        Quaternionf turn = rest.getUnnormalizedRotation(new Quaternionf()).slerp(to.getUnnormalizedRotation(new Quaternionf()), q);
        return new Matrix4f().translation(at).rotate(turn).scale(0.85f / 16).mul(HELD_BACK);
    }
}
