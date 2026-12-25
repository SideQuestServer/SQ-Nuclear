package com.sqc.nuclearsq.door;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class DoorLeaf {
    private static final double P = 1 / 16.0, E = P / 4, STEP = 2 * P;

    private final List<double[]> parts = new ArrayList<>();
    private final DoorBlockEntity be;
    private final double w, h;

    DoorLeaf(DoorBlockEntity be, double f) {
        this.be = be;
        w = be.width();
        h = be.height();
        switch (be.kind()) {
            case AIRLOCK -> {
                double sw = smooth((f - 0.25) / 0.75);
                if (be.flat()) turned(2 * P, w - 2 * P, 5 * P, 7 * P, 180 * sw, P, P);
                else turned(2 * P, w - 2 * P, 5 * P, 7 * P, 90 * sw, 3 * P, 5 * P);
            }
            case VAULT -> swing(w >= 4, 2 * P, 0, P / 2 + E, 5.6 * P, 90 * smooth((f - 0.35) / 0.65), 5.6 * P, 7.6 * P);
            case SECURE_VAULT -> swing(w >= 4, 3 * P, 0, -0.2 * P, 0.4 * P, 170 * smooth((f - 0.36) / 0.64), 1.8 * P, 13.5 * P);
            case LAB -> swing(w >= 2, 1.5 * P, E, 0.3 * P + E, 7 * P, 90 * smooth((f - 0.1) / 0.9), 7 * P, 9 * P);
            case GLASS -> swing(w >= 2, 1.5 * P, E, 0, 7 * P, 90 * smooth((f - 0.1) / 0.9), 7 * P, 9 * P);
            case CAGE -> swing(w >= 2, 1.5 * P, E, P / 2 + E, 7 * P, 90 * smooth((f - 0.1) / 0.9), 7 * P, 9 * P);
            case SHIELD -> swing(w >= 2, 3 * P, E, P / 2 + E, 6 * P, 90 * smooth((f - 0.15) / 0.85), 6 * P, 8 * P);
            case COLD -> swing(w >= 2, 2.5 * P, E, 0.3 * P + E, 6 * P, 90 * smooth((f - 0.15) / 0.85), 6 * P, 8 * P);
            case ROUND_VAULT -> round(f);
            case BUNKER -> flat(3 * P + smooth((f - 0.28) / 0.72) * (w - 2.5 * P), w - 3 * P, 0, h, 2.2 * P, 13.8 * P);
            case SLIDE -> {
                int halves = w >= 2 ? 2 : 1;
                double len = w / halves, off = smooth(f) * (len - 1.5 * P);
                flat(-off, len - off, 0, h, 7 * P, 9 * P);
                if (halves == 2) flat(len + off, w + off, 0, h, 7 * P, 9 * P);
            }
            case FOLDING -> folding(f);
            case LIFT -> flat(0, w, smooth(f) * h, h, 5 * P, 11 * P);
            default -> flat(0, w, f * h, h, 5 * P, 11 * P);
        }
    }

    private static double smooth(double x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private void flat(double u0, double u1, double v0, double v1, double n0, double n1) {
        parts.add(new double[] {v0, v1, u0, n0, u1, n0, u1, n1, u0, n1});
    }

    private void turned(double u0, double u1, double n0, double n1, double deg, double pu, double pn) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        double[] part = {0, h, u0, n0, u1, n0, u1, n1, u0, n1};
        for (int i = 2; i < 10; i += 2) {
            double u = part[i] - pu, n = part[i + 1] - pn;
            part[i] = pu + u * c + n * s;
            part[i + 1] = pn - u * s + n * c;
        }
        parts.add(part);
    }

    private void swing(boolean two, double frame, double over, double pivot, double pn, double deg, double n0, double n1) {
        double len = two ? w / 2 - frame + over : w - 2 * frame;
        turned(frame, frame + len, n0, n1, deg, frame + pivot, pn);
        if (two) turned(w - frame - len, w - frame, n0, n1, -deg, w - frame - pivot, pn);
    }

    private void round(double f) {
        boolean floor = be.axis() == Direction.Axis.Y;
        double d = Math.min(w, h), cu = w / 2, fr = floor ? 0.6 * P : Mth.clamp(d * 0.09, 2 * P, 1), ro = d / 2 - fr, cv = floor ? h / 2 : ro - 2 * P;
        double pk = Mth.clamp(d * 0.05, 1.2 * P, 4 * P);
        turned(cu - ro, cu + ro, 1.6 * P, 14.5 * P, 165 * smooth((f - 0.42) / 0.58), cu - ro - Math.max(fr * 0.45, pk + 0.5 * P), -1.5 * P - pk);
        if (w > h) {
            flat(0, cu - ro, 0, h, P, 15 * P);
            flat(cu + ro, w, 0, h, P, 15 * P);
        } else if (h > w) {
            flat(0, w, cv + ro, h, P, 15 * P);
            if (floor) flat(0, w, 0, cv - ro, P, 15 * P);
        }
    }

    private void folding(double f) {
        double half = (w - 4 * P) / 2, angle = f * 80, s = Math.sin(Math.toRadians(angle)), sign = be.axis() == Direction.Axis.Z ? 1 : -1;
        int n = Math.max(2, (int) Math.round(half * 2) / 2 * 2);
        double pw = half / n, c = Math.cos(Math.toRadians(angle));
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < n; i++) {
                boolean even = i % 2 == 0;
                double x = 2 * P + P * s - 3 * P * f + (even ? i : i + 1) * pw * c, pivot = side == 0 ? x : w - x, end = pivot + ((side == 0) == even ? pw : -pw);
                turned(Math.min(pivot, end), Math.max(pivot, end), 7 * P, 9 * P, ((side == 0) == even ? sign : -sign) * angle, pivot, 8 * P);
            }
        }
    }

    VoxelShape cell(int cu, int cv) {
        VoxelShape out = Shapes.empty();
        for (double[] p : parts) {
            double v0 = Math.max(p[0] - cv, 0), v1 = Math.min(p[1] - cv, 1);
            if (v1 - v0 < 0.001) continue;
            boolean straight = p[3] == p[5] && p[2] == p[8];
            double lo = Math.min(Math.min(p[2], p[4]), Math.min(p[6], p[8])) - cu, hi = Math.max(Math.max(p[2], p[4]), Math.max(p[6], p[8])) - cu;
            for (double a = 0; a < 1; a += straight ? 1 : STEP) {
                double u0 = Math.max(a, lo), u1 = Math.min(a + (straight ? 1 : STEP), hi);
                if (u1 - u0 < 0.001) continue;
                double[] n = depth(p, u0 + cu, u1 + cu);
                double n0 = Math.max(n[0], 0), n1 = Math.min(n[1], 1);
                if (n1 - n0 >= 0.001) out = Shapes.or(out, world(u0, v0, n0, u1, v1, n1));
            }
        }
        return out;
    }

    private static double[] depth(double[] p, double a, double b) {
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 2; i < 10; i += 2) {
            int j = i == 8 ? 2 : i + 2;
            double u0 = p[i], n0 = p[i + 1], du = p[j] - u0, dn = p[j + 1] - n0;
            double t0 = 0, t1 = 1;
            if (Math.abs(du) < 1e-9) {
                if (u0 < a || u0 > b) continue;
            } else {
                double x = (a - u0) / du, y = (b - u0) / du;
                t0 = Math.max(0, Math.min(x, y));
                t1 = Math.min(1, Math.max(x, y));
                if (t0 > t1) continue;
            }
            lo = Math.min(lo, Math.min(n0 + dn * t0, n0 + dn * t1));
            hi = Math.max(hi, Math.max(n0 + dn * t0, n0 + dn * t1));
        }
        return new double[] {lo, hi};
    }

    private VoxelShape world(double u0, double v0, double n0, double u1, double v1, double n1) {
        double[] lo = new double[3], hi = new double[3];
        put(lo, hi, be.wide().ordinal(), be.uSign() < 0, u0, u1);
        put(lo, hi, be.tall().ordinal(), be.vSign() < 0, v0, v1);
        put(lo, hi, be.axis().ordinal(), be.flip(), n0, n1);
        return Shapes.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    private static void put(double[] lo, double[] hi, int axis, boolean back, double a, double b) {
        lo[axis] = back ? 1 - b : a;
        hi[axis] = back ? 1 - a : b;
    }
}
