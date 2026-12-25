package com.sqc.nuclearsq.hub.client.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.crane.CraneEndBlock;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.hub.client.map.MapCells.Look;
import com.sqc.nuclearsq.reactor.ReactorProps;
import com.sqc.nuclearsq.transport.PowerMastBlock;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.model.data.ModelData;

final class MapScan {
    private static final int LIT = 1, W = 18;
    private static final Direction[] SIDES = Direction.values();

    private final int sections, minY;
    private final List<PalettedContainer<BlockState>> states;
    private final List<List<PalettedContainer<BlockState>>> beside = new ArrayList<>();
    private final DataLayer[][] sky = new DataLayer[5][];
    private final int[] surface = new int[W * W];
    private final Map<Integer, Look> looks = new HashMap<>();
    private final ResourceLocation[] biomes = new ResourceLocation[16];
    private final int[] roof = new int[256];
    private final boolean day;
    private final int ceiling;

    MapScan(ClientLevel level, LevelChunk chunk) {
        ChunkPos cp = chunk.getPos();
        sections = level.getSectionsCount();
        minY = level.getMinBuildHeight();
        day = level.dimensionType().hasSkyLight();
        ceiling = level.dimensionType().hasCeiling() ? level.dimensionType().logicalHeight() : 0;
        states = copy(chunk);
        int[][] near = {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int i = 0; i < 5; i++) {
            int cx = cp.x + near[i][0], cz = cp.z + near[i][1];
            boolean there = level.getChunkSource().hasChunk(cx, cz);
            beside.add(i == 0 ? states : there ? copy(level.getChunk(cx, cz)) : null);
            if (!day || !there) continue;
            sky[i] = new DataLayer[sections + 1];
            for (int s = 0; s <= sections; s++) sky[i][s] = level.getLightEngine().getLayerListener(LightLayer.SKY).getDataLayerData(SectionPos.of(cx, level.getMinSection() + s, cz));
        }
        for (int z = 0; z < W; z++) for (int x = 0; x < W; x++) {
            int h = MapStore.height(cp.getMinBlockX() + x - 1, cp.getMinBlockZ() + z - 1);
            surface[z * W + x] = h == MapRegion.EMPTY ? Integer.MAX_VALUE : h;
        }
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            ModelData d = be.getModelData();
            if (d == ModelData.EMPTY || d.getProperties().isEmpty()) continue;
            BlockPos p = be.getBlockPos();
            looks.put(p.getY() - minY << 8 | (p.getZ() & 15) << 4 | p.getX() & 15,
                    Look.of(be.getBlockState(), Minecraft.getInstance().getBlockColors().getColor(be.getBlockState(), level, p, 0), d));
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 16; i++) {
            int x = (i & 3) * 4 + 2, z = (i >> 2) * 4 + 2, h = surface[(z + 1) * W + x + 1];
            pos.set(cp.getMinBlockX() + x, h == Integer.MAX_VALUE ? minY : h, cp.getMinBlockZ() + z);
            ResourceLocation id = level.registryAccess().registryOrThrow(Registries.BIOME).getKey(level.getBiome(pos).value());
            biomes[i] = id == null ? Biomes.PLAINS.location() : id;
        }
    }

    private static List<PalettedContainer<BlockState>> copy(LevelChunk chunk) {
        List<PalettedContainer<BlockState>> out = new ArrayList<>();
        for (LevelChunkSection s : chunk.getSections()) out.add(s.hasOnlyAir() ? null : s.getStates().copy());
        return out;
    }

    static BlockState shown(BlockState s) {
        if (s.isAir() || s.getBlock() instanceof PowerMastBlock) return null;
        if (s.getBlock() instanceof LiquidBlock) return s;
        if (s.getBlock() instanceof DoorPanelBlock) return s.setValue(DoorPanelBlock.PHASE, DoorPanelBlock.Phase.RAW);
        if (s.getBlock() instanceof CraneEndBlock) return s.setValue(CraneEndBlock.FORMED, false);
        if (s.getOptionalValue(ReactorProps.FORMED).orElse(false) || s.getRenderShape() == RenderShape.INVISIBLE) return null;
        return s;
    }

    private boolean lit(int side, int x, int y, int z) {
        if (y + minY > surface[(z + 1 + (side == 3 ? -16 : side == 4 ? 16 : 0)) * W + x + 1 + (side == 1 ? -16 : side == 2 ? 16 : 0)]) return true;
        if (!day) {
            List<PalettedContainer<BlockState>> own = beside.get(side);
            return own != null && (own.get(y >> 4) == null || !own.get(y >> 4).get(x, y & 15, z).canOcclude());
        }
        DataLayer[] d = sky[side];
        if (d == null) return false;
        int s = y >> 4, in = y & 15;
        while (s <= sections && d[s] == null) {
            s++;
            in = 0;
        }
        return s > sections || d[s].get(x, in, z) >= LIT;
    }

    MapCells.Chunk run() {
        int h = sections * 16;
        java.util.Arrays.fill(roof, h);
        if (ceiling > 0) for (int i = 0; i < 256; i++) {
            int y = Math.min(h, ceiling);
            while (y > 0 && shown(or(state(i & 15, y - 1, i >> 4))) != null) y--;
            roof[i] = y;
        }
        boolean[] open = new boolean[W * W * (h + 2)], level = new boolean[h + 2];
        for (int y = 0; y < h; y++) for (int z = -1; z <= 16; z++) for (int x = -1; x <= 16; x++) {
            boolean ex = x < 0 || x > 15, ez = z < 0 || z > 15;
            if (ex && ez || y >= roof[Math.clamp(z, 0, 15) << 4 | Math.clamp(x, 0, 15)]) continue;
            if (!lit(x < 0 ? 1 : x > 15 ? 2 : z < 0 ? 3 : z > 15 ? 4 : 0, x & 15, y, z & 15)) continue;
            open[((y + 1) * W + z + 1) * W + x + 1] = true;
            level[y + 1] = true;
        }
        java.util.Arrays.fill(open, (h + 1) * W * W, open.length, ceiling == 0);
        level[h + 1] = true;
        for (int y = h - 1; y >= 0; y--) if (level[y + 2]) for (int z = -1; z <= 16; z++) for (int x = -1; x <= 16; x++) {
            int o = ((y + 1) * W + z + 1) * W + x + 1;
            if (open[o] || !open[o + W * W] || (x < 0 || x > 15) && (z < 0 || z > 15)) continue;
            List<PalettedContainer<BlockState>> column = beside.get(x < 0 ? 1 : x > 15 ? 2 : z < 0 ? 3 : z > 15 ? 4 : 0);
            PalettedContainer<BlockState> c = column == null ? null : column.get(y >> 4);
            if (c != null && !c.get(x & 15, y & 15, z & 15).getFluidState().isEmpty()) open[o] = level[y + 1] = true;
        }
        IntArrayList at = new IntArrayList(), what = new IntArrayList();
        Map<Look, Integer> ids = new HashMap<>();
        Map<BlockState, Integer> plain = new HashMap<>();
        List<Look> list = new ArrayList<>();
        for (int s = 0; s < sections; s++) {
            PalettedContainer<BlockState> c = states.get(s);
            if (c == null) continue;
            for (int i = 0; i < 4096; i++) {
                int x = i & 15, z = i >> 4 & 15, y = s << 4 | i >> 8;
                if (x == 0 && z == 0 && !level[y] && !level[y + 1] && !level[y + 2]) {
                    i += 255;
                    continue;
                }
                BlockState st = c.get(x, i >> 8, z);
                if (st.isAir() || y >= roof[z << 4 | x]) continue;
                int o = ((y + 1) * W + z + 1) * W + x + 1, faces = 0;
                boolean any = open[o];
                for (Direction d : SIDES) any |= open[o + d.getStepX() + (d.getStepZ() + d.getStepY() * W) * W];
                if (!any) continue;
                BlockState shown = shown(st);
                if (shown == null) continue;
                FluidState fluid = st.getFluidState();
                boolean liquid = st.getBlock() instanceof LiquidBlock;
                for (Direction d : SIDES) {
                    if (!open[o + d.getStepX() + (d.getStepZ() + d.getStepY() * W) * W]) continue;
                    BlockState n = state(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
                    boolean edge = n == null && d.getAxis().isHorizontal(), wet = !fluid.isEmpty() && (edge ? surface[(z + 1 + d.getStepZ()) * W + x + 1 + d.getStepX()] >= y + minY : n != null && n.getFluidState().getType().isSame(fluid.getType()));
                    if (d == Direction.UP && !fluid.isEmpty() && !wet) faces |= MapCells.SURFACE;
                    if (liquid ? !wet : n == null || !(st.getBlock() instanceof LeavesBlock && n.getBlock() instanceof LeavesBlock) && !st.skipRendering(n, d)) faces |= 1 << 20 + d.ordinal();
                }
                if (faces == 0 && (liquid || !open[o] || st.getBlock() instanceof LeavesBlock)) continue;
                Look look = looks.get(y << 8 | z << 4 | x);
                int id;
                if (look != null && look.state() == shown) {
                    id = ids.computeIfAbsent(look, k -> {
                        list.add(k);
                        return list.size() - 1;
                    });
                } else id = plain.computeIfAbsent(shown, k -> {
                    list.add(Look.of(k));
                    return list.size() - 1;
                });
                at.add(y << 8 | z << 4 | x | faces);
                what.add(id);
            }
        }
        short[] w = new short[what.size()];
        for (int i = 0; i < w.length; i++) w[i] = (short) what.getInt(i);
        return new MapCells.Chunk(at.toIntArray(), w, list.toArray(new Look[0]), biomes);
    }

    private static BlockState or(BlockState s) {
        return s == null ? Blocks.AIR.defaultBlockState() : s;
    }

    private BlockState state(int x, int y, int z) {
        if (((x | z) & ~15) != 0 || y < 0 || y >= sections * 16) return null;
        PalettedContainer<BlockState> c = states.get(y >> 4);
        return c == null ? null : c.get(x, y & 15, z);
    }
}
