package com.sqc.nuclearsq.fauna;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class CreeperCraters {
    private CreeperCraters() {}

    private static final String RISING = "nuclearsq_crater_floor";
    private static final float HARDEST = 6;
    private static final int RISE_TICKS = 30, TURNS = 12, CLIMB_LIMIT = 400, MIN_ZOMBIES = 3, SUN_FIRE = 160, MOST_RISING = 16;
    private static final double TURN = 0.9, WALK = 0.115, CLIMB = 0.085, FALL = 0.25, BURIED = 2.05;

    private static final class Crater {
        final BlockPos ground;
        final int look, seed;
        final float scale;
        final Set<BlockPos> shape;
        final List<BlockPos> blown;
        final List<Integer> torn;
        final RandomSource random;
        final List<Climber> climbers = new ArrayList<>();
        int age, wave;

        Crater(BlockPos ground, int look, int seed, float scale, Set<BlockPos> shape, List<BlockPos> blown, List<Integer> torn) {
            this.ground = ground;
            this.look = look;
            this.seed = seed;
            this.scale = scale;
            this.shape = shape;
            this.blown = blown;
            this.torn = torn;
            random = RandomSource.create(seed);
        }
    }

    private static final class Climber {
        final BlockPos floor;
        final double x, z;
        double dx, dz;
        final int start;
        Zombie zombie;
        int age, turns;

        Climber(BlockPos floor, double x, double z, double angle, int start) {
            this.floor = floor;
            this.x = x;
            this.z = z;
            dx = Math.cos(angle);
            dz = Math.sin(angle);
            this.start = start;
        }
    }

    private static final Map<Level, List<Crater>> CRATERS = new HashMap<>();

    private static boolean natural(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SANDSTONE) || s.is(Blocks.SNOW_BLOCK);
    }

    private static boolean breaks(Level level, BlockPos pos, BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.hasBlockEntity() && s.getDestroySpeed(level, pos) >= 0 && s.getBlock().getExplosionResistance() <= HARDEST;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getExplosion().getDirectSourceEntity() instanceof Creeper creeper) || !NuclearConfig.value(NuclearConfig.CREEPER_CRATERS)) return;
        if (!event.getExplosion().interactsWithBlocks() || !level.getFluidState(creeper.blockPosition()).isEmpty()) return;
        int look = FaunaLooks.of(creeper) % FaunaLooks.MONSTER, seed = creeper.getRandom().nextInt();
        float scale = creeper.isPowered() ? CraterShape.CHARGED : 1;
        BlockPos ground = BlockPos.containing(creeper.getX(), creeper.getY() - 0.05, creeper.getZ());
        Set<BlockPos> shape = CraterShape.of(ground, look, scale, seed);
        List<BlockPos> blown = event.getAffectedBlocks();
        Set<BlockPos> had = new HashSet<>(blown);
        blown.removeIf(p -> p.getY() <= ground.getY() && !shape.contains(p) && natural(level.getBlockState(p)));
        for (BlockPos p : shape) {
            if (!had.contains(p) && breaks(level, p, level.getBlockState(p))) blown.add(p);
            if (p.getY() != ground.getY()) continue;
            for (int up = 1; up <= 2; up++) {
                BlockPos over = p.above(up);
                BlockState s = level.getBlockState(over);
                if (!had.contains(over) && (natural(s) || s.canBeReplaced() && !s.isAir()) && breaks(level, over, s)) blown.add(over);
            }
        }
        List<Integer> torn = blown.stream().map(level::getBlockState).filter(s -> !s.isAir() && s.isSolidRender(level, ground)).collect(Collectors.groupingBy(Block::getId, Collectors.counting())).entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(8).map(Map.Entry::getKey).toList();
        CRATERS.computeIfAbsent(level, k -> new ArrayList<>()).add(new Crater(ground, look, seed, scale, shape, blown, torn));
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        List<Crater> all = CRATERS.get(event.getLevel());
        if (all == null || !(event.getLevel() instanceof ServerLevel level)) return;
        for (Crater c : List.copyOf(all)) {
            if (c.age++ == 0) continue;
            if (c.age == 2) open(level, c);
            climb(level, c);
            if (c.climbers.isEmpty()) all.remove(c);
        }
        if (all.isEmpty()) CRATERS.remove(level);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        CRATERS.clear();
    }

    private static void open(ServerLevel level, Crater c) {
        Set<BlockPos> hole = new HashSet<>();
        for (BlockPos p : c.blown) if (c.shape.contains(p) && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) hole.add(p);
        PacketDistributor.sendToPlayersNear(level, null, c.ground.getX(), c.ground.getY(), c.ground.getZ(), 128, new CraterPayload(c.ground, c.look, c.seed, c.scale, c.torn));
        if (hole.isEmpty()) return;
        dress(level, c, hole);
        plan(level, c, hole);
    }

    private static BlockState rim(int look, float n) {
        return switch (look) {
            case CraterShape.SPORES -> (n > -0.2f ? Blocks.MOSS_BLOCK : Blocks.DIRT).defaultBlockState();
            case CraterShape.SHRAPNEL -> (n > -0.55f ? Blocks.BLACKSTONE : Blocks.COARSE_DIRT).defaultBlockState();
            case CraterShape.GORE -> (n > 0.25f ? Blocks.NETHER_WART_BLOCK : n > -0.25f ? Blocks.RED_TERRACOTTA : Blocks.COARSE_DIRT).defaultBlockState();
            default -> (n > 0.62f ? Blocks.BLUE_ICE : Blocks.SCULK).defaultBlockState();
        };
    }

    private static void dress(ServerLevel level, Crater c, Set<BlockPos> hole) {
        Set<ChunkPos> open = hole.stream().map(ChunkPos::new).collect(Collectors.toSet());
        Set<BlockPos> edge = new HashSet<>();
        for (BlockPos p : hole) for (Direction d : Direction.values()) if (d != Direction.UP && !hole.contains(p.relative(d))) edge.add(p.relative(d));
        FakePlayer nobody = FakePlayerFactory.getMinecraft(level);
        edge.removeIf(p -> natural(level.getBlockState(p)) && !mayChange(level, p, nobody) || level.getBlockState(p.above()).isAir() && !mayChange(level, p.above(), nobody));
        for (BlockPos p : edge) if (open.contains(new ChunkPos(p)) && natural(level.getBlockState(p))) level.setBlock(p, rim(c.look, CraterShape.noise(p.getX(), p.getY(), p.getZ(), c.seed)), Block.UPDATE_ALL);
        for (BlockPos p : edge) {
            BlockPos over = p.above();
            if (!level.getBlockState(over).isAir() || !level.getBlockState(p).isFaceSturdy(level, p, Direction.UP)) continue;
            float n = CraterShape.noise(p.getX(), p.getY() + 77, p.getZ(), c.seed);
            if (c.look == CraterShape.SPORES) {
                BlockState grown = n < -0.8f ? Blocks.RED_MUSHROOM.defaultBlockState() : n < -0.6f ? Blocks.BROWN_MUSHROOM.defaultBlockState() : n < -0.3f ? Blocks.SHORT_GRASS.defaultBlockState() : n < 0 ? Blocks.MOSS_CARPET.defaultBlockState() : null;
                if (grown != null && (grown.canSurvive(level, over) || grown.getBlock() instanceof MushroomBlock)) level.setBlock(over, grown, Block.UPDATE_CLIENTS);
            } else if (c.look == CraterShape.SHRAPNEL && n < -0.75f && safe(level, over)) level.setBlockAndUpdate(over, BaseFireBlock.getState(level, over));
        }
    }

    public static boolean mayChange(ServerLevel level, BlockPos p, FakePlayer nobody) {
        BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(level, p, level.getBlockState(p), nobody);
        NeoForge.EVENT_BUS.post(ev);
        return !ev.isCanceled();
    }

    private static boolean safe(ServerLevel level, BlockPos fire) {
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-2, -1, -2), fire.offset(2, 4, 2))) {
            BlockState s = level.getBlockState(p);
            if (s.isFlammable(level, p, Direction.UP) && !s.canBeReplaced()) return false;
        }
        return true;
    }

    private static void plan(ServerLevel level, Crater c, Set<BlockPos> hole) {
        int most = NuclearConfig.value(NuclearConfig.CRATER_ZOMBIES);
        if (most <= 0 || level.getDifficulty() == Difficulty.PEACEFUL || CRATERS.getOrDefault(level, List.of()).stream().filter(o -> !o.climbers.isEmpty()).count() >= MOST_RISING) return;
        List<BlockPos> floor = new ArrayList<>();
        for (BlockPos p : hole) if (!hole.contains(p.below()) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && Math.hypot(p.getX() - c.ground.getX(), p.getZ() - c.ground.getZ()) < 2.3 * c.scale && free(level, p, c.ground.getY() + 1)) floor.add(p);
        int low = floor.stream().mapToInt(BlockPos::getY).min().orElse(0);
        floor.removeIf(p -> p.getY() > low + 1);
        if (floor.isEmpty() || low >= c.ground.getY()) return;
        int count = most < MIN_ZOMBIES ? most : MIN_ZOMBIES + c.random.nextInt(most - MIN_ZOMBIES + 1), first = c.look == CraterShape.FLASH ? 122 : 52;
        double turn = c.random.nextDouble() * Mth.TWO_PI;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < count; i++) order.add(i);
        Collections.shuffle(order, new Random(c.seed));
        for (int i = 0; i < count; i++) {
            BlockPos at = floor.get(c.random.nextInt(floor.size()));
            c.climbers.add(new Climber(at, at.getX() + 0.5, at.getZ() + 0.5, turn + order.get(i) * Mth.TWO_PI / count, first + i * 7 + c.random.nextInt(8)));
        }
    }

    private static boolean free(ServerLevel level, BlockPos p, int top) {
        for (int y = p.getY(); y <= Math.max(top, p.getY() + 1); y++) if (!level.getBlockState(p.atY(y)).getCollisionShape(level, p.atY(y)).isEmpty()) return false;
        return true;
    }

    private static void climb(ServerLevel level, Crater c) {
        c.climbers.removeIf(k -> {
            if (c.age < k.start) return false;
            if (k.zombie == null) {
                if (c.climbers.stream().anyMatch(o -> o.zombie != null && o.zombie.isAlive() && Math.abs(o.zombie.getX() - k.x) < 0.8 && Math.abs(o.zombie.getZ() - k.z) < 0.8 && o.zombie.getY() < k.floor.getY() + 1.9) && c.age < k.start + CLIMB_LIMIT) return false;
                return !rise(level, c, k);
            }
            if (!k.zombie.isAlive()) return true;
            return step(level, c, k);
        });
    }

    private static boolean rise(ServerLevel level, Crater c, Climber k) {
        if (!level.isPositionEntityTicking(k.floor)) return false;
        Zombie z = EntityType.ZOMBIE.create(level);
        if (z == null) return false;
        z.setData(FaunaLooks.LOOK, FaunaLooks.CRATER_FIRST + c.look);
        z.getPersistentData().putInt(RISING, k.floor.getY());
        z.setNoAi(true);
        z.setInvulnerable(true);
        z.noPhysics = true;
        face(z, k);
        z.moveTo(k.x, k.floor.getY() - BURIED, k.z, z.getYRot(), 0);
        k.zombie = z;
        return level.addFreshEntity(z);
    }

    private static void face(Zombie z, Climber k) {
        float yaw = (float) (Mth.atan2(k.dz, k.dx) * Mth.RAD_TO_DEG) - 90;
        z.setYRot(yaw);
        z.yBodyRot = z.yHeadRot = yaw;
    }

    private static boolean step(ServerLevel level, Crater c, Climber k) {
        Zombie z = k.zombie;
        z.fallDistance = 0;
        int age = ++k.age;
        if (age <= RISE_TICKS) {
            z.setPos(k.x, k.floor.getY() - BURIED * (1 - age / (double) RISE_TICKS), k.z);
            if (age % 4 == 0) level.levelEvent(2001, k.floor.below(), Block.getId(level.getBlockState(k.floor.below())));
            if (age == RISE_TICKS) z.setInvulnerable(false);
            return false;
        }
        face(z, k);
        Vec3 at = z.position(), next = at.add(k.dx * WALK, 0, k.dz * WALK);
        AABB box = z.getBoundingBox();
        boolean stuck = false;
        if (level.noBlockCollision(z, box.move(k.dx * WALK, 0, k.dz * WALK))) {
            double fall = 0;
            AABB moved = box.move(k.dx * WALK, 0, k.dz * WALK);
            while (fall < FALL && level.noBlockCollision(z, moved.move(0, -fall - 0.05, 0))) fall += 0.05;
            z.setPos(next.x, at.y - fall, next.z);
            z.setOnGround(fall == 0);
        } else if (level.noBlockCollision(z, box.move(0, CLIMB, 0))) {
            z.setPos(at.x, at.y + CLIMB, at.z);
            z.setOnGround(false);
        } else if (k.turns++ < TURNS) {
            double dx = k.dx;
            k.dx = dx * Math.cos(TURN) - k.dz * Math.sin(TURN);
            k.dz = dx * Math.sin(TURN) + k.dz * Math.cos(TURN);
        } else stuck = true;
        boolean out = Math.hypot(z.getX() - c.ground.getX() - 0.5, z.getZ() - c.ground.getZ() - 0.5) > 5.4 * c.scale || z.getY() >= c.ground.getY() + 0.9 && z.onGround() && !c.shape.contains(z.blockPosition().below());
        if (!out && !stuck && age < CLIMB_LIMIT) return false;
        release(z);
        return true;
    }

    private static void release(Zombie z) {
        z.noPhysics = false;
        z.setInvulnerable(false);
        z.setNoAi(false);
        z.getPersistentData().remove(RISING);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || event.getLevel().isClientSide() || !(event.getEntity() instanceof Zombie z) || !z.getPersistentData().contains(RISING)) return;
        z.setPos(z.getX(), Math.max(z.getY(), z.getPersistentData().getInt(RISING)), z.getZ());
        release(z);
    }

    @SubscribeEvent
    public static void onZombieTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Zombie z) || z.level().isClientSide() || Math.abs(z.getRemainingFireTicks() - SUN_FIRE) > 1 || !z.hasData(FaunaLooks.LOOK)) return;
        if (z.getType() == EntityType.ZOMBIE && z.getData(FaunaLooks.LOOK) >= FaunaLooks.CRATER_FIRST && z.level().isDay() && z.level().canSeeSky(BlockPos.containing(z.getX(), z.getEyeY(), z.getZ()))) z.clearFire();
    }
}
