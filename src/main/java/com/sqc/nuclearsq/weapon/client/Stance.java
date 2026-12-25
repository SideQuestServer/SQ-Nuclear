package com.sqc.nuclearsq.weapon.client;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.sqc.nuclearsq.exo.client.ExoSuit;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public abstract class Stance {
    static final float ARM = 8.7f;
    private static final float UPPER = ExoSuit.ELBOW * ExoSuit.GRIP, NEAR = 4.2f, THIGH = 5.7f, SHIN = 4.3f, SOLE = 2;
    static final int H = 0, W = 3, E = 6, R = 9, FORWARD = 12, LEFT_FOOT = 13, RIGHT_FOOT = 14, GRIP = 15, L = 16;

    final Vector3f hand = new Vector3f(), rightShoulder = new Vector3f(), leftShoulder = new Vector3f();
    final Quaternionf body = new Quaternionf(), rightArm = new Quaternionf(), leftArm = new Quaternionf(), weapon = new Quaternionf();
    float hips = 12, forward, grip, rightScale = 1, leftScale = 1, lean;
    private final float[] feet = {0, 0};
    final float[] lift = {0, 0};
    final Quaternionf[] elbow = pair(), wrist = pair(), knee = pair(), ankle = pair();
    boolean elbows, knees;
    public boolean solo;
    float stretch = 0.6f;

    private static Quaternionf[] pair() {
        return new Quaternionf[] {new Quaternionf(), new Quaternionf()};
    }

    private void within(Vector3f p, Vector3f center) {
        if (!elbows) {
            onto(p, center);
            return;
        }
        Vector3f q = new Quaternionf(body).invert().transform(p.sub(0, hips, forward, new Vector3f()));
        float room = 5.9f * Mth.clamp(q.z / 2.5f, 0, 1) * Mth.clamp((8 - Math.abs(q.x)) / 1.5f, 0, 1) * Mth.clamp((13 - q.y) / 1.5f, 0, 1);
        if (q.z < room) {
            q.z = room;
            body.transform(q, p).add(0, hips, forward);
        }
        p.sub(center);
        float n = Math.max(1e-4f, p.length());
        p.mul(Mth.clamp(n, NEAR, far()) / n).add(center);
    }

    private float far() {
        return Mth.lerp(stretch, 7.6f, 8.65f);
    }

    private static void onto(Vector3f p, Vector3f center) {
        p.sub(center);
        p.mul(ARM / Math.max(1e-4f, p.length())).add(center);
    }

    final void solve(float[] p, boolean both, float grip, float low, float reach, boolean walking, boolean crouching) {
        this.grip = grip;
        forward = p[FORWARD] * (walking ? 0.4f : 1) - (crouching ? 4 : 0);
        hips = 12;
        if (!walking && !crouching) for (int i = 0; i < 2; i++) {
            float z = p[LEFT_FOOT + i] - forward;
            hips = Math.min(hips, Mth.sqrt(144 - Math.min(110, z * z)));
            feet[i] = z;
        }
        if (knees && !walking && !crouching) hips -= 0.9f;
        lean = p[R + 1] + (crouching ? 0.5f : 0);
        body.rotationXYZ(lean, p[R], p[R + 2]);
        body.transform(rightShoulder.set(-6, 10, 0)).add(0, hips, forward);
        body.transform(leftShoulder.set(6, 10, 0)).add(0, hips, forward);
        Vector3f w = new Vector3f(p[W], p[W + 1], p[W + 2]).normalize(), e = new Vector3f(p[E], p[E + 1], p[E + 2]), off = new Vector3f();
        float drop = hips - 12 - (crouching ? 3 : 0);
        hand.set(p[H], p[H + 1] + drop, p[H + 2] + forward);
        if (both) {
            float s = low;
            Vector3f a = new Vector3f(), b = new Vector3f();
            for (int i = 0; i < 24; i++) {
                if (reach > 0 && i % 6 == 0) {
                    float best = 1e9f;
                    for (float x = 3.2f; x <= reach; x += 0.25f) {
                        float f = Math.abs(b.set(w).mul(x).add(hand).distance(leftShoulder) - (elbows ? far() : ARM)) + Math.abs(x - 7) * 0.04f;
                        if (f < best) {
                            best = f;
                            s = x;
                        }
                    }
                }
                within(a.set(hand), rightShoulder);
                within(b.set(w).mul(s).add(hand), leftShoulder);
                b.sub(off.set(w).mul(s));
                hand.set(a).add(b).mul(0.5f);
            }
            off.set(w).mul(s).add(hand);
        } else {
            within(hand, rightShoulder);
            off.set(p[L], p[L + 1] + drop, p[L + 2] + forward);
            within(off, leftShoulder);
        }
        rightScale = elbows ? bend(0, rightArm, rightShoulder, hand, w) : arm(rightArm, rightShoulder, hand);
        leftScale = elbows ? bend(1, leftArm, leftShoulder, off, both ? w : body.transform(new Vector3f(0, 1, 0))) : arm(leftArm, leftShoulder, off);
        if (!elbows) for (int i = 0; i < 2; i++) {
            elbow[i].identity();
            wrist[i].identity();
        }
        e.sub(new Vector3f(w).mul(e.dot(w))).normalize();
        weapon.setFromNormalized(new Matrix3f(e, w, new Vector3f(e).cross(w)));
    }

    private float arm(Quaternionf to, Vector3f shoulder, Vector3f at) {
        Vector3f d = new Vector3f(at).sub(shoulder);
        float n = d.length();
        Quaternionf back = new Quaternionf(body).invert();
        back.transform(d.div(Math.max(1e-4f, n)));
        to.set(body).mul(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), d));
        return Mth.clamp(n / ARM, 0.85f, 1.22f);
    }

    private static Vector3f joint(Vector3f to, float upper, float lower, Vector3f pole) {
        float n = Mth.clamp(to.length(), Math.abs(upper - lower) + 0.1f, upper + lower - 0.01f), along = (upper * upper - lower * lower + n * n) / (2 * n);
        Vector3f d = new Vector3f(to).normalize(), side = new Vector3f(pole).sub(new Vector3f(d).mul(pole.dot(d))).normalize();
        to.set(d).mul(n);
        return d.mul(along).add(side.mul(Mth.sqrt(Math.max(0, upper * upper - along * along))));
    }

    private float bend(int i, Quaternionf to, Vector3f shoulder, Vector3f at, Vector3f grip) {
        Vector3f d = new Vector3f(at).sub(shoulder);
        float n = d.length();
        Vector3f mid = joint(d, UPPER, ARM - UPPER, body.transform(new Vector3f(i == 0 ? -0.7f : 0.7f, -1, -0.25f)));
        Vector3f lower = d.sub(mid).normalize(), upper = mid.normalize();
        to.set(body).mul(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), new Quaternionf(body).invert().transform(new Vector3f(upper))));
        Quaternionf fore = new Quaternionf().rotationTo(upper, lower).mul(to);
        float x = grip.dot(fore.transform(new Vector3f(1, 0, 0))), z = grip.dot(fore.transform(new Vector3f(0, 0, 1))), turn = (float) Mth.atan2(x, z);
        turn *= Mth.clamp((Mth.PI - Math.abs(turn)) / 0.9f, 0, 1) * Mth.clamp(Mth.sqrt(x * x + z * z) * 3, 0, 1);
        float own = Mth.clamp(turn * 0.5f, -0.7f, 0.7f);
        to.rotateY(own);
        fore.rotateY(own);
        elbow[i].set(to).invert().mul(fore);
        wrist[i].rotationY(turn - own);
        return Mth.clamp(n / ARM, 1, 1.22f);
    }

    private static void set(ModelPart part, float x, float y, float z, Quaternionf q) {
        part.setPos(x, 24 - y, -z);
        Vector3f r = new Matrix3f().set(new Quaternionf(q.x, -q.y, -q.z, q.w)).getEulerAnglesZYX(new Vector3f());
        part.setRotation(r.x, r.y, r.z);
    }

    private static Quaternionf turned(Quaternionf[] all, int i, boolean left) {
        Quaternionf q = all[left ? 1 - i : i];
        return left ? new Quaternionf(q.x, q.y, q.z, q.w) : new Quaternionf(q.x, -q.y, -q.z, q.w);
    }

    public Quaternionf elbow(int i, boolean left) {
        return turned(elbow, i, left);
    }

    public Quaternionf wrist(int i, boolean left) {
        return turned(wrist, i, left);
    }

    public Quaternionf knee(int i, boolean left) {
        return turned(knee, i, left);
    }

    public Quaternionf ankle(int i, boolean left) {
        return turned(ankle, i, left);
    }

    void body(ModelPart torso, ModelPart head) {
        Vector3f neck = body.transform(new Vector3f(0, 12, 0)).add(0, hips, forward);
        set(torso, neck.x, neck.y, neck.z, body);
        head.setPos(neck.x, 24 - neck.y, -neck.z);
    }

    void arms(ModelPart right, ModelPart left) {
        Vector3f a = rightArm.transform(new Vector3f(1, 0, 0)).add(rightShoulder), b = leftArm.transform(new Vector3f(-1, 0, 0)).add(leftShoulder);
        set(right, a.x, a.y, a.z, rightArm);
        set(left, b.x, b.y, b.z, leftArm);
        right.yScale = rightScale;
        left.yScale = leftScale;
    }

    void legs(ModelPart right, ModelPart left) {
        ModelPart[] legs = {left, right};
        for (int i = 0; i < 2; i++) {
            float z = feet[i];
            if (knees) {
                float side = i == 0 ? 1 : -1;
                Vector3f to = new Vector3f(side * 0.7f, SOLE + lift[i] - hips, z), mid = joint(to, THIGH, SHIN, new Vector3f(side * 0.2f, 0, 1));
                Vector3f lower = to.sub(mid).normalize(), upper = mid.normalize();
                Quaternionf thigh = new Quaternionf().rotationTo(new Vector3f(0, -1, 0), upper), shin = new Quaternionf().rotationTo(upper, lower).mul(thigh);
                knee[1 - i].set(thigh).invert().mul(shin);
                ankle[1 - i].set(shin).invert();
                set(legs[i], side * 1.9f, hips, forward, thigh);
                legs[i].yScale = 1;
                continue;
            }
            legs[i].setPos(i == 0 ? 1.9f : -1.9f, 24 - hips, -forward);
            legs[i].setRotation(-(float) Math.atan2(z, hips), i == 0 ? -0.06f : 0.06f, 0);
            legs[i].yScale = (Mth.sqrt(z * z + hips * hips) - lift[i]) / 12;
        }
    }
}
