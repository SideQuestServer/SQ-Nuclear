package com.sqc.nuclearsq.portal;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

public final class PortalMeteor {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "meteor"));
    public static final int RADIUS = 32, CRATERS = 7;
    public static final double SX = 1.35, SY = 0.8;
    public static final int[] LOBE = {-24, -8, 14, 20};

    private PortalMeteor() {}

    @Nullable
    public static GlobalPos base(MinecraftServer server) {
        ServerLevel l = server.getLevel(DIM);
        if (l == null) return null;
        PortalNetwork net = PortalNetwork.get(server);
        GlobalPos gp = net.base(DIM);
        BlockPos old = gp != null ? gp.pos() : null;
        if (old != null) {
            l.getChunkAt(old);
            if (l.getBlockEntity(old) instanceof PortalBlockEntity p && p.base() && p.formed()) return gp;
        }
        GlobalPos at = GlobalPos.of(DIM, build(l, BlockPos.ZERO));
        net.setBase(at);
        return at;
    }

    public static BlockPos build(ServerLevel l, BlockPos center) {
        meteor(l, center);
        BlockPos.MutableBlockPos m = center.mutable().move(0, RADIUS * 2, 0);
        while (m.getY() > center.getY() && l.getBlockState(m).isAir()) m.move(Direction.DOWN);
        BlockState pad = s(Blocks.POLISHED_DEEPSLATE), fill = s(Blocks.COBBLED_DEEPSLATE);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -3; x <= 3; x++) {
            for (int z = -1; z <= 5; z++) {
                l.setBlock(p.setWithOffset(m, x, 0, z), pad, 2);
                for (p.move(Direction.DOWN); p.getY() > center.getY() && l.getBlockState(p).isAir(); p.move(Direction.DOWN)) l.setBlock(p, fill, 2);
            }
        }
        return PortalTunnel.build(l, m.immutable());
    }

    private static BlockState s(Block b) {
        return b.defaultBlockState();
    }

    private static void meteor(ServerLevel l, BlockPos c) {
        RandomSource rnd = RandomSource.create(20261202L);
        SimplexNoise shape = new SimplexNoise(rnd), ore = new SimplexNoise(rnd);
        double[][] craters = new double[CRATERS][];
        for (int i = 0; i < CRATERS; i++) {
            double x = rnd.nextGaussian(), y = rnd.nextGaussian(), z = rnd.nextGaussian();
            double n = Math.sqrt(x * x + y * y + z * z) + 1.0E-6;
            if (y / n > 0.7) y = -y;
            double k = (RADIUS + 2) / n;
            craters[i] = new double[] {x * k * SX, y * k * SY, z * k, 4 + rnd.nextDouble() * 6};
        }
        double[][] body = facets(rnd, 30, RADIUS), lobe = facets(rnd, 16, LOBE[3]);
        int mx = (int) (RADIUS * SX * 1.45) + 2, my = RADIUS + 8, mz = (int) (RADIUS * 1.45) + 2;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = -my; y <= my; y++) {
            for (int x = -mx; x <= mx; x++) {
                for (int z = -mz; z <= mz; z++) {
                    double rough = 1.2 * shape.getValue(x * 0.18, y * 0.18, z * 0.18);
                    double depth = Math.max(hull(body, x / SX, y / SY, z), hull(lobe, x - LOBE[0], y - LOBE[1], z - LOBE[2])) + rough;
                    if (depth < 0 || crater(craters, x, y, z)) continue;
                    l.setBlock(p.setWithOffset(c, x, y, z), rock(ore, rnd, x, y, z, Math.sqrt(x * x + y * y + z * z), depth), 2);
                }
            }
        }
    }

    private static double[][] facets(RandomSource rnd, int n, double r) {
        double[][] f = new double[n][];
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n, w = Math.sqrt(1 - y * y), t = i * 2.39996;
            double nx = Math.cos(t) * w + 0.35 * rnd.nextGaussian(), ny = y + 0.35 * rnd.nextGaussian(), nz = Math.sin(t) * w + 0.35 * rnd.nextGaussian();
            double m = Math.sqrt(nx * nx + ny * ny + nz * nz) + 1.0E-6;
            f[i] = new double[] {nx / m, ny / m, nz / m, r * (0.8 + 0.3 * rnd.nextDouble())};
        }
        return f;
    }

    private static double hull(double[][] f, double x, double y, double z) {
        double m = Double.MAX_VALUE;
        for (double[] k : f) m = Math.min(m, k[3] - (k[0] * x + k[1] * y + k[2] * z));
        return m;
    }

    private static boolean crater(double[][] craters, int x, int y, int z) {
        for (double[] k : craters) {
            double dx = x - k[0], dy = y - k[1], dz = z - k[2];
            if (dx * dx + dy * dy + dz * dz < k[3] * k[3]) return true;
        }
        return false;
    }

    private static BlockState rock(SimplexNoise ore, RandomSource rnd, int x, int y, int z, double d, double depth) {
        if (d <= 5) return s(Blocks.RAW_IRON_BLOCK);
        if (depth > 2) {
            double a = ore.getValue(x * 0.12, y * 0.12, z * 0.12), b = ore.getValue(x * 0.2 + 300, y * 0.2, z * 0.2);
            if (a > 0.62) return s(Blocks.DEEPSLATE_IRON_ORE);
            if (a < -0.66) return s(Blocks.DEEPSLATE_COPPER_ORE);
            if (b > 0.72) return s(d < RADIUS * 0.6 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DEEPSLATE_GOLD_ORE);
            if (b < -0.74) return s(Blocks.DEEPSLATE_REDSTONE_ORE);
        }
        int v = rnd.nextInt(100);
        if (depth < 1.5) {
            if (v < 35) return s(Blocks.SMOOTH_BASALT);
            if (v < 65) return s(Blocks.BLACKSTONE);
            if (v < 88) return s(Blocks.TUFF);
            return s(Blocks.COBBLED_DEEPSLATE);
        }
        if (v < 45) return s(Blocks.DEEPSLATE);
        if (v < 65) return s(Blocks.TUFF);
        if (v < 80) return s(Blocks.BLACKSTONE);
        if (v < 90) return s(Blocks.SMOOTH_BASALT);
        if (v < 97) return s(Blocks.COBBLED_DEEPSLATE);
        return s(Blocks.DEEPSLATE_COAL_ORE);
    }
}
