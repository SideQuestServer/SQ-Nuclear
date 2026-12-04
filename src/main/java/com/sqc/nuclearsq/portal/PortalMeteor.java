package com.sqc.nuclearsq.portal;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class PortalMeteor {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "meteor"));
    public static final int RADIUS = 12, TOP = 8;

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
        RandomSource rnd = RandomSource.create(20261202L);
        int r2 = RADIUS * RADIUS + RADIUS;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = -RADIUS; y <= TOP; y++) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    int d = x * x + y * y + z * z;
                    if (d > r2) continue;
                    l.setBlock(m.setWithOffset(center, x, y, z), rock(d, rnd), 2);
                }
            }
        }
        return PortalTunnel.build(l, center.offset(0, TOP, -2));
    }

    private static BlockState rock(int d, RandomSource rnd) {
        if (d <= 9) return Blocks.RAW_IRON_BLOCK.defaultBlockState();
        int v = rnd.nextInt(100);
        if (v < 35) return Blocks.DEEPSLATE.defaultBlockState();
        if (v < 55) return Blocks.TUFF.defaultBlockState();
        if (v < 75) return Blocks.BLACKSTONE.defaultBlockState();
        if (v < 85) return Blocks.SMOOTH_BASALT.defaultBlockState();
        if (v < 95) return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        if (v < 98) return Blocks.DEEPSLATE_IRON_ORE.defaultBlockState();
        if (v < 99) return Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState();
        return Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState();
    }
}
