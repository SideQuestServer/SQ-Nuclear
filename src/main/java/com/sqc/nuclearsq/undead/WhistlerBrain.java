package com.sqc.nuclearsq.undead;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class WhistlerBrain {
    private static final double SEE = 50, KEEP = 10, ATTACK = 5, RELEASE = 12, LOOK_COS = 0.6;
    private static final int WHISTLE_TICKS = 300, LAUGH_PAUSE = 120, SAFE_TICKS = 24, ADVANCE_TICKS = 110, RUN_LIMIT = 240;
    private static final double RUN = Math.sqrt(4.8 / UndeadType.ZOMBIE);

    private enum Mode { SEEK, RUN, COVER, ATTACK }

    private record Cover(BlockPos at, Direction toward, boolean right) {}

    private final UndeadEntity mob;
    private Mode mode = Mode.SEEK;
    @Nullable private Player prey;
    @Nullable private Cover cover;
    private int timer, unseen, whistle = 100, laugh, fled;
    private boolean laughed;

    WhistlerBrain(UndeadEntity mob) {
        this.mob = mob;
    }

    boolean running() {
        return mode == Mode.RUN;
    }

    void hit(Player by) {
        prey = by;
        attack();
    }

    private void attack() {
        mode = Mode.ATTACK;
        cover = null;
        mob.enter(UndeadEntity.NORMAL);
        mob.setTarget(prey);
    }

    void tick() {
        if (mob.tickCount % 10 == 0 || prey != null && !UndeadEntity.prey(prey)) {
            Player p = mob.nearest(SEE);
            if (p == null || prey == null || p == prey || mob.distanceToSqr(prey) > SEE * SEE * 1.2 || !UndeadEntity.prey(prey)) prey = p;
        }
        if (whistle > 0) whistle--;
        if (laugh > 0) laugh--;
        if (prey == null) {
            if (mode != Mode.SEEK || !mob.free()) reset();
            return;
        }
        double d = mob.distanceTo(prey);
        if (mode == Mode.ATTACK) {
            if (d > RELEASE) reset();
            return;
        }
        if (d <= ATTACK) {
            attack();
            return;
        }
        boolean seen = watched();
        unseen = seen ? 0 : unseen + 1;
        if (!seen) laughed = false;
        switch (mode) {
            case SEEK -> seek(d);
            case RUN -> run(seen);
            case COVER -> hide(seen, d);
            default -> { }
        }
    }

    private void reset() {
        mode = Mode.SEEK;
        cover = null;
        mob.setTarget(null);
        mob.enter(UndeadEntity.NORMAL);
    }

    private void seek(double d) {
        if (mob.tickCount % 10 != 0) return;
        Cover c = find(d, d + 4);
        if (c != null) go(c);
    }

    private void go(Cover c) {
        cover = c;
        mode = Mode.RUN;
        timer = 0;
        mob.enter(UndeadEntity.NORMAL);
        mob.getNavigation().moveTo(c.at.getX() + 0.5, c.at.getY(), c.at.getZ() + 0.5, 0, RUN);
        if (mob.getRandom().nextInt(3) == 0) laugh();
    }

    private void run(boolean seen) {
        Vec3 to = Vec3.atBottomCenterOf(cover.at);
        double dx = to.x - mob.getX(), dz = to.z - mob.getZ(), d2 = dx * dx + dz * dz;
        if (seen) laughOnce();
        if (++timer > RUN_LIMIT) {
            reset();
            return;
        }
        if (d2 < 0.0225 && Math.abs(mob.getY() - to.y) < 0.6) {
            mob.getNavigation().stop();
            mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
            mob.setZza(0);
            mode = Mode.COVER;
            timer = 0;
            fled = 0;
            mob.enter(cover.right ? UndeadEntity.HIDE_R : UndeadEntity.HIDE_L);
        } else if (d2 < 1.7) {
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(to.x, to.y, to.z, d2 < 0.3 ? 0.7 : RUN);
        } else if (mob.getNavigation().isDone() && !mob.getNavigation().moveTo(to.x, to.y, to.z, 0, RUN)) reset();
    }

    private void hide(boolean seen, double d) {
        timer++;
        mob.turn(Mth.approachDegrees(mob.getYRot(), cover.toward.toYRot(), 25f));
        Vec3 v = prey.position().subtract(mob.position());
        double along = (v.x * cover.toward.getStepX() + v.z * cover.toward.getStepZ()) / Math.max(0.1, Math.hypot(v.x, v.z));
        if (along < 0.6 || !wall(cover.at, cover.toward)) {
            if (mob.tickCount % 5 == 0) {
                Cover c = find(d + 6, d + 10);
                if (c != null) go(c);
                else if (++fled > 8) reset();
            }
            return;
        }
        boolean peeking = mob.state() == UndeadEntity.PEEK_L || mob.state() == UndeadEntity.PEEK_R;
        if (seen) {
            if (peeking) mob.enter(cover.right ? UndeadEntity.HIDE_R : UndeadEntity.HIDE_L);
            laughOnce();
            return;
        }
        if (unseen < SAFE_TICKS) return;
        if (!peeking) {
            mob.enter(cover.right ? UndeadEntity.PEEK_R : UndeadEntity.PEEK_L);
            timer = 0;
            return;
        }
        if (timer < 14) return;
        if (whistle <= 0) {
            whistle = WHISTLE_TICKS;
            mob.say(UndeadSounds.WHISTLE, 130);
            summon();
        } else if (timer > ADVANCE_TICKS && mob.tickCount % 20 == 0 && d > KEEP + 3) {
            Cover c = find(d - 3, d - 3);
            if (c != null) go(c);
        }
    }

    private void laughOnce() {
        if (laughed) return;
        laughed = true;
        laugh();
    }

    private void laugh() {
        if (laugh > 0) return;
        laugh = LAUGH_PAUSE;
        mob.say(UndeadSounds.LAUGH, 100);
    }

    private boolean watched() {
        Vec3 eye = prey.getEyePosition(), look = prey.getViewVector(1f);
        Vec3 head = mob.position().add(0, 1.7, 0);
        if (look.dot(head.subtract(eye).normalize()) < LOOK_COS) return false;
        if (mode == Mode.COVER && (mob.state() == UndeadEntity.HIDE_L || mob.state() == UndeadEntity.HIDE_R)) return true;
        if (cover != null && mode == Mode.COVER) {
            Direction side = cover.right ? cover.toward.getClockWise() : cover.toward.getCounterClockWise();
            head = head.add(side.getStepX() * 0.6, 0, side.getStepZ() * 0.6);
        }
        return free(eye, head) || free(eye, mob.position().add(0, 1.0, 0));
    }

    private boolean free(Vec3 a, Vec3 b) {
        return mob.level().clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }

    private boolean wall(BlockPos at, Direction toward) {
        BlockPos w = at.relative(toward);
        return mob.solid(w) && mob.solid(w.above());
    }

    @Nullable
    private Cover find(double max, double score) {
        RandomSource r = mob.getRandom();
        Vec3 to = prey.position().subtract(mob.position());
        double base = Math.atan2(to.z, to.x), best = score;
        List<Cover> found = new ArrayList<>();
        for (int i = 0; i < 70; i++) {
            double a = base + (r.nextDouble() - 0.5) * (i < 45 ? 2.4 : 6.2), l = 1.5 + r.nextDouble() * 15;
            BlockPos p = ground(BlockPos.containing(mob.getX() + Math.cos(a) * l, mob.getY() + 3, mob.getZ() + Math.sin(a) * l), 8);
            if (p == null) continue;
            double dx = prey.getX() - p.getX() - 0.5, dz = prey.getZ() - p.getZ() - 0.5, d = Math.hypot(dx, dz);
            if (d < KEEP || d > max || d >= best) continue;
            Direction dir = Direction.getNearest(dx, 0, dz);
            if (Math.abs(dx * dir.getStepX() + dz * dir.getStepZ()) / d < 0.77 || !wall(p, dir)) continue;
            BlockPos w = p.relative(dir).above();
            boolean right = open(p, w, dir.getClockWise()), left = open(p, w, dir.getCounterClockWise());
            if (!right && !left) continue;
            double aside = dx * dir.getClockWise().getStepX() + dz * dir.getClockWise().getStepZ();
            found.add(new Cover(p, dir, right && (!left || (Math.abs(aside) > 0.5 ? aside > 0 : r.nextBoolean()))));
            best = d + 2;
        }
        Collections.reverse(found);
        for (int i = 0; i < Math.min(3, found.size()); i++) {
            Cover c = found.get(i);
            Path path = mob.getNavigation().createPath(c.at, 0);
            if (path != null && path.canReach()) return c;
        }
        return null;
    }

    private boolean open(BlockPos stand, BlockPos wall, Direction side) {
        return mob.empty(wall.relative(side)) && mob.empty(stand.above().relative(side));
    }

    @Nullable
    private BlockPos ground(BlockPos from, int down) {
        if (!mob.level().isLoaded(from)) return null;
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i < down; i++, p.move(Direction.DOWN)) if (mob.empty(p) && mob.empty(p.above()) && mob.solid(p.below())) return p.immutable();
        return null;
    }

    private void summon() {
        if (!(mob.level() instanceof ServerLevel sl)) return;
        int near = sl.getEntitiesOfClass(UndeadEntity.class, prey.getBoundingBox().inflate(48)).size();
        if (near >= NuclearConfig.value(NuclearConfig.UNDEAD_CAP) + 4) return;
        List<UndeadType> kinds = new ArrayList<>();
        boolean hot = UndeadSpawner.irradiated(sl, mob.blockPosition());
        for (UndeadType t : UndeadType.ALL) if (t != UndeadType.WHISTLER && (hot || t != UndeadType.MUTANT) && NuclearConfig.value(NuclearConfig.UNDEAD_WEIGHT.get(t)) > 0) kinds.add(t);
        RandomSource r = mob.getRandom();
        for (int n = 0; n < 2 && !kinds.isEmpty(); n++) {
            UndeadType t = kinds.remove(r.nextInt(kinds.size()));
            for (int i = 0; i < 30; i++) {
                double a = r.nextDouble() * Math.PI * 2, l = 3 + r.nextDouble() * 9;
                BlockPos p = ground(BlockPos.containing(mob.getX() + Math.cos(a) * l, mob.getY() + 3, mob.getZ() + Math.sin(a) * l), 8);
                if (p == null || p.distToCenterSqr(prey.position()) < 36) continue;
                UndeadEntity e = UndeadSpawner.spawn(sl, t, p, MobSpawnType.EVENT);
                if (e == null) continue;
                e.hunt(prey);
                break;
            }
        }
    }
}
