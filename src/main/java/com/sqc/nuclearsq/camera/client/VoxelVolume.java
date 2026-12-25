package com.sqc.nuclearsq.camera.client;

import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.GlStateManager;
import com.sqc.nuclearsq.crane.CraneBridgeBlock;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

final class VoxelVolume {
    static final int SX = Math.round(com.sqc.nuclearsq.camera.CameraConfig.range() / 16f) * 32, SY = 64, SZ = SX, UNIT_Z = 16, SECTIONS = (SX / 16) * (SY / 16) * (SZ / 16);
    static final int AIR = 0, OPAQUE = 1, CUTOUT = 2, TRANSLUCENT = 3, CROSS = 4, PARTIAL = 5;
    static final int TINT_TOP = 1 << 11, TINT_SIDE = 1 << 12, TINT_BOTTOM = 1 << 13, EMISSIVE = 1 << 14, WATER = 1 << 15;

    private record Info(int top, int side, int bottom, int flags, int color, boolean tinted, boolean fluid, boolean model) {}

    private static final Info EMPTY = new Info(0, 0, 0, 0, 0xFFFFFF, false, false, false);
    private static final Info MODEL = new Info(0, 0, 0, 0, 0xFFFFFF, false, false, true);
    private static final Map<BlockState, Info> INFO = new IdentityHashMap<>();
    private static final RandomSource RAND = RandomSource.create(42);
    private static final Direction[] DIRECTIONS = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};

    final BlockPos origin;
    private final int texA, texB, texBricks;
    private final byte[] solid = new byte[SX * SY * SZ];
    private final short[] brickCount = new short[(SX / 4) * (SY / 4) * (SZ / 4)];
    private final ByteBuffer brickBuf = MemoryUtil.memCalloc((SX / 4) * (SY / 4) * (SZ / 4));
    private boolean bricksDirty;
    private final byte[] modelCell = new byte[SX * SY * SZ];
    private final short[] modelCount = new short[SECTIONS];
    private final boolean[] meshDirty = new boolean[SECTIONS];
    private int meshRefresh;
    private final ShortBuffer unitA = MemoryUtil.memAllocShort(SY * UNIT_Z * 4);
    private final ByteBuffer unitB = MemoryUtil.memAlloc(SY * UNIT_Z * 4);
    private final ShortBuffer oneA = MemoryUtil.memAllocShort(4);
    private final ByteBuffer oneB = MemoryUtil.memAlloc(4);
    private final ArrayDeque<Integer> initial = new ArrayDeque<>();
    private final LongLinkedOpenHashSet dirty = new LongLinkedOpenHashSet();
    private int version;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private int refresh;
    private boolean freed;

    VoxelVolume(BlockPos center) {
        origin = center.offset(-SX / 2, -SY / 2, -SZ / 2);
        texA = make3d(GL30.GL_RGBA16UI, GL30.GL_RGBA_INTEGER, GL11.GL_UNSIGNED_SHORT);
        texB = make3d(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
        texBricks = GlStateManager._genTexture();
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texBricks);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        resetUnpack();
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL30.GL_R8, SX / 4, SY / 4, SZ / 4, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, brickBuf);
        resetUnpack();
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        int per = SZ / UNIT_Z;
        List<Integer> units = new java.util.ArrayList<>(SX * per);
        for (int i = 0; i < SX * per; i++) units.add(i);
        units.sort(java.util.Comparator.comparingInt(u -> Math.abs(u / per - SX / 2) + Math.abs((u % per) * UNIT_Z + UNIT_Z / 2 - SZ / 2)));
        initial.addAll(units);
    }

    private static int make3d(int internal, int format, int type) {
        int id = GlStateManager._genTexture();
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
        resetUnpack();
        if (type == GL11.GL_UNSIGNED_SHORT) {
            ShortBuffer zero = MemoryUtil.memCallocShort(SX * SY * SZ * 4);
            GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, internal, SX, SY, SZ, 0, format, type, zero);
            MemoryUtil.memFree(zero);
        } else {
            ByteBuffer zero = MemoryUtil.memCalloc(SX * SY * SZ * 4);
            for (int i = 3; i < zero.capacity(); i += 4) zero.put(i, (byte) 0x0F);
            GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, internal, SX, SY, SZ, 0, format, type, zero);
            MemoryUtil.memFree(zero);
        }
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        return id;
    }

    static void resetUnpack() {
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_IMAGES, 0);
    }

    int texA() {
        return texA;
    }

    int texB() {
        return texB;
    }

    int texBricks() {
        return texBricks;
    }

    private void occupy(int x, int y, int z, int flags) {
        int i = (x * SY + y) * SZ + z;
        byte now = (byte) ((flags & 7) != 0 ? 1 : 0);
        if (solid[i] == now) return;
        solid[i] = now;
        int b = ((x >> 2) * (SY / 4) + (y >> 2)) * (SZ / 4) + (z >> 2);
        int before = brickCount[b];
        brickCount[b] += now == 1 ? 1 : -1;
        if ((before == 0) != (brickCount[b] == 0)) {
            brickBuf.put(((z >> 2) * (SY / 4) + (y >> 2)) * (SX / 4) + (x >> 2), (byte) (brickCount[b] == 0 ? 0 : 255));
            bricksDirty = true;
        }
    }

    static int section(int x, int y, int z) {
        return ((x >> 4) * (SY / 16) + (y >> 4)) * (SZ / 16) + (z >> 4);
    }

    static int sectionX(int s) {
        return s / ((SY / 16) * (SZ / 16));
    }

    static int sectionY(int s) {
        return s / (SZ / 16) % (SY / 16);
    }

    static int sectionZ(int s) {
        return s % (SZ / 16);
    }

    private void model(int x, int y, int z, boolean on, boolean changed) {
        int i = (x * SY + y) * SZ + z, s = section(x, y, z);
        byte now = (byte) (on ? 1 : 0);
        if (modelCell[i] != now) {
            modelCell[i] = now;
            modelCount[s] += on ? 1 : -1;
            meshDirty[s] = true;
        } else if (on && changed) meshDirty[s] = true;
    }

    boolean modelAt(int x, int y, int z) {
        return modelCell[(x * SY + y) * SZ + z] != 0;
    }

    int modelCount(int s) {
        return modelCount[s];
    }

    boolean takeMeshDirty(int s) {
        boolean d = meshDirty[s];
        meshDirty[s] = false;
        return d;
    }

    private void touchMeshes(BlockPos p) {
        int x = p.getX() - origin.getX() >> 4, y = p.getY() - origin.getY() >> 4, z = p.getZ() - origin.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    int sx = x + dx, sy = y + dy, sz = z + dz;
                    if (sx < 0 || sy < 0 || sz < 0 || sx >= SX / 16 || sy >= SY / 16 || sz >= SZ / 16) continue;
                    int s = (sx * (SY / 16) + sy) * (SZ / 16) + sz;
                    if (modelCount[s] > 0) meshDirty[s] = true;
                }
    }

    private void uploadBricks() {
        if (!bricksDirty) return;
        bricksDirty = false;
        resetUnpack();
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texBricks);
        GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, 0, SX / 4, SY / 4, SZ / 4, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, brickBuf);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        resetUnpack();
    }

    float progress() {
        return 1f - initial.size() / (float) (SX * (SZ / UNIT_Z));
    }

    boolean contains(BlockPos p) {
        int x = p.getX() - origin.getX(), y = p.getY() - origin.getY(), z = p.getZ() - origin.getZ();
        return x >= 0 && y >= 0 && z >= 0 && x < SX && y < SY && z < SZ;
    }

    int version() {
        return version;
    }

    void markDirty(BlockPos p) {
        if (contains(p) && dirty.size() < 4096 && dirty.add(p.asLong())) version++;
    }

    long work(ClientLevel level, long deadline, boolean idle) {
        int done = 0;
        while (!dirty.isEmpty() && done < 512) {
            long l = dirty.removeFirstLong();
            cursor.set(l);
            writeOne(level, cursor);
            touchMeshes(cursor);
            version++;
            if (++done % 64 == 0 && System.nanoTime() > deadline) {
                uploadBricks();
                return System.nanoTime();
            }
            for (Direction d : Direction.values()) {
                BlockPos n = cursor.relative(d);
                if (contains(n) && level.getBlockState(n).isAir()) writeOne(level, n);
            }
        }
        while (!initial.isEmpty() && System.nanoTime() < deadline) {
            buildUnit(level, initial.poll());
            version++;
        }
        if (initial.isEmpty() && idle && System.nanoTime() < deadline) {
            buildUnit(level, refresh);
            refresh = (refresh + 1) % (SX * (SZ / UNIT_Z));
            meshRefresh = (meshRefresh + 1) % (SECTIONS * 8);
            if (meshRefresh % 8 == 0 && modelCount[meshRefresh / 8] > 0) meshDirty[meshRefresh / 8] = true;
        }
        uploadBricks();
        return System.nanoTime();
    }

    private void buildUnit(ClientLevel level, int unit) {
        int x = unit / (SZ / UNIT_Z), z0 = (unit % (SZ / UNIT_Z)) * UNIT_Z;
        int wx = origin.getX() + x;
        ChunkAccess chunk = null;
        int chunkZ = Integer.MIN_VALUE;
        unitA.clear();
        unitB.clear();
        for (int dz = 0; dz < UNIT_Z; dz++) {
            int wz = origin.getZ() + z0 + dz;
            if (wz >> 4 != chunkZ) {
                chunkZ = wz >> 4;
                chunk = level.getChunkSource().getChunk(wx >> 4, chunkZ, false);
            }
            for (int y = 0; y < SY; y++) {
                cursor.set(wx, origin.getY() + y, wz);
                BlockState state = chunk == null || level.isOutsideBuildHeight(cursor) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : chunk.getBlockState(cursor);
                boolean model = encode(level, cursor, state, chunk != null, unitA, unitB);
                occupy(x, y, z0 + dz, unitA.get(unitA.position() - 1));
                model(x, y, z0 + dz, model, false);
            }
        }
        unitA.flip();
        unitB.flip();
        resetUnpack();
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texA);
        GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, x, 0, z0, 1, SY, UNIT_Z, GL30.GL_RGBA_INTEGER, GL11.GL_UNSIGNED_SHORT, unitA);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texB);
        GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, x, 0, z0, 1, SY, UNIT_Z, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, unitB);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
    }

    private void writeOne(ClientLevel level, BlockPos p) {
        oneA.clear();
        oneB.clear();
        boolean model = encode(level, p, level.getBlockState(p), true, oneA, oneB);
        oneA.flip();
        oneB.flip();
        int x = p.getX() - origin.getX(), y = p.getY() - origin.getY(), z = p.getZ() - origin.getZ();
        occupy(x, y, z, oneA.get(3));
        model(x, y, z, model, true);
        resetUnpack();
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texA);
        GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, x, y, z, 1, 1, 1, GL30.GL_RGBA_INTEGER, GL11.GL_UNSIGNED_SHORT, oneA);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texB);
        GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, x, y, z, 1, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, oneB);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
    }

    private static boolean encode(ClientLevel level, BlockPos pos, BlockState state, boolean loaded, ShortBuffer a, ByteBuffer b) {
        Info info = state.isAir() ? EMPTY : info(state);
        int kind = info.flags & 7;
        int light = 0x0F;
        if (loaded && kind != OPAQUE) light = (level.getBrightness(LightLayer.BLOCK, pos) << 4) | level.getBrightness(LightLayer.SKY, pos);
        int color = info.color;
        if (info.tinted) {
            int c = info.fluid ? IClientFluidTypeExtensions.of(state.getFluidState()).getTintColor(state.getFluidState(), level, pos)
                    : Minecraft.getInstance().getBlockColors().getColor(state, level, pos, 0);
            if (c != -1) color = c & 0xFFFFFF;
        }
        a.put((short) info.top).put((short) info.side).put((short) info.bottom).put((short) info.flags);
        b.put((byte) (color >> 16)).put((byte) (color >> 8)).put((byte) color).put((byte) light);
        return info.model;
    }

    private static Info info(BlockState state) {
        Info known = INFO.get(state);
        if (known != null) return known;
        Info made;
        try {
            made = compute(state);
        } catch (RuntimeException e) {
            made = EMPTY;
        }
        INFO.put(state, made);
        return made;
    }

    private static boolean missing(TextureAtlasSprite s) {
        return s == null || s.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    private static int[] faceSprite(net.minecraft.client.resources.model.BakedModel model, BlockState state, Direction dir) {
        List<BakedQuad> quads = model.getQuads(state, dir, RAND);
        if (quads.isEmpty()) {
            for (BakedQuad q : model.getQuads(state, null, RAND)) if (q.getDirection() == dir) {
                quads = List.of(q);
                break;
            }
        }
        if (quads.isEmpty()) return null;
        BakedQuad q = quads.get(0);
        return new int[] {SpriteTable.id(q.getSprite()), q.isTinted() ? 1 : 0};
    }

    private static Info fluid(FluidState fluid, boolean model) {
        ResourceLocation still = IClientFluidTypeExtensions.of(fluid).getStillTexture();
        TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
        int id = missing(s) ? 0 : SpriteTable.id(s);
        boolean lava = fluid.is(net.minecraft.tags.FluidTags.LAVA);
        int flags = (lava ? OPAQUE | EMISSIVE : TRANSLUCENT | WATER) | (15 << 7) | TINT_TOP | TINT_SIDE | TINT_BOTTOM;
        int top = fluid.getAmount() >= 8 ? 15 : Math.max(2, fluid.getAmount() * 2);
        flags = (flags & ~(15 << 7)) | (top << 7);
        if (top < 15) flags = (flags & ~7) | (lava ? PARTIAL : TRANSLUCENT);
        return new Info(id, id, id, flags, lava ? 0xFF7020 : 0x3F76E4, !lava, true, model);
    }

    private static Info model(BlockState state) {
        FluidState fluid = state.getFluidState();
        return fluid.isEmpty() ? MODEL : fluid(fluid, true);
    }

    private static boolean wholeSprite(BakedQuad q) {
        TextureAtlasSprite s = q.getSprite();
        int[] v = q.getVertices();
        int stride = v.length / 4;
        float u0 = 1f, u1 = 0f, v0 = 1f, v1 = 0f;
        for (int i = 0; i < 4; i++) {
            float u = Float.intBitsToFloat(v[i * stride + 4]), w = Float.intBitsToFloat(v[i * stride + 5]);
            u0 = Math.min(u0, u);
            u1 = Math.max(u1, u);
            v0 = Math.min(v0, w);
            v1 = Math.max(v1, w);
        }
        return u1 - u0 >= (s.getU1() - s.getU0()) * 0.9f && v1 - v0 >= (s.getV1() - s.getV0()) * 0.9f;
    }

    private static boolean plainCube(net.minecraft.client.resources.model.BakedModel model, BlockState state) {
        if (!model.getQuads(state, null, RAND).isEmpty()) return false;
        for (Direction d : Direction.values()) {
            List<BakedQuad> quads = model.getQuads(state, d, RAND);
            if (quads.isEmpty() || !wholeSprite(quads.get(0))) return false;
        }
        return true;
    }

    private static boolean plainCross(net.minecraft.client.resources.model.BakedModel model, BlockState state) {
        for (Direction d : Direction.values()) if (!model.getQuads(state, d, RAND).isEmpty()) return false;
        int n = model.getQuads(state, null, RAND).size();
        return n > 0 && n <= 4;
    }

    private static boolean plainSlab(net.minecraft.client.resources.model.BakedModel model, BlockState state, VoxelShape outline) {
        if (outline.toAabbs().size() != 1) return false;
        AABB b = outline.bounds();
        if (b.minX > 0.01 || b.maxX < 0.99 || b.minZ > 0.01 || b.maxZ < 0.99) return false;
        for (Direction d : DIRECTIONS)
            for (BakedQuad q : model.getQuads(state, d, RAND)) if (q.getSprite().contents().width() > 16 || q.getSprite().contents().height() > 16) return false;
        return true;
    }

    private static Info compute(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CraneBridgeBlock) return EMPTY;
        if (block instanceof com.sqc.nuclearsq.machine.big.BigMachineControllerBlock && state.getValue(com.sqc.nuclearsq.reactor.ReactorProps.FORMED)) return EMPTY;
        FluidState fluid = state.getFluidState();
        if (block instanceof LiquidBlock && !fluid.isEmpty()) return fluid(fluid, false);
        RenderShape shape = state.getRenderShape();
        VoxelShape outline = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        VoxelShape collision = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        var shaper = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper();
        int emissive = state.getLightEmission() > 0 ? EMISSIVE : 0;
        if (shape == RenderShape.INVISIBLE) return EMPTY;
        if (shape != RenderShape.MODEL) {
            if (block instanceof net.minecraft.world.level.block.EntityBlock) return EMPTY;
            if (collision.isEmpty()) return EMPTY;
            TextureAtlasSprite p = shaper.getParticleIcon(state);
            int id = missing(p) ? 0 : SpriteTable.id(p);
            MapColor mc = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (id == 0 && mc == MapColor.NONE) return EMPTY;
            return new Info(id, id, id, partialFlags(collision.bounds()) | emissive, mc.col, false, false, false);
        }
        var model = shaper.getBlockModel(state);
        int[] up = faceSprite(model, state, Direction.UP), side = faceSprite(model, state, Direction.NORTH), down = faceSprite(model, state, Direction.DOWN);
        if (side == null) side = faceSprite(model, state, Direction.EAST);
        TextureAtlasSprite particle = model.getParticleIcon(net.neoforged.neoforge.client.model.data.ModelData.EMPTY);
        int pid = missing(particle) ? 0 : SpriteTable.id(particle);
        int t = up != null ? up[0] : side != null ? side[0] : pid;
        int s = side != null ? side[0] : t;
        int d = down != null ? down[0] : s;
        int tint = (up != null && up[1] == 1 ? TINT_TOP : 0) | (side != null && side[1] == 1 ? TINT_SIDE : 0) | (down != null && down[1] == 1 ? TINT_BOTTOM : 0);
        if (outline.isEmpty()) return EMPTY;
        RenderType rt = ItemBlockRenderTypes.getChunkRenderType(state);
        int kind;
        int flags;
        if (Block.isShapeFullBlock(outline)) {
            if (!plainCube(model, state)) return model(state);
            kind = rt == RenderType.translucent() ? TRANSLUCENT : rt == RenderType.solid() ? OPAQUE : CUTOUT;
            flags = kind | (15 << 7);
        } else if (collision.isEmpty()) {
            if (!plainCross(model, state)) return model(state);
            if (up == null && side == null) {
                int[] any = null;
                for (BakedQuad q : model.getQuads(state, null, RAND)) {
                    any = new int[] {SpriteTable.id(q.getSprite()), q.isTinted() ? 1 : 0};
                    break;
                }
                if (any != null) {
                    s = any[0];
                    if (any[1] == 1) tint |= TINT_SIDE;
                }
            }
            flags = CROSS | (15 << 7);
        } else {
            if (!plainSlab(model, state, outline)) return model(state);
            flags = partialFlags(outline.bounds());
            if (rt == RenderType.translucent()) flags = (flags & ~7) | PARTIAL;
        }
        int color = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
        boolean tinted = tint != 0;
        int in = inset(outline);
        return new Info(t | (in & 1) << 15, s | (in >> 1 & 1) << 15, d, flags | tint | emissive, color, tinted, false, false);
    }

    private static int partialFlags(AABB b) {
        int lo = Math.max(0, Math.min(14, (int) Math.floor(b.minY * 16)));
        int hi = Math.max(lo + 1, Math.min(16, (int) Math.ceil(b.maxY * 16))) - 1;
        boolean full = lo == 0 && hi == 15 && b.minX <= 0.01 && b.maxX >= 0.99 && b.minZ <= 0.01 && b.maxZ >= 0.99;
        return (full ? OPAQUE : PARTIAL) | (lo << 3) | (hi << 7);
    }

    private static int inset(VoxelShape s) {
        if (s.isEmpty()) return 0;
        AABB b = s.bounds();
        double w = Math.min(b.maxX - b.minX, b.maxZ - b.minZ);
        return w >= 0.95 ? 0 : w >= 0.7 ? 1 : w >= 0.45 ? 2 : 3;
    }

    static void clearCache() {
        INFO.clear();
    }

    void free() {
        if (freed) return;
        freed = true;
        GlStateManager._deleteTexture(texA);
        GlStateManager._deleteTexture(texB);
        GlStateManager._deleteTexture(texBricks);
        MemoryUtil.memFree(brickBuf);
        MemoryUtil.memFree(unitA);
        MemoryUtil.memFree(unitB);
        MemoryUtil.memFree(oneA);
        MemoryUtil.memFree(oneB);
    }
}
