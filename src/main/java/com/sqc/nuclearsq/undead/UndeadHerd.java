package com.sqc.nuclearsq.undead;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearConfig;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class UndeadHerd extends Goal {
    private static final int CALL_PAUSE = 1200, LURE_TICKS = 600, JOIN_RANGE = 24, PLAYER_RANGE = 64;

    private static final class Pack {
        final List<UndeadEntity> all = new ArrayList<>();
        int size;
    }

    private final UndeadEntity mob;
    private Pack pack = new Pack();
    @Nullable private UndeadEntity head;
    @Nullable private Vec3 lure;
    private int lureEnd, nextCall, next;

    UndeadHerd(UndeadEntity mob) {
        this.mob = mob;
        pack.all.add(mob);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    public static int limit(int level) {
        return level < 16 ? 1 + level / 4 : 5 + (level - 15) / 10;
    }

    public List<UndeadEntity> group() {
        return List.copyOf(pack.all);
    }

    private int roll() {
        int n = 0;
        for (Player p : mob.level().players()) if (!p.isSpectator() && p.distanceToSqr(mob) < PLAYER_RANGE * PLAYER_RANGE) n += limit(p.experienceLevel);
        n = Math.min((int) Math.round(n * NuclearConfig.undeadHordes()), NuclearConfig.value(NuclearConfig.UNDEAD_GROUP));
        return n > 0 ? 1 + mob.getRandom().nextInt(n) : 0;
    }

    boolean call(Player p) {
        int range = (int) Math.round(NuclearConfig.value(NuclearConfig.UNDEAD_CALL_RANGE) * NuclearConfig.undeadHordes());
        if (range == 0 || mob.tickCount < nextCall || !mob.hears()) return false;
        nextCall = mob.tickCount + CALL_PAUSE;
        for (UndeadEntity e : mob.level().getEntitiesOfClass(UndeadEntity.class, mob.getBoundingBox().inflate(range), e -> e != mob && e.free() && e.getTarget() == null && e.hears() && e.distanceToSqr(mob) <= range * range))
            e.herd.lure(p.position());
        return true;
    }

    private void lure(Vec3 at) {
        lure = at;
        lureEnd = mob.tickCount + LURE_TICKS;
        nextCall = Math.max(nextCall, mob.tickCount + CALL_PAUSE);
        next = 0;
        mob.leaveCorner();
        mob.getNavigation().stop();
    }

    private void gather() {
        pack.all.removeIf(e -> !e.isAlive() || e.dormant());
        if (!pack.all.contains(mob) || pack.all.get(0).distanceToSqr(mob) > 4 * JOIN_RANGE * JOIN_RANGE) {
            pack.all.remove(mob);
            pack = new Pack();
            pack.all.add(mob);
        }
        if (pack.size == 0) pack.size = roll();
        if (pack.all.size() >= pack.size) return;
        UndeadEntity near = null;
        for (UndeadEntity e : mob.level().getEntitiesOfClass(UndeadEntity.class, mob.getBoundingBox().inflate(JOIN_RANGE, 8, JOIN_RANGE), e -> e.isAlive() && e.herds() && !e.dormant()))
            if (e.herd.pack != pack && e.herd.pack.all.size() + pack.all.size() <= e.herd.pack.size && (near == null || e.distanceToSqr(mob) < near.distanceToSqr(mob))) near = e;
        if (near == null) return;
        Pack into = near.herd.pack;
        List<UndeadEntity> mine = pack.all;
        for (UndeadEntity e : mine) e.herd.pack = into;
        into.all.addAll(mine);
    }

    private boolean far(Vec3 at, double from) {
        return mob.position().distanceToSqr(at) > from * from;
    }

    @Override
    public boolean canUse() {
        if (mob.tickCount < next || !mob.strolls()) return false;
        next = mob.tickCount + (lure != null ? 20 : 40);
        if (lure != null) {
            if (mob.tickCount < lureEnd && far(lure, 4)) return mob.getNavigation().moveTo(lure.x, lure.y, lure.z, 1);
            lure = null;
        }
        if (!mob.herds() || NuclearConfig.undeadHordes() == 0 || NuclearConfig.value(NuclearConfig.UNDEAD_GROUP) == 0) return false;
        gather();
        head = pack.all.get(0);
        return head != mob && far(head.position(), 4 + 3 * mob.trait(5)) && mob.getNavigation().moveTo(head, Math.sqrt(mob.kind.wander / mob.kind.hunt));
    }

    @Override
    public boolean canContinueToUse() {
        return mob.strolls() && !mob.getNavigation().isDone() && far(lure != null ? lure : head.position(), 4);
    }

    @Override
    public void start() {
        mob.setAggressive(lure != null);
    }

    @Override
    public void stop() {
        mob.setAggressive(false);
        mob.getNavigation().stop();
    }
}
