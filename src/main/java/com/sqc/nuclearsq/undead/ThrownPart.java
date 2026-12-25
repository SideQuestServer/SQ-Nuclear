package com.sqc.nuclearsq.undead;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class ThrownPart extends ThrowableProjectile {
    private static final EntityDataAccessor<Byte> PART = SynchedEntityData.defineId(ThrownPart.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(ThrownPart.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> LYING = SynchedEntityData.defineId(ThrownPart.class, EntityDataSerializers.BOOLEAN);
    private static final int LIE_TICKS = 200;

    private float damage = 3;
    private int lying;
    public float spin, spinO;

    public ThrownPart(EntityType<? extends ThrownPart> type, Level level) {
        super(type, level);
    }

    public ThrownPart(LivingEntity owner, int part, int variant, float damage) {
        super(UndeadRegistry.PART.get(), owner, owner.level());
        this.damage = damage;
        entityData.set(PART, (byte) part);
        entityData.set(VARIANT, (byte) variant);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PART, (byte) 0).define(VARIANT, (byte) 0).define(LYING, false);
    }

    public int part() {
        return entityData.get(PART);
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public boolean lying() {
        return entityData.get(LYING);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    public void tick() {
        spinO = spin;
        if (lying()) {
            baseTick();
            if (!level().isClientSide && ++lying > LIE_TICKS) discard();
            return;
        }
        spin += 0.65f;
        super.tick();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Entity e = hit.getEntity();
        if (level().isClientSide || e instanceof UndeadEntity) return;
        Entity owner = getOwner();
        e.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), damage);
        splash(12);
        setDeltaMovement(getDeltaMovement().multiply(-0.05, 0, -0.05));
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !(e instanceof UndeadEntity);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level().isClientSide) return;
        splash(6);
        if (hit.getDirection() == Direction.UP) {
            setDeltaMovement(Vec3.ZERO);
            setPos(hit.getLocation().add(0, 0.05, 0));
            entityData.set(LYING, true);
        } else {
            setPos(hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.2)));
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        }
        hasImpulse = true;
    }

    private void splash(int n) {
        if (level() instanceof ServerLevel sl) sl.sendParticles(UndeadRegistry.BLOOD.get(), getX(), getY() + 0.1, getZ(), n, 0.08, 0.05, 0.08, 0.08);
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 0.6f, 0.8f + random.nextFloat() * 0.3f);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Part", (byte) part());
        tag.putByte("Variant", (byte) variant());
        tag.putBoolean("Lying", lying());
        tag.putInt("Age", lying);
        tag.putFloat("Damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PART, tag.getByte("Part"));
        entityData.set(VARIANT, tag.getByte("Variant"));
        entityData.set(LYING, tag.getBoolean("Lying"));
        lying = tag.getInt("Age");
        damage = tag.getFloat("Damage");
    }
}
