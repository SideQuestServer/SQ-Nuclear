package com.sqc.nuclearsq.fauna.client;

import java.util.Map;
import java.util.WeakHashMap;

import com.sqc.nuclearsq.fauna.FaunaLooks;
import com.sqc.nuclearsq.fauna.client.FaunaKind.Rig;
import com.sqc.nuclearsq.fauna.client.FaunaMotion.Clip;
import com.sqc.nuclearsq.machine.big.AnimalPen;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Items;

final class FaunaAnimator {
    private FaunaAnimator() {}

    private static final float FADE = 0.25f, MAX_RATE = 3.5f, LEAD = 0.12f, AFTER = 0.75f;
    private static final float[] HUMAN_HITS = {0.45f, 0.45f, 0.55f, 0.8f, 0.35f, 0.35f, 0.5f, 0.45f, 0.45f}, BONE_HITS = {0.45f, 0.45f, 0.8f, 0.35f, 0.45f}, PIGLIN_HITS = {0.38f, 0.47f, 0.52f}, SPIDER_HITS = {1.2f, 0.6f, 0.64f}, WOLF_HITS = {0.6f, 1.22f, -1, 0.24f};
    private static final float[] HEAD_SHOTS = {0.35f, 1.05f, 1.75f};
    private static final String[][] HEADS = {{"hals", "kopf", "kiefer"}, {"hals_r", "kopf_r", "kiefer_r"}, {"hals_l", "kopf_l", "kiefer_l"}};

    static final class Visual {
        Clip clip, last, act, rest;
        float time, lastTime, fade = 1, speed, now = -1, dt, actTime, actEnd, actStart, swing, restUntil, bow, bowTime = 9, look = 1, climb, meal;
        boolean actUpper, drawing, runs;
        int rests;
        final float[] shots = {9, 9, 9};
        int phase = -1;
        float phaseTime;
        boolean moves, holdBack;
        int hop = -1, spell;
        float hopTime, landed = -1, holdTime, holdWeight, age, aim, spellTime, before, roar = 9, sink, shownTime, shownWeight;
        String hold;
        Clip shown;
        FaunaActs.FaunaShot shot;

        void show(Clip c, float at, float weight) {
            if (weight < 0.35f) return;
            shown = c;
            shownTime = at;
            shownWeight = weight;
        }

        boolean held() {
            return hold != null && holdWeight > 0.5f;
        }
    }

    private static final Map<LivingEntity, Visual> VISUALS = new WeakHashMap<>();

    static Visual of(LivingEntity e) {
        return VISUALS.computeIfAbsent(e, k -> new Visual());
    }

    private static float random(int seed) {
        int h = seed * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        return ((h ^ h >>> 13) >>> 8) / 16777216f;
    }

    static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    static float size(LivingEntity e, FaunaKind kind) {
        return e.getScale() * e.getAgeScale();
    }

    static void pose(FaunaPose p, LivingEntity e, FaunaKind kind, float pt, float yaw, float pitch, boolean riding) {
        Visual v = of(e);
        int hash = FaunaLooks.hash(e);
        float now = (e.tickCount + pt) / 20f, dt = v.now < 0 ? 0 : Mth.clamp(now - v.now, 0, 0.25f);
        v.now = now;
        v.dt = dt;
        double dx = e.getX() - e.xo, dy = e.getY() - e.yo, dz = e.getZ() - e.zo;
        float across = riding ? 0 : (float) Math.sqrt(dx * dx + dz * dz + (kind.afloat ? dy * dy : 0)) * 20;
        v.speed += (across - v.speed) * Math.min(1, dt * 9);
        v.age += dt;
        if (foreign(p, v.clip) || foreign(p, v.last)) v.clip = v.last = v.act = v.rest = v.shown = null;
        Clip c = choose(p, e, v, kind, hash, dy);
        if (c != v.clip) {
            v.last = v.clip;
            v.lastTime = v.time;
            v.fade = v.clip == null ? 1 : 0;
            v.time = v.last != null && v.last.distance > 0 && c.distance > 0 ? v.lastTime / v.last.length % 1 * c.length : c.loop && c != v.rest ? random(hash + 7) * c.length : 0;
            v.clip = c;
        }
        v.fade = Math.min(1, v.fade + dt / FADE);
        if (e.deathTime == 0) {
            if (c.name.equals("klettert")) v.time += dt;
            else if (c.distance > 0) v.time += dt * Mth.clamp(v.speed / size(e, kind) / (c.distance / c.length), kind.afloat ? 0.8f : 0, MAX_RATE);
            else v.time += dt;
            if (v.last != null && v.last.distance == 0) v.lastTime += dt;
        }
        p.play(c, v.time);
        v.shown = null;
        v.show(c, v.time, 1);
        if (v.fade < 1 && v.last != null) p.blend(v.last, v.lastTime, 1 - smooth(v.fade), null, false);
        if (e.deathTime == 0) swing(p, e, v, kind, hash, pt);
        if (kind.rig == Rig.FREE) {
            if (e.deathTime == 0 && !FaunaActs.hops(p, (Mob) e, v, kind, hash, dy)) act(p, v);
            else if (e.deathTime == 0 && v.act != null) v.act = null;
            if (e.deathTime == 0) FaunaActs.drive(p, (Mob) e, v, kind, hash, pt, yaw, pitch, riding);
        } else act(p, v);
        switch (kind.rig) {
            case HUMAN, BONES -> human(p, (Mob) e, v, kind, hash, pt, yaw, pitch, riding);
            case SPIDER -> look(p, v, yaw, pitch, null, "kopf");
            case CREEPER -> creeper(p, (Creeper) e, v, pt, yaw, pitch);
            case BEAST -> beast(p, e, v, pt, yaw, pitch);
            case CHICKEN -> chicken(p, (Chicken) e, v, pt, yaw, pitch);
            case WOLF -> wolf(p, (Wolf) e, v, pt, yaw, pitch);
            case WITHER -> wither(p, (WitherBoss) e, v, pt, yaw, pitch);
            case DRAGON -> dragon(p, (EnderDragon) e, v, pt);
            case FREE -> {
                if (kind != FaunaKind.GUARDIAN && kind != FaunaKind.ELDER_GUARDIAN) look(p, v, yaw, pitch, "hals", "kopf");
            }
        }
        if (e.isBaby()) p.grow("kopf", 1.5f);
    }

    private static boolean foreign(FaunaPose p, Clip c) {
        return c != null && p.shape.clips.get(c.name) != c;
    }

    private static Clip choose(FaunaPose p, LivingEntity e, Visual v, FaunaKind kind, int hash, double dy) {
        if (kind.rig == Rig.DRAGON) return dragonClip(p, (EnderDragon) e, v);
        if (kind.rig == Rig.WITHER) {
            if (((WitherBoss) e).getInvulnerableTicks() > 0) return rest(p, e, v, kind, hash, 0);
            float speed = v.speed + (float) Math.abs(dy) * 10;
            return speed > 4 ? p.shape.clip("jagd" + hash % 4) : speed > 0.4f ? p.shape.clip("geht" + (hash >> 3) % 4) : rest(p, e, v, kind, hash, 0);
        }
        if (kind.rig == Rig.FREE) return free(p, (Mob) e, v, kind, hash, dy);
        if (e instanceof Wolf w && w.isInSittingPose()) return p.shape.clip("sitzt");
        if (dy > 0.03 && !e.onGround() && p.shape.has("klettert") && e.hasData(FaunaLooks.LOOK) && e.getData(FaunaLooks.LOOK) >= FaunaLooks.CRATER_FIRST) return p.shape.clip("klettert");
        float speed = v.speed / size(e, kind);
        boolean moves = speed > (v.clip != null && v.clip.distance > 0 ? 0.06f : 0.15f);
        if (!moves) {
            v.runs = false;
            return rest(p, e, v, kind, hash, kind.grazes() ? 0.35f : 0);
        }
        boolean angry = kind.humanoid() ? e instanceof Mob m && m.isAggressive() && !(m.getMainHandItem().getItem() instanceof BowItem) : speed > kind.runFrom * (v.runs ? 0.85f : 1);
        v.runs = angry;
        if (!angry) return p.shape.clip("geht" + hash % kind.walks);
        return p.shape.clip("jagd" + (kind.humanoid() ? hash % kind.walks : (hash >> 4) % kind.runs));
    }

    private static float pace(Clip c) {
        return c.distance / c.length;
    }

    private static Clip free(FaunaPose p, Mob e, Visual v, FaunaKind kind, int hash, double dy) {
        float speed = v.speed / size(e, kind), walk = pace(p.shape.clip("geht0")), run = pace(p.shape.clip("jagd0"));
        v.moves = speed > (kind.afloat ? 0.3f : v.moves ? 0.06f : 0.15f);
        v.runs = v.moves && (run > walk * 1.2f ? speed > (walk + run) / 2 * (v.runs ? 0.85f : 1) : e.isAggressive());
        Clip own = FaunaActs.base(p, e, v, kind, hash, speed, dy);
        if (own != null) return own;
        if (!v.moves) return kind == FaunaKind.SLIME || kind == FaunaKind.MAGMA_CUBE ? p.shape.clip("steht" + (hash + (int) (v.now / 7)) % 3) : rest(p, e, v, kind, hash, 0);
        return p.shape.clip((v.runs ? "jagd" : "geht") + (v.runs ? hash >> 4 : hash) % 4);
    }

    static void strike(FaunaPose p, Visual v, FaunaKind kind, int hash, int tick) {
        if (kind.hits.length == 0) return;
        int n = (int) (random(hash + tick) * (kind.hits.length - 0.001f));
        start(v, p.shape.clip("tut" + kind.hits[n]), kind.hitTimes[n] - LEAD, kind.hitTimes[n] + AFTER, v.speed > 0.4f && p.shape.mesh.node("brust") >= 0);
    }

    private static Clip rest(FaunaPose p, LivingEntity e, Visual v, FaunaKind kind, int hash, float graze) {
        if (v.rest != null && v.now < v.restUntil && v.clip == v.rest) return v.rest;
        int seed = hash + ++v.rests * 31;
        if (graze > 0 && random(seed) < graze && !e.isBaby() && e.onGround() && e.level().getBlockState(e.blockPosition().below()).is(BlockTags.DIRT)) v.rest = p.shape.clip("tut" + (int) (random(seed + 1) * 2.999f));
        else if (kind.idles.length > 0 && random(seed) < 0.3f && !e.isBaby() && (e.onGround() || kind.afloat) && !e.isVehicle()) v.rest = p.shape.clip("tut" + kind.idles[(int) (random(seed + 1) * (kind.idles.length - 0.001f))]);
        else v.rest = p.shape.clip("steht" + (int) (random(seed + 1) * (kind.rests - 0.001f)));
        v.restUntil = v.now + v.rest.length * (v.rest.loop ? 0.7f + 0.6f * random(seed + 2) : 1);
        return v.rest;
    }

    static void start(Visual v, Clip c, float from, float to, boolean upper) {
        v.act = c;
        v.actStart = v.actTime = from;
        v.actEnd = Math.min(c.length, to);
        v.actUpper = upper;
    }

    private static void swing(FaunaPose p, LivingEntity e, Visual v, FaunaKind kind, int hash, float pt) {
        float swing = e.getAttackAnim(pt);
        boolean begins = swing > 0 && (v.swing == 0 || swing < v.swing - 0.3f);
        v.swing = swing;
        if (!begins || kind.rig == Rig.WITHER || kind.rig == Rig.CREEPER) return;
        if (kind.rig == Rig.FREE) {
            strike(p, v, kind, hash, e.tickCount);
            return;
        }
        int pick = (int) (random(hash + e.tickCount) * 1000);
        float[] hits = switch (kind.rig) {
            case HUMAN -> kind == FaunaKind.ZOMBIFIED_PIGLIN ? PIGLIN_HITS : HUMAN_HITS;
            case BONES -> BONE_HITS;
            case SPIDER -> SPIDER_HITS;
            case WOLF -> WOLF_HITS;
            default -> null;
        };
        if (hits == null) return;
        int n = pick % hits.length;
        if (hits[n] < 0) n = 0;
        start(v, p.shape.clip("tut" + n), hits[n] - LEAD, hits[n] + AFTER, v.speed > 0.4f);
    }

    private static void act(FaunaPose p, Visual v) {
        if (v.act == null) return;
        v.actTime += v.dt;
        if (v.actTime >= v.actEnd) {
            v.act = null;
            return;
        }
        float w = Math.min(smooth((v.actTime - v.actStart + 0.03f) / 0.1f), smooth((v.actEnd - v.actTime) / 0.25f));
        p.blend(v.act, v.actTime, w, v.actUpper ? p.shape.upper : null, false);
        v.show(v.act, v.actTime, w);
    }

    private static void look(FaunaPose p, Visual v, float yaw, float pitch, String neck, String head) {
        yaw = Mth.clamp(yaw, -75, 75) * v.look;
        pitch = Mth.clamp(pitch, -60, 60) * v.look;
        if (neck != null) p.aim(neck, yaw * 0.35f, pitch * 0.35f, 0);
        p.aim(head, neck == null ? yaw : yaw * 0.65f, neck == null ? pitch : pitch * 0.65f, 0);
    }

    private static void human(FaunaPose p, Mob e, Visual v, FaunaKind kind, int hash, float pt, float yaw, float pitch, boolean riding) {
        boolean bow = kind.rig == Rig.BONES && e.getMainHandItem().getItem() instanceof BowItem;
        if (riding) {
            p.set("thigh_r", -81, 18, 4, 1);
            p.set("thigh_l", -81, -18, -4, 1);
            p.set("shin_r", 62, 0, 0, 1);
            p.set("shin_l", 62, 0, 0, 1);
        }
        boolean using = bow && e.isUsingItem();
        if (using) {
            v.bowTime = 0.42f + Math.min(1, (e.getTicksUsingItem() + pt) / 20f) * 1.25f;
            v.drawing = true;
        } else if (v.drawing) {
            v.drawing = false;
            v.bowTime = 1.76f;
        } else v.bowTime = Math.min(9, v.bowTime + v.dt);
        boolean aims = bow && p.shape.has("schuss0") && (e.isAggressive() || using || v.bowTime < 2.6f);
        v.bow = Mth.clamp(v.bow + (aims ? v.dt : -v.dt) / 0.3f, 0, 1);
        if (v.bow > 0 && p.shape.has("schuss0")) {
            float at = using || v.bowTime < 2.45f ? v.bowTime : 0.44f, w = smooth(v.bow), stride = riding ? 1 : smooth((v.speed - 0.1f) / 0.5f);
            p.blend(p.shape.clip("schuss0"), at, w * (1 - stride), riding ? p.shape.legs : null, true);
            p.blend(p.shape.clip("schuss2"), at, w * stride, p.shape.legs, true);
            p.aim("belly", Mth.clamp(yaw, -60, 60) * w, 0, 0);
            p.aim("chest", 0, Mth.clamp(pitch, -45, 45) * w, 0);
            v.look = 1 - w;
        } else v.look = 1;
        look(p, v, yaw, pitch, "neck", "kopf");
        if (!e.getMainHandItem().isEmpty()) grip(p, e.isLeftHanded() ? "_l" : "_r");
        if (!e.getOffhandItem().isEmpty()) grip(p, e.isLeftHanded() ? "_r" : "_l");
        boolean aiming = bow && v.bow > 0.5f && using;
        if (!bow) for (String s : new String[] {"bogen", "pfeil"}) p.hide(s);
        else if (!aiming || v.bowTime < 0.5f) p.hide("pfeil");
        if (kind == FaunaKind.ZOMBIFIED_PIGLIN) {
            if (!e.getMainHandItem().is(Items.GOLDEN_SWORD) || e.isInvisible()) p.hide("schwert");
            if (!e.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) p.hide("reif");
        } else if (e.getMainHandItem().isEmpty() || !FaunaLayer.stoneSword(e)) p.hide("schwert");
        else p.set("schwert", 18, 0, 0, 1);
    }

    static float string(LivingEntity e) {
        Visual v = of(e);
        return v.drawing && v.bow > 0.5f ? smooth((v.bowTime - 0.72f) / 0.08f) : 0;
    }

    private static void grip(FaunaPose p, String side) {
        for (String f : new String[] {"fin0", "fin1", "fin2", "thumb"}) p.set(f + side, -78, 0, 0, 1);
    }

    private static void creeper(FaunaPose p, Creeper e, Visual v, float pt, float yaw, float pitch) {
        float swell = e.getSwelling(pt);
        if (swell > 0) p.blend(p.shape.clip("zuendet"), Math.min(1, swell) * 1.67f, Math.min(1, swell * 6), null, false);
        v.look = 1 - 0.6f * Math.min(1, swell * 3);
        look(p, v, yaw, pitch, null, "kopf");
    }

    private static boolean meal(FaunaPose p, LivingEntity e, Visual v, String clip, float at, float deep) {
        v.meal = Mth.clamp(v.meal + (e instanceof Animal a && AnimalPen.eats(a) ? v.dt : -v.dt) * 3, 0, 1);
        if (v.meal > 0) p.blend(p.shape.clip(clip), at, smooth(v.meal) * deep, null, false);
        return v.meal > 0;
    }

    private static void beast(FaunaPose p, LivingEntity e, Visual v, float pt, float yaw, float pitch) {
        boolean eats = false;
        if (e instanceof Sheep s) {
            float at = s.getHeadEatPositionScale(pt);
            eats = at > 0;
            if (eats) p.blend(p.shape.clip("tut2"), 1.6f + (e.tickCount + pt) / 20f % 2.4f, smooth(at), null, false);
        }
        eats |= meal(p, e, v, "tut2", 1.6f + (e.tickCount + pt) / 20f % 2.4f, 0.8f);
        v.look = Mth.clamp(v.look + (eats || v.clip.name.startsWith("tut") ? -v.dt : v.dt) * 3, 0, 1);
        look(p, v, yaw, pitch, "hals", "kopf");
    }

    private static void chicken(FaunaPose p, Chicken e, Visual v, float pt, float yaw, float pitch) {
        boolean eats = meal(p, e, v, "tut0", (e.tickCount + pt) / 20f % p.shape.clip("tut0").length, 1);
        v.look = Mth.clamp(v.look + (eats || v.clip.name.startsWith("tut") ? -v.dt : v.dt) * 3, 0, 1);
        look(p, v, yaw, pitch, "hals", "kopf");
        float flap = Mth.lerp(pt, e.oFlap, e.flap), wide = Mth.lerp(pt, e.oFlapSpeed, e.flapSpeed), a = (Mth.sin(flap) + 1) * wide * Mth.RAD_TO_DEG * 0.9f;
        if (wide <= 0.01f) return;
        p.turn("fluegel_r", 0, 0, a);
        p.turn("fluegel_l", 0, 0, -a);
        p.turn("schwinge_r", 0, 0, a * 0.25f);
        p.turn("schwinge_l", 0, 0, -a * 0.25f);
    }

    private static void wolf(FaunaPose p, Wolf e, Visual v, float pt, float yaw, float pitch) {
        if (e.isAngry() && v.speed < 0.3f && v.act == null) p.blend(p.shape.clip("tut2"), 0.6f + (e.tickCount + pt) / 20f % 2.2f, 0.9f, null, false);
        v.look = 1;
        look(p, v, yaw, pitch, "hals", "kopf");
        float beg = (e.getHeadRollAngle(pt) + e.getBodyRollAngle(pt, 0)) * Mth.RAD_TO_DEG;
        p.aim("kopf", 0, 0, beg);
        p.aim("hals", 0, 0, e.getBodyRollAngle(pt, -0.08f) * Mth.RAD_TO_DEG);
        p.aim("rumpf", 0, 0, e.getBodyRollAngle(pt, -0.16f) * Mth.RAD_TO_DEG * 0.4f);
        p.turn("schwanz", 0, 0, e.getBodyRollAngle(pt, -0.2f) * Mth.RAD_TO_DEG);
        if (e.isAngry()) p.turn("schwanz", 40, 0, 0);
        else if (e.isTame()) p.turn("schwanz", (e.getTailAngle() - 0.85f) * Mth.RAD_TO_DEG * 0.7f, 0, 0);
    }

    private static void wither(FaunaPose p, WitherBoss e, Visual v, float pt, float yaw, float pitch) {
        float wakes = e.getInvulnerableTicks() - pt;
        if (wakes > 0) p.blend(p.shape.clip("tut3"), 1 + (220 - wakes) / 20f % 1.8f, smooth(wakes / 12), null, false);
        for (int h = 0; h < 3; h++) {
            float s = v.shots[h] += v.dt;
            if (s > 0.55f) continue;
            boolean[] only = p.shape.mesh.below(HEADS[h]);
            p.blend(p.shape.clip("tut0"), HEAD_SHOTS[h] - 0.02f + s, Math.min(1, smooth((0.55f - s) / 0.25f)), only, false);
        }
        v.look = wakes > 0 ? 0.2f : 1;
        look(p, v, yaw, pitch, "hals", "kopf");
        for (int h = 0; h < 2; h++) p.aim(HEADS[h + 1][1], Mth.clamp(Mth.wrapDegrees(e.getHeadYRot(h) - e.yBodyRot), -80, 80) * v.look, Mth.clamp(e.getHeadXRot(h), -45, 45) * v.look, 0);
        for (int i = 0; i < 3; i++) p.hide("ges" + i);
    }

    static void shot(WitherBoss e, double x, double z) {
        Visual v = of(e);
        float a = e.yBodyRot * Mth.DEG_TO_RAD;
        double side = (x - e.getX()) * Mth.cos(a) + (z - e.getZ()) * Mth.sin(a);
        v.shots[Math.abs(side) < 0.7 ? 0 : side < 0 ? 1 : 2] = 0;
    }

    static void spit(EnderDragon e) {
        of(e).shots[0] = 0;
    }

    private static Clip dragonClip(FaunaPose p, EnderDragon e, Visual v) {
        EnderDragonPhase<?> phase = e.getPhaseManager().getCurrentPhase().getPhase();
        if (phase.getId() != v.phase) {
            v.phase = phase.getId();
            v.phaseTime = 0;
        }
        v.phaseTime += v.dt;
        if (phase == EnderDragonPhase.SITTING_SCANNING || phase == EnderDragonPhase.SITTING_FLAMING) return v.clip != null && v.clip.name.startsWith("steht") && v.now < v.restUntil ? v.clip : sits(p, v, (int) (random(v.rests + e.getId()) * 1.999f));
        if (phase == EnderDragonPhase.SITTING_ATTACKING) return p.shape.clip("steht2");
        if (phase == EnderDragonPhase.CHARGING_PLAYER) return p.shape.clip("jagd3");
        if (phase == EnderDragonPhase.LANDING_APPROACH || phase == EnderDragonPhase.LANDING || phase == EnderDragonPhase.TAKEOFF || phase == EnderDragonPhase.HOVERING || phase == EnderDragonPhase.DYING) return p.shape.clip("geht1");
        if (v.clip != null && v.clip.name.startsWith("geht") && v.now < v.restUntil) return v.clip;
        return sits(p, v, (int) (random(v.rests * 5 + e.getId()) * 3.999f) + 10);
    }

    private static Clip sits(FaunaPose p, Visual v, int n) {
        v.rests++;
        Clip c = p.shape.clip(n >= 10 ? "geht" + (n - 10) : "steht" + n);
        v.restUntil = v.now + c.length;
        return c;
    }

    private static void dragon(FaunaPose p, EnderDragon e, Visual v, float pt) {
        EnderDragonPhase<?> phase = e.getPhaseManager().getCurrentPhase().getPhase();
        if (phase == EnderDragonPhase.SITTING_FLAMING) p.blend(p.shape.clip("tut0"), Math.min(4.8f, 0.6f + v.phaseTime), smooth(v.phaseTime / 0.4f), null, false);
        float s = v.shots[0] += v.dt;
        if (s < 1) p.blend(p.shape.clip("tut1"), 1.4f + s, smooth((1 - s) / 0.5f), p.shape.mesh.below("hals0"), false);
        if (e.posPointer < 0 || e.isDeadOrDying()) return;
        double before = e.getLatencyPos(6, pt)[0];
        for (int n = 0; n < 6; n++) {
            double[] at = e.getLatencyPos(5 - n, pt);
            p.aim("hals" + n, (float) Mth.clamp(Mth.wrapDegrees(at[0] - before) * 1.5, -18, 18), 0, 0);
            before = at[0];
        }
        before = e.getLatencyPos(11, pt)[0];
        for (int n = 0; n < 12; n++) {
            double[] at = e.getLatencyPos(12 + n, pt);
            p.aim("schw" + n, (float) Mth.clamp(Mth.wrapDegrees(at[0] - before) * 1.5, -14, 14), 0, 0);
            before = at[0];
        }
        p.aim("rumpf", 0, 0, (float) Mth.clamp(-Mth.wrapDegrees(e.getLatencyPos(5, pt)[0] - e.getLatencyPos(10, pt)[0]) * 1.5, -40, 40));
    }

    static float climb(Spider e, float dt) {
        Visual v = of(e);
        v.climb = Mth.clamp(v.climb + (e.isClimbing() && e.getY() > e.yo + 0.01 && !e.onGround() ? dt : -dt) * 4, 0, 1);
        return smooth(v.climb);
    }
}
