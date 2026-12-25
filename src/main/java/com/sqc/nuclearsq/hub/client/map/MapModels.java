package com.sqc.nuclearsq.hub.client.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.client.ChunkMachines;
import com.sqc.nuclearsq.progression.client.ModelMesh;
import com.sqc.nuclearsq.transport.LargePowerMastBlock;
import com.sqc.nuclearsq.transport.PowerMastBlock;
import com.sqc.nuclearsq.transport.client.GridClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;

final class MapModels {
    record Quad(float[] at, float[] uv, int tint, int side, float light, boolean glass) {}

    record Skin(ModelMesh mesh, ResourceLocation texture, TextureAtlasSprite sprite) {}

    record Built(MapQuads.Built solid, MapQuads.Built glass, float unit, float[] box, ResourceLocation texture) implements AutoCloseable {
        int size() {
            return solid.size() + glass.size();
        }

        @Override
        public void close() {
            solid.close();
            glass.close();
        }
    }

    private static final Map<MapCells.Look, Quad[]> BLOCKS = new ConcurrentHashMap<>();

    private MapModels() {}

    static void clear() {
        BLOCKS.clear();
    }

    static Quad[] of(MapCells.Look look) {
        Quad[] q = BLOCKS.get(look);
        if (q == null) BLOCKS.put(look, q = make(look));
        return q;
    }

    private static Quad[] make(MapCells.Look look) {
        BlockState st = look.state();
        if (st.getBlock() instanceof LiquidBlock) return new Quad[0];
        List<Quad> out = new ArrayList<>();
        try {
            BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(st);
            ModelData data = look.data();
            RandomSource random = RandomSource.create(42);
            ChunkRenderTypeSet types = model.getRenderTypes(st, random, data);
            if (st.getRenderShape() == RenderShape.MODEL) for (RenderType type : types) for (int s = -1; s < 6; s++) {
                random.setSeed(42);
                for (BakedQuad q : model.getQuads(st, s < 0 ? null : Direction.values()[s], random, data, type)) out.add(quad(q, s, type == RenderType.translucent()));
            }
            if (out.isEmpty() && st.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED) box(st, model.getParticleIcon(data), out);
        } catch (RuntimeException e) {
            NuclearSQ.LOGGER.debug("No map model for {}", st, e);
        }
        return out.toArray(new Quad[0]);
    }

    private static Quad quad(BakedQuad q, int side, boolean glass) {
        int[] v = q.getVertices();
        float[] at = new float[12], uv = new float[8];
        for (int k = 0; k < 4; k++) {
            for (int a = 0; a < 3; a++) at[k * 3 + a] = Float.intBitsToFloat(v[k * 8 + a]);
            uv[k * 2] = Float.intBitsToFloat(v[k * 8 + 4]);
            uv[k * 2 + 1] = Float.intBitsToFloat(v[k * 8 + 5]);
        }
        Direction d = q.getDirection();
        return new Quad(at, uv, q.getTintIndex(), side, q.isShade() ? MapQuads.light(d.getStepX(), d.getStepY(), d.getStepZ()) : 1, glass);
    }

    private static void box(BlockState st, TextureAtlasSprite s, List<Quad> out) {
        var shape = st.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty()) return;
        AABB b = shape.bounds();
        float[] lo = {(float) b.minX, (float) b.minY, (float) b.minZ}, hi = {(float) b.maxX, (float) b.maxY, (float) b.maxZ};
        int[][] corner = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (Direction d : Direction.values()) {
            int n = d.getAxis().ordinal(), u = n == 0 ? 2 : 0, w = n == 1 ? 2 : 1;
            float[] at = new float[12], uv = new float[8];
            for (int k = 0; k < 4; k++) {
                at[k * 3 + n] = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? hi[n] : lo[n];
                at[k * 3 + u] = corner[k][0] == 0 ? lo[u] : hi[u];
                at[k * 3 + w] = corner[k][1] == 0 ? lo[w] : hi[w];
                uv[k * 2] = s.getU(at[k * 3 + u]);
                uv[k * 2 + 1] = s.getV(1 - at[k * 3 + w]);
            }
            out.add(new Quad(at, uv, -1, -1, MapQuads.light(d.getStepX(), d.getStepY(), d.getStepZ()), false));
        }
    }

    static Skin skin(String id) {
        ModelMesh mesh = ModelMesh.geo(id);
        if (mesh == null) return null;
        ResourceLocation block = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block/" + id);
        TextureAtlasSprite s = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(block);
        boolean own = s.contents().name().equals(MissingTextureAtlasSprite.getLocation());
        return new Skin(mesh, own ? ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/" + id + ".png") : null, own ? null : s);
    }

    static Built machine(Skin skin, MapThings.Look look) {
        ModelMesh m = skin.mesh;
        List<float[]> pos = new ArrayList<>(), uv = new ArrayList<>(), normal = new ArrayList<>(), gp = new ArrayList<>(), gu = new ArrayList<>(), gn = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        double c = cos(look.yaw()), s = sin(look.yaw());
        for (int i = 0; i < m.pos.size(); i++) {
            String bone = m.bones.get(i);
            if (bone.startsWith("join_") || look.tint() == 0 && bone.equals("panel")) continue;
            boolean glass = bone.startsWith("glass");
            float[] p = turn(m.pos.get(i), c, s);
            (glass ? gp : pos).add(p);
            (glass ? gu : uv).add(m.uv.get(i));
            (glass ? gn : normal).add(turn(m.nrm.get(i), c, s));
            if (!glass) colors.add(bone.equals("bands") ? look.tint() : -1);
        }
        int[] white = new int[gp.size()];
        java.util.Arrays.fill(white, -1);
        boolean pane = look.id().startsWith("greenhouse");
        return build(ChunkMachines.flatten(pos, uv, normal, colors.stream().mapToInt(i -> i).toArray(), skin.sprite),
                pane ? List.of() : ChunkMachines.flatten(gp, gu, gn, white, skin.sprite), pane ? gp : List.of(), skin.texture);
    }

    static Built mast(MapThings.Look look) {
        PowerMastBlock mast = (PowerMastBlock) BuiltInRegistries.BLOCK.get(ResourceLocation.parse(look.id().substring(MapThings.MAST.length())));
        BlockState st = mast.defaultBlockState().setValue(PowerMastBlock.AXIS, look.yaw() == 0 ? Direction.Axis.X : Direction.Axis.Z);
        List<BakedQuad> out = new ArrayList<>();
        var models = Minecraft.getInstance().getBlockRenderer();
        for (int i = 0; i < mast.height(); i++) {
            BlockState part = st.setValue(mast.part(), i);
            put(models.getBlockModel(part), part, i, 1, 0, out);
        }
        if (mast instanceof LargePowerMastBlock) put(Minecraft.getInstance().getModelManager().getModel(GridClient.LARGE_ARMS), null, 0, cos(look.yaw()), sin(look.yaw()), out);
        return build(out, List.of(), List.of(), null);
    }

    private static void put(BakedModel model, BlockState st, int y, double c, double s, List<BakedQuad> out) {
        for (int side = -1; side < 6; side++) for (BakedQuad q : model.getQuads(st, side < 0 ? null : Direction.values()[side], RandomSource.create(42), ModelData.EMPTY, null)) {
            int[] v = q.getVertices().clone();
            float[] p = new float[12];
            for (int k = 0; k < 4; k++) for (int a = 0; a < 3; a++) p[k * 3 + a] = Float.intBitsToFloat(v[k * 8 + a]) + (a == 1 ? y : -0.5f);
            p = turn(p, c, s);
            for (int k = 0; k < 4; k++) for (int a = 0; a < 3; a++) v[k * 8 + a] = Float.floatToRawIntBits(p[k * 3 + a]);
            Direction d = q.getDirection();
            v[7] = (byte) Math.round((d.getStepX() * c - d.getStepZ() * s) * 127) & 255 | (d.getStepY() * 127 & 255) << 8 | ((byte) Math.round((d.getStepX() * s + d.getStepZ() * c) * 127) & 255) << 16;
            v[3] = -1;
            out.add(new BakedQuad(v, -1, d, q.getSprite(), q.isShade()));
        }
    }

    private static double cos(float yaw) {
        return yaw % 90 == 0 ? Math.round(Math.cos(Math.toRadians(yaw))) : Math.cos(Math.toRadians(yaw));
    }

    private static double sin(float yaw) {
        return yaw % 90 == 0 ? Math.round(Math.sin(Math.toRadians(yaw))) : Math.sin(Math.toRadians(yaw));
    }

    private static float[] turn(float[] p, double c, double s) {
        float[] out = p.clone();
        for (int i = 0; i < p.length; i += 3) {
            out[i] = (float) (p[i] * c - p[i + 2] * s);
            out[i + 2] = (float) (p[i] * s + p[i + 2] * c);
        }
        return out;
    }

    private static Built build(List<BakedQuad> solid, List<BakedQuad> glass, List<float[]> panes, ResourceLocation texture) {
        float reach = 1;
        for (BakedQuad q : solid) for (int k = 0; k < 4; k++) for (int a = 0; a < 3; a++) reach = Math.max(reach, Math.abs(Float.intBitsToFloat(q.getVertices()[k * 8 + a])));
        for (float[] p : panes) for (float v : p) reach = Math.max(reach, Math.abs(v));
        float unit = Integer.highestOneBit((int) (32000 / (reach + 1)));
        MapQuads a = new MapQuads(1 << 16, unit), b = new MapQuads(1 << 12, unit);
        for (BakedQuad q : solid) add(a, q);
        for (BakedQuad q : glass) add(b, q);
        for (float[] p : panes) b.add(p, null, 0, 0, 0, 0xC8E0EE, 1);
        float[] box = {a.minX, a.minY, a.minZ, a.maxX, a.maxY, a.maxZ};
        return new Built(a.build(), b.build(), unit, box, texture);
    }

    private static void add(MapQuads to, BakedQuad q) {
        int[] v = q.getVertices();
        Quad f = quad(q, -1, false);
        int c = v[3], n = v[7];
        to.add(f.at, f.uv, 0, 0, 0, (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255, MapQuads.light((byte) n, (byte) (n >> 8), (byte) (n >> 16)));
    }
}
