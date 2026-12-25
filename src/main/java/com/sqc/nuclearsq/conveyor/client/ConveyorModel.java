package com.sqc.nuclearsq.conveyor.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.conveyor.Conveyor;
import com.sqc.nuclearsq.conveyor.ConveyorBeltBlock;
import com.sqc.nuclearsq.conveyor.ConveyorBlockEntity;
import com.sqc.nuclearsq.conveyor.ConveyorRegistry;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

public final class ConveyorModel implements IUnbakedGeometry<ConveyorModel> {
    static final int CURVE_PARTS = 8;
    private static final float SIZE = 64;
    private static final float[] RAIL = {32, 0, 32, 8}, RAIL_TOP = {32, 8, 32, 4}, RAIL_IN = {32, 12, 32, 2}, BAR = {32, 14, 24, 4}, DARK = {57, 15, 2, 2},
            FOOT = {4, 32, 8, 8}, CAP = {12, 32, 4, 8}, POST = {0, 32, 4, 32}, BAND = {0, 0, 32, 32}, PLATE = {33, 9, 30, 2};

    @Override
    public BakedModel bake(IGeometryBakingContext ctx, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState modelState, ItemOverrides overrides) {
        return new Baked(sprites.apply(ctx.getMaterial("0")), sprites.apply(ctx.getMaterial("particle")));
    }

    interface Track {
        Vec3 at(double s, double side, double h);
    }

    static final class Builder {
        final List<BakedQuad> quads = new ArrayList<>();
        private final TextureAtlasSprite sprite;

        Builder(TextureAtlasSprite sprite) {
            this.sprite = sprite;
        }

        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] tex, double u0, double u1, double v0, double v1, Vec3 facing) {
            Vec3 e = b.subtract(a).lengthSqr() < 1e-8 ? c.subtract(d) : b.subtract(a);
            Vec3 n = e.cross(c.subtract(a).lengthSqr() < 1e-8 ? d.subtract(a) : c.subtract(a)).normalize();
            boolean flip = n.dot(facing) < 0;
            if (flip) n = n.scale(-1);
            QuadBakingVertexConsumer out = new QuadBakingVertexConsumer();
            out.setSprite(sprite);
            out.setShade(true);
            out.setDirection(Direction.getNearest(n.x, n.y, n.z));
            Vec3[] p = {a, b, c, d};
            double[] u = {u0, u1, u1, u0}, v = {v0, v0, v1, v1};
            for (int k = 0; k < 4; k++) {
                int i = flip ? 3 - k : k;
                out.addVertex((float) p[i].x / 16, (float) p[i].y / 16, (float) p[i].z / 16).setColor(-1)
                        .setUv(sprite.getU((float) (tex[0] + tex[2] * u[i]) / SIZE), sprite.getV((float) (tex[1] + tex[3] * v[i]) / SIZE))
                        .setUv2(0, 0).setNormal((float) n.x, (float) n.y, (float) n.z);
            }
            quads.add(out.bakeQuad());
        }

        void strip(Track t, double s0, double s1, double l0, double h0, double l1, double h1, float[] tex, double out, double up) {
            double u0 = Mth.positiveModulo(s0, 16) / 16, u1 = u0 + (s1 - s0) / 16, m = (s0 + s1) / 2;
            Vec3 base = t.at(m, 0, 0), dir = t.at(m, out, up).subtract(base);
            quad(t.at(s0, l0, h0), t.at(s1, l0, h0), t.at(s1, l1, h1), t.at(s0, l1, h1), tex, u0, u1, 0, 1, dir);
        }

        void box(Track t, double l0, double h0, double s0, double l1, double h1, double s1, float[] tex) {
            for (double y = h0; y < h1 - 1e-6; y += 16) {
                double top = Math.min(y + 16, h1), v = tex == POST ? (top - y) / 16 : 1;
                for (int k = 0; k < 2; k++) {
                    double l = k == 0 ? l0 : l1, s = k == 0 ? s0 : s1, sign = k * 2 - 1;
                    quad(t.at(s0, l, top), t.at(s1, l, top), t.at(s1, l, y), t.at(s0, l, y), tex, 0, 1, 0, v, t.at(8, sign, 0).subtract(t.at(8, 0, 0)));
                    quad(t.at(s, l0, top), t.at(s, l1, top), t.at(s, l1, y), t.at(s, l0, y), tex, 0, 1, 0, v, t.at(8 + sign, 0, 0).subtract(t.at(8, 0, 0)));
                }
            }
            double v = tex == POST ? 0.125 : 1;
            quad(t.at(s0, l0, h1), t.at(s0, l1, h1), t.at(s1, l1, h1), t.at(s1, l0, h1), tex, 0, 1, 0, v, new Vec3(0, 1, 0));
            quad(t.at(s0, l0, h0), t.at(s0, l1, h0), t.at(s1, l1, h0), t.at(s1, l0, h0), tex, 0, 1, 0, v, new Vec3(0, -1, 0));
        }

        void belt(Track t, double from, double to, int parts, int look) {
            for (int i = 0; i < parts; i++) {
                double s0 = from + (to - from) * i / parts, s1 = from + (to - from) * (i + 1) / parts;
                for (int m = -1; m < 2; m += 2) {
                    if ((look & (m < 0 ? ConveyorBlockEntity.LEFT_IN : ConveyorBlockEntity.RIGHT_IN)) != 0) {
                        strip(t, s0, s1, 8 * m, 2.95, 6 * m, 2.95, PLATE, 0, 1);
                        continue;
                    }
                    strip(t, s0, s1, 8 * m, 4, 8 * m, 0, RAIL, m, 0);
                    strip(t, s0, s1, 8 * m, 4, 6 * m, 4, RAIL_TOP, 0, 1);
                    strip(t, s0, s1, 6 * m, 4, 6 * m, 2.95, RAIL_IN, -m, 0);
                }
                strip(t, s0, s1, -8, 0, 8, 0, DARK, 0, -1);
                double v0 = Mth.positiveModulo(s0, 16) / 16, v1 = v0 + (s1 - s0) / 16;
                quad(t.at(s0, -6, 2.95), t.at(s0, 6, 2.95), t.at(s1, 6, 2.95), t.at(s1, -6, 2.95), BAND, 0, 1, 1 - v0, 1 - v1, new Vec3(0, 1, 0));
            }
        }

        void cap(Track t, double s, int dir) {
            Vec3 out = t.at(s + dir, 0, 0).subtract(t.at(s, 0, 0));
            for (int m = -1; m < 2; m += 2) quad(t.at(s, 8 * m, 4), t.at(s, 6 * m, 4), t.at(s, 6 * m, 0), t.at(s, 8 * m, 0), CAP, 0, 1, 0, 1, out);
            quad(t.at(s, -6, 2.95), t.at(s, 6, 2.95), t.at(s, 6, 0), t.at(s, -6, 0), DARK, 0, 1, 0, 1, out);
        }

        void hold(Track t, int kind, int reach) {
            if (kind == ConveyorBlockEntity.LEGS || kind == ConveyorBlockEntity.STACKED) {
                boolean feet = kind == ConveyorBlockEntity.LEGS;
                double y = feet ? 16 - 16 * reach : 4 - 16 * reach;
                for (int m = -1; m < 2; m += 2) {
                    box(t, 7 * m - 1, feet ? y + 1 : y, 7, 7 * m + 1, 0, 9, POST);
                    if (feet) box(t, 7 * m - 2, y, 6, 7 * m + 2, y + 1, 10, FOOT);
                }
                box(t, -6, -2, 7, 6, 0, 9, BAR);
            } else if (kind == ConveyorBlockEntity.CEILING) {
                double y = 16 * reach;
                for (int m = -1; m < 2; m += 2) {
                    box(t, 9 * m - 1, -2, 7, 9 * m + 1, y - 1, 9, POST);
                    box(t, 9 * m - 2, y - 1, 6, 9 * m + 2, y, 10, FOOT);
                }
                box(t, -8, -2, 7, 8, 0, 9, BAR);
            } else {
                double m = kind == ConveyorBlockEntity.WALL_LEFT ? -1 : 1;
                Track w = (s, l, h) -> t.at(s, l * m, h);
                box(w, 7, -7, 6.5, 8, 0, 9.5, FOOT);
                box(w, -7, -2, 7, 7, 0, 9, BAR);
                Track low = (s, l, h) -> w.at(s, l, h - 5 * (l + 4) / 11);
                box(low, -4, -2, 7.2, 7, -1, 8.8, BAR);
            }
        }
    }

    static final class Baked implements IDynamicBakedModel {
        private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());
        private final TextureAtlasSprite sprite, particle;
        private final Map<Long, List<BakedQuad>> cache = new ConcurrentHashMap<>();

        Baked(TextureAtlasSprite sprite, TextureAtlasSprite particle) {
            this.sprite = sprite;
            this.particle = particle;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
            if (side != null) return List.of();
            BlockState s = (state == null ? ConveyorRegistry.BELT.get().defaultBlockState() : state).setValue(Conveyor.POWERED, false);
            Integer l = data.get(ConveyorBlockEntity.LOOK);
            int look = l == null ? 0 : l;
            return cache.computeIfAbsent((long) net.minecraft.world.level.block.Block.getId(s) << 32 | look, k -> build(s, look));
        }

        private List<BakedQuad> build(BlockState s, int look) {
            Builder b = new Builder(sprite);
            ConveyorBeltBlock block = (ConveyorBeltBlock) s.getBlock();
            Direction in = ConveyorBeltBlock.entry(s);
            Track t = (d, side, h) -> block.path(s, in, d, side, h);
            b.belt(t, 0, 16, in == s.getValue(Conveyor.FACING) ? 1 : CURVE_PARTS, look);
            if ((look & ConveyorBlockEntity.FRONT_LONG) != 0) {
                b.belt(t, 16, 24, 1, 0);
                b.cap(t, 24, 1);
            } else if ((look & ConveyorBlockEntity.FRONT_OPEN) != 0) b.cap(t, 16, 1);
            if ((look & ConveyorBlockEntity.BACK_LONG) != 0) {
                b.belt(t, -8, 0, 1, 0);
                b.cap(t, -8, -1);
            } else if ((look & ConveyorBlockEntity.BACK_OPEN) != 0) b.cap(t, 0, -1);
            int kind = look >> ConveyorBlockEntity.HOLD_SHIFT & 7;
            if (kind != 0) b.hold(t, kind, look >> ConveyorBlockEntity.REACH_SHIFT);
            return b.quads;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return SOLID;
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return particle;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
