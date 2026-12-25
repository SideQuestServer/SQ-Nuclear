package com.sqc.nuclearsq.undead;

import static com.sqc.nuclearsq.undead.UndeadEntity.*;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.radiation.Contamination;
import com.sqc.nuclearsq.radiation.HazmatArmorItem;
import com.sqc.nuclearsq.radiation.RadiationValues;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class UndeadPowers {
    public static final int SWELL_TICKS = 40, SLAM_TICKS = 52, SLAM_HIT = 22, LEAK_TICKS = 72, SPIT_TICKS = 46, SPIT_LAUNCH = 26, WAKE_TICKS = 36, STAND_TICKS = 32,
            CROUCH_TICKS = 13, LANDED_TICKS = 19, GRAB_TICKS = 28, GRAB_CATCH = 14, RELEASE_TICKS = 34, JUMPS = 6;
    public static final double RADIANCE_RANGE = 6, RADIANCE_SV_H = 0.15, SPIT_RANGE = 12;
    private static final double BURST_RANGE = 3.5, BLAST_RANGE = 4, BLAST = 10, GRAB_DISTANCE = 0.56, GRAVITY = 0.08;
    private static final Set<UndeadEntity> RADIANT = Collections.newSetFromMap(new WeakHashMap<>());

    private final UndeadEntity mob;
    private int pause, jumps, second;
    private boolean burst, caught;

    UndeadPowers(UndeadEntity mob) {
        this.mob = mob;
    }

    public static boolean radiant(ServerLevel level) {
        return RADIANT.stream().anyMatch(e -> e.level() == level && e.isAlive() && !e.isRemoved());
    }

    public static double radiance(ServerLevel level, Vec3 at) {
        double sum = 0;
        for (UndeadEntity e : RADIANT) {
            if (e.level() != level || !e.isAlive() || e.isRemoved()) continue;
            double d = e.position().add(0, 1, 0).distanceTo(at);
            if (d < RADIANCE_RANGE) sum += RADIANCE_SV_H * Mth.square(Math.min(1, (RADIANCE_RANGE - d) / 4.5));
        }
        return sum;
    }

    void settle() {
        if (mob.kind != UndeadType.SLEEPER) return;
        BlockPos at = mob.blockPosition();
        search:
        for (BlockPos p : BlockPos.withinManhattan(at, 5, 1, 5)) {
            if (!mob.empty(p) || !mob.empty(p.above()) || !mob.solid(p.below())) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!mob.solid(p.relative(d)) || !mob.empty(p.relative(d.getOpposite()))) continue;
                mob.setPos(Vec3.atBottomCenterOf(p));
                mob.turn(d.getOpposite().toYRot());
                break search;
            }
        }
        mob.enter(SLEEP);
    }

    void tick() {
        if (pause > 0) pause--;
        LivingEntity t = mob.getTarget();
        if (mob.kind == UndeadType.RADIANT) RADIANT.add(mob);
        if (second > 0 && --second == 0 && t != null) {
            t.invulnerableTime = 0;
            mob.strike(1.3);
        }
        int n = mob.stateTicks;
        switch (mob.state()) {
            case SWELL -> {
                if (t == null || mob.distanceToSqr(t) > 25 && n < SWELL_TICKS - 10) mob.enter(NORMAL);
                else if (n >= SWELL_TICKS) mob.kill();
            }
            case SLAM -> {
                if (t != null && n < SLAM_HIT - 6) face(t, 12);
                if (n == SLAM_HIT) slam();
                if (n >= SLAM_TICKS) mob.enter(NORMAL);
            }
            case LEAK -> {
                if (n % 6 == 0) mob.playSound(SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.6f);
                if (mob.level() instanceof ServerLevel level) {
                    Vec3 back = Vec3.directionFromRotation(0, mob.yBodyRot).scale(-0.45);
                    level.sendParticles(ParticleTypes.CLOUD, mob.getX() + back.x, mob.getY() + 1.3, mob.getZ() + back.z, 2, 0.05, 0.05, 0.05, 0.08);
                }
                if (n >= LEAK_TICKS) mob.kill();
            }
            case SPIT -> {
                if (t != null) face(t, 20);
                if (n == SPIT_LAUNCH) spit(t);
                if (n >= SPIT_TICKS) mob.enter(NORMAL);
            }
            case SLEEP -> {
                if (n % 5 != 0) return;
                Player p = mob.nearest(2.2);
                if (p == null || p.isShiftKeyDown() && mob.distanceToSqr(p) > 1.7) return;
                mob.setTarget(p);
                mob.enter(WAKE);
                mob.herd.call(p);
                mob.say(UndeadSounds.ATTACK, 90);
            }
            case WAKE -> {
                if (n == 6 && t instanceof Player p && mob.distanceToSqr(p) < 6.5) {
                    UndeadGrip.hold(p, WAKE_TICKS - 6);
                    squeeze(p, (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
                }
                if (n >= WAKE_TICKS) mob.enter(STAND);
            }
            case STAND -> {
                if (n >= STAND_TICKS) mob.enter(NORMAL);
            }
            case DUCK -> {
                if (t == null) mob.enter(NORMAL);
                else {
                    face(t, 30);
                    if (n >= CROUCH_TICKS) leap(t);
                }
            }
            case FLY -> {
                if (!caught && t != null && mob.getBoundingBox().inflate(0.35, 0.2, 0.35).intersects(t.getBoundingBox())) {
                    caught = true;
                    if (mob.doHurtTarget(t) && t instanceof Player p) UndeadGrip.knockDown(p);
                    mob.setDeltaMovement(mob.getDeltaMovement().multiply(0.25, 1, 0.25));
                }
                if (n > 2 && mob.onGround() || mob.isInWater() || n > 60) mob.enter(LAND);
            }
            case LAND -> {
                if (n >= LANDED_TICKS) mob.enter(NORMAL);
            }
            case GRAB -> {
                if (t != null) face(t, 20);
                if (n == GRAB_CATCH && !(t instanceof Player p && mob.near(p, 1.1))) mob.enter(NORMAL);
                else if (n > GRAB_CATCH) {
                    if (n % 10 == 5 && t instanceof Player p) UndeadGrip.hold(p, 15);
                    if (t != null) embrace(t);
                    if (n >= GRAB_TICKS) mob.enter(HOLD);
                }
            }
            case HOLD -> {
                if (!(t instanceof Player p) || !mob.has(UndeadBody.ARM_L) || !mob.has(UndeadBody.ARM_R) || mob.distanceToSqr(t) > 6) {
                    release();
                    return;
                }
                if (n % 10 == 1) UndeadGrip.hold(p, 15);
                embrace(p);
                if (n % 20 == 0) squeeze(p, 1);
            }
            case RELEASE -> {
                if (n >= RELEASE_TICKS) mob.enter(NORMAL);
            }
            default -> { }
        }
    }

    private void face(LivingEntity t, float step) {
        float yaw = (float) (Mth.atan2(t.getZ() - mob.getZ(), t.getX() - mob.getX()) * Mth.RAD_TO_DEG) - 90f;
        mob.turn(Mth.approachDegrees(mob.getYRot(), yaw, step));
    }

    private void embrace(LivingEntity t) {
        face(t, 25);
        Vec3 to = t.position().subtract(Vec3.directionFromRotation(0, mob.getYRot()).scale(GRAB_DISTANCE)), by = to.subtract(mob.position());
        mob.setDeltaMovement(Vec3.ZERO);
        mob.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(by.x, Math.abs(by.y) > 1.2 ? 0 : by.y, by.z).scale(0.5));
    }

    private void squeeze(Player p, float damage) {
        Vec3 still = p.getDeltaMovement();
        p.hurt(mob.damageSources().mobAttack(mob), damage);
        p.setDeltaMovement(still);
        p.hurtMarked = false;
    }

    void release() {
        if (mob.getTarget() instanceof Player p) UndeadGrip.free(p);
        pause = 120;
        jumps = 0;
        mob.enter(mob.isAlive() && !mob.crawling() ? RELEASE : NORMAL);
    }

    void shake(Player p) {
        if (mob.state() == HOLD && mob.getTarget() == p && ++jumps >= JUMPS) release();
    }

    boolean act(LivingEntity t, double d) {
        if (mob.crawling()) return false;
        boolean sees = mob.hasLineOfSight(t);
        switch (mob.kind) {
            case BLOATER -> {
                if (d < 9 && sees) mob.enter(SWELL);
            }
            case COLOSSUS -> {
                if (pause > 0 || !mob.near(t, 1.8)) return false;
                pause = SLAM_TICKS + 24;
                mob.enter(SLAM);
            }
            case SPITTER -> {
                if (d < 6.25 || !sees || d > SPIT_RANGE * SPIT_RANGE) return false;
                if (pause <= 0) {
                    pause = 80;
                    mob.enter(SPIT);
                } else if (d < 30 && mob.getNavigation().isDone()) {
                    Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 4, t.position());
                    if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1);
                } else if (d >= 30) mob.getNavigation().stop();
                return true;
            }
            case LEAPER -> {
                if (pause > 0 || d < 4 || d > 36 || !sees || !mob.onGround()) return false;
                pause = 120;
                mob.enter(DUCK);
            }
            case GRABBER -> {
                if (pause > 0 || !(t instanceof Player p) || UndeadGrip.held(p) || !mob.has(UndeadBody.ARM_L) || !mob.has(UndeadBody.ARM_R) || !mob.near(t, 1)) return false;
                pause = 60;
                jumps = 0;
                mob.enter(GRAB);
            }
            case MUTANT -> {
                if (mob.variant() != 3 || pause > 0 || d < 4 || d > 20 || !sees) return false;
                pause = 70;
                Vec3 pull = mob.position().subtract(t.position()).normalize().scale(0.85);
                if (t.hurt(mob.damageSources().mobAttack(mob), 2)) {
                    t.push(pull.x, 0.28, pull.z);
                    t.hurtMarked = true;
                }
                mob.swing(UndeadMoves.BASIC + 2);
                return false;
            }
            default -> {
                return false;
            }
        }
        return mob.state() != NORMAL;
    }

    private void leap(LivingEntity t) {
        Vec3 to = t.position().add(t.getKnownMovement().scale(6)).subtract(mob.position());
        double ticks = 12, glide = 5.2, l = Math.max(0.01, Math.hypot(to.x, to.z)), k = Math.min(l, 6.5) / l / glide;
        caught = false;
        mob.enter(FLY);
        mob.setDeltaMovement(to.x * k, Math.min(0.75, GRAVITY * ticks / 2 + Math.max(0, to.y) / ticks), to.z * k);
        mob.hasImpulse = true;
        mob.say(UndeadSounds.ATTACK, 60);
    }

    private void slam() {
        float yaw = mob.yBodyRot;
        Vec3 look = Vec3.directionFromRotation(0, yaw), at = mob.position().add(look.scale(1.6));
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().move(look.scale(1.5)).inflate(0.8, 0.3, 0.8))) {
            if (e == mob || e instanceof UndeadEntity || e instanceof SeveredLimb || !mob.hasLineOfSight(e) || !mob.doHurtTarget(e)) continue;
            Vec3 v = e.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
            double hold = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            e.push(v.x * 1.3 * hold, 0.5 * hold, v.z * 1.3 * hold);
            e.hurtMarked = true;
        }
        if (mob.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.POOF, at.x, mob.getY() + 0.1, at.z, 14, 0.5, 0.05, 0.5, 0.05);
        mob.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.5f);
    }

    private void spit(@Nullable LivingEntity t) {
        Vec3 look = Vec3.directionFromRotation(0, mob.yBodyRot);
        SpitProjectile s = new SpitProjectile(mob, (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2);
        s.setPos(mob.getX() + look.x * 0.45, mob.getY() + 1.6, mob.getZ() + look.z * 0.45);
        double dx = look.x * 8, dy = 0, dz = look.z * 8;
        if (t != null) {
            dx = t.getX() - s.getX();
            dy = t.getY(0.5) - s.getY();
            dz = t.getZ() - s.getZ();
        }
        s.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.13, dz, 1.1f, 4f);
        mob.level().addFreshEntity(s);
        mob.playSound(SoundEvents.LLAMA_SPIT, 1f, 0.7f);
    }

    void struck(LivingEntity e) {
        if (mob.kind == UndeadType.TWIN) {
            if (mob.attackTime() >= 0) second = second < 0 ? 0 : 6;
        } else if (mob.kind == UndeadType.MUTANT && e instanceof Player p) {
            if (NuclearConfig.radiationEnabled()) Contamination.setBody(p, Contamination.body(p) + RadiationValues.LEAK_AIR_BODY_SV_H * (1 - HazmatArmorItem.shielding(p)));
            if (mob.variant() == 1) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false), mob);
        }
    }

    boolean behind(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        return from != null && from.subtract(mob.position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, mob.yBodyRot)) < -0.3;
    }

    float soften(DamageSource source, float amount) {
        return mob.kind == UndeadType.LIQUIDATOR && source.getDirectEntity() != null && !behind(source) ? amount * 0.75f : amount;
    }

    void hurt(DamageSource source, int limb) {
        int s = mob.state();
        if (s == SLEEP || s == WAKE) {
            if (s == WAKE && mob.getTarget() instanceof Player p) UndeadGrip.free(p);
            mob.enter(STAND);
        }
        if (mob.kind == UndeadType.LIQUIDATOR && s != LEAK && limb < UndeadBody.LEG_L && source.getDirectEntity() != null && behind(source)) {
            mob.enter(LEAK);
            mob.playSound(SoundEvents.ITEM_BREAK, 1f, 0.6f);
        }
    }

    void die() {
        if (!(mob.level() instanceof ServerLevel level) || burst) return;
        burst = true;
        if (mob.state() == HOLD || mob.state() == GRAB || mob.state() == WAKE) if (mob.getTarget() instanceof Player p) UndeadGrip.free(p);
        if (mob.kind == UndeadType.BLOATER) {
            blast(BURST_RANGE, mob.getAttributeValue(Attributes.ATTACK_DAMAGE), false);
            level.sendParticles(UndeadRegistry.BLOOD.get(), mob.getX(), mob.getY() + 1, mob.getZ(), 140, 0.3, 0.3, 0.3, 0.28);
            level.sendParticles(UndeadRegistry.GAS.get(), mob.getX(), mob.getY() + 1, mob.getZ(), 40, 0.7, 0.5, 0.7, 0.03);
            level.playSound(null, mob, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 2f, 0.5f);
            level.playSound(null, mob, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.6f, 1.5f);
            UndeadHazard.spawn(level, UndeadHazard.CLOUD, mob.position(), 0, null);
        } else if (mob.state() == LEAK) {
            blast(BLAST_RANGE, BLAST, true);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, mob.getX(), mob.getY() + 1, mob.getZ(), 1, 0, 0, 0, 0);
            level.playSound(null, mob, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 1f);
        } else if (mob.kind == UndeadType.TWIN) {
            UndeadEntity h = UndeadType.HALVED.entity().create(level);
            if (h == null) return;
            h.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.yBodyRot, 0);
            h.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.CONVERSION, null);
            level.addFreshEntity(h);
            if (mob.getTarget() instanceof Player p) h.hunt(p);
        }
    }

    boolean gone() {
        return burst && (mob.kind == UndeadType.BLOATER || mob.state() == LEAK);
    }

    private void blast(double range, double damage, boolean all) {
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range))) {
            double d = e.distanceTo(mob);
            if (e == mob || d > range || !all && e instanceof UndeadEntity || !mob.hasLineOfSight(e)) continue;
            e.hurt(mob.damageSources().explosion(mob, mob), (float) (damage * (1 - 0.6 * d / range)));
            Vec3 v = e.position().subtract(mob.position()).normalize().scale(0.6 * (1 - d / range));
            e.push(v.x, 0.2, v.z);
            e.hurtMarked = true;
        }
    }
}
