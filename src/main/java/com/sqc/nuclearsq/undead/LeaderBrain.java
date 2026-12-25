package com.sqc.nuclearsq.undead;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class LeaderBrain {
    public enum Plan { ATTACK, FLANK, COVER, DARKEN, FLEE }

    private static final int THINK = 10, REMEMBER = 1200, COMMAND = 16, CALL = 32, LIGHT_RANGE = 6;

    private final UndeadEntity mob;
    private Plan plan = Plan.ATTACK;
    private int planTicks, seenTick, blind;
    @Nullable private Vec3 seen, goal;
    @Nullable private BlockPos light;
    private boolean ranged;

    LeaderBrain(UndeadEntity mob) {
        this.mob = mob;
    }

    boolean busy() {
        return plan != Plan.ATTACK && mob.getTarget() != null;
    }

    void tick() {
        if (!mob.free()) return;
        LivingEntity t = mob.getTarget();
        if (t == null) {
            search();
            return;
        }
        boolean sees = mob.hasLineOfSight(t);
        if (sees) {
            seen = t.position();
            seenTick = mob.tickCount;
            blind = 0;
            if (t.getMainHandItem().getItem() instanceof ProjectileWeaponItem) ranged = true;
        } else if (++blind > 160) {
            mob.setTarget(null);
            return;
        }
        planTicks++;
        if (mob.tickCount % THINK == 0) think(t, sees);
        follow(t, sees);
    }

    private void search() {
        plan = Plan.ATTACK;
        if (seen == null) return;
        if (mob.tickCount - seenTick > REMEMBER || mob.position().distanceToSqr(seen) < 4) {
            seen = null;
            return;
        }
        if (mob.tickCount % 20 != 0) return;
        mob.getNavigation().moveTo(seen.x, seen.y, seen.z, 1);
        for (UndeadEntity e : pack(COMMAND)) if (e.free() && e.getTarget() == null) e.getNavigation().moveTo(seen.x, seen.y, seen.z, 1);
    }

    private List<UndeadEntity> pack(double range) {
        return mob.level().getEntitiesOfClass(UndeadEntity.class, mob.getBoundingBox().inflate(range), e -> e != mob && e.isAlive() && e.kind != UndeadType.LEADER && e.kind != UndeadType.WHISTLER);
    }

    private static boolean watches(LivingEntity t, UndeadEntity mob) {
        return t.getViewVector(1f).dot(mob.getEyePosition().subtract(t.getEyePosition()).normalize()) > 0.7;
    }

    private void think(LivingEntity t, boolean sees) {
        double d = mob.distanceTo(t), hp = mob.getHealth() / mob.getMaxHealth();
        int help = Math.min(4, pack(COMMAND).size());
        boolean watched = sees && watches(t, mob), aiming = ranged && t.isUsingItem();
        if (mob.tickCount % 40 == 0 || light != null && !shines(light)) light = findLight();
        Map<Plan, Double> score = new EnumMap<>(Plan.class);
        score.put(Plan.ATTACK, 40 + help * 6 + (d < 3 ? 25 : 0) - (ranged && d > 6 ? 15 : 0) - (1 - hp) * 35 + (t.getHealth() < 8 ? 20 : 0));
        score.put(Plan.FLANK, watched && d > 4 ? help > 0 ? 66d : 44d : 0d);
        score.put(Plan.COVER, watched && ranged && d > 5 ? aiming ? 80d : 52d : 0d);
        score.put(Plan.DARKEN, light != null && d > 7 ? 58d : 0d);
        score.put(Plan.FLEE, hp < 0.35 ? 88 - help * 8d : 0d);
        Plan best = plan;
        for (Plan p : Plan.values()) if (score.get(p) > score.get(best) + (best == plan ? 8 : 0)) best = p;
        if (best != plan) start(best, t);
    }

    private void start(Plan next, LivingEntity t) {
        plan = next;
        planTicks = 0;
        goal = null;
        mob.getNavigation().stop();
        if (next == Plan.COVER || next == Plan.DARKEN || !(t instanceof Player p)) return;
        for (UndeadEntity e : pack(next == Plan.FLEE ? CALL : COMMAND)) e.hunt(p);
        mob.say(UndeadSounds.GROAN, 90);
    }

    private void follow(LivingEntity t, boolean sees) {
        double d = mob.distanceToSqr(t);
        switch (plan) {
            case FLANK -> {
                if (d < 9 || !watches(t, mob) && d < 36 || planTicks > 200) {
                    start(Plan.ATTACK, t);
                    return;
                }
                if (planTicks % 20 != 1) return;
                Vec3 look = Vec3.directionFromRotation(0, t.getYRot());
                double side = mob.trait(12) < 0.5 ? 1 : -1;
                goal = t.position().subtract(look.scale(3)).add(-look.z * 5 * side, 0, look.x * 5 * side);
                go(1.1);
            }
            case COVER -> {
                if (goal == null || planTicks % 30 == 0 && sees) goal = cover(t);
                if (goal == null || planTicks > 120) {
                    start(Plan.ATTACK, t);
                    return;
                }
                if (planTicks % 10 == 1) go(1.2);
            }
            case DARKEN -> {
                if (light == null || planTicks > 160) {
                    light = null;
                    start(Plan.ATTACK, t);
                } else if (light.distToCenterSqr(mob.getEyePosition()) < 6.5) {
                    if (mob.level() instanceof ServerLevel level && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, mob)) level.destroyBlock(light, true, mob);
                    light = null;
                } else if (planTicks % 20 == 1) {
                    goal = Vec3.atBottomCenterOf(light);
                    go(1);
                }
            }
            case FLEE -> {
                if (planTicks % 20 != 1 || d > 400) return;
                UndeadEntity friend = pack(CALL).stream().filter(e -> e.distanceToSqr(t) > d).findFirst().orElse(null);
                goal = friend != null ? friend.position() : DefaultRandomPos.getPosAway(mob, 16, 7, t.position());
                go(1.2);
            }
            default -> { }
        }
    }

    private void go(double speed) {
        if (goal != null) mob.getNavigation().moveTo(goal.x, goal.y, goal.z, speed);
    }

    @Nullable
    private Vec3 cover(LivingEntity t) {
        Vec3 best = null;
        double d = Double.MAX_VALUE;
        for (int i = 0; i < 14; i++) {
            Vec3 p = DefaultRandomPos.getPos(mob, 9, 3);
            if (p == null || p.distanceToSqr(mob.position()) >= d || p.distanceToSqr(t.position()) < 9) continue;
            if (mob.level().clip(new ClipContext(t.getEyePosition(), p.add(0, 1.4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t)).getType() == HitResult.Type.MISS) continue;
            best = p;
            d = p.distanceToSqr(mob.position());
        }
        return best;
    }

    private boolean shines(BlockPos p) {
        BlockState s = mob.level().getBlockState(p);
        return (s.getBlock() instanceof BaseTorchBlock || s.getBlock() instanceof LanternBlock) && s.getLightEmission(mob.level(), p) >= 10;
    }

    @Nullable
    private BlockPos findLight() {
        for (BlockPos p : BlockPos.withinManhattan(mob.blockPosition(), LIGHT_RANGE, 3, LIGHT_RANGE)) if (shines(p)) return p.immutable();
        return null;
    }
}
