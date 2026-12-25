package com.sqc.nuclearsq.hub.client.map;

import java.util.IdentityHashMap;
import java.util.Map;

import com.sqc.nuclearsq.hub.client.map.MapCells.Chunk;
import com.sqc.nuclearsq.hub.client.map.MapCells.Look;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

final class MapFine implements BlockAndTintGetter {
    static final float UNIT = 64;
    static final int BASE = 256;
    private static final int TILE = MapRegion.TILE, SEEN = 64;

    record Built(MapQuads.Built solid, MapQuads.Built glass, float minY, float maxY) implements AutoCloseable {
        int size() {
            return solid.size() + glass.size();
        }

        @Override
        public void close() {
            solid.close();
            glass.close();
        }
    }

    private final MapRegion[] near;
    private final MapCells cells;
    private final Registry<Biome> biomes;
    private final int tx, tz, high;
    private final MapQuads solid = new MapQuads(1 << 20, UNIT), glass = new MapQuads(1 << 16, UNIT);
    private final Map<ColorResolver, int[]> tints = new IdentityHashMap<>();
    private final Holder<?>[] biome = new Holder<?>[1024];
    private final float[] shade = new float[TILE * TILE];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private BlockState asked = Blocks.AIR.defaultBlockState();

    private MapFine(MapRegion[] near, MapCells cells, Registry<Biome> biomes, int tile) {
        this.near = near;
        this.cells = cells;
        this.biomes = biomes;
        tx = tile % MapRegion.TILES;
        tz = tile / MapRegion.TILES;
        int top = MapRegion.EMPTY;
        for (MapRegion m : near) if (m != null) for (short h : m.height) top = Math.max(top, h);
        high = top;
    }

    static Built build(MapRegion[] near, MapCells cells, Registry<Biome> biomes, int tile) {
        MapFine f = new MapFine(near, cells, biomes, tile);
        f.run();
        float low = Math.min(f.solid.minY, f.glass.minY), high = Math.max(f.solid.maxY, f.glass.maxY);
        return new Built(f.solid.build(), f.glass.build(), low, high);
    }

    private void run() {
        for (int i = 0; i < 1024; i++) {
            Chunk c = cells.chunks[(tz * 8 + (i >> 5 >> 2)) * MapCells.CHUNKS + tx * 8 + ((i & 31) >> 2)];
            if (c != null) biome[i] = MapCells.biome(biomes, c.biomes()[(i >> 5 & 3) * 4 + (i & 3)]);
        }
        for (int z = 0; z < TILE; z++) for (int x = 0; x < TILE; x++) shade[z * TILE + x] = MapMesh.light(near, tx * TILE + x, tz * TILE + z, high);
        for (int i = 0; i < 64; i++) {
            Chunk c = cells.chunks[(tz * 8 + (i >> 3)) * MapCells.CHUNKS + tx * 8 + (i & 7)];
            int x = (i & 7) * 16, z = (i >> 3) * 16;
            if (c == null) coarse(x, z);
            else fine(c, x, z);
        }
    }

    private void coarse(int x0, int z0) {
        MapRegion r = near[4];
        for (int z = z0; z < z0 + 16; z++) for (int x = x0; x < x0 + 16; x++) {
            int gx = tx * TILE + x, gz = tz * TILE + z, h = r.height[gz * MapRegion.SIZE + gx], c = r.color[gz * MapRegion.SIZE + gx];
            if (h == MapRegion.EMPTY) continue;
            float y = h + 1 - BASE, l = shade[z * TILE + x] * 1.08f;
            solid.add(new float[] {x, y, z, x, y, z + 1, x + 1, y, z + 1, x + 1, y, z}, null, 0, 0, 0, c, l);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int n = MapMesh.at(near, gx + d.getStepX(), gz + d.getStepZ());
                if (n == MapRegion.EMPTY || n >= h) continue;
                float b = n + 1 - BASE, x1 = d.getStepX() > 0 ? x + 1 : x, z1 = d.getStepZ() > 0 ? z + 1 : z, x2 = d.getStepX() == 0 ? x + 1 : x1, z2 = d.getStepZ() == 0 ? z + 1 : z1;
                solid.add(new float[] {x1, y, z1, x1, b, z1, x2, b, z2, x2, y, z2}, null, 0, 0, 0, c, l * MapQuads.light(d.getStepX(), 0, d.getStepZ()));
            }
        }
    }

    private void fine(Chunk c, int x0, int z0) {
        int[] ground = new int[256];
        java.util.Arrays.fill(ground, -9999);
        MapModels.Quad[][] models = new MapModels.Quad[c.looks().length][];
        for (int i = 0; i < models.length; i++) models[i] = MapModels.of(c.looks()[i]);
        for (int i = 0; i < c.at().length; i++) {
            int v = c.at()[i], x = x0 + (v & 15), z = z0 + (v >> 4 & 15), y = (v >> 8 & 4095) + cells.minY, w = c.what()[i], col = v & 255;
            Look look = c.looks()[w];
            BlockState st = asked = look.state();
            pos.set(cells.rx * MapRegion.SIZE + tx * TILE + x, y, cells.rz * MapRegion.SIZE + tz * TILE + z);
            int h = MapMesh.at(near, tx * TILE + x, tz * TILE + z);
            float light = shade[z * TILE + x] * 1.08f;
            if (h != MapRegion.EMPTY && y < h) {
                boolean wet = (near[4].color[(tz * TILE + z) * MapRegion.SIZE + tx * TILE + x] & MapRegion.WATER) != 0;
                light *= Math.max(wet ? 0.5f : 0.62f, 1 - (h - y) * (wet ? 0.03f : 0.06f));
            }
            Vec3 o = st.getOffset(EmptyBlockGetter.INSTANCE, pos);
            float dx = x + (float) o.x, dy = y - BASE + (float) o.y, dz = z + (float) o.z;
            int tint = Integer.MIN_VALUE, last = Integer.MIN_VALUE;
            for (MapModels.Quad q : models[w]) {
                if (q.side() >= 0 && (v >> 20 + q.side() & 1) == 0) continue;
                int rgb = -1;
                if (q.tint() >= 0) {
                    if (q.tint() != last) tint = look.tinted() ? look.tint() : color(st, q.tint());
                    last = q.tint();
                    rgb = tint;
                }
                (q.glass() ? glass : solid).add(q.at(), q.uv(), dx, dy, dz, rgb, light * q.light());
            }
            FluidState f = st.getFluidState();
            if (f.isEmpty()) ground[col] = y;
            else liquid(f, v, x, y, z, light, ground[col]);
        }
    }

    private int color(BlockState st, int index) {
        try {
            return Minecraft.getInstance().getBlockColors().getColor(st, this, pos, index);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private void liquid(FluidState f, int v, int x, int y, int z, float light, int ground) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(f);
        TextureAtlasSprite s = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(ext.getStillTexture(f, this, pos));
        int rgb = ext.getTintColor(f, this, pos);
        boolean clear = f.getFluidType().getLightLevel() == 0 && y - ground <= SEEN;
        MapQuads to = clear ? glass : solid;
        if (!clear) light *= f.getFluidType().getLightLevel() > 0 ? 1.2f : 0.75f;
        float top = (v & MapCells.SURFACE) != 0 ? f.getOwnHeight() : 1, by = y - BASE;
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        if (top < 1) to.add(new float[] {x, by + top, z, x, by + top, z + 1, x + 1, by + top, z + 1, x + 1, by + top, z}, new float[] {u0, v0, u0, v1, u1, v1, u1, v0}, 0, 0, 0, rgb, light);
        if (!(asked.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) return;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((v >> 20 + d.ordinal() & 1) == 0) continue;
            float x1 = d.getStepX() > 0 ? x + 1 : x, z1 = d.getStepZ() > 0 ? z + 1 : z, x2 = d.getStepX() == 0 ? x + 1 : x1, z2 = d.getStepZ() == 0 ? z + 1 : z1;
            to.add(new float[] {x1, by + top, z1, x1, by, z1, x2, by, z2, x2, by + top, z2}, new float[] {u0, v0, u0, v1, u1, v1, u1, v0}, 0, 0, 0, rgb, light * MapQuads.light(d.getStepX(), 0, d.getStepZ()));
        }
    }

    @Override
    public int getBlockTint(BlockPos at, ColorResolver resolver) {
        int[] all = tints.computeIfAbsent(resolver, k -> new int[TILE * TILE]);
        int x = at.getX() & TILE - 1, z = at.getZ() & TILE - 1, i = z * TILE + x;
        if (all[i] != 0) return all[i];
        int r = 0, g = 0, b = 0, n = 0;
        for (int dz = -4; dz <= 4; dz += 4) for (int dx = -4; dx <= 4; dx += 4) {
            Holder<?> h = biome[Math.min(TILE - 1, Math.max(0, z + dz)) / 4 * 32 + Math.min(TILE - 1, Math.max(0, x + dx)) / 4];
            if (h == null) continue;
            int c = resolver.getColor((Biome) h.value(), at.getX() + dx, at.getZ() + dz);
            r += c >> 16 & 255;
            g += c >> 8 & 255;
            b += c & 255;
            n++;
        }
        return all[i] = n == 0 ? -1 : 0xFF000000 | r / n << 16 | g / n << 8 | b / n;
    }

    @Override
    public float getShade(Direction d, boolean shade) {
        return 1;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return Minecraft.getInstance().level.getLightEngine();
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos at) {
        return null;
    }

    @Override
    public BlockState getBlockState(BlockPos at) {
        return at.equals(pos) ? asked : Blocks.AIR.defaultBlockState();
    }

    @Override
    public FluidState getFluidState(BlockPos at) {
        return getBlockState(at).getFluidState();
    }

    @Override
    public int getHeight() {
        return EmptyBlockGetter.INSTANCE.getHeight();
    }

    @Override
    public int getMinBuildHeight() {
        return EmptyBlockGetter.INSTANCE.getMinBuildHeight();
    }
}
