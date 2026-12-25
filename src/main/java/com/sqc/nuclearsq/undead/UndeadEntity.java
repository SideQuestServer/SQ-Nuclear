package com.sqc.nuclearsq.undead;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.radiation.Contamination;
import com.sqc.nuclearsq.radiation.HazmatArmorItem;
import com.sqc.nuclearsq.radiation.RadiationValues;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class UndeadEntity extends Monster {
    public static final int NORMAL = 0, PLAYDEAD = 1, RISE = 2, COWER = 3, NOTICE = 4, PEEK_L = 5, PEEK_R = 6, HIDE_L = 7, HIDE_R = 8, LURK = 9, DUCK = 10,
            FLY = 11, LAND = 12, APE = 13, CLIMB = 14, HANG = 15, BURIED = 16, EMERGE = 17, SINK = 18, THROW = 19, FALL = 20,
            SWELL = 21, SLAM = 22, LEAK = 23, SPIT = 24, SLEEP = 25, WAKE = 26, STAND = 27, GRAB = 28, HOLD = 29, RELEASE = 30;
    public static final int PARTS = 10, NOTICE_TICKS = 18, RISE_TICKS = 24, DIG_TICKS = 81, THROW_TICKS = 47, THROW_RIP = 15, THROW_LAUNCH = 29, THROW_CYCLE = 48, FALL_TICKS = 24;
    private static final int THROW_RANGE = 15, SIGHT = 35, HEAR = 16, HEADLESS_SENSE = 6, WAKE_CRAWLER = 6, WAKE_BURROWER = 5;
    private static final ResourceLocation SQUEEZE = ResourceLocation.fromNamespaceAndPath("nuclearsq", "squeeze");

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> LOST = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> CUT = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.BYTE);
    private static final int BROKEN = 1 << 6;
    public static final int TUMBLE_TICKS = 34;
    private static final EntityDataAccessor<Integer> TUMBLE = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SWING = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VOICE = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SQUEEZED = SynchedEntityData.defineId(UndeadEntity.class, EntityDataSerializers.BOOLEAN);

    public final UndeadType kind;
    @Nullable private final WhistlerBrain whistler;
    @Nullable private final TreeBrain tree;
    @Nullable public final LeaderBrain leader;
    private final UndeadPowers powers = new UndeadPowers(this);
    final UndeadBody body = new UndeadBody(this);
    public final UndeadHerd herd = new UndeadHerd(this);
    int stateTicks;
    private int swingHit, swingPause, voicePause, idle, throwPause, silent, attack = -1, attackTime = -1, lastAttack = -1;
    @Nullable private BlockPos corner;
    private final Map<List<UndeadSounds.Voice>, List<UndeadSounds.Voice>> unused = new HashMap<>();

    public int stateStart, swingStart = -1000, voiceStart = -1000, tumbleStart = -1000;
    private int stunned;
    @Nullable public Object visual;
    public int woundTicks;
    public float woundX, woundY, woundZ;

    public UndeadEntity(EntityType<? extends UndeadEntity> type, Level level, UndeadType kind) {
        super(type, level);
        this.kind = kind;
        this.whistler = kind == UndeadType.WHISTLER ? new WhistlerBrain(this) : null;
        this.tree = kind == UndeadType.TREE_LURKER ? new TreeBrain(this) : null;
        this.leader = kind == UndeadType.LEADER ? new LeaderBrain(this) : null;
        this.xpReward = kind == UndeadType.COLOSSUS || kind == UndeadType.LEADER ? 20 : 5;
        this.voicePause = 40 + random.nextInt(80);
        if (kind.low()) getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
        applySpeed();
        refreshDimensions();
        goalSelector.addGoal(0, new FloatGoal(this));
        if (leader != null && getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        }
        goalSelector.addGoal(2, new Hunt());
        goalSelector.addGoal(4, herd);
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, Math.sqrt(kind.wander / kind.hunt), kind == UndeadType.CLICKER ? 0.004f : 0.001f) {
            @Override
            public boolean canUse() {
                return strolls() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return strolls() && super.canContinueToUse();
            }
        });
        if (kind != UndeadType.CLICKER && kind != UndeadType.HEADLESS) {
            goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f) {
                @Override
                public boolean canUse() {
                    return free() && super.canUse();
                }
            });
            goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
                @Override
                public boolean canUse() {
                    return free() && super.canUse();
                }
            });
        }
    }

    public static AttributeSupplier.Builder attributes(UndeadType t) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, t.health).add(Attributes.ATTACK_DAMAGE, t.damage)
                .add(Attributes.MOVEMENT_SPEED, UndeadType.speed(t.hunt)).add(Attributes.FOLLOW_RANGE, t == UndeadType.WHISTLER ? 50 : SIGHT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0).define(VARIANT, (byte) 0).define(LOST, (byte) 0).define(CUT, (byte) 0).define(SWING, 0).define(VOICE, 0).define(SQUEEZED, false).define(TUMBLE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key)) {
            stateStart = tickCount;
            blocksBuilding = state() != BURIED;
            refreshDimensions();
        } else if (LOST.equals(key) || CUT.equals(key)) {
            refreshDimensions();
        } else if (SWING.equals(key)) {
            swingStart = tickCount;
        } else if (TUMBLE.equals(key)) {
            tumbleStart = entityData.get(TUMBLE) > 0 && tickCount > 1 ? tickCount : -1000;
        } else if (VOICE.equals(key)) {
            voiceStart = tickCount;
        }
    }

    public int state() {
        return entityData.get(STATE);
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public int lost() {
        return entityData.get(LOST);
    }

    public int cuts() {
        return entityData.get(CUT);
    }

    public boolean has(int limb) {
        return (cuts() >> limb & 1) == 0 && UndeadBody.grown(kind, variant(), limb);
    }

    public boolean legless() {
        return (cuts() & (1 << UndeadBody.LEG_L | 1 << UndeadBody.LEG_R | BROKEN)) != 0;
    }

    public int limbAt(DamageSource source) {
        return body.limb(source);
    }

    public void wound(int limb, float amount, DamageSource source) {
        body.hit(limb, amount, source);
    }

    public boolean stagger(int ticks) {
        if (state() != NORMAL || kind == UndeadType.COLOSSUS) return false;
        stopAttack();
        getNavigation().stop();
        stunned = Math.max(stunned, ticks);
        return true;
    }

    public boolean knockOver() {
        if (crawling() || downTicks() > 0 || !stagger(TUMBLE_TICKS)) return false;
        entityData.set(TUMBLE, entityData.get(TUMBLE) + 1);
        return true;
    }

    public int downTicks() {
        return Math.max(0, TUMBLE_TICKS - (tickCount - tumbleStart));
    }

    public void breakLegs(float damage) {
        if (crawling() || damage < getMaxHealth() * 0.3f || kind == UndeadType.COLOSSUS || !has(UndeadBody.LEG_L) && !has(UndeadBody.LEG_R)) return;
        entityData.set(CUT, (byte) (cuts() | BROKEN));
        fallen();
        playSound(net.minecraft.sounds.SoundEvents.TURTLE_EGG_CRACK, 1f, 0.5f);
    }

    void cut(int limb) {
        entityData.set(CUT, (byte) (cuts() | 1 << limb));
        stopAttack();
        if (limb == UndeadBody.LEG_L || limb == UndeadBody.LEG_R) fallen();
        else applySpeed();
    }

    private void fallen() {
        stopAttack();
        if (isAlive()) {
            if (state() == HOLD) powers.release();
            if (state() != LEAK) enter(NORMAL);
        }
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
        applySpeed();
    }

    @Override
    protected boolean isImmobile() {
        return stunned > 0 || super.isImmobile();
    }

    int attackTime() {
        return attackTime;
    }

    void shake(Player p) {
        powers.shake(p);
    }

    public int swing() {
        return entityData.get(SWING);
    }

    public int voice() {
        return entityData.get(VOICE) & 0xFF;
    }

    public float trait(int i) {
        return (Mth.murmurHash3Mixer(getUUID().hashCode() + i * 0x9E3779B9) >>> 8) / (float) (1 << 24);
    }

    public float pitch() {
        return whistler != null ? 1 : 0.94f + 0.12f * trait(9);
    }

    public boolean squeezed() {
        return entityData.get(SQUEEZED);
    }

    public boolean crawling() {
        return kind.low() || kind == UndeadType.THROWER && lost() >= PARTS || legless();
    }

    boolean free() {
        return state() == NORMAL;
    }

    boolean dormant() {
        return state() == PLAYDEAD || state() == BURIED || state() == SLEEP;
    }

    boolean herds() {
        return whistler == null && tree == null;
    }

    boolean hears() {
        return herds() && (has(UndeadBody.HEAD) || kind.spareHead(variant()));
    }

    void leaveCorner() {
        corner = null;
    }

    boolean strolls() {
        return free() && getTarget() == null && corner == null && !(leader != null && leader.busy()) && (whistler == null || !whistler.running()) && (tree == null || !tree.homing());
    }

    void enter(int state) {
        stateTicks = 0;
        entityData.set(STATE, (byte) state);
        if (state != NORMAL) getNavigation().stop();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (kind == null) return super.getDefaultDimensions(pose);
        if (kind == UndeadType.THROWER && lost() >= PARTS || legless()) return EntityDimensions.scalable(0.8f, 0.8f).withEyeHeight(0.5f);
        if (state() == COWER || state() == SLEEP || state() == WAKE) return EntityDimensions.scalable(0.7f, 1.1f).withEyeHeight(0.9f);
        return super.getDefaultDimensions(pose);
    }

    void applySpeed() {
        double bps = kind == UndeadType.THROWER && lost() >= PARTS ? 1.6 : kind.huntSpeed(variant());
        if (legless()) bps = has(UndeadBody.ARM_L) || has(UndeadBody.ARM_R) ? Math.min(1.6, bps * 0.5) : 0.15;
        if (kind != UndeadType.CLICKER) bps *= 0.9 + 0.2 * trait(8);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(UndeadType.speed(bps * NuclearConfig.undeadSpeed()));
    }

    private void applyConfig() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(NuclearConfig.undeadHealth(kind));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(NuclearConfig.undeadDamage(kind));
        setHealth(getMaxHealth());
    }

    @Nullable
    @Override
    @SuppressWarnings("deprecation")
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        entityData.set(VARIANT, (byte) random.nextInt(4));
        applyConfig();
        applySpeed();
        if (kind == UndeadType.MUTANT && variant() == 0) getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        if (kind == UndeadType.COLOSSUS) getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
        if (reason != MobSpawnType.EVENT) powers.settle();
        if (kind == UndeadType.CRAWLER) enter(PLAYDEAD);
        if (kind == UndeadType.BURROWER && canDig()) enter(BURIED);
        if (tree != null && reason != MobSpawnType.EVENT) tree.settle();
        if (kind == UndeadType.CLICKER && random.nextInt(3) == 0) corner = findCorner();
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public MobCategory getClassification(boolean forSpawnCount) {
        return forSpawnCount ? MobCategory.MISC : super.getClassification(false);
    }

    public void hunt(Player p) {
        if (state() == PLAYDEAD) enter(RISE);
        else if (state() == BURIED) enter(EMERGE);
        else if (state() == SLEEP) enter(STAND);
        setTarget(p);
    }

    void spot(Player p) {
        hunt(p);
        if (herd.call(p)) say(throat(), 90);
    }

    static boolean prey(@Nullable Entity e) {
        return e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    @Nullable
    Player nearest(double range) {
        Player best = null;
        double d = range * range;
        for (Player p : level().players()) {
            double q = p.distanceToSqr(this);
            if (q <= d && prey(p)) {
                d = q;
                best = p;
            }
        }
        return best;
    }

    static boolean loud(Player p) {
        if (p.isShiftKeyDown() && !p.swinging) return false;
        return p.isSprinting() || p.swinging || p.getKnownMovement().horizontalDistanceSqr() > 4e-4 || !p.onGround();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        if (swingPause > 0) swingPause--;
        if (throwPause > 0) throwPause--;
        if (swingHit > 0 && --swingHit == 0) strike(1.3);
        fight();
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t instanceof Player && !prey(t))) setTarget(null);
        if (whistler != null && !legless()) whistler.tick();
        else if (tree != null && !legless() && tree.tick()) return;
        else if (kind == UndeadType.CLICKER) clicker();
        else sense();
        if (tree == null) powers.tick();
        if (leader != null) leader.tick();
        machine();
        squeeze();
        talk();
    }

    private void sense() {
        if (tickCount % 5 != 0 || !free()) return;
        LivingEntity t = getTarget();
        if (kind == UndeadType.HEADLESS) {
            if (t == null) {
                Player p = nearest(HEADLESS_SENSE);
                if (p != null && !p.isShiftKeyDown()) setTarget(p);
            } else if (t.isShiftKeyDown() || distanceToSqr(t) > SIGHT * SIGHT) setTarget(null);
            return;
        }
        if (t == null) {
            Player p = nearest(SIGHT);
            if (p != null && (hasLineOfSight(p) || distanceToSqr(p) < (kind == UndeadType.MUTANT && variant() == 2 ? 144 : 9))) spot(p);
        } else if (distanceToSqr(t) > SIGHT * SIGHT * 1.6) setTarget(null);
    }

    private void clicker() {
        LivingEntity t = getTarget();
        if (t != null) {
            if (t instanceof Player p && loud(p) && distanceToSqr(p) < HEAR * HEAR * 2) silent = 0;
            else if (++silent > 120) setTarget(null);
            return;
        }
        silent = 0;
        if (tickCount % 4 == 0 && (free() || state() == COWER)) {
            Player p = nearest(HEAR);
            if (p != null && (loud(p) || distanceToSqr(p) < 1.7)) {
                setTarget(p);
                corner = null;
                enter(NOTICE);
                herd.call(p);
                say(UndeadSounds.ATTACK, 200);
                return;
            }
        }
        if (!free()) return;
        if (corner == null) {
            if (tickCount % 600 == 0 && random.nextInt(4) == 0) corner = findCorner();
            return;
        }
        if (position().distanceToSqr(Vec3.atBottomCenterOf(corner)) < 0.2) {
            face(corner);
            enter(COWER);
            corner = null;
        } else if (tickCount % 20 == 0 && !getNavigation().moveTo(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5, 0, 0.3)) corner = null;
    }

    private void face(BlockPos at) {
        Vec3 out = Vec3.ZERO;
        for (Direction d : Direction.Plane.HORIZONTAL) if (solid(at.relative(d))) out = out.subtract(Vec3.atLowerCornerOf(d.getNormal()));
        if (out.lengthSqr() > 0.1) turn((float) (Mth.atan2(out.z, out.x) * Mth.RAD_TO_DEG) - 90f);
        setPos(at.getX() + 0.5, getY(), at.getZ() + 0.5);
    }

    void turn(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    boolean solid(BlockPos p) {
        return level().getBlockState(p).isCollisionShapeFullBlock(level(), p);
    }

    boolean empty(BlockPos p) {
        BlockState s = level().getBlockState(p);
        return s.getCollisionShape(level(), p).isEmpty() && s.getFluidState().isEmpty();
    }

    @Nullable
    private BlockPos findCorner() {
        for (BlockPos p : BlockPos.withinManhattan(blockPosition(), 8, 1, 8)) {
            if (!empty(p) || !empty(p.above()) || !solid(p.below())) continue;
            boolean ns = solid(p.north()) != solid(p.south()), ew = solid(p.east()) != solid(p.west());
            if (ns && ew) return p.immutable();
        }
        return null;
    }

    boolean canDig() {
        BlockState s = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(com.sqc.nuclearsq.registry.CatalogRegistry.FALLOUT.get());
    }

    private void machine() {
        switch (state()) {
            case PLAYDEAD -> {
                if (tickCount % 5 == 0) {
                    Player p = nearest(WAKE_CRAWLER);
                    if (p != null) spot(p);
                }
            }
            case RISE -> done(RISE_TICKS);
            case NOTICE -> {
                if (getTarget() != null) getLookControl().setLookAt(getTarget());
                done(NOTICE_TICKS);
            }
            case BURIED -> {
                if (tickCount % 5 == 0) {
                    Player p = nearest(WAKE_BURROWER);
                    if (p != null) {
                        turn((float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90f);
                        spot(p);
                    }
                }
            }
            case EMERGE, SINK -> {
                if (stateTicks % 3 == 0 && stateTicks < 60) crumbs(getBlockPosBelowThatAffectsMyMovement(), getY() + 0.05, 5);
                if (stateTicks == 6) say(UndeadSounds.GROAN, 90);
                if (stateTicks >= DIG_TICKS) enter(state() == SINK ? BURIED : NORMAL);
            }
            case THROW -> {
                LivingEntity t = getTarget();
                if (t != null) getLookControl().setLookAt(t, 30f, 30f);
                if (stateTicks == THROW_LAUNCH) launch(t);
                if (stateTicks >= THROW_TICKS) {
                    entityData.set(LOST, (byte) (lost() + 1));
                    enter(lost() >= PARTS ? FALL : NORMAL);
                    applySpeed();
                    if (lost() >= PARTS) getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
                }
            }
            case FALL -> done(FALL_TICKS);
            default -> { }
        }
        if (!free() || getTarget() != null) idle = 0;
        else if (++idle > 500) {
            idle = 0;
            if (kind == UndeadType.CRAWLER && nearest(12) == null) enter(PLAYDEAD);
            if (kind == UndeadType.BURROWER && canDig() && nearest(12) == null) enter(SINK);
        }
    }

    private void done(int ticks) {
        if (stateTicks >= ticks) enter(NORMAL);
    }

    private void crumbs(BlockPos of, double y, int n) {
        if (!(level() instanceof ServerLevel sl)) return;
        BlockState s = sl.getBlockState(of);
        if (s.isAir()) return;
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), getX(), y, getZ(), n, 0.3, 0.05, 0.3, 0.05);
        if (stateTicks % 9 == 0) playSound(s.getSoundType(sl, of, this).getHitSound(), 0.5f, 0.8f);
    }

    private void squeeze() {
        if (kind != UndeadType.CRAWLER || tickCount % 4 != 0) return;
        BlockPos up = BlockPos.containing(getX(), getY() + 1.01, getZ());
        boolean now = free() && !empty(up);
        if (now && getDeltaMovement().horizontalDistanceSqr() > 1e-4) crumbs(up, getY() + 0.8, 3);
        if (now == squeezed()) return;
        entityData.set(SQUEEZED, now);
        AttributeInstance a = getAttribute(Attributes.MOVEMENT_SPEED);
        a.removeModifier(SQUEEZE);
        if (now) a.addTransientModifier(new AttributeModifier(SQUEEZE, -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private void launch(@Nullable LivingEntity t) {
        Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
        ThrownPart part = new ThrownPart(this, lost(), variant(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        part.setPos(getX() + look.x * 0.5, getY() + 1.6, getZ() + look.z * 0.5);
        double dx = look.x * 8, dy = 0, dz = look.z * 8;
        if (t != null) {
            dx = t.getX() - part.getX();
            dy = t.getY(0.3333333333333333) - part.getY();
            dz = t.getZ() - part.getZ();
        }
        part.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6f, 6f);
        level().addFreshEntity(part);
    }

    void swing(int code) {
        entityData.set(SWING, ((swing() >> 5) + 1 & 0xFFFFFF) << 5 | code);
    }

    private void stopAttack() {
        if (attack >= 0) swing(UndeadMoves.NONE);
        attack = attackTime = -1;
        swingHit = 0;
    }

    private void attack() {
        boolean left = has(UndeadBody.ARM_L), right = has(UndeadBody.ARM_R);
        if (kind.basic() || legless()) {
            boolean stump = legless();
            if (stump && !left && !right) swingPause = 30;
            else {
                int side = left && right ? random.nextInt(2) : left ? 1 : 0;
                swing((stump ? UndeadMoves.STUMP : UndeadMoves.BASIC) | side * UndeadMoves.MIRROR);
                swingPause = Math.max(20, stump ? 0 : kind.swing + 4);
            }
            swingHit = stump ? 7 : kind.hit;
            return;
        }
        attack = UndeadMoves.pick(kind, variant(), left, right, lastAttack, random);
        if (attack == UndeadMoves.NONE) {
            attack = -1;
            swingHit = 5;
            swingPause = 30;
            return;
        }
        lastAttack = attack;
        attackTime = 0;
        boolean mirror = left && right || !left && !right ? kind.mirrored(variant()) && random.nextBoolean() : !right;
        swing(attack | (mirror ? UndeadMoves.MIRROR : 0));
    }

    private void fight() {
        if (attack < 0) return;
        LivingEntity t = getTarget();
        if (t == null || !free() || distanceToSqr(t) > 6.25 + getBbWidth()) {
            stopAttack();
            swingPause = 6;
            return;
        }
        attackTime++;
        for (int h : UndeadMoves.HITS[attack]) if (h == attackTime && strike(1.3) && attack == UndeadMoves.PUSH) t.knockback(1.1, getX() - t.getX(), getZ() - t.getZ());
        if (attackTime < UndeadMoves.TICKS[attack]) return;
        attack = attackTime = -1;
        swingPause = 4 + random.nextInt(8);
    }

    boolean strike(double reach) {
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || !near(t, reach)) return false;
        return doHurtTarget(t);
    }

    boolean near(LivingEntity t, double grow) {
        return getAttackBoundingBox().inflate((grow - 1) * 1.2, 0.2, (grow - 1) * 1.2).intersects(t.getHitbox()) && hasLineOfSight(t);
    }

    @Override
    public boolean doHurtTarget(Entity e) {
        boolean ok = super.doHurtTarget(e);
        if (ok && e instanceof LivingEntity l) powers.struck(l);
        if (ok && kind == UndeadType.CRAWLER && e instanceof Player p && NuclearConfig.radiationEnabled()) {
            Contamination.setBody(p, Contamination.body(p) + RadiationValues.LEAK_AIR_BODY_SV_H * (1 - HazmatArmorItem.shielding(p)));
        }
        return ok;
    }

    void say(List<UndeadSounds.Voice> from, int maxTicks) {
        say(from, maxTicks, 1f);
    }

    void say(List<UndeadSounds.Voice> from, int maxTicks, float volume) {
        UndeadSounds.Voice v = UndeadSounds.pick(from, unused, random, maxTicks);
        voicePause = v.ticks() + 20 + random.nextInt(60);
        entityData.set(VOICE, ((entityData.get(VOICE) >> 8) + 1 & 0xFFFF) << 8 | v.index());
        level().playSound(null, this, v.event().get(), SoundSource.HOSTILE, volume, pitch());
    }

    private void talk() {
        if (whistler != null || !has(UndeadBody.HEAD) && !kind.spareHead(variant()) || --voicePause > 0) return;
        int s = state();
        if (s == PLAYDEAD || s == BURIED || s == LURK || s == HANG || s == DUCK || s == SLEEP) return;
        switch (kind) {
            case CRAWLER -> say(UndeadSounds.CRAWL, 200);
            case CLICKER -> say(s == COWER ? UndeadSounds.WHIMPER : getTarget() != null ? UndeadSounds.ATTACK : UndeadSounds.CLICK, 200);
            case BACKCRAWLER -> say(UndeadSounds.SCUTTLE, 200);
            case THROWER, COLOSSUS, BLOATER -> say(UndeadSounds.GROAN, 200);
            case RUNNER -> say(random.nextBoolean() ? UndeadSounds.SCUTTLE : UndeadSounds.CRAWL, 200);
            default -> say(random.nextBoolean() ? UndeadSounds.CRAWL : UndeadSounds.GROAN, 200);
        }
        if (getTarget() == null) voicePause += 40 + random.nextInt(80);
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return cry(45);
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return cry(60);
    }

    @Nullable
    private SoundEvent cry(int max) {
        return kind == UndeadType.HEADLESS ? null : UndeadSounds.pick(throat(), unused, random, max).event().get();
    }

    private List<UndeadSounds.Voice> throat() {
        return switch (kind) {
            case WHISTLER -> UndeadSounds.LAUGH;
            case CLICKER -> UndeadSounds.ATTACK;
            case BACKCRAWLER -> UndeadSounds.SCUTTLE;
            case THROWER, COLOSSUS, BLOATER -> UndeadSounds.GROAN;
            default -> UndeadSounds.CRAWL;
        };
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        int limb = level().isClientSide ? -1 : body.limb(source);
        float before = getHealth();
        boolean ok = super.hurt(source, powers.soften(source, amount));
        if (ok && !level().isClientSide) {
            if (isAlive()) powers.hurt(source, limb);
            int s = state();
            if (tree == null || s == NORMAL || limb == UndeadBody.HEAD) body.hit(limb, before - getHealth(), source);
        }
        if (ok && !level().isClientSide && isAlive() && prey(source.getEntity())) {
            if (whistler != null && !legless()) whistler.hit((Player) source.getEntity());
            else {
                if (state() == COWER) enter(NOTICE);
                if (state() == LURK || state() == HANG || state() == CLIMB) tree.startle((Player) source.getEntity());
                else spot((Player) source.getEntity());
                silent = 0;
            }
        }
        return ok;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        powers.die();
    }

    @Override
    protected void tickDeath() {
        if (!level().isClientSide && powers.gone()) discard();
        else super.tickDeath();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide && state() == HOLD && getTarget() instanceof Player p) UndeadGrip.free(p);
        super.remove(reason);
    }

    @Override
    public void handleDamageEvent(DamageSource source) {
        super.handleDamageEvent(source);
        if (level().isClientSide) com.sqc.nuclearsq.undead.client.BloodParticle.hit(this, source.getSourcePosition());
    }

    @Override
    public void tick() {
        super.tick();
        if (stunned > 0) stunned--;
        if (level().isClientSide) com.sqc.nuclearsq.undead.client.BloodParticle.drip(this);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(0.9, 0.5, 0.9);
    }

    @Override
    public boolean isPickable() {
        return state() != BURIED && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        int s = state();
        return s != BURIED && s != LURK && s != HANG && s != CLIMB && s != SLEEP && s != WAKE && s != GRAB && s != HOLD && super.isPushable();
    }

    @Override
    protected void doPush(Entity e) {
        if (state() != BURIED && state() != GRAB && state() != HOLD) super.doPush(e);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return state() == BURIED && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    @Override
    protected int calculateFallDamage(float distance, float multiplier) {
        return tree != null || kind == UndeadType.LEAPER ? 0 : super.calculateFallDamage(distance, multiplier);
    }

    @Override
    public void jumpFromGround() {
        if (!crawling()) super.jumpFromGround();
    }

    @Override
    protected float getMaxHeadRotationRelativeToBody() {
        return 40f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Variant", (byte) variant());
        tag.putByte("Lost", (byte) lost());
        tag.putByte("Cut", (byte) cuts());
        int s = state();
        tag.putByte("State", (byte) (s == PLAYDEAD || s == COWER || s == BURIED || s == LURK || s == SLEEP ? s : s == SINK ? BURIED : NORMAL));
        if (tree != null) tree.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(VARIANT, (byte) (tag.getByte("Variant") & 3));
        entityData.set(LOST, (byte) Mth.clamp(tag.getByte("Lost"), 0, PARTS));
        entityData.set(CUT, tag.getByte("Cut"));
        if (legless()) getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
        enter(tag.getByte("State"));
        if (tree != null) tree.load(tag);
        applySpeed();
    }

    private final class Hunt extends Goal {
        private int path;

        Hunt() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return free() && getTarget() != null && !(leader != null && leader.busy());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            setAggressive(true);
            path = 0;
        }

        @Override
        public void stop() {
            setAggressive(state() != NORMAL && getTarget() != null);
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30f, 30f);
            double d = distanceToSqr(t);
            if (kind == UndeadType.THROWER && lost() < PARTS) {
                if (d <= THROW_RANGE * THROW_RANGE && hasLineOfSight(t)) {
                    getNavigation().stop();
                    if (throwPause <= 0) {
                        throwPause = THROW_CYCLE;
                        enter(THROW);
                        if (voicePause <= 20) say(UndeadSounds.TEAR, 200);
                    }
                    return;
                }
            }
            if (tree == null && powers.act(t, d)) return;
            if (attack >= 0 && near(t, 1)) {
                getNavigation().stop();
                path = 0;
                return;
            }
            if (--path <= 0) {
                path = 4 + random.nextInt(5) + (d > 256 ? 8 : 0);
                if (!getNavigation().moveTo(t, 1.0)) path += 10;
            }
            if (swingPause <= 0 && attack < 0 && kind != UndeadType.BLOATER | legless() && near(t, 1) && !(kind == UndeadType.COLOSSUS && !legless())) attack();
        }
    }
}
