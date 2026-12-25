package com.sqc.nuclearsq.weapon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

public class ThrownWeapon extends AbstractArrow {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(ThrownWeapon.class, EntityDataSerializers.ITEM_STACK);
    private boolean spent;

    public ThrownWeapon(EntityType<? extends ThrownWeapon> type, Level level) {
        super(type, level);
    }

    ThrownWeapon(Player owner, ItemStack stack) {
        super(WeaponRegistry.THROWN.get(), owner, owner.level(), stack, null);
        entityData.set(ITEM, stack.copy());
        pickup = Pickup.ALLOWED;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ITEM, ItemStack.EMPTY);
    }

    public ItemStack shown() {
        return entityData.get(ITEM);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return WeaponItem.make(WeaponParts.EXAMPLES.get(2));
    }

    @Override
    protected EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return spent ? null : super.findHitEntity(from, to);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        spent = true;
        if (level().isClientSide) return;
        setDeltaMovement(getDeltaMovement().multiply(-0.02, -0.1, -0.02));
        if (!(hit.getEntity() instanceof LivingEntity e) || getOwner() instanceof Player p && NeoForge.EVENT_BUS.post(new AttackEntityEvent(p, e)).isCanceled()) return;
        WeaponSkills.spear(this, getOwner() instanceof LivingEntity l ? l : null, e, WeaponItem.parts(shown()));
        playSound(SoundEvents.TRIDENT_HIT, 1f, 0.9f);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    protected void tickDespawn() {
        if (pickup != Pickup.ALLOWED) super.tickDespawn();
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ITEM, getPickupItemStackOrigin().copy());
        spent = tag.getBoolean("Spent");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Spent", spent);
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }
}
