package com.sqc.nuclearsq.undead;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.Contamination;
import com.sqc.nuclearsq.registry.CatalogRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class UndeadSpawner {
    private UndeadSpawner() {}

    private static final int NEAR = 24, FAR = 48, COUNT_RANGE = 72;
    private static final UndeadType[] FOLLOWERS = {UndeadType.HEADLESS, UndeadType.MUTILATED, UndeadType.BROKEN, UndeadType.SLEEPER, UndeadType.LEAPER, UndeadType.SPITTER};

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % NuclearConfig.value(NuclearConfig.UNDEAD_INTERVAL) != 0) return;
        if (!NuclearConfig.value(NuclearConfig.UNDEAD_SPAWN) || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : level.players()) if (!p.isSpectator()) around(level, p);
    }

    private static void around(ServerLevel level, ServerPlayer p) {
        int cap = NuclearConfig.value(NuclearConfig.UNDEAD_CAP);
        int left = cap - level.getEntitiesOfClass(UndeadEntity.class, p.getBoundingBox().inflate(COUNT_RANGE)).size();
        if (left <= 0) return;
        RandomSource r = level.random;
        boolean night = level.dimension() == Level.OVERWORLD && level.isNight() && r.nextDouble() < NuclearConfig.value(NuclearConfig.UNDEAD_NIGHT_CHANCE);
        for (int i = 0; i < 6; i++) {
            BlockPos at = spot(level, p, r);
            if (at == null) continue;
            boolean hot = irradiated(level, at);
            if (!hot && (!night || level.getBiome(at).is(net.neoforged.neoforge.common.Tags.Biomes.NO_DEFAULT_MONSTERS) || !Monster.isDarkEnoughToSpawn(level, at, r))) continue;
            int n = Math.min(left, hot ? 1 + r.nextInt(3) : 1);
            for (int k = 0; k < n; k++) {
                BlockPos q = k == 0 ? at : ground(level, at.offset(r.nextInt(7) - 3, 3, r.nextInt(7) - 3), 7);
                UndeadType t = roll(r);
                if (q != null && t != null && (hot || t != UndeadType.MUTANT) && (t != UndeadType.TREE_LURKER || TreeBrain.find(level, q, 8) != null)) {
                    UndeadEntity e = spawn(level, t, q, MobSpawnType.NATURAL);
                    if (e != null && t == UndeadType.LEADER) followers(level, q, r);
                }
            }
            return;
        }
    }

    private static void followers(ServerLevel level, BlockPos at, RandomSource r) {
        for (int i = 2 + r.nextInt(3); i > 0; i--) {
            BlockPos q = ground(level, at.offset(r.nextInt(9) - 4, 3, r.nextInt(9) - 4), 7);
            if (q != null) spawn(level, FOLLOWERS[r.nextInt(FOLLOWERS.length)], q, MobSpawnType.EVENT);
        }
    }

    static boolean irradiated(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).is(CatalogRegistry.FALLOUT.get()) || level.getBlockState(at.below()).is(CatalogRegistry.FALLOUT.get())
                || Contamination.rateAt(level, Vec3.atCenterOf(at)) >= NuclearConfig.value(NuclearConfig.UNDEAD_RADIATION);
    }

    @Nullable
    private static BlockPos spot(ServerLevel level, ServerPlayer p, RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2, d = NEAR + r.nextDouble() * (FAR - NEAR);
        BlockPos c = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d);
        if (!level.isPositionEntityTicking(c)) return null;
        if (level.canSeeSky(p.blockPosition())) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c);
            return ground(level, top.above(), 3);
        }
        return ground(level, c.above(6), 14);
    }

    @Nullable
    private static BlockPos ground(ServerLevel level, BlockPos from, int down) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i < down; i++, p.move(Direction.DOWN)) {
            if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && clear(level, p) && clear(level, p.above())) return p.immutable();
        }
        return null;
    }

    private static boolean clear(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
    }

    @Nullable
    private static UndeadType roll(RandomSource r) {
        int sum = 0;
        for (UndeadType t : UndeadType.ALL) sum += NuclearConfig.value(NuclearConfig.UNDEAD_WEIGHT.get(t));
        if (sum <= 0) return null;
        int k = r.nextInt(sum);
        for (UndeadType t : UndeadType.ALL) if ((k -= NuclearConfig.value(NuclearConfig.UNDEAD_WEIGHT.get(t))) < 0) return t;
        return null;
    }

    @Nullable
    static UndeadEntity spawn(ServerLevel level, UndeadType t, BlockPos at, MobSpawnType reason) {
        UndeadEntity e = t.entity().create(level);
        if (e == null) return null;
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360f, 0);
        if (!level.noCollision(e)) return null;
        e.finalizeSpawn(level, level.getCurrentDifficultyAt(at), reason, null);
        level.addFreshEntity(e);
        return e;
    }

    public static int horde(ServerLevel level, BlockPos center, int count) {
        RandomSource r = level.random;
        int made = 0;
        for (int tries = count * 20; tries > 0 && made < count; tries--) {
            double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * (8 + Math.sqrt(count) * 2);
            BlockPos at = ground(level, BlockPos.containing(center.getX() + Math.cos(a) * d, center.getY() + 6, center.getZ() + Math.sin(a) * d), 14);
            UndeadType t = roll(r);
            if (t == null) return made;
            if (at == null || t == UndeadType.TREE_LURKER && TreeBrain.find(level, at, 8) == null) continue;
            if (spawn(level, t, at, MobSpawnType.COMMAND) != null) made++;
        }
        return made;
    }

    public static int clear(ServerLevel level, Vec3 center, int radius) {
        int n = 0;
        for (Entity e : level.getEntities((Entity) null, new AABB(BlockPos.containing(center)).inflate(radius),
                e -> e instanceof UndeadEntity || e instanceof SeveredLimb || e instanceof ThrownPart || e instanceof SpitProjectile || e instanceof UndeadHazard)) {
            if (e.position().distanceToSqr(center) > (double) radius * radius) continue;
            if (e instanceof UndeadEntity) n++;
            e.discard();
        }
        return n;
    }
}
