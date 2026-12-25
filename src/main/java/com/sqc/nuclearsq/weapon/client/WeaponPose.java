package com.sqc.nuclearsq.weapon.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.weapon.Extra;
import com.sqc.nuclearsq.weapon.Handle;
import com.sqc.nuclearsq.weapon.Head;
import com.sqc.nuclearsq.weapon.WeaponMoves;
import com.sqc.nuclearsq.weapon.WeaponParts;
import com.sqc.nuclearsq.weapon.WeaponSkills;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

public final class WeaponPose extends Stance {
    static final float SCALE = 0.6f, BLEND = 0.16f, LEAD = 0.045f, LAG = 0.012f;

    final WeaponParts parts;
    final WeaponMoves moves;
    private final WeaponMoves.Set set;
    final boolean both;
    int swing = -1;
    float time, haste = 1, raise = 1;
    double seen = -1;
    private float blend = 1, clock, stop, hold, passed;
    private final float[] now = new float[WeaponMoves.SIZE], from = new float[WeaponMoves.SIZE], out = new float[WeaponMoves.SIZE];

    private Chain chain, handChain;
    private final HandMotion.Style style;
    private final HandMotion.Track track;
    private final float heft;
    private final boolean wide;
    private final float[] rested;

    WeaponPose(WeaponParts parts) {
        this.parts = parts;
        this.moves = WeaponMoves.of(parts);
        this.set = moves.set();
        this.both = set.both() && parts.handle() != Handle.SHORT;
        System.arraycopy(set.rest(), 0, now, 0, now.length);
        System.arraycopy(now, 0, from, 0, now.length);
        this.heft = heft(parts, moves);
        this.wide = parts.handle() == Handle.CLADDING && moves != WeaponMoves.SPEAR;
        this.style = HandMotion.style(moves.id());
        float[] rest = style.rest().clone();
        rest[1] -= 0.05f * Math.max(0, heft);
        this.rested = rest;
        this.track = new HandMotion.Track(place(rest.clone()));
    }

    private static float heft(WeaponParts parts, WeaponMoves moves) {
        int mass = switch (parts.handle()) {
            case WOOD -> 1;
            case PIPE -> 3;
            case CLADDING -> 2;
            case REBAR -> 4;
            case SHORT -> 0;
        } + switch (parts.head()) {
            case CLUB, SAW -> 4;
            case TIP -> 1;
            case GEAR, CHAIN -> 6;
            case CONCRETE -> 9;
            case BLADE -> 2;
            case SHARD -> 0;
        } + (parts.extra() == Extra.WEIGHT ? 3 : 0);
        int usual = switch (moves) {
            case CLUB -> 5;
            case AXE, FLAIL -> 7;
            case HAMMER -> 13;
            case BLADE -> 2;
            case SPEAR -> 3;
            case KNIFE -> 0;
        };
        return Mth.clamp((mass - usual) / 6f, -1, 1);
    }

    private float[] place(float[] p) {
        if (moves == WeaponMoves.SPEAR && parts.handle() != Handle.CLADDING) {
            float n = Mth.sqrt(p[3] * p[3] + p[4] * p[4] + p[5] * p[5]);
            for (int j = 0; j < 3; j++) p[j] += 0.35f * p[3 + j] / n;
        } else if (moves == WeaponMoves.FLAIL && parts.handle() == Handle.SHORT) {
            p[0] -= 0.06f;
            p[1] += 0.13f;
        }
        return p;
    }

    private void startHand(int index) {
        HandMotion.Strike k = style.strikes()[index];
        WeaponMoves.Swing s = set.swings()[index];
        float[] t = k.times().clone();
        for (int i = 0; i < t.length; i++) t[i] = t[i] < s.hit ? s.hit * (float) Math.pow(t[i] / s.hit, 1 - 0.25f * heft) : s.hit + (t[i] - s.hit) * (1 + 0.12f * heft);
        float[][] rows = HandMotion.copy(k.hand());
        for (int i = 0; i < rows.length; i++) {
            float[] p = rows[i];
            boolean hit = i == k.hit() || i == k.hit() + 1 && !k.smooth(), bent = p.length > 9;
            if (!hit && heft != 0) {
                float g = 1 + (heft < 0 ? 0.3f : 0.1f) * heft;
                int upTo = bent && heft < 0 ? 10 : 3;
                for (int j = 0; j < upTo; j++) p[j] = rested[j] + (p[j] - rested[j]) * g;
                if (bent && heft > 0) p[9] = rested[9] + (p[9] - rested[9]) * g;
            }
            if (wide) {
                p[1] -= 0.04f;
                if (hit) p[2] += 0.1f;
                if (bent && p[9] > 95) p[9] = 95 + (p[9] - 95) * 0.5f;
            }
            place(p);
        }
        if (style.flip()) HandMotion.flip(rows, track.now);
        track.start(t, rows, k.smooth() ? -1 : k.hit() + 1, -0.12f);
    }

    private float warp(float t, WeaponMoves.Swing s) {
        return t < s.hit ? s.hit * (float) Math.pow(Math.max(0, t) / s.hit, 1 / (1 - 0.25f * heft)) : t;
    }

    void start(int index) {
        startHand(index);
        System.arraycopy(now, 0, from, 0, now.length);
        blend = 0;
        swing = index;
        time = 0;
        stop = hold = 0;
    }

    void guard() {
        if (swing >= 0) hold = WeaponSkills.GUARD / 20f;
    }

    void go() {
        hold = 0;
    }

    void hit() {
        if (swing < 0) return;
        if (time < set.swings()[swing].hit + 0.2f) stop = set.stop() * (1 + 0.5f * heft);
        if (chain != null) chain.bounce();
    }

    void cancel() {
        System.arraycopy(now, 0, from, 0, now.length);
        blend = 0;
        swing = -1;
        if (track.moving()) track.release(style.flip());
    }

    float blend() {
        return raise * raise * (3 - 2 * raise);
    }

    private float[] swayed(float stride, float pace) {
        float[] p = now.clone();
        float k = pace * (swing >= 0 ? 0.35f : 1), s = Mth.sin(stride), up = Mth.sin(stride * 2);
        p[H] += 0.7f * k * s;
        p[H + 1] += 0.5f * k * up;
        p[W] += 0.05f * k * s;
        p[W + 2] += 0.04f * k * up;
        p[R] += 0.1f * k * s;
        p[R + 2] += 0.035f * k * s;
        p[L + 1] += 0.5f * k * up;
        p[L + 2] -= 1.8f * k * s;
        return p;
    }

    private float reached() {
        if (swing < 0) return 0;
        WeaponMoves.Swing s = set.swings()[swing];
        float in = Mth.clamp((time - 0.55f * s.hit) / (0.45f * s.hit), 0, 1), out = Mth.clamp((time - s.hit - 0.08f) / (s.end - s.hit - 0.08f), 0, 1);
        return in * in * (3 - 2 * in) * (1 - out * out * (3 - 2 * out));
    }

    void advance(double seconds, boolean walking, boolean crouching, boolean lowered, float stride, float pace) {
        float dt = seen < 0 ? 0 : (float) Mth.clamp(seconds - seen, 0, 0.1);
        if (dt > 0 || seen < 0) {
            if (seen < 0) raise = lowered ? 0 : 1;
            else raise = Mth.clamp(raise + (lowered ? -dt / 0.35f : dt / 0.2f), 0, 1);
            seen = seconds;
            step(dt * (swing >= 0 ? parts.rate(swing) * haste : 1), dt);
        }
        Handle h = parts.handle();
        float g = gripAt(now[GRIP]) + (elbows && both && !wide && moves != WeaponMoves.SPEAR ? 2 * (1 - now[GRIP]) : 0);
        stretch = reached();
        solve(swayed(stride, pace), both, g, (wide ? -11 : h.handLow + 0.9f - g) * SCALE, moves == WeaponMoves.SPEAR ? Math.min(11, (h.length - 3 - g) * SCALE) : 0, walking, crouching);
        passed = dt;
    }

    void swingChain() {
        if (parts.head() != Head.CHAIN) return;
        float dt = passed;
        passed = 0;
        if (chain == null) chain = new Chain(WeaponMesh.links(parts), false);
        float d = stop > 0 ? dt * 0.04f : dt * (swing >= 0 ? parts.rate(swing) * haste : 1);
        chain.move(d);
        if (handChain != null) handChain.move(d);
    }

    private void step(float dt, float real) {
        clock += real;
        if (stop > 0) {
            stop -= real;
            dt *= 0.04f;
        }
        if (swing >= 0) {
            WeaponMoves.Swing s = set.swings()[swing];
            if (hold > 0) {
                hold -= real;
                dt = Math.min(dt, Math.max(0, 0.45f * s.hit - time));
            }
            time += dt;
            if (time >= s.end) swing = -1;
            else {
                s.sample(warp(time, s), out, H, 3);
                s.sample(warp(time - LAG, s), out, W, 6);
                s.sample(warp(time + LEAD, s), out, R, 7);
                s.sample(warp(time, s), out, L, 3);
            }
            if (track.moving()) {
                track.at(time, dt);
                if (time > s.hit + 0.55f * (s.end - s.hit)) track.release(style.flip());
            }
        }
        track.settle(real, Mth.clamp(0.0225f * parts.pause(), 0.25f, 0.5f));
        if (swing < 0) {
            System.arraycopy(set.rest(), 0, out, 0, out.length);
            float a = Mth.sin(clock * 1.9f);
            out[H + 1] += a * 0.22f;
            out[R + 1] += a * 0.012f;
            out[L + 1] += a * 0.22f;
        }
        if (blend < 1) {
            blend = Math.min(1, blend + dt / (swing >= 0 ? Math.min(BLEND, 0.4f * set.swings()[swing].hit) : BLEND));
            float q = blend * blend * (3 - 2 * blend);
            for (int i = 0; i < out.length; i++) out[i] = from[i] + (out[i] - from[i]) * q;
        }
        for (int i = 0; i < 2; i++) lift[i] = real > 0 ? Math.min(1.8f, Math.abs(out[LEFT_FOOT + i] - now[LEFT_FOOT + i]) / real * 0.06f) : lift[i];
        System.arraycopy(out, 0, now, 0, now.length);
    }

    private float gripAt(float slide) {
        Handle h = parts.handle();
        if (moves == WeaponMoves.SPEAR) return h == Handle.CLADDING ? 13 : 5;
        if (moves == WeaponMoves.HAMMER && both) return h.handLow + 6.4f + slide * (h.length - h.handLow - 13);
        return both ? h.handLow + (h == Handle.CLADDING ? 7 : 6.6f) : (h.handLow + h.handHigh) / 2;
    }

    void carry(Vector3f at, Quaternionf turn) {
        float q = 1 - blend();
        if (q <= 0) return;
        hand.lerp(at, q);
        weapon.slerp(turn, q);
        grip = Mth.lerp(q, grip, (parts.handle().handLow + parts.handle().handHigh) / 2);
    }

    void draw(PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        ps.pushPose();
        ps.translate(hand.x, hand.y, hand.z);
        ps.mulPose(weapon);
        ps.scale(SCALE, SCALE, SCALE);
        ps.translate(0, -grip, 0);
        WeaponMesh.rigid(parts, ps, buf, light, overlay, clock);
        ps.popPose();
        if (chain != null) chain.draw(ps, buf, light, overlay);
    }

    private Matrix4f handFrame(HandMotion.Grip g) {
        return g.frame(SCALE / 16).translate(0, -gripAt(0), 0);
    }

    void drawHand(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p) {
        HandMotion.Grip g = new HandMotion.Grip(track.now);
        if (parts.head() == Head.CHAIN && handChain == null) handChain = new Chain(WeaponMesh.links(parts), true);
        ps.pushPose();
        ps.mulPose(handFrame(g));
        WeaponMesh.rigid(parts, ps, buf, light, OverlayTexture.NO_OVERLAY, clock);
        ps.popPose();
        if (handChain != null) {
            ps.pushPose();
            ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            handChain.draw(ps, buf, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        float second = !both ? 0 : moves == WeaponMoves.SPEAR ? Mth.clamp((g.at.z + 1.02f) / -g.shaft.z, 0.24f, 1) : (wide ? -11 : parts.handle().handLow + 0.9f - gripAt(0)) * SCALE / 16;
        HandMotion.arms(ps, buf, light, p, g, 0, second, 1);
    }

    private Matrix4f frame() {
        return new Matrix4f().translation(hand).rotate(weapon).scale(SCALE).translate(0, -grip, 0);
    }

    private final class Chain {
        private static final float LINK = WeaponMesh.LINK * SCALE, BALL = WeaponMesh.BALL * SCALE, RADIUS = 4 * SCALE, DOWN = 170;
        private final int n;
        private final boolean held;
        private final Vector3f[] p, v;
        private final Vector3f top = new Vector3f(), high = new Vector3f(), low = new Vector3f();

        Chain(int n, boolean held) {
            this.n = n;
            this.held = held;
            p = new Vector3f[n + 2];
            v = new Vector3f[n + 2];
            anchor(top, high, low);
            for (int i = 0; i < p.length; i++) {
                p[i] = new Vector3f(top).add(i * 0.18f, -i * LINK * 0.9f, 0);
                v[i] = new Vector3f(p[i]);
            }
            for (int i = 0; i < 15; i++) move(0.1f);
        }

        private void anchor(Vector3f t, Vector3f h, Vector3f l) {
            Matrix4f m = held ? new Matrix4f().scaling(16).mul(handFrame(new HandMotion.Grip(track.now))) : frame();
            float len = parts.handle().length;
            m.transformPosition(t.set(0, len + WeaponMesh.RING, 0));
            m.transformPosition(h.set(0, len + 0.6f, 0));
            m.transformPosition(l.set(0, 0, 0));
        }

        void bounce() {
            Vector3f a = p[n + 1], b = v[n + 1], q = new Vector3f(a).sub(b);
            b.set(a).add(q.x * -0.3f, q.y * -0.3f, q.z * 0.35f);
        }

        void move(float dt) {
            Vector3f t1 = new Vector3f(), h1 = new Vector3f(), l1 = new Vector3f();
            anchor(t1, h1, l1);
            if (dt <= 0) return;
            int steps = Mth.clamp(Mth.ceil(dt * 300), 1, 60);
            float h = dt / steps, g = -DOWN * h * h, drag = (float) Math.pow(0.55, h);
            Vector3f a = new Vector3f(), o = new Vector3f(), u = new Vector3f(), e = new Vector3f(), c = new Vector3f(), old = new Vector3f();
            for (int s = 1; s <= steps; s++) {
                float q = s / (float) steps;
                top.lerp(t1, q, a);
                high.lerp(h1, q, o);
                low.lerp(l1, q, u);
                p[0].set(a);
                for (int i = 1; i < p.length; i++) {
                    old.set(p[i]);
                    p[i].add(e.set(p[i]).sub(v[i]).mul(drag));
                    p[i].y += g;
                    v[i].set(old);
                }
                for (int k = 0; k < 10; k++) {
                    for (int i = 1; i < p.length; i++) {
                        boolean last = i == n + 1;
                        float want = last ? BALL : LINK, wa = i == 1 ? 0 : 1, wb = last ? 0.12f : 1;
                        e.set(p[i]).sub(p[i - 1]);
                        float len = Math.max(1e-5f, e.length()), f = (len - want) / len;
                        p[i - 1].add(c.set(e).mul(f * wa / (wa + wb)));
                        p[i].sub(c.set(e).mul(f * wb / (wa + wb)));
                    }
                    for (int i = 3; i < p.length; i++) {
                        boolean last = i == n + 1;
                        float r = last ? RADIUS + 1.32f : 1.26f;
                        e.set(o).sub(u);
                        float along = Mth.clamp(c.set(p[i]).sub(u).dot(e) / e.lengthSquared(), 0, 1);
                        c.set(e).mul(along).add(u);
                        e.set(p[i]).sub(c);
                        float d = e.length();
                        if (d < r) p[i].add(d > 0.01f ? e.mul((r - d) / d) : e.set(r, 0, 0));
                        if (!held) p[i].y = Math.max(p[i].y, last ? RADIUS : 0.5f);
                    }
                }
            }
            top.set(t1);
            high.set(h1);
            low.set(l1);
        }

        void draw(PoseStack ps, MultiBufferSource buf, int light, int overlay) {
            Vector3f d = new Vector3f(), up = new Vector3f(0, 1, 0);
            for (int i = 0; i <= n; i++) {
                d.set(p[i]).sub(p[i + 1]).normalize();
                ps.pushPose();
                if (i < n) ps.translate((p[i].x + p[i + 1].x) / 2, (p[i].y + p[i + 1].y) / 2, (p[i].z + p[i + 1].z) / 2);
                else ps.translate(p[i + 1].x, p[i + 1].y, p[i + 1].z);
                ps.mulPose(new Quaternionf().rotationTo(up, d));
                ps.scale(SCALE, SCALE, SCALE);
                if (i < n) WeaponMesh.link(i, ps, buf, light, overlay);
                else WeaponMesh.ball(parts, ps, buf, light, overlay);
                ps.popPose();
            }
        }
    }
}
