package com.sqc.nuclearsq.fauna.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.sqc.nuclearsq.fauna.client.FaunaLibrary.Shape;
import com.sqc.nuclearsq.fauna.client.FaunaMotion.Clip;

import net.minecraft.util.Mth;

final class FaunaPose {
    private static final int TRS = FaunaMotion.TRS;
    private static final Quaternionf Q = new Quaternionf(), P = new Quaternionf(), R = new Quaternionf();

    Shape shape;
    float[] now = {}, other = {};
    float shift;
    Matrix4f[] world = {};
    boolean[] hidden = {}, off = {};

    void start(Shape s) {
        shape = s;
        int n = s.mesh.names.length;
        if (world.length < n) {
            now = new float[n * TRS];
            other = new float[n * TRS];
            world = new Matrix4f[n];
            for (int i = 0; i < n; i++) world[i] = new Matrix4f();
            hidden = new boolean[n];
            off = new boolean[n];
        }
        for (int i = 0; i < n; i++) hidden[i] = false;
        shift = 0;
    }

    int node(String name) {
        return shape.mesh.node(name);
    }

    void play(Clip c, float time) {
        c.sample(time, now);
    }

    void blend(Clip c, float time, float weight, boolean[] only, boolean except) {
        if (weight <= 0) return;
        c.sample(time, other);
        int n = shape.mesh.names.length;
        for (int i = 0; i < n; i++) {
            if (only != null && only[i] == except) continue;
            int o = i * TRS;
            float s = now[o + 3] * other[o + 3] + now[o + 4] * other[o + 4] + now[o + 5] * other[o + 5] + now[o + 6] * other[o + 6] < 0 ? -1 : 1, l = 0;
            for (int k = 0; k < TRS; k++) now[o + k] += (other[o + k] * (k > 2 && k < 7 ? s : 1) - now[o + k]) * weight;
            for (int k = 3; k < 7; k++) l += now[o + k] * now[o + k];
            l = 1f / Mth.sqrt(l);
            for (int k = 3; k < 7; k++) now[o + k] *= l;
        }
    }

    private Quaternionf local(int i, Quaternionf to) {
        int o = i * TRS;
        return to.set(now[o + 3], now[o + 4], now[o + 5], now[o + 6]).premul(shape.mesh.turn[i]);
    }

    private void store(int i, Quaternionf q) {
        int o = i * TRS;
        q.premul(R.set(shape.mesh.turn[i]).conjugate());
        now[o + 3] = q.x;
        now[o + 4] = q.y;
        now[o + 5] = q.z;
        now[o + 6] = q.w;
    }

    private Quaternionf above(int i) {
        P.identity();
        Quaternionf q = new Quaternionf();
        for (int p = shape.mesh.parent[i]; p >= 0; p = shape.mesh.parent[p]) P.premul(local(p, q));
        return P;
    }

    void turn(String bone, float x, float y, float z) {
        int i = node(bone);
        if (i < 0) return;
        store(i, local(i, Q).mul(new Quaternionf().rotationZYX(z * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD)));
    }

    void aim(String bone, float yaw, float pitch, float roll) {
        int i = node(bone);
        if (i < 0) return;
        Quaternionf up = above(i), turn = new Quaternionf().rotationZYX(roll * Mth.DEG_TO_RAD, yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD);
        Quaternionf q = new Quaternionf(up).conjugate().mul(turn).mul(up);
        store(i, local(i, Q).premul(q));
    }

    void set(String bone, float x, float y, float z, float weight) {
        int i = node(bone);
        if (i < 0) return;
        Quaternionf q = new Quaternionf().rotationZYX(z * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD);
        store(i, local(i, Q).slerp(q, weight));
    }

    void move(String bone, float x, float y, float z) {
        int o = node(bone) * TRS;
        if (o < 0) return;
        now[o] += x;
        now[o + 1] += y;
        now[o + 2] += z;
    }

    void ground(String bone) {
        int o = node(bone) * TRS;
        if (o < 0 || now[o + 1] >= 0) return;
        shift -= now[o + 1];
        now[o + 1] = 0;
    }

    void grow(String bone, float s) {
        int o = node(bone) * TRS;
        if (o < 0) return;
        for (int k = 7; k < 10; k++) now[o + k] *= s;
    }

    boolean shows(String bone) {
        int i = node(bone);
        return i >= 0 && !hidden[i];
    }

    void hide(String bone) {
        int i = node(bone);
        if (i >= 0) hidden[i] = true;
    }

    void finish() {
        FaunaMesh m = shape.mesh;
        for (int i = 0; i < m.names.length; i++) {
            int o = i * TRS, p = m.parent[i];
            Matrix4f w = world[i];
            if (p >= 0) w.set(world[p]);
            else w.identity();
            w.translate(m.at[i][0] + now[o], m.at[i][1] + now[o + 1], m.at[i][2] + now[o + 2]).rotate(local(i, Q)).scale(now[o + 7], now[o + 8], now[o + 9]);
            off[i] = hidden[i] || p >= 0 && off[p];
        }
    }

    Vector3f point(String bone, float x, float y, float z) {
        int i = node(bone);
        return i < 0 ? new Vector3f() : world[i].transformPosition(new Vector3f(x, y, z));
    }
}
