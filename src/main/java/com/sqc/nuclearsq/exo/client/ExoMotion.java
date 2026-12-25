package com.sqc.nuclearsq.exo.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.exo.ExoJetpack;
import com.sqc.nuclearsq.weapon.WeaponItem;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TieredItem;

final class ExoMotion {
    static final int HIPS = 0, CHEST = 1, ARM = 3, FORE = 4, HAND = 5, LEG = 6, SHIN = 7, FOOT = 8, SIDE = 7;
    private static final int BONES = 17, WIDTH = BONES * 4 + 3;
    private static final int STAND = 0, WALK = 1, RUN = 2, SNEAK = 3, JUMP = 4, FLY = 5;
    private static final float[] STRIDE = {0, 2.4f, 2.9f, 1.1f}, USUAL = {1, 0.216f, 0.28f, 0.066f};
    private static final float WAIST = 9.8f, KNEE = 5.7f, ANKLE = 10;

    private record Clip(int frames, float ticks, short[] data) {}

    private static Clip[] clips;

    final Quaternionf[] bends = fresh();
    final Vector3f seat = new Vector3f();
    private final Quaternionf[] bones = fresh(), from = fresh();
    private final Vector3f root = new Vector3f(), start = new Vector3f();
    private int mode = -1;
    private float last, air, phase, blend = 1, go, slide, rise, busy, hit, hold, course;
    private final float[] lag = new float[6], pull = new float[6];
    private boolean back;
    private double x, y, z;

    private static Quaternionf[] fresh() {
        Quaternionf[] all = new Quaternionf[BONES];
        for (int i = 0; i < BONES; i++) all[i] = new Quaternionf();
        return all;
    }

    private static void load() {
        clips = new Clip[0];
        try (var in = ExoMotion.class.getResourceAsStream("/assets/nuclearsq/exo/motion.bin")) {
            ShortBuffer b = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            Clip[] all = new Clip[5];
            for (int i = 0; i < all.length; i++) {
                int frames = b.get();
                float ticks = b.get() / 50f;
                short[] data = new short[frames * WIDTH];
                b.get(data);
                all[i] = new Clip(frames, ticks, data);
            }
            clips = all;
        } catch (IOException | RuntimeException ex) {
            NuclearSQ.LOGGER.error("Exo-Bewegungen nicht lesbar", ex);
        }
    }

    static boolean ready() {
        if (clips == null) load();
        return clips.length > 0;
    }

    boolean flying() {
        return mode == FLY;
    }

    void forget() {
        mode = -1;
    }

    void update(Player p, float time, boolean crouching, boolean striking) {
        float partial = time - p.tickCount, dt = time - last;
        double nx = Mth.lerp(partial, p.xo, p.getX()), ny = Mth.lerp(partial, p.yo, p.getY()), nz = Mth.lerp(partial, p.zo, p.getZ());
        if (mode >= 0 && dt <= 0 && dt > -3) return;
        if (mode < 0 || dt < 0 || dt > 40) {
            mode = -1;
            dt = 0;
            air = go = slide = rise = busy = course = 0;
            java.util.Arrays.fill(lag, 0);
            java.util.Arrays.fill(pull, 0);
        }
        double dx = dt > 0 ? (nx - x) / dt : 0, dy = dt > 0 ? (ny - y) / dt : 0, dz = dt > 0 ? (nz - z) / dt : 0;
        if (dx * dx + dy * dy + dz * dz > 16) dx = dy = dz = 0;
        x = nx;
        y = ny;
        z = nz;
        last = time;
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, near = 1 - (float) Math.exp(-dt * 0.35f);
        go = Mth.lerp(near, go, (float) (dz * Mth.cos(yaw) - dx * Mth.sin(yaw)));
        slide = Mth.lerp(near, slide, (float) (dx * Mth.cos(yaw) + dz * Mth.sin(yaw)));
        rise = Mth.lerp(near, rise, (float) dy);
        busy = Mth.lerp(near, busy, striking ? 1 : 0);
        boolean climbs = p.onClimbable();
        air = p.onGround() || climbs || p.isInWater() || p.isInLava() ? 0 : air + dt;
        float speed = climbs ? Math.abs(rise) : Mth.sqrt(go * go + slide * slide);
        boolean flies = p.getAbilities().flying ? air > 2 : air > 8 && rise > -0.9f && ExoJetpack.level(p) > 0;
        int want = flies ? FLY : air > 0 && (mode == JUMP || dy > 0.15 || air > 5) ? JUMP
                : crouching ? SNEAK : speed < 0.03f ? STAND : p.isSprinting() ? RUN : WALK;
        if (want != mode) {
            for (int i = 0; i < BONES; i++) from[i].set(bones[i]);
            start.set(root);
            blend = mode < 0 ? 1 : 0;
            if (want == JUMP) phase = 0.41f;
            mode = want;
        }
        blend = Math.min(1, blend + dt / (mode == FLY ? 12 : 5));
        steer(speed, near);
        trail(dt);
        if (mode == FLY) fly(p, time);
        else {
            if (mode == STAND) phase += dt / clips[STAND].ticks;
            else if (mode == JUMP) phase = Mth.lerp(near, phase, Mth.clamp(rise > 0 ? 0.52f - rise * 0.26f : 0.52f - rise * 0.15f, 0.4f, 0.61f));
            else phase += dt * (back ? -speed : speed) / STRIDE[mode] * (float) Math.pow(Math.min(1, USUAL[mode] / Math.max(1e-3f, speed)), 0.4);
            phase -= Mth.floor(phase);
            play(clips[mode]);
            if (mode != STAND && mode != JUMP) aside();
        }
        if (blend < 1) {
            float f = blend * blend * (3 - 2 * blend);
            for (int i = 0; i < BONES; i++) bones[i].set(new Quaternionf(from[i]).slerp(bones[i], f));
            root.set(new Vector3f(start).lerp(root, f));
        }
    }

    private void steer(float speed, float near) {
        float way = speed < 0.03f || mode == STAND ? 0 : (float) Mth.atan2(slide, go);
        back = Math.abs(way) > (back ? 1.45f : 1.9f);
        if (back) way -= Math.signum(way) * Mth.PI;
        course = Mth.lerp(near * 0.8f, course, way);
    }

    private void aside() {
        Quaternionf was = new Quaternionf(bones[HIPS]);
        bones[HIPS].premul(new Quaternionf().rotationY(-0.5f * course));
        bones[CHEST].premul(was).premul(new Quaternionf().rotationY(-0.12f * course)).premul(new Quaternionf(bones[HIPS]).invert());
        for (int i = 0; i < 2; i++) bones[LEG + i * SIDE].premul(new Quaternionf().rotationY(-0.5f * course)).rotateY(0.5f * course);
    }

    private void trail(float dt) {
        boolean on = mode == FLY;
        float calm = on ? 1 - 0.85f * busy : 0, k = Mth.clamp(Math.abs(go) / 0.45f, 0, 1), bank = Mth.clamp(slide / 0.5f, -1, 1) * calm;
        k = k * k * (3 - 2 * k) * (go < 0 ? -0.25f : 1) * calm;
        float[] to = {k, k, k, bank, bank, on ? Mth.clamp(rise / 0.35f, -0.4f, 1) : 0}, pace = {0.34f, 0.24f, 0.17f, 0.24f, 0.16f, 0.25f};
        int steps = Mth.clamp(Mth.ceil(dt * 4), 1, 40);
        float h = Math.min(dt, 10) / steps;
        for (int s = 0; s < steps; s++) for (int i = 0; i < 6; i++) {
            pull[i] += ((to[i] - lag[i]) * pace[i] * pace[i] - 1.4f * pace[i] * pull[i]) * h;
            lag[i] += pull[i] * h;
        }
    }

    private void play(Clip c) {
        float at = phase * c.frames, f = at - Mth.floor(at);
        int a = Mth.floor(at) % c.frames * WIDTH, b = (Mth.floor(at) + 1) % c.frames * WIDTH;
        for (int i = 0; i < BONES; i++) read(c, a + i * 4, bones[i]).slerp(read(c, b + i * 4, new Quaternionf()), f);
        a += BONES * 4;
        b += BONES * 4;
        root.set(c.data[a], c.data[a + 1], c.data[a + 2]).lerp(new Vector3f(c.data[b], c.data[b + 1], c.data[b + 2]), f).div(500);
        if (mode == JUMP) root.y = Math.max(0, root.y);
    }

    private static Quaternionf read(Clip c, int at, Quaternionf to) {
        return to.set(c.data[at], c.data[at + 1], c.data[at + 2], c.data[at + 3]).normalize();
    }

    private void turn(int bone, float x, float y, float z) {
        Quaternionf q = new Quaternionf().rotationXYZ(x, y, z);
        bones[bone].set(q.x, -q.y, -q.z, q.w);
    }

    private void fly(Player p, float time) {
        float t = time / 20, chest = lag[0], hips = lag[1], legs = lag[2], lean = Mth.clamp(hips, 0, 1), up = Mth.clamp(lag[5], 0, 1), free = (1 - lean) * (1 - 0.7f * busy), tuck = Math.max(lean, up);
        float a = Mth.sin(t * 0.9f), l = Mth.sin(t * 0.9f - 0.7f), s = Mth.sin(t * 1.5f), b = Mth.sin(t * 2.3f) * 0.6f + Mth.sin(t * 3.7f) * 0.4f, q = Mth.sin(t * 3.1f), w = Mth.sin(t * 0.55f), brake = Mth.clamp(legs - hips, -1, 1);
        turn(HIPS, 0.05f + 1.04f * hips + 0.05f * free * s + 0.02f * b, 0.12f * free * a, (0.03f + 0.07f * free) * l - 0.42f * lag[3]);
        turn(CHEST, 0.05f + 0.06f * lean + 0.45f * (chest - hips) - 0.05f * free * Mth.sin(t * 1.5f - 0.6f), 0.08f * free * Mth.sin(t * 0.9f + 0.5f), -0.05f * free * l - 0.12f * lag[3]);
        int main = p.getMainArm() == HumanoidArm.LEFT ? 0 : 1;
        boolean armed = p.getMainHandItem().getItem() instanceof WeaponItem || p.getMainHandItem().getItem() instanceof TieredItem;
        for (int i = 0; i < 2; i++) {
            int o = i * SIDE, d = i == 0 ? 1 : -1;
            float sway = Mth.sin(t * 1.5f - 0.9f + i * 0.8f), lazy = 0.5f + 0.5f * d * w;
            turn(ARM + o, Mth.lerp(lean, 0.05f, 0.24f) + 0.16f * free * sway + 0.03f * b + 0.5f * brake, -d * 0.2f, d * (Mth.lerp(tuck, 0.52f, 0.24f) + 0.09f * free * s + 0.35f * Math.abs(brake)) + 0.06f * l + 0.12f * lag[4]);
            if (armed && i == main) {
                turn(FORE + o, -Mth.lerp(lean, 1.05f, 1.4f) - 0.08f * free * sway, 0, 0);
                turn(HAND + o, 0, 0, 0);
            } else {
                turn(FORE + o, -0.2f - 0.28f * free - 0.14f * free * Mth.sin(t * 1.5f - 1.6f + i * 0.8f) - d * 0.03f * q, 0, 0);
                turn(HAND + o, Mth.lerp(lean, -0.55f, 0.25f) + 0.15f * free * sway, 0, d * Mth.lerp(tuck, 0.3f, 0.05f));
            }
            float knee = 0.16f + 0.5f * lazy;
            turn(LEG + o, free * (-0.05f - 0.34f * lazy + 0.08f * Mth.sin(t * 1.5f - 1.4f + i * 1.7f)) + 0.05f * lean + 0.6f * brake + d * 0.05f * q * (1 - 0.5f * free), 0, d * (0.05f + 0.04f * free) + 0.3f * (lag[4] - lag[3]));
            turn(SHIN + o, Mth.lerp(lean, knee, 0.14f) + 0.1f * free * Mth.sin(t * 1.5f - 2 + i * 1.7f) + 0.5f * Math.abs(brake) - d * 0.04f * q, 0, 0);
            turn(FOOT + o, Mth.lerp(lean, 0.3f + 0.15f * lazy, 0.7f), 0, 0);
        }
        root.set(0.8f * free * a, -free * (0.9f * s + 0.3f * b) - 0.3f * b * lean - 1.5f * lean, 0.4f * free * w);
    }

    static Quaternionf turned(ModelPart part) {
        return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
    }

    private static void put(ModelPart part, Vector3f at, Quaternionf q) {
        part.setPos(at.x, at.y, at.z);
        Vector3f r = new Matrix3f().set(q).getEulerAnglesZYX(new Vector3f());
        part.setRotation(r.x, r.y, r.z);
    }

    void apply(PlayerModel<?> m, Player p, boolean arms, boolean legs) {
        Quaternionf hips = bones[HIPS], chest = new Quaternionf(hips).mul(bones[CHEST]);
        seat.set(0, m.crouching ? 10 : 12, 0).add(root);
        for (int i = 0; i < BONES; i++) bends[i].set(bones[i]);
        Vector3f waist = hips.transform(new Vector3f(0, WAIST - 12, 0)).add(seat);
        Vector3f neck = chest.transform(new Vector3f(0, -WAIST, 0)).add(waist);
        put(m.body, neck, chest);
        m.head.setPos(neck.x, neck.y, neck.z);
        busyArms(m, p);
        for (int i = 0; i < 2; i++) {
            int o = i * SIDE, d = i == 0 ? 1 : -1;
            ModelPart arm = i == 0 ? m.leftArm : m.rightArm, leg = i == 0 ? m.leftLeg : m.rightLeg;
            Quaternionf q = new Quaternionf(chest).mul(bones[ARM + o]);
            if (!arms) q.mul(new Quaternionf().slerp(bones[FORE + o], 0.5f));
            float own = i == 0 == (p.getMainArm() == HumanoidArm.LEFT) ? Math.max(hit, hold) : hold;
            if (own > 0) {
                q.slerp(turned(arm), own);
                for (int k = FORE; k <= HAND; k++) bends[k + o].slerp(new Quaternionf(), own);
            }
            put(arm, chest.transform(new Vector3f(5 * d, 2 - WAIST, 0)).add(waist), q);
            q = new Quaternionf(hips).mul(bones[LEG + o]);
            if (!legs) {
                Vector3f shin = bones[SHIN + o].transform(new Vector3f(0, ANKLE - KNEE, 0)).add(0, KNEE, 0);
                q.mul(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), shin));
            }
            put(leg, hips.transform(new Vector3f(1.9f * d, 0, 0)).add(seat), q);
        }
    }

    private void busyArms(PlayerModel<?> m, Player p) {
        hit = m.attackTime > 0 ? Math.min(1, Mth.sin(m.attackTime * Mth.PI) * 1.6f) : 0;
        hold = plain(m.rightArmPose) && plain(m.leftArmPose) && !p.isUsingItem() ? 0 : 1;
    }

    private static boolean plain(HumanoidModel.ArmPose pose) {
        return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM;
    }
}
