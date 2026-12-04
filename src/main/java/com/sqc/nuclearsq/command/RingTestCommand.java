package com.sqc.nuclearsq.command;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.accelerator.AcceleratorMesh;
import com.sqc.nuclearsq.accelerator.AcceleratorRegistry;
import com.sqc.nuclearsq.accelerator.AcceleratorSegmentBlockEntity;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class RingTestCommand {
    private RingTestCommand() {}

    static final int MIN_DIAMETER = 128;
    static final int MAX_DIAMETER = 3200;
    static final int SEGMENTS = AcceleratorMesh.SEGMENTS;
    static final double STEP = AcceleratorMesh.STEP;
    static final double WALK = 5;
    static final double HEAD = 3;
    static final int CORRIDOR_START = 20;
    static final int UNCHECKED = -1;
    static final int PARTIAL = -2;
    private static final long TICK_BUDGET_NS = 25_000_000L;
    private static final int REPORT_TICKS = 100;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    @Nullable
    private static Job job;

    private static final class Job {
        final ServerLevel level;
        final CommandSourceStack source;
        final BlockPos center;
        final int diameter;
        final Dim dim;
        final boolean remove;
        final ArrayDeque<Long> queue;
        final int total;
        final long started = System.nanoTime();
        int done, blocks, ticks;

        Job(ServerLevel level, CommandSourceStack source, BlockPos center, int diameter, boolean remove) {
            this.level = level;
            this.source = source;
            this.center = center;
            this.diameter = diameter;
            this.dim = new Dim(diameter);
            this.remove = remove;
            this.queue = chunks(center, diameter);
            this.total = queue.size();
        }
    }

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static final class Dim {
        final double scale, radius, half, halfY, centerY, tunnel, top, cabinet;
        final int topDy, frameDy;

        Dim(int diameter) {
            AcceleratorMesh m = AcceleratorMesh.get();
            scale = diameter / m.outer;
            radius = m.radius * scale;
            half = m.half * scale;
            halfY = m.halfY * scale;
            centerY = m.centerY * scale;
            tunnel = half + WALK;
            top = centerY + halfY + HEAD;
            cabinet = radius - half - 1;
            topDy = (int) Math.ceil(top);
            frameDy = (int) Math.ceil(centerY + halfY);
        }
    }

    static int defaultDiameter() {
        return (int) Math.round(AcceleratorMesh.get().outer);
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(NuclearSQ.MODID)
                .requires(s -> s.hasPermission(NuclearCommands.PERMISSION))
                .then(Commands.literal("ring")
                        .executes(c -> build(c.getSource(), defaultDiameter()))
                        .then(Commands.argument("diameter", IntegerArgumentType.integer(MIN_DIAMETER, MAX_DIAMETER))
                                .executes(c -> build(c.getSource(), IntegerArgumentType.getInteger(c, "diameter"))))
                        .then(Commands.literal("remove").executes(c -> remove(c.getSource())))
                        .then(Commands.literal("stop").executes(c -> stop(c.getSource())))));
    }

    private static int build(CommandSourceStack source, int diameter) {
        if (busy(source)) return 0;
        ServerLevel level = source.getLevel();
        BlockPos p = BlockPos.containing(source.getPosition());
        int y = Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 3 - new Dim(diameter).topDy, p.getY()));
        BlockPos center = new BlockPos(p.getX(), y, p.getZ());
        Stored.get(level).set(level, center, diameter);
        return start(new Job(level, source, center, diameter, false));
    }

    private static int remove(CommandSourceStack source) {
        if (busy(source)) return 0;
        Stored s = Stored.get(source.getLevel());
        ServerLevel level = s.level(source.getServer());
        if (level == null || s.diameter == 0) {
            source.sendFailure(Component.translatable("commands.nuclearsq.ring.none"));
            return 0;
        }
        return start(new Job(level, source, s.center, s.diameter, true));
    }

    private static boolean busy(CommandSourceStack source) {
        if (job == null) return false;
        source.sendFailure(Component.translatable("commands.nuclearsq.ring.busy"));
        return true;
    }

    private static int start(Job j) {
        job = j;
        int d = j.diameter, c = Math.round(j.diameter / 16f), n = j.total;
        BlockPos m = j.center;
        String key = j.remove ? "commands.nuclearsq.ring.removing" : "commands.nuclearsq.ring.started";
        j.source.sendSuccess(() -> Component.translatable(key, d, c, SEGMENTS, n, m.getX(), m.getY(), m.getZ()), true);
        return Math.max(1, n);
    }

    private static int stop(CommandSourceStack source) {
        if (job == null) {
            source.sendFailure(Component.translatable("commands.nuclearsq.ring.idle"));
            return 0;
        }
        finish(true);
        return 1;
    }

    static int panelX(Dim g) {
        return (int) Math.round(g.cabinet) - 2;
    }

    static ArrayDeque<Long> chunks(BlockPos center, int diameter) {
        Dim g = new Dim(diameter);
        double r = g.radius, reach = g.tunnel + 1;
        int min = (int) Math.floor((-r - reach) / 16) - 1, max = (int) Math.ceil((r + reach) / 16) + 1;
        int ccx = center.getX() >> 4, ccz = center.getZ() >> 4;
        Set<Long> out = new LinkedHashSet<>();
        for (int cx = ccx + min; cx <= ccx + max; cx++) {
            for (int cz = ccz + min; cz <= ccz + max; cz++) {
                double x0 = cx * 16 - center.getX(), x1 = x0 + 15, z0 = cz * 16 - center.getZ(), z1 = z0 + 15;
                double nx = Math.max(x0, Math.min(0, x1)), nz = Math.max(z0, Math.min(0, z1));
                double fx = Math.max(Math.abs(x0), Math.abs(x1)), fz = Math.max(Math.abs(z0), Math.abs(z1));
                double near = Math.sqrt(nx * nx + nz * nz), far = Math.sqrt(fx * fx + fz * fz);
                if (near <= r + reach && far >= r - reach) out.add(ChunkPos.asLong(cx, cz));
            }
        }
        for (int x = center.getX() + CORRIDOR_START; x <= center.getX() + panelX(g); x++) {
            for (int z = center.getZ() - 1; z <= center.getZ() + 1; z++) out.add(ChunkPos.asLong(x >> 4, z >> 4));
        }
        return new ArrayDeque<>(out);
    }

    static int segment(double dx, double dz) {
        return AcceleratorMesh.segment(dx, dz);
    }

    static double segmentStart(int seg) {
        return seg * STEP - STEP / 2;
    }

    static boolean frame(int dx, int dy, int dz, Dim g) {
        if (dy < 0 || dy > g.frameDy) return false;
        double t = Math.sqrt((double) dx * dx + (double) dz * dz) - g.radius, h = dy + 0.5 - g.centerY;
        if (Math.abs(t) > g.half + 1) return false;
        if ((t / g.half) * (t / g.half) + (h / g.halfY) * (h / g.halfY) <= 1) return true;
        double y = dy + 0.5;
        for (AcceleratorMesh.Leg l : AcceleratorMesh.get().legs) {
            if (y <= l.top() * g.scale && dx >= l.x0() * g.scale && dx <= l.x1() * g.scale && dz >= l.z0() * g.scale && dz <= l.z1() * g.scale) return true;
        }
        return false;
    }

    static boolean tunnel(int dx, int dy, int dz, Dim g) {
        if (dy < 0 || dy > g.topDy) return false;
        double t = Math.sqrt((double) dx * dx + (double) dz * dz) - g.radius, h = dy + 0.5 - g.centerY, arch = g.top - g.centerY;
        if (Math.abs(t) > g.tunnel) return false;
        return h <= 0 || (t / g.tunnel) * (t / g.tunnel) + (h / arch) * (h / arch) <= 1;
    }

    @Nullable
    static BlockState shape(int dx, int dy, int dz, Dim g) {
        if (!tunnel(dx, dy, dz, g)) return null;
        return frame(dx, dy, dz, g) ? AcceleratorRegistry.FRAME.get().defaultBlockState() : AIR;
    }

    static boolean corridor(int dx, int dy, int dz, Dim g) {
        return dx >= CORRIDOR_START && dx < panelX(g) && Math.abs(dz) <= 1 && dy >= 0 && dy <= 2;
    }

    static BlockPos segmentPos(BlockPos c, Dim g, int seg) {
        double a = seg * STEP;
        return c.offset((int) Math.round(Math.cos(a) * g.cabinet), 0, (int) Math.round(Math.sin(a) * g.cabinet));
    }

    private static boolean ours(BlockState s) {
        return AcceleratorRegistry.isPart(s.getBlock()) || s.is(cable(false)) || s.is(cable(true)) || s.is(Blocks.LIGHT);
    }

    private static Block cable(boolean data) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, data ? "data_cable_sqc" : "cable_basic_sqc"));
    }

    private static int put(Job j, BlockPos.MutableBlockPos pos, BlockState want) {
        BlockState have = j.level.getBlockState(pos);
        if (j.remove) {
            if (!ours(have)) return 0;
            want = AIR;
        } else if (have == want) {
            return 0;
        }
        return j.level.setBlock(pos, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE) ? 1 : 0;
    }

    private static int process(Job j, long key) {
        int cx = ChunkPos.getX(key), cz = ChunkPos.getZ(key);
        j.level.getChunk(cx, cz);
        Dim g = j.dim;
        int n = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = cx * 16; x < cx * 16 + 16; x++) {
            int dx = x - j.center.getX();
            for (int z = cz * 16; z < cz * 16 + 16; z++) {
                int dz = z - j.center.getZ();
                double d = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (Math.abs(d - g.radius) <= g.tunnel + 0.5) {
                    for (int dy = 0; dy <= g.topDy; dy++) {
                        BlockState want = shape(dx, dy, dz, g);
                        if (want == null) continue;
                        pos.set(x, j.center.getY() + dy, z);
                        n += put(j, pos, want);
                    }
                }
                for (int dy = 0; dy <= 2; dy++) {
                    if (!corridor(dx, dy, dz, g)) continue;
                    pos.set(x, j.center.getY() + dy, z);
                    n += put(j, pos, AIR);
                }
            }
        }
        return n;
    }

    private static int fittings(Job j) {
        Dim g = j.dim;
        BlockPos c = j.center;
        int n = 0;
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        double[][] lamps = { { 0, g.frameDy + 1 }, { -(g.half + 3), 6 }, { g.half + 3, 6 } };
        for (int k = 0; k < SEGMENTS; k++) {
            for (double[] l : lamps) {
                double r = g.radius + l[0], a0 = segmentStart(k), len = STEP * r;
                for (double s = 4; s < len; s += 8) {
                    double a = a0 + s / r;
                    BlockPos p = c.offset((int) Math.round(Math.cos(a) * r), (int) l[1], (int) Math.round(Math.sin(a) * r));
                    if (j.level.getBlockState(p).isAir() && j.level.setBlock(p, light, Block.UPDATE_CLIENTS)) n++;
                }
            }
            BlockPos p = segmentPos(c, g, k);
            if (j.level.setBlock(p, AcceleratorRegistry.SEGMENT.get().defaultBlockState(), Block.UPDATE_CLIENTS)) n++;
            if (j.level.getBlockEntity(p) instanceof AcceleratorSegmentBlockEntity be) be.setup(c, j.diameter, k, k == 0);
            if (j.level.setBlock(p.above(), AcceleratorRegistry.FRAME.get().defaultBlockState(), Block.UPDATE_CLIENTS)) n++;
        }
        if (j.level.setBlock(c.offset(panelX(g), 0, 0), AcceleratorRegistry.PANEL.get().defaultBlockState(), Block.UPDATE_CLIENTS)) n++;
        List<BlockPos> wires = new ArrayList<>();
        for (int x = CORRIDOR_START; x <= panelX(g); x++) {
            for (int side = -1; side <= 1; side += 2) {
                BlockPos p = c.offset(x, 0, side);
                if (j.level.setBlock(p, cable(side > 0).defaultBlockState(), Block.UPDATE_ALL)) n++;
                wires.add(p);
            }
        }
        for (BlockPos p : wires) {
            BlockState s = j.level.getBlockState(p);
            BlockState u = Block.updateFromNeighbourShapes(s, j.level, p);
            if (u != s) j.level.setBlock(p, u, Block.UPDATE_CLIENTS);
        }
        return n;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        Job j = job;
        if (j == null) return;
        long end = System.nanoTime() + TICK_BUDGET_NS;
        do {
            Long key = j.queue.poll();
            if (key == null) {
                if (!j.remove) j.blocks += fittings(j);
                finish(false);
                return;
            }
            j.blocks += process(j, key);
            j.done++;
        } while (System.nanoTime() < end);
        if (++j.ticks % REPORT_TICKS == 0) {
            int c = j.done, t = j.total;
            j.source.sendSuccess(() -> Component.translatable("commands.nuclearsq.ring.progress", c, t), false);
        }
    }

    private static void finish(boolean stopped) {
        Job j = job;
        job = null;
        if (j == null) return;
        int b = j.blocks, c = j.done;
        long sec = Math.max(1, (System.nanoTime() - j.started) / 1_000_000_000L);
        if (j.remove && !stopped) Stored.get(j.level).set(null, BlockPos.ZERO, 0);
        String key = stopped ? "commands.nuclearsq.ring.stopped" : j.remove ? "commands.nuclearsq.ring.removed" : "commands.nuclearsq.ring.done";
        j.source.sendSuccess(() -> Component.translatable(key, b, c, sec), true);
    }

    @Nullable
    private static Stored ring(ServerLevel level, Player player) {
        Stored s = Stored.get(level);
        if (s.diameter == 0 || !s.dimension.equals(level.dimension().location().toString())) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.ring.none"), false);
            return null;
        }
        return s;
    }

    public static void checkSegment(ServerLevel level, BlockPos pos, Player player) {
        Stored s = ring(level, player);
        if (s == null) return;
        BlockPos c = s.center;
        int seg = segment(pos.getX() - c.getX(), pos.getZ() - c.getZ());
        Dim g = new Dim(s.diameter);
        double a0 = segmentStart(seg);
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i <= 32; i++) {
            double a = a0 + STEP * i / 32;
            for (double rr : new double[] { g.radius - g.half - 2, g.radius + g.half + 2 }) {
                int x = (int) Math.floor(Math.cos(a) * rr), z = (int) Math.floor(Math.sin(a) * rr);
                minX = Math.min(minX, x - 1);
                maxX = Math.max(maxX, x + 1);
                minZ = Math.min(minZ, z - 1);
                maxZ = Math.max(maxZ, z + 1);
            }
        }
        int missing = 0, unloaded = 0, total = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dz = minZ; dz <= maxZ; dz++) {
                if (segment(dx, dz) != seg) continue;
                for (int dy = 0; dy <= g.frameDy; dy++) {
                    if (!frame(dx, dy, dz, g)) continue;
                    total++;
                    p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!level.isLoaded(p)) {
                        unloaded++;
                        continue;
                    }
                    if (!AcceleratorRegistry.isPart(level.getBlockState(p).getBlock())) missing++;
                }
            }
        }
        s.states[seg] = missing == 0 && unloaded > 0 ? PARTIAL : missing;
        s.setDirty();
        int no = seg + 1, m = missing, u = unloaded, t = total;
        if (missing == 0 && unloaded == 0) player.displayClientMessage(Component.translatable("message.nuclearsq.ring.segment_ok", no, SEGMENTS, t), false);
        else if (missing == 0) player.displayClientMessage(Component.translatable("message.nuclearsq.ring.segment_partial", no, SEGMENTS, u), false);
        else player.displayClientMessage(Component.translatable("message.nuclearsq.ring.segment_missing", no, SEGMENTS, m), false);
    }

    public static void panelStatus(ServerLevel level, Player player) {
        Stored s = ring(level, player);
        if (s == null) return;
        int ok = 0;
        for (int v : s.states) if (v == 0) ok++;
        MutableComponent msg = Component.translatable("message.nuclearsq.ring.panel", s.diameter, ok, SEGMENTS);
        for (int k = 0; k < SEGMENTS; k++) {
            int v = s.states[k], no = k + 1;
            Component line = v == UNCHECKED ? Component.translatable("message.nuclearsq.ring.state_unchecked", no)
                    : v == PARTIAL ? Component.translatable("message.nuclearsq.ring.state_partial", no)
                    : v == 0 ? Component.translatable("message.nuclearsq.ring.state_ok", no)
                    : Component.translatable("message.nuclearsq.ring.state_missing", no, v);
            msg.append(Component.literal("\n")).append(line);
        }
        player.displayClientMessage(msg, false);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        job = null;
    }

    static final class Stored extends SavedData {
        private static final String KEY = "nuclearsq_ring_test";
        private static final SavedData.Factory<Stored> FACTORY = new SavedData.Factory<>(Stored::new, Stored::load, null);

        String dimension = "";
        BlockPos center = BlockPos.ZERO;
        int diameter;
        final int[] states = unchecked();

        private static int[] unchecked() {
            int[] a = new int[SEGMENTS];
            Arrays.fill(a, UNCHECKED);
            return a;
        }

        static Stored get(ServerLevel any) {
            return any.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
        }

        void set(@Nullable ServerLevel level, BlockPos center, int diameter) {
            this.dimension = level == null ? "" : level.dimension().location().toString();
            this.center = center;
            this.diameter = diameter;
            Arrays.fill(states, UNCHECKED);
            setDirty();
        }

        @Nullable
        ServerLevel level(MinecraftServer server) {
            for (ServerLevel l : server.getAllLevels()) {
                if (l.dimension().location().toString().equals(dimension)) return l;
            }
            return null;
        }

        private static Stored load(CompoundTag tag, HolderLookup.Provider registries) {
            Stored s = new Stored();
            s.dimension = tag.getString("dimension");
            s.center = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
            s.diameter = tag.getInt("diameter");
            int[] st = tag.getIntArray("states");
            if (st.length == SEGMENTS) System.arraycopy(st, 0, s.states, 0, SEGMENTS);
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putString("dimension", dimension);
            tag.putInt("x", center.getX());
            tag.putInt("y", center.getY());
            tag.putInt("z", center.getZ());
            tag.putInt("diameter", diameter);
            tag.putIntArray("states", states);
            return tag;
        }
    }
}
