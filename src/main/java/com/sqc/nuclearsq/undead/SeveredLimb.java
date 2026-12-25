package com.sqc.nuclearsq.undead;

import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SeveredLimb extends Monster {
    public static final int LIFE = 600, WAKE = 25, MAX_ON_PLAYER = 2, JUMPS = 3;
    public static final double SLOW = 0.35, SPEED = 1.1;
    private static final double SIGHT = 16;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> PART = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.INT);

    @Nullable private Player close;
    private int slot, jumps, pause, held;
    public float phase, phaseO;
    public boolean landed;

    public SeveredLimb(EntityType<? extends SeveredLimb> type, Level level) {
        super(type, level);
        xpReward = 0;
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.MOVEMENT_SPEED, UndeadType.speed(SPEED)).add(Attributes.FOLLOW_RANGE, SIGHT);
    }

    void of(UndeadType kind, int variant, int limb) {
        entityData.set(KIND, (byte) kind.ordinal());
        entityData.set(PART, (byte) (variant << 3 | limb));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, (byte) 0).define(PART, (byte) 0).define(HOST, 0);
    }

    public UndeadType kind() {
        return UndeadType.ALL[Mth.clamp(entityData.get(KIND), 0, UndeadType.ALL.length - 1)];
    }

    public int variant() {
        return entityData.get(PART) >> 3 & 3;
    }

    public int limb() {
        return entityData.get(PART) & 7;
    }

    public boolean arm() {
        return limb() <= UndeadBody.ARM_R;
    }

    @Nullable
    public Player host() {
        int id = entityData.get(HOST);
        return id != 0 && level().getEntity(id) instanceof Player p ? p : null;
    }

    private static ResourceLocation slow(int slot) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "undead_arm_" + slot);
    }

    private List<SeveredLimb> on(Player p) {
        return level().getEntitiesOfClass(SeveredLimb.class, p.getBoundingBox().inflate(2), l -> l != this && l.isAlive() && l.host() == p);
    }

    void cling(Player p) {
        List<SeveredLimb> others = on(p);
        if (others.size() >= MAX_ON_PLAYER) return;
        slot = others.stream().anyMatch(l -> l.slot == 0) ? 1 : 0;
        entityData.set(HOST, p.getId());
        jumps = 0;
        held = 0;
        p.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(slow(slot), -SLOW, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        playSound(SoundEvents.SLIME_BLOCK_PLACE, 0.8f, 0.7f);
    }

    void letGo() {
        Player p = host();
        entityData.set(HOST, 0);
        if (p != null) p.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(slow(slot));
    }

    void shake(Player p) {
        if (host() != p || ++jumps < JUMPS) return;
        letGo();
        pause = 40;
        Vec3 off = position().subtract(p.position()).multiply(1, 0, 1).normalize();
        setDeltaMovement(off.x * 0.3, 0.25, off.z * 0.3);
        hasImpulse = true;
    }

    @Override
    public void tick() {
        super.tick();
        landed |= onGround();
        Player p = host();
        if (p != null) hang(p);
        phaseO = phase;
        phase += (float) (Math.hypot(getX() - xo, getZ() - zo) / 0.3);
        if (!level().isClientSide && tickCount > LIFE) {
            spawnAnim();
            discard();
        }
    }

    private void hang(Player p) {
        float a = (p.yBodyRot + (entityData.get(HOST) + getId()) % 2 * 60 - 30) * Mth.DEG_TO_RAD;
        double x = p.getX() - Mth.sin(a) * 0.52, z = p.getZ() + Mth.cos(a) * 0.52;
        setDeltaMovement(Vec3.ZERO);
        setPos(x, p.getY(), z);
        float yaw = (float) (Mth.atan2(p.getZ() - z, p.getX() - x) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!arm()) return;
        Player p = host();
        if (entityData.get(HOST) != 0) {
            if (p == null || !UndeadEntity.prey(p) || p.level() != level()) letGo();
            else if (++held % 40 == 0) p.hurt(damageSources().mobAttack(this), 1);
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        if (tickCount % 5 == 0) close = null;
        else if (close != null) getMoveControl().setWantedPosition(close.getX(), close.getY(), close.getZ(), 1);
        if (tickCount < WAKE || tickCount % 5 != 0) return;
        Player best = null;
        double d = SIGHT * SIGHT;
        for (Player q : level().players()) {
            if (!UndeadEntity.prey(q) || q.distanceToSqr(this) >= d) continue;
            d = q.distanceToSqr(this);
            best = q;
        }
        if (best == null) {
            getNavigation().stop();
            return;
        }
        if (d < 0.75 && Math.abs(best.getY() - getY()) < 1) cling(best);
        else if (d < 6 && hasLineOfSight(best)) {
            getNavigation().stop();
            close = best;
        } else getNavigation().moveTo(best, 1);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide) letGo();
        super.remove(reason);
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) letGo();
        super.die(source);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Kind", kind().id);
        tag.putByte("Part", entityData.get(PART));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        for (UndeadType t : UndeadType.ALL) if (t.id.equals(tag.getString("Kind"))) of(t, tag.getByte("Part") >> 3 & 3, tag.getByte("Part") & 7);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {
    }

    @Override
    public void jumpFromGround() {
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_BLOCK_BREAK;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
