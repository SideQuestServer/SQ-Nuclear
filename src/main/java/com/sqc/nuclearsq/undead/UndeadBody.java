package com.sqc.nuclearsq.undead;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class UndeadBody {
    public static final int ARM_L = 0, ARM_R = 1, LEG_L = 2, LEG_R = 3, HEAD = 4, LIMBS = 5;
    private static final float[] TOUGH = {0.35f, 0.35f, 0.45f, 0.45f, 0.6f};

    private final UndeadEntity mob;
    private final float[] damage = new float[LIMBS];

    UndeadBody(UndeadEntity mob) {
        this.mob = mob;
    }

    static boolean grown(UndeadType kind, int variant, int limb) {
        return switch (kind) {
            case CRAWLER, BACKCRAWLER, HALVED, THROWER -> limb == HEAD;
            case HEADLESS -> limb != HEAD;
            case COLOSSUS -> limb != ARM_R;
            case MUTILATED -> !(limb == ARM_L && variant < 2 || limb == ARM_R && (variant == 1 || variant == 3));
            case MUTANT -> limb != ARM_L || variant != 3;
            default -> true;
        };
    }

    int limb(DamageSource source) {
        Entity by = source.getDirectEntity();
        AABB box = mob.getBoundingBox().inflate(0.12);
        Vec3 from, to;
        if (by instanceof LivingEntity a) {
            from = a.getEyePosition();
            to = from.add(a.getViewVector(1f).scale(7));
            if (box.contains(from)) return -1;
        } else if (by instanceof Projectile) {
            Vec3 v = by.getDeltaMovement();
            from = by.position().subtract(v);
            to = by.position().add(v.scale(2));
        } else return -1;
        Vec3 in = box.contains(from) ? from : box.clip(from, to).orElse(null), way = to.subtract(from).normalize();
        if (in == null) return -1;
        double flat = way.x * way.x + way.z * way.z, deep = flat < 1e-4 ? 0 : Mth.clamp(((mob.getX() - in.x) * way.x + (mob.getZ() - in.z) * way.z) / flat, 0, 1.5);
        Vec3 p = in.add(way.scale(deep));
        float a = mob.yBodyRot * Mth.DEG_TO_RAD, c = Mth.cos(a), s = Mth.sin(a);
        double left = (p.x - mob.getX()) * c + (p.z - mob.getZ()) * s, front = (p.z - mob.getZ()) * c - (p.x - mob.getX()) * s, up = (p.y - mob.getY()) / mob.getBbHeight();
        double side = (in.x - mob.getX()) * c + (in.z - mob.getZ()) * s, wide = mob.getBbWidth() * 0.32;
        if (mob.crawling()) return (in.z - mob.getZ()) * c - (in.x - mob.getX()) * s < 0.1 ? -1 : Math.abs(side) < 0.22 ? HEAD : side > 0 ? ARM_L : ARM_R;
        if (up > 0.78) return HEAD;
        if (up < 0.4) return (Math.abs(left) > 0.05 ? left : side) > 0 ? LEG_L : LEG_R;
        if (Math.abs(left) > wide) return left > 0 ? ARM_L : ARM_R;
        boolean across = Math.abs(way.x * c + way.z * s) > 0.75;
        return across && Math.abs(front) < 0.16 ? side > 0 ? ARM_L : ARM_R : -1;
    }

    void hit(int limb, float amount, DamageSource source) {
        if (limb < 0 || amount <= 0 || !mob.has(limb)) return;
        damage[limb] += amount;
        if (damage[limb] >= TOUGH[limb] * mob.getMaxHealth() || limb == HEAD && !mob.isAlive() && damage[limb] >= mob.getMaxHealth() * 0.2f) sever(limb, source.getSourcePosition());
    }

    void sever(int limb, @Nullable Vec3 from) {
        if (!(mob.level() instanceof ServerLevel level) || !mob.has(limb)) return;
        boolean down = mob.crawling();
        mob.cut(limb);
        float a = mob.yBodyRot * Mth.DEG_TO_RAD, c = Mth.cos(a), s = Mth.sin(a);
        double side = limb == HEAD ? 0 : (limb & 1) == 0 ? 0.32 : -0.32, up = mob.getBbHeight() * (limb == HEAD ? 0.85 : limb < LEG_L ? 0.7 : 0.35);
        if (limb < HEAD && limb >= LEG_L) {
            up = down ? 0.3 : 0.7;
            side *= 0.6;
        }
        Vec3 at = mob.position().add(c * side, up, s * side), away = from == null ? new Vec3(c * side, 0, s * side) : at.subtract(from);
        away = new Vec3(away.x, 0, away.z).normalize();
        SeveredLimb part = UndeadRegistry.LIMB.get().create(level);
        if (part != null) {
            part.of(mob.kind, mob.variant(), limb);
            part.moveTo(at.x, at.y, at.z, mob.yBodyRot, 0);
            part.setDeltaMovement(away.x * 0.16 + mob.getRandom().nextGaussian() * 0.04, 0.24, away.z * 0.16 + mob.getRandom().nextGaussian() * 0.04);
            level.addFreshEntity(part);
        }
        level.sendParticles(UndeadRegistry.BLOOD.get(), at.x, at.y, at.z, 45, 0.08, 0.08, 0.08, 0.1);
        mob.playSound(SoundEvents.SLIME_BLOCK_BREAK, 1f, 0.7f);
        mob.playSound(SoundEvents.TURTLE_EGG_CRACK, 0.8f, 0.6f);
        if (limb == HEAD && !mob.kind.spareHead(mob.variant()) && mob.isAlive()) mob.kill();
    }
}
