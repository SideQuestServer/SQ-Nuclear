package com.sqc.nuclearsq.undead;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class TreeBrain {
    private static final double TRIGGER = 3.2, CLIMB_SPEED = 0.095, GRAVITY = 0.08;
    private static final int DUCK_TICKS = 8, LAND_TICKS = 7, APE_TICKS = 48, HANG_TICKS = 88, SETTLE_TICKS = 300;
    private static final int[] APE_HITS = {15, 25, 31};

    record Perch(BlockPos foot, BlockPos seat, Direction trunk) {}

    private final UndeadEntity mob;
    @Nullable private Perch perch;
    private int calm;

    TreeBrain(UndeadEntity mob) {
        this.mob = mob;
    }

    @Nullable
    static Perch find(LevelReader level, BlockPos around, int radius) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        Perch best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double d = dx * dx + dz * dz;
            if (d > radius * radius || d >= bestD) continue;
            for (int dy = 3; dy >= -4; dy--) {
                p.set(around.getX() + dx, around.getY() + dy, around.getZ() + dz);
                if (!level.hasChunkAt(p) || !level.getBlockState(p).is(BlockTags.LOGS) || level.getBlockState(p.below()).is(BlockTags.LOGS)) continue;
                Perch q = side(level, p.immutable());
                if (q == null) continue;
                best = q;
                bestD = d;
                break;
            }
        }
        return best;
    }

    @Nullable
    private static Perch side(LevelReader level, BlockPos root) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos foot = root.relative(d);
            if (!level.getBlockState(foot.below()).isCollisionShapeFullBlock(level, foot.below())) continue;
            for (int h = 0; h < 24; h++) {
                BlockPos c = foot.above(h);
                BlockState s = level.getBlockState(c);
                if (s.is(BlockTags.LEAVES)) {
                    if (h < 3 || !level.getBlockState(root.above(h)).is(BlockTags.LOGS)) break;
                    if (!soft(level, c.above()) || !soft(level, c.above(2))) break;
                    return new Perch(foot, c.above(), d.getOpposite());
                }
                if (!s.getCollisionShape(level, c).isEmpty() || !level.getBlockState(root.above(h)).is(BlockTags.LOGS)) break;
            }
        }
        return null;
    }

    private static boolean soft(LevelReader level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.is(BlockTags.LEAVES) || s.getCollisionShape(level, p).isEmpty();
    }

    boolean homing() {
        return calm > SETTLE_TICKS && perch != null;
    }

    void settle() {
        perch = find(mob.level(), mob.blockPosition(), 8);
        if (perch != null) sit();
    }

    private void sit() {
        mob.setNoGravity(true);
        mob.noPhysics = true;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setPos(Vec3.atBottomCenterOf(perch.seat));
        mob.enter(UndeadEntity.LURK);
    }

    void startle(Player by) {
        mob.setTarget(by);
        leap(by);
    }

    private void leap(@Nullable LivingEntity to) {
        mob.setNoGravity(false);
        mob.noPhysics = true;
        double fall = Math.max(1, to == null ? 4 : mob.getY() - to.getY()), t = Math.sqrt(2 * fall / GRAVITY) + 4;
        Vec3 v = to == null ? Vec3.ZERO : to.position().subtract(mob.position());
        double l = Math.hypot(v.x, v.z), k = l < 0.01 ? 0 : Math.max(0, l - 0.7) / l / t * 1.35;
        mob.setDeltaMovement(v.x * k, 0.18, v.z * k);
        mob.hasImpulse = true;
        mob.enter(UndeadEntity.FLY);
    }

    boolean tick() {
        LivingEntity t = mob.getTarget();
        switch (mob.state()) {
            case UndeadEntity.LURK -> {
                mob.setDeltaMovement(Vec3.ZERO);
                if (perch == null || !mob.level().getBlockState(perch.seat.below()).is(BlockTags.LEAVES)) {
                    leap(null);
                    return true;
                }
                if (mob.tickCount % 2 != 0) return true;
                Player p = mob.nearest(16);
                if (p == null) return true;
                aim(p, 12f);
                double dx = p.getX() - mob.getX(), dz = p.getZ() - mob.getZ(), h = mob.getY() - p.getY();
                if (h > 1.5 && h < 20 && dx * dx + dz * dz < TRIGGER * TRIGGER) {
                    mob.setTarget(p);
                    mob.enter(UndeadEntity.DUCK);
                    mob.say(UndeadSounds.GROAN, 60);
                }
            }
            case UndeadEntity.DUCK -> {
                mob.setDeltaMovement(Vec3.ZERO);
                if (t != null) aim(t, 40f);
                if (mob.stateTicks >= DUCK_TICKS) leap(t);
            }
            case UndeadEntity.FLY -> {
                if (mob.noPhysics && (mob.stateTicks > 3 && mob.level().noCollision(mob) || perch != null && mob.getY() < perch.seat.getY() - 1.5 || mob.stateTicks > 30)) mob.noPhysics = false;
                if (!mob.noPhysics && (mob.onGround() || mob.isInWater()) || mob.stateTicks > 100) {
                    mob.noPhysics = false;
                    mob.enter(UndeadEntity.LAND);
                }
            }
            case UndeadEntity.LAND -> {
                if (mob.stateTicks >= LAND_TICKS) mob.enter(t == null ? UndeadEntity.NORMAL : UndeadEntity.APE);
            }
            case UndeadEntity.APE -> {
                if (t != null) aim(t, 10f);
                for (int h : APE_HITS) if (mob.stateTicks == h) mob.strike(1.4);
                if (mob.stateTicks >= APE_TICKS) mob.enter(UndeadEntity.NORMAL);
            }
            case UndeadEntity.CLIMB -> climb();
            case UndeadEntity.HANG -> {
                mob.setDeltaMovement(Vec3.ZERO);
                if (mob.stateTicks >= HANG_TICKS) sit();
            }
            default -> {
                calm(t);
                return false;
            }
        }
        return true;
    }

    private void calm(@Nullable LivingEntity t) {
        if (t != null) {
            calm = 0;
            return;
        }
        if (++calm < SETTLE_TICKS) return;
        if (calm == SETTLE_TICKS) perch = find(mob.level(), mob.blockPosition(), 12);
        if (perch == null || calm > SETTLE_TICKS * 3) {
            calm = 0;
            return;
        }
        Vec3 to = Vec3.atBottomCenterOf(perch.foot);
        double dx = to.x - mob.getX(), dz = to.z - mob.getZ(), d = dx * dx + dz * dz;
        if (d < 0.04 && Math.abs(to.y - mob.getY()) < 0.6) {
            mob.setPos(to);
            mob.turn(perch.trunk.toYRot());
            mob.setNoGravity(true);
            mob.noPhysics = true;
            mob.enter(UndeadEntity.CLIMB);
            calm = 0;
        } else if (d < 1.5) {
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(to.x, to.y, to.z, 0.6);
        } else if (calm % 20 == 0) mob.getNavigation().moveTo(to.x, to.y, to.z, 0, 0.6);
    }

    private void climb() {
        mob.setYRot(perch.trunk.toYRot());
        mob.setYBodyRot(mob.getYRot());
        double top = perch.seat.getY() - 2.1;
        if (mob.getY() >= top || mob.stateTicks > 400) {
            mob.setDeltaMovement(Vec3.ZERO);
            if (mob.getY() < perch.seat.getY() - 3 || !mob.level().getBlockState(perch.seat.below()).is(BlockTags.LEAVES)) leap(null);
            else mob.enter(UndeadEntity.HANG);
            return;
        }
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setPos(mob.getX(), Math.min(top, mob.getY() + CLIMB_SPEED), mob.getZ());
    }

    private void aim(LivingEntity at, float step) {
        float yaw = (float) (Mth.atan2(at.getZ() - mob.getZ(), at.getX() - mob.getX()) * Mth.RAD_TO_DEG) - 90f;
        mob.turn(Mth.approachDegrees(mob.getYRot(), yaw, step));
    }

    void save(CompoundTag tag) {
        if (perch == null) return;
        tag.put("Foot", NbtUtils.writeBlockPos(perch.foot));
        tag.put("Seat", NbtUtils.writeBlockPos(perch.seat));
        tag.putByte("Trunk", (byte) perch.trunk.get3DDataValue());
    }

    void load(CompoundTag tag) {
        BlockPos foot = NbtUtils.readBlockPos(tag, "Foot").orElse(null), seat = NbtUtils.readBlockPos(tag, "Seat").orElse(null);
        perch = foot == null || seat == null ? null : new Perch(foot, seat, Direction.from3DDataValue(tag.getByte("Trunk")));
        boolean up = mob.state() == UndeadEntity.LURK;
        mob.setNoGravity(up);
        mob.noPhysics = up;
    }
}
