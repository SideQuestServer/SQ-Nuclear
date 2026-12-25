package com.sqc.nuclearsq.undead;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.radiation.RadiationManager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class UndeadHazard extends Entity {
    public static final int CLOUD = 0, PUDDLE = 1, STUCK = 2;
    public static final int[] LIFE = {160, 80, 60};
    public static final float CLOUD_RADIUS = 2.6f, PUDDLE_RADIUS = 0.9f;
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(UndeadHazard.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(UndeadHazard.class, EntityDataSerializers.INT);

    private float damage;

    public UndeadHazard(EntityType<? extends UndeadHazard> type, Level level) {
        super(type, level);
    }

    static void spawn(Level level, int kind, Vec3 at, float damage, @javax.annotation.Nullable Entity host) {
        UndeadHazard h = UndeadRegistry.HAZARD.get().create(level);
        if (h == null) return;
        h.entityData.set(KIND, (byte) kind);
        if (host != null) h.entityData.set(HOST, host.getId());
        h.damage = damage;
        h.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0);
        level.addFreshEntity(h);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0).define(HOST, 0);
    }

    public int kind() {
        return Math.min(2, entityData.get(KIND));
    }

    @Override
    public void tick() {
        super.tick();
        int kind = kind();
        Entity host = kind == STUCK ? level().getEntity(entityData.get(HOST)) : null;
        if (host != null) setPos(host.position());
        if (level().isClientSide) {
            particles(kind, host);
            return;
        }
        if (tickCount > LIFE[kind] || kind == STUCK && (host == null || !host.isAlive())) {
            discard();
            return;
        }
        if (tickCount % 10 != 0 || kind == STUCK) return;
        double r = kind == CLOUD ? CLOUD_RADIUS : PUDDLE_RADIUS;
        for (Player p : level().players()) {
            double dx = p.getX() - getX(), dz = p.getZ() - getZ(), dy = p.getY() - getY();
            if (!UndeadEntity.prey(p) || dx * dx + dz * dz > r * r || dy < -1.5 || dy > (kind == CLOUD ? 2.5 : 0.4)) continue;
            if (kind == PUDDLE) p.hurt(damageSources().source(net.minecraft.world.damagesource.DamageTypes.MAGIC), damage);
            else if (NuclearConfig.radiationEnabled()) RadiationManager.breatheLeak(p);
        }
    }

    private void particles(int kind, @javax.annotation.Nullable Entity host) {
        if (kind == CLOUD) {
            if (tickCount > LIFE[CLOUD] - 30) return;
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * CLOUD_RADIUS;
                level().addParticle(UndeadRegistry.GAS.get(), getX() + Math.cos(a) * r, getY() + 0.2 + random.nextDouble() * 1.4, getZ() + Math.sin(a) * r, 0, 0.004, 0);
            }
        } else if (kind == PUDDLE) {
            if (random.nextInt(6) == 0) level().addParticle(UndeadRegistry.GAS.get(), getX() + random.nextGaussian() * 0.35, getY() + 0.1, getZ() + random.nextGaussian() * 0.35, 0, 0.012, -1);
        } else if (host != null) {
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = host.getBbWidth() * 0.55;
                level().addParticle(UndeadRegistry.ACID.get(), host.getX() + Math.cos(a) * r, host.getY() + host.getBbHeight() * (0.3 + random.nextDouble() * 0.55), host.getZ() + Math.sin(a) * r, 0, 0, 0);
            }
        }
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
