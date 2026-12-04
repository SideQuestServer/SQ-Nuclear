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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class PortalTunnel {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "tunnelers_dream"));

    private PortalTunnel() {}

    @Nullable
    public static GlobalPos base(MinecraftServer server) {
        ServerLevel l = server.getLevel(DIM);
        if (l == null) return null;
        PortalNetwork net = PortalNetwork.get(server);
        GlobalPos gp = net.base(DIM);
        BlockPos old = gp != null && gp.dimension().equals(DIM) ? gp.pos() : null;
        if (old != null) {
            l.getChunkAt(old);
            if (l.getBlockEntity(old) instanceof PortalBlockEntity p && p.base() && p.formed()) return gp;
        }
        GlobalPos at = GlobalPos.of(DIM, build(l, old));
        net.setBase(at);
        return at;
    }

    public static BlockPos build(ServerLevel l, @Nullable BlockPos old) {
        BlockPos master = old;
        if (master == null) {
            l.getChunkAt(BlockPos.ZERO);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(0, l.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0), 0);
            while (m.getY() > l.getMinBuildHeight() && !l.getBlockState(m).is(BlockTags.DIRT) && !l.getBlockState(m).is(BlockTags.BASE_STONE_OVERWORLD)) m.move(Direction.DOWN);
            master = m.immutable();
        }
        Direction f = Direction.SOUTH, r = f.getCounterClockWise();
        for (int a = -2; a <= 2; a++) {
            for (int b = 0; b <= 3; b++) {
                BlockPos g = master.relative(r, a).relative(f, b);
                for (int dy = 1; dy <= 5; dy++) l.setBlock(g.above(dy), Blocks.AIR.defaultBlockState(), 3);
                if (b > 0 && !l.getBlockState(g).isFaceSturdy(l, g, Direction.UP)) l.setBlock(g, Blocks.STONE.defaultBlockState(), 3);
            }
        }
        BlockState s = PortalRegistry.PORTAL.get().defaultBlockState().setValue(PortalBlock.FACING, f);
        l.setBlock(master, s, 3);
        for (int i = 1; i < PortalBlock.CELLS.length; i++) l.setBlock(PortalBlock.cellPos(master, f, i), s.setValue(PortalBlock.PART, i), 3);
        if (l.getBlockEntity(master) instanceof PortalBlockEntity p) p.makeBase();
        return master;
    }
}
