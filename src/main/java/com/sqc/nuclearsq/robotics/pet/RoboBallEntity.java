package com.sqc.nuclearsq.robotics.pet;

import javax.annotation.Nullable;

import org.joml.Quaternionf;

import com.sqc.nuclearsq.registry.ModSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class RoboBallEntity extends ItemEntity {
    public static final float SIZE = 0.375f;
    private static final double BOUNCE = 0.8, GRIP = 0.75, REST = 0.1, AIR = 0.98, STOP = 0.008;

    @Nullable private Vec3 next;
    @Nullable private ItemEntity origin;
    private int originAge;
    private final Quaternionf spin = new Quaternionf(), spinO = new Quaternionf();

    public RoboBallEntity(EntityType<? extends RoboBallEntity> type, Level level) {
        super(type, level);
    }

    public static RoboBallEntity of(ItemEntity from) {
        RoboBallEntity ball = new RoboBallEntity(RoboPetRegistry.BALL_ENTITY.get(), from.level());
        CompoundTag tag = from.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        ball.load(tag);
        ball.setUnlimitedLifetime();
        ball.origin = from;
        ball.originAge = from.getAge();
        return ball;
    }

    @Override
    public ItemEntity copy() {
        RoboBallEntity ball = new RoboBallEntity(RoboPetRegistry.BALL_ENTITY.get(), level());
        ball.setItem(getItem().copy());
        ball.copyPosition(this);
        ball.spin.set(spin);
        ball.spinO.set(spinO);
        return ball;
    }

    @Override
    public void tick() {
        if (origin != null) {
            boolean fake = origin.getAge() != originAge;
            origin = null;
            if (fake) {
                discard();
                return;
            }
        }
        if (onGround() && getDeltaMovement().y < 0) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
        else if (getDeltaMovement().y > 0) setOnGround(false);
        next = null;
        super.tick();
        if (isRemoved()) return;
        if (next != null) setDeltaMovement(next);
        if (level().isClientSide) roll(getX() - xo, getZ() - zo);
    }

    @Override
    public void move(MoverType type, Vec3 way) {
        boolean stuck = stuckSpeedMultiplier.lengthSqr() > 1e-7;
        super.move(type, way);
        if (type != MoverType.SELF || noPhysics || stuck || isRemoved()) return;
        Vec3 v = getDeltaMovement();
        double x = v.x == 0 ? -way.x * BOUNCE : v.x, y = v.y, z = v.z == 0 ? -way.z * BOUNCE : v.z;
        double hit = Math.max(v.x == 0 ? Math.abs(way.x) : 0, v.z == 0 ? Math.abs(way.z) : 0);
        if (verticalCollision && Math.abs(way.y) > REST) {
            y = Math.max(y, -way.y * BOUNCE);
            x *= GRIP;
            z *= GRIP;
            hit = Math.max(hit, Math.abs(way.y));
        }
        if (hit > REST) {
            hasImpulse = true;
            if (!level().isClientSide)
                level().playSound(null, getX(), getY(), getZ(), ModSounds.BALL_BOUNCE.get(), SoundSource.NEUTRAL, (float) Math.min(1, hit * 1.5), 0.9f + random.nextFloat() * 0.2f);
        }
        double drag = AIR;
        if (onGround() && !isInWater()) {
            BlockPos below = getBlockPosBelowThatAffectsMyMovement();
            drag = 0.887 + 0.105 * level().getBlockState(below).getFriction(level(), below, this);
            if (y <= 0 && x * x + z * z < STOP * STOP) x = z = 0;
        }
        next = new Vec3(x * drag, y * AIR, z * drag);
    }

    private void roll(double dx, double dz) {
        spinO.set(spin);
        double way = Math.sqrt(dx * dx + dz * dz);
        if (way > 1e-5) spin.premul(new Quaternionf().rotationAxis((float) (way * 2 / SIZE), (float) (dz / way), 0, (float) (-dx / way))).normalize();
    }

    public Quaternionf spin(float partialTick) {
        return spinO.slerp(spin, partialTick, new Quaternionf());
    }
}
