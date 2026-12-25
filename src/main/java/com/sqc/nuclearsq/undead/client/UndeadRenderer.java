package com.sqc.nuclearsq.undead.client;

import java.util.Arrays;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.undead.UndeadBody;
import com.sqc.nuclearsq.undead.UndeadEntity;
import com.sqc.nuclearsq.undead.UndeadMoves;
import com.sqc.nuclearsq.undead.UndeadSounds;
import com.sqc.nuclearsq.undead.UndeadType;
import com.sqc.nuclearsq.undead.client.UndeadModel.Clip;
import com.sqc.nuclearsq.undead.client.UndeadModel.Rig;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class UndeadRenderer extends EntityRenderer<UndeadEntity> {
    static final String[] PARTS = {"rib", "cage", "heart", "liver", "kidney", "guts", "low_l", "arm_l", "shin_l", "thigh_l"};
    private static final String[] STUMPS = {null, null, null, null, null, null, "st_el", "stump_l", "st_kn", "st_hip"};
    private static final float[][] HELD = {{0, 6, 1, 0, 1.5f, .4f}, {0, 7, 1, .4f, .3f, 0}, {0, 7, 0, 0, 0, 0}, {0, 7, 0, .3f, 0, 0}, {0, 7, 0, 0, 0, 0}, {0, 8, -1, 0, 0, 0},
            {-1, 6, 6, -1.5f, 0, 1.2f}, {-1, 5, 5, -1.5f, 0, 1.2f}, {0, 6, 6, -1.4f, 0, .4f}, {0, 6, 6, -1.4f, 0, .4f}};
    private static final String[] GAITS = {"", "_1", "_2", "_3", "_4"};
    private static final float FADE = 0.2f, MAX_RATE = 3.5f;
    private static final float NEAR = 32 * 32, MID = 64 * 64;

    static final String[] LIMBS = {"arm_l", "arm_r", "thigh_l", "thigh_r", "head"};
    static final ResourceLocation STUMP = UndeadModel.id("textures/entity/undead/stump.png"), HALO = UndeadModel.id("textures/entity/undead/halo.png"),
            HALO_SOFT = UndeadModel.id("textures/entity/undead/halo_soft.png");
    private static final float[][] CAPS = {cap(4.2f, 2.6f, 4.2f, 0), cap(4.2f, 2.6f, 4.2f, 0), cap(4.6f, 2.6f, 4.6f, 0), cap(4.6f, 2.6f, 4.6f, 0), cap(6, 2.6f, 6, 0)},
            BONES = {cap(1.6f, 4.4f, 1.6f, 0.5f), cap(1.6f, 4.4f, 1.6f, 0.5f), cap(2, 4.4f, 2, 0.5f), cap(2, 4.4f, 2, 0.5f), cap(2.2f, 4.4f, 2.2f, 0.5f)};

    private static final class Visual {
        Clip clip, last;
        float time, lastTime, fade = 1, speed, now = -1, dt;
        Clip hit;
        boolean mirror;
        float weight, legs;
    }

    private final UndeadType kind;
    private final ResourceLocation[] textures = new ResourceLocation[4];
    private final float[] pose, other;
    private final Matrix4f[] world;
    private final boolean[] hidden, done;
    private final int[] limbs = new int[LIMBS.length], partner;
    private final boolean[] upper;
    @javax.annotation.Nullable private boolean[] lower;
    private final int head, jaw, chest, pout, hand, armL, armR;
    private final int[] parts = new int[PARTS.length], stumps = new int[PARTS.length];
    private final int neckStump;
    private final String modelName;
    private final Quaternionf q = new Quaternionf();

    UndeadRenderer(EntityRendererProvider.Context ctx, UndeadType kind) {
        super(ctx);
        this.kind = kind;
        this.shadowRadius = kind.low() ? 0.45f : kind == UndeadType.COLOSSUS ? 0.8f : 0.5f;
        for (int i = 0; i < 4; i++) textures[i] = UndeadModel.id("textures/entity/undead/" + kind.id + "_" + i + ".png");
        modelName = switch (kind) {
            case CRAWLER, CLICKER, BACKCRAWLER, THROWER, WHISTLER -> kind.id;
            case HALVED, TREE_LURKER, BURROWER, HEADLESS, MUTILATED, BROKEN -> "pack";
            default -> kind.id;
        };
        UndeadModel m = UndeadModel.model(modelName);
        int n = m.names.length;
        pose = new float[(n + 1) * UndeadModel.TRS];
        other = new float[pose.length];
        world = new Matrix4f[n];
        for (int i = 0; i < n; i++) world[i] = new Matrix4f();
        hidden = new boolean[n];
        done = new boolean[n];
        head = m.node("head");
        jaw = m.node("jaw");
        chest = Math.max(m.node("chest"), m.node("torso"));
        pout = m.node("pout");
        hand = m.node("hand_r");
        armL = m.node("arm_l");
        armR = m.node("arm_r");
        neckStump = m.node("stump_h");
        partner = m.partners();
        upper = new boolean[n];
        for (int i = 0; i < n; i++) upper[i] = i == chest || m.parent[i] >= 0 && upper[m.parent[i]];
        for (int i = 0; i < LIMBS.length; i++) limbs[i] = m.node(LIMBS[i]);
        for (int i = 0; i < PARTS.length; i++) {
            parts[i] = kind == UndeadType.THROWER ? m.node(PARTS[i]) : -1;
            stumps[i] = kind == UndeadType.THROWER && STUMPS[i] != null ? m.node(STUMPS[i]) : -1;
        }
    }

    @Override
    public ResourceLocation getTextureLocation(UndeadEntity e) {
        return textures[e.variant()];
    }

    @Override
    public boolean shouldRender(UndeadEntity e, Frustum f, double x, double y, double z) {
        return e.state() != UndeadEntity.BURIED && super.shouldRender(e, f, x, y, z) && (com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass()
                || com.sqc.nuclearsq.client.OcclusionCull.visible(e.level(), e.blockPosition(), e.getBoundingBoxForCulling()));
    }

    @Override
    protected float getShadowRadius(UndeadEntity e) {
        int s = e.state();
        return s == UndeadEntity.BURIED || s == UndeadEntity.LURK || s == UndeadEntity.CLIMB || s == UndeadEntity.HANG ? 0 : super.getShadowRadius(e);
    }

    static float[] cap(float w, float h, float d, float u) {
        float x = w / 2, y = h / 2, z = d / 2, a = u + 0.1f, b = u + 0.4f;
        return new float[] {
                0, -1, 0, x, -y, z, b, a, -x, -y, z, a, a, -x, -y, -z, a, b, x, -y, -z, b, b,
                0, 1, 0, x, y, -z, b, a, -x, y, -z, a, a, -x, y, z, a, b, x, y, z, b, b,
                -1, 0, 0, -x, -y, -z, b, a, -x, -y, z, a, a, -x, y, z, a, b, -x, y, -z, b, b,
                1, 0, 0, x, -y, z, b, a, x, -y, -z, a, a, x, y, -z, a, b, x, y, z, b, b,
                0, 0, -1, x, -y, -z, b, a, -x, -y, -z, a, a, -x, y, -z, a, b, x, y, -z, b, b,
                0, 0, 1, -x, -y, z, b, a, x, -y, z, a, a, x, y, z, a, b, -x, y, z, b, b};
    }

    static void stump(VertexConsumer vc, Matrix4f at, int limb, int light, int overlay) {
        UndeadModel.emit(vc, at, CAPS[limb], -1, light, overlay);
        UndeadModel.emit(vc, at, BONES[limb], -1, light, overlay);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private String loop(UndeadEntity e, Visual v) {
        boolean moves = v.speed > (v.clip != null && v.clip.dist > 0 ? 0.05f : 0.12f), angry = e.isAggressive();
        if (e.legless()) return e.has(UndeadBody.ARM_L) ? e.has(UndeadBody.ARM_R) ? "stumpf" : "stumpf_l" : e.has(UndeadBody.ARM_R) ? "stumpf_r" : "stumpf_o";
        if (e.crawling()) {
            if (kind == UndeadType.THROWER) return "kriecht";
            if (e.squeezed()) return "eng";
            return moves ? "geht" : "steht";
        }
        if (moves) {
            if (kind == UndeadType.WHISTLER && v.speed > 3.2f) return "lauf";
            return angry && kind != UndeadType.THROWER ? "jagd" : "geht";
        }
        if (kind == UndeadType.THROWER && e.lost() >= 9) return "steht1";
        return angry && kind == UndeadType.CLICKER ? "merkt" : "steht";
    }

    private Visual advance(UndeadEntity e, Rig rig, float pt) {
        Visual v = e.visual instanceof Visual o ? o : new Visual();
        e.visual = v;
        float now = (e.tickCount + pt) / 20f, dt = v.now < 0 ? 0 : Mth.clamp(now - v.now, 0, 0.25f);
        v.now = now;
        v.dt = dt;
        double dx = e.getX() - e.xo, dy = e.getY() - e.yo, dz = e.getZ() - e.zo;
        float speed = (float) Math.sqrt(dx * dx + dz * dz) * 20;
        v.speed += (speed - v.speed) * Math.min(1, dt * 9);
        float since = (e.tickCount - e.stateStart + pt) / 20f;
        int s = e.state();
        String name = switch (s) {
            case UndeadEntity.PLAYDEAD -> "tot";
            case UndeadEntity.RISE -> "auf";
            case UndeadEntity.COWER -> "kauert";
            case UndeadEntity.NOTICE -> "merkt";
            case UndeadEntity.PEEK_L -> "lauer_l";
            case UndeadEntity.PEEK_R, UndeadEntity.LURK -> "lauer";
            case UndeadEntity.HIDE_L -> "versteckt_l";
            case UndeadEntity.HIDE_R -> "versteckt";
            case UndeadEntity.DUCK -> "duckt";
            case UndeadEntity.FLY -> "flug";
            case UndeadEntity.LAND -> "landet";
            case UndeadEntity.APE -> "affe";
            case UndeadEntity.CLIMB -> "klettert";
            case UndeadEntity.HANG -> "haengt";
            case UndeadEntity.EMERGE, UndeadEntity.SINK -> "bricht";
            case UndeadEntity.THROW -> "wurf" + Math.min(9, e.lost());
            case UndeadEntity.FALL -> "fall";
            case UndeadEntity.SWELL -> "schwillt";
            case UndeadEntity.SLAM -> "schlag";
            case UndeadEntity.LEAK -> "leckt";
            case UndeadEntity.SPIT -> "spuckt";
            case UndeadEntity.SLEEP -> "ruht";
            case UndeadEntity.WAKE -> "wacht";
            case UndeadEntity.STAND -> "hoch";
            case UndeadEntity.GRAB -> "greift";
            case UndeadEntity.HOLD -> "haelt";
            case UndeadEntity.RELEASE -> "laesst";
            default -> loop(e, v);
        };
        Clip c = rig.clip(e.variant(), name);
        if (c == null) c = rig.clip(e.variant(), "geht");
        if (c.loop && c.dist > 0) {
            Clip own = rig.clip(e.variant(), c.name + GAITS[(int) (e.trait(0) * (kind.low() ? 4 : GAITS.length))]);
            if (own != null) c = own;
        }
        if (c != v.clip) {
            v.last = v.clip;
            v.lastTime = v.time;
            v.fade = v.clip == null ? 1 : 0;
            v.time = v.last != null && v.last.loop && c.loop && v.last.dist > 0 && c.dist > 0 ? v.lastTime / v.last.dur % 1 * c.dur : c.loop ? e.trait(1) * c.dur : 0;
            v.clip = c;
        }
        v.fade = Math.min(1, v.fade + dt / FADE);
        if (e.deathTime > 0) return v;
        if (!c.loop) v.time = name.equals("merkt") && s == UndeadEntity.NORMAL ? c.dur : s == UndeadEntity.SINK ? c.dur - since : since;
        else if (c.dist > 0) v.time += dt * Mth.clamp((s == UndeadEntity.CLIMB ? (float) dy * 20 : v.speed) / (c.dist / c.dur), 0, MAX_RATE);
        else v.time += dt;
        if (v.last != null && v.last.loop && v.last.dist == 0) v.lastTime += dt;
        return v;
    }

    @Override
    public void render(UndeadEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        super.render(e, yaw, pt, ps, buf, light);
        if (e.isInvisible()) return;
        int variant = e.variant(), state = e.state();
        Rig rig = Rig.of(kind.id, modelName);
        UndeadModel m = rig.model;
        Visual v = advance(e, rig, pt);
        v.clip.sample(v.time, pose);
        if (v.fade < 1 && v.last != null) {
            v.last.sample(v.lastTime, other);
            UndeadModel.mix(pose, other, 1 - smooth(v.fade), null);
        }
        strike(e, rig, v, state, variant, pt);
        look(e, state, pt);
        posture(e, state, pt);
        voice(e, pt);
        recoil(e, pt);
        visible(e, rig, v, variant, state);
        Arrays.fill(done, false);
        for (int i = 0; i < world.length; i++) resolve(m, rig.headParent[variant], i);

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
        if (e.deathTime > 0 && !e.crawling()) ps.mulPose(Axis.ZP.rotationDegrees(Math.min(1, Mth.sqrt((e.deathTime + pt - 1) / 20f * 1.6f)) * 90));
        float down = e.tickCount - e.tumbleStart + pt;
        if (down < UndeadEntity.TUMBLE_TICKS && e.deathTime == 0 && !e.crawling()) {
            float lie = smooth(down / 7) * (1 - smooth((down - 20) / 13));
            ps.translate(0, 0.12f * lie, 0);
            ps.mulPose(Axis.XP.rotationDegrees(86 * lie * (1 + 0.06f * Mth.sin(down * 0.9f) * Math.max(0, 1 - down / 14))));
        }
        UndeadModel.root(ps, m.scale);
        double d = entityRenderDispatcher.distanceToSqr(e);
        int lod = d < NEAR ? 0 : d < MID ? 1 : 2, overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(textures[variant]));
        Matrix4f base = ps.last().pose();
        m.draw(vc, base, world, hidden, lod, v.clip.eyes && e.deathTime == 0, light, overlay);
        if (state == UndeadEntity.THROW) held(vc, m, base, e, lod, light, overlay, pt);
        if (e.cuts() != 0 && lod < 2) stumps(e, m, base, buf, light, overlay);
        ps.popPose();
        if (kind == UndeadType.RADIANT && e.deathTime == 0) halo(e, ps, buf, pt);
    }

    @javax.annotation.Nullable
    private Clip attack(UndeadEntity e, Rig rig, int variant) {
        int code = e.swing() & 15;
        boolean left = (e.swing() & UndeadMoves.MIRROR) != 0;
        if (code < UndeadMoves.BASIC) return rig.clip(variant, "hieb" + code);
        if (code == UndeadMoves.STUMP) return rig.clip(variant, left ? "hiebs_l" : "hiebs_r");
        if (code == UndeadMoves.BASIC + 2) return rig.clip(variant, "hieb2");
        if (code != UndeadMoves.BASIC) return null;
        Clip h = rig.clip(variant, left ? "hieb_l" : "hieb_r");
        return h == null ? rig.clip(variant, "hieb") : h;
    }

    private void strike(UndeadEntity e, Rig rig, Visual v, int state, int variant, float pt) {
        float hit = (e.tickCount - e.swingStart + pt) / 20f;
        Clip want = state == UndeadEntity.NORMAL && e.swingStart > -1000 && e.deathTime == 0 ? attack(e, rig, variant) : null;
        boolean mirror = (e.swing() & UndeadMoves.MIRROR) != 0 && (e.swing() & 15) < UndeadMoves.BASIC;
        if (want != null && hit < want.dur - 0.16f) {
            if (v.hit != want || v.mirror != mirror) v.weight = Math.min(v.weight, 0.4f);
            v.hit = want;
            v.mirror = mirror;
            v.weight = Math.min(1, v.weight + v.dt / 0.14f);
        } else v.weight = Math.max(0, v.weight - v.dt / 0.16f);
        float step = v.speed > 0.7f ? 1 : 0;
        v.legs += Mth.clamp(step - v.legs, -v.dt / 0.2f, v.dt / 0.2f);
        if (v.hit == null || v.weight <= 0) return;
        v.hit.sample(Math.min(hit, v.hit.dur), other);
        if (v.mirror) UndeadModel.flip(other, v.hit, partner);
        float w = smooth(v.weight), legs = smooth(v.legs);
        if (!v.hit.whole) UndeadModel.mix(pose, other, w, v.hit.nodes);
        else if (legs <= 0) UndeadModel.mix(pose, other, w, null);
        else {
            UndeadModel.mix(pose, other, w, upper);
            UndeadModel.mix(pose, other, w * (1 - legs), lower());
        }
    }

    private boolean[] lower() {
        if (lower == null) {
            lower = new boolean[upper.length];
            for (int i = 0; i < upper.length; i++) lower[i] = !upper[i];
        }
        return lower;
    }

    private void stumps(UndeadEntity e, UndeadModel m, Matrix4f base, MultiBufferSource buf, int light, int overlay) {
        VertexConsumer vc = null;
        for (int i = 0; i < limbs.length; i++) {
            int n = limbs[i];
            if (n < 0 || (e.cuts() >> i & 1) == 0 || m.parent[n] >= 0 && hidden[m.parent[n]]) continue;
            if (vc == null) vc = buf.getBuffer(RenderType.entityCutoutNoCull(STUMP));
            int o = (n + 1) * UndeadModel.TRS;
            Matrix4f at = new Matrix4f(base);
            if (m.parent[n] >= 0) at.mul(world[m.parent[n]]);
            stump(vc, at.translate(pose[o], pose[o + 1], pose[o + 2] + (i == UndeadBody.HEAD && m.node("neck_l") >= 0 ? 2 : 0)), i, light, overlay);
        }
    }

    private void halo(UndeadEntity e, PoseStack ps, MultiBufferSource buf, float pt) {
        float h = e.getBbHeight(), w = 0.95f, k = 0.8f + 0.2f * Mth.sin((e.tickCount + pt) * 0.13f + e.trait(3) * 6);
        ps.pushPose();
        ps.translate(0, h * 0.55, 0);
        boolean shader = com.sqc.nuclearsq.compat.iris.IrisCompat.shaderPackInUse();
        Quaternionf c = entityRenderDispatcher.cameraOrientation();
        ps.mulPose(shader ? new Quaternionf(0, c.y, 0, c.w).normalize() : c);
        if (shader) ps.translate(0, 0, -0.4);
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(shader ? RenderType.eyes(HALO_SOFT) : RenderType.entityTranslucentEmissive(HALO));
        int color = (int) ((shader ? 30 : 200) * k) << 24 | 0xFFFFFF;
        float t = h * 0.72f;
        vc.addVertex(m, -w, -t, 0).setColor(color).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, w, -t, 0).setColor(color).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, w, t, 0).setColor(color).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, -w, t, 0).setColor(color).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        ps.popPose();
    }

    private void held(VertexConsumer vc, UndeadModel m, Matrix4f base, UndeadEntity e, int lod, int light, int overlay, float pt) {
        float t = e.tickCount - e.stateStart + pt;
        int k = e.lost();
        if (t < UndeadEntity.THROW_RIP || t >= UndeadEntity.THROW_LAUNCH || k >= PARTS.length) return;
        float[] o = HELD[k];
        Matrix4f at = new Matrix4f(base).mul(world[hand]).translate(o[0], o[1], o[2]).rotateZYX(o[5], o[4], o[3]);
        part(vc, m, at, k, lod, light, overlay);
    }

    static void part(VertexConsumer vc, UndeadModel m, Matrix4f at, int k, int lod, int light, int overlay) {
        int root = m.node(PARTS[k]), skip = k == 7 ? m.node("low_l") : k == 9 ? m.node("shin_l") : -1;
        Rig rig = Rig.of("thrower", "thrower");
        float[] rest = new float[(m.names.length + 1) * UndeadModel.TRS];
        rig.clip(0, "steht").sample(0, rest);
        Matrix4f[] w = new Matrix4f[m.names.length];
        for (int i = root; i < w.length; i++) {
            if (i == root) w[i] = new Matrix4f(at);
            else if (m.parent[i] >= root && w[m.parent[i]] != null && i != skip) w[i] = local(rest, i, new Matrix4f(w[m.parent[i]]));
            if (w[i] == null) continue;
            UndeadModel.emit(vc, w[i], m.quads[lod][i], -1, light, overlay);
        }
    }

    private static Matrix4f local(float[] p, int node, Matrix4f into) {
        int o = (node + 1) * UndeadModel.TRS;
        return into.translate(p[o], p[o + 1], p[o + 2]).rotate(new Quaternionf(p[o + 3], p[o + 4], p[o + 5], p[o + 6])).scale(p[o + 7], p[o + 8], p[o + 9]);
    }

    private void resolve(UndeadModel m, int headParent, int i) {
        if (done[i]) return;
        done[i] = true;
        int p = i == head && headParent >= 0 ? headParent : m.parent[i];
        Matrix4f w = world[i];
        if (p >= 0) {
            resolve(m, headParent, p);
            w.set(world[p]);
            hidden[i] |= hidden[p];
        } else {
            w.identity();
            apply(w, 0);
        }
        apply(w, (i + 1) * UndeadModel.TRS);
    }

    private void apply(Matrix4f w, int o) {
        w.translate(pose[o], pose[o + 1], pose[o + 2]).rotate(q.set(pose[o + 3], pose[o + 4], pose[o + 5], pose[o + 6])).scale(pose[o + 7], pose[o + 8], pose[o + 9]);
    }

    private void visible(UndeadEntity e, Rig rig, Visual v, int variant, int state) {
        boolean[] a = rig.hidden[variant], b = v.clip.hidden;
        for (int i = 0; i < hidden.length; i++) hidden[i] = a[i] || b[i];
        for (int i = 0; i < limbs.length; i++) if (limbs[i] >= 0 && (e.cuts() >> i & 1) != 0) hidden[limbs[i]] = true;
        if (pout >= 0) hidden[pout] = !whistling(e);
        if (kind != UndeadType.THROWER) return;
        int gone = e.lost() + (state == UndeadEntity.THROW && e.tickCount - e.stateStart >= UndeadEntity.THROW_RIP ? 1 : 0);
        for (int i = 0; i < PARTS.length; i++) {
            if (i < gone) hidden[parts[i]] = true;
            if (stumps[i] >= 0) hidden[stumps[i]] = i >= gone;
        }
        hidden[neckStump] = true;
    }

    private static boolean whistling(UndeadEntity e) {
        UndeadSounds.Voice s = UndeadSounds.ALL.get(Math.min(e.voice(), UndeadSounds.ALL.size() - 1));
        return e.voiceStart > -1000 && UndeadSounds.WHISTLE.contains(s) && e.tickCount - e.voiceStart < s.ticks();
    }

    private void rotate(int node, Quaternionf r, boolean before) {
        int o = (node + 1) * UndeadModel.TRS + 3;
        q.set(pose[o], pose[o + 1], pose[o + 2], pose[o + 3]);
        if (before) q.premul(r);
        else q.mul(r);
        pose[o] = q.x;
        pose[o + 1] = q.y;
        pose[o + 2] = q.z;
        pose[o + 3] = q.w;
    }

    private void look(UndeadEntity e, int state, float pt) {
        if (head < 0 || state != UndeadEntity.NORMAL || kind == UndeadType.CLICKER || kind == UndeadType.HEADLESS || kind == UndeadType.BACKCRAWLER || e.crawling()) return;
        float y = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)), -40, 40), x = Mth.clamp(Mth.lerp(pt, e.xRotO, e.getXRot()), -30, 30);
        rotate(head, new Quaternionf().rotationYXZ(y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD, 0), true);
    }

    private static float sway(UndeadEntity e, int i, float t, float lean, float swing) {
        return ((e.trait(i) * 2 - 1) * lean + Mth.sin(t * (0.5f + e.trait(i + 20)) + e.trait(i + 40) * Mth.TWO_PI) * swing) * Mth.DEG_TO_RAD;
    }

    private void posture(UndeadEntity e, int state, float pt) {
        if (state != UndeadEntity.NORMAL || kind == UndeadType.CLICKER || e.crawling() || e.deathTime > 0) return;
        float t = (e.tickCount + pt) / 20f;
        rotate(chest, new Quaternionf().rotationZYX(sway(e, 2, t, 4, 2), sway(e, 3, t, 5, 3), sway(e, 4, t, 4, 1.5f)), false);
        if (kind != UndeadType.HEADLESS) rotate(head, new Quaternionf().rotationZYX(sway(e, 5, t, 11, 4), 0, sway(e, 6, t, 5, 3)), false);
        rotate(armL, new Quaternionf().rotationX(sway(e, 7, t, 8, 4)), true);
        rotate(armR, new Quaternionf().rotationX(sway(e, 10, t, 8, 4)), true);
    }

    private void voice(UndeadEntity e, float pt) {
        if (jaw < 0 || e.voiceStart <= -1000 || kind == UndeadType.HEADLESS || e.deathTime > 0) return;
        float[] env = UndeadModel.voice(UndeadSounds.ALL.get(Math.min(e.voice(), UndeadSounds.ALL.size() - 1)).name());
        float t = (e.tickCount - e.voiceStart + pt) * e.pitch();
        int i = (int) t;
        if (env == null || t < 0 || i >= env.length || whistling(e)) return;
        float a = Mth.lerp(t - i, env[i], i + 1 < env.length ? env[i + 1] : 0) / 99f;
        rotate(jaw, new Quaternionf().rotationX(a * 16 * Mth.DEG_TO_RAD), false);
    }

    private void recoil(UndeadEntity e, float pt) {
        if (e.hurtTime <= 0 || chest < 0 || kind == UndeadType.MUTANT && e.variant() == 0) return;
        float u = (10 - e.hurtTime + pt) / 20f, k = Mth.sin(Math.min(1, u * 2) * Mth.PI) * (float) Math.exp(-u * 3);
        rotate(chest, new Quaternionf().rotationXYZ(-0.34f * k, 0.3f * k, 0), false);
    }
}
