package com.sqc.nuclearsq.undead;

import java.util.ArrayDeque;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class SpitProjectile extends ThrowableProjectile {
    private static final int WEAR = 6, TRAIL = 9;
    private float damage = 4;
    public final ArrayDeque<Vec3> trail = new ArrayDeque<>();

    public SpitProjectile(EntityType<? extends SpitProjectile> type, Level level) {
        super(type, level);
    }

    SpitProjectile(LivingEntity owner, float damage) {
        super(UndeadRegistry.SPIT.get(), owner, owner.level());
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.035;
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            trail.addFirst(position());
            if (trail.size() > TRAIL) trail.removeLast();
        }
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 2; i++) level().addParticle(UndeadRegistry.ACID.get(), getX(), getY(), getZ(), getDeltaMovement().x * 0.4 + random.nextGaussian() * 0.03, random.nextGaussian() * 0.03, getDeltaMovement().z * 0.4 + random.nextGaussian() * 0.03);
        } else if (tickCount > 80) discard();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !(e instanceof UndeadEntity) && !(e instanceof SeveredLimb);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) return;
        Vec3 at = hit.getLocation();
        level.sendParticles(UndeadRegistry.ACID.get(), at.x, at.y, at.z, 30, 0.12, 0.12, 0.12, 0.12);
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 1f, 0.6f);
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        Entity e = hit.getEntity();
        if (!e.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity l ? l : null), damage) || !(e instanceof LivingEntity l)) return;
        for (EquipmentSlot s : EquipmentSlot.values()) {
            ItemStack stack = l.getItemBySlot(s);
            if (s.isArmor() && !stack.isEmpty()) stack.hurtAndBreak(WEAR, l, s);
        }
        UndeadHazard.spawn(level(), UndeadHazard.STUCK, e.position(), 0, e);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!level().isClientSide && hit.getDirection() == Direction.UP) UndeadHazard.spawn(level(), UndeadHazard.PUDDLE, hit.getLocation().add(0, 0.01, 0), 1, null);
    }
}
