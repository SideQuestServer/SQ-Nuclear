package com.sqc.nuclearsq.tool.client;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

final class BuildingGhost {
    static final int MAX = 8192;
    private static final int ALPHA = 150, STRIDE = 8;

    final BlockPos[] rel;
    private final int[] start;
    private final float[] v;
    private final int[] c;

    private BuildingGhost(BlockPos[] rel, int[] start, float[] v, int[] c) {
        this.rel = rel;
        this.start = start;
        this.v = v;
        this.c = c;
    }

    @Nullable
    static BuildingGhost of(Map<BlockPos, BlockState> blocks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        Scene scene = new Scene(blocks, mc);
        List<BlockPos> visible = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            if (e.getValue().getRenderShape() != RenderShape.MODEL) continue;
            for (Direction d : Direction.values()) {
                BlockPos n = e.getKey().relative(d);
                BlockState ns = blocks.get(n);
                if (ns == null || !ns.isSolidRender(scene, n)) {
                    visible.add(e.getKey());
                    break;
                }
            }
        }
        if (visible.size() > MAX) return null;
        BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
        Capture cap = new Capture();
        PoseStack ps = new PoseStack();
        RandomSource random = RandomSource.create();
        int[] start = new int[visible.size() + 1];
        for (int i = 0; i < visible.size(); i++) {
            BlockPos p = visible.get(i);
            BlockState st = blocks.get(p);
            start[i] = cap.c.size();
            ps.pushPose();
            ps.translate(p.getX(), p.getY(), p.getZ());
            try {
                BakedModel model = dispatcher.getBlockModel(st);
                long seed = st.getSeed(p);
                for (RenderType type : model.getRenderTypes(st, RandomSource.create(seed), ModelData.EMPTY)) {
                    dispatcher.getModelRenderer().tesselateBlock(scene, model, st, p, ps, cap, true, random, seed, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                }
            } catch (RuntimeException ex) {
                cap.cut(start[i]);
            }
            ps.popPose();
        }
        start[visible.size()] = cap.c.size();
        return new BuildingGhost(visible.toArray(BlockPos[]::new), start, cap.v.toFloatArray(), cap.c.toIntArray());
    }

    void draw(PoseStack ps, VertexConsumer vc, Vec3 cam, BlockPos anchor, @Nullable BitSet hidden) {
        ps.pushPose();
        ps.translate(anchor.getX() - cam.x, anchor.getY() - cam.y, anchor.getZ() - cam.z);
        PoseStack.Pose pose = ps.last();
        for (int b = 0; b < rel.length; b++) {
            if (hidden != null && hidden.get(b)) continue;
            for (int i = start[b]; i < start[b + 1]; i++) {
                int k = i * STRIDE, col = c[i];
                vc.addVertex(pose, v[k], v[k + 1], v[k + 2]).setColor(col >> 16 & 255, col >> 8 & 255, col & 255, ALPHA).setUv(v[k + 3], v[k + 4])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, v[k + 5], v[k + 6], v[k + 7]);
            }
        }
        ps.popPose();
    }

    private static final class Capture implements VertexConsumer {
        final FloatArrayList v = new FloatArrayList();
        final IntArrayList c = new IntArrayList();

        void cut(int vertices) {
            v.size(vertices * STRIDE);
            c.size(vertices);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            v.add(x);
            v.add(y);
            v.add(z);
            v.add(0f);
            v.add(0f);
            v.add(0f);
            v.add(1f);
            v.add(0f);
            c.add(0xFFFFFF);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            c.set(c.size() - 1, r << 16 | g << 8 | b);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float w) {
            v.set(v.size() - 5, u);
            v.set(v.size() - 4, w);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int w) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int w) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            v.set(v.size() - 3, x);
            v.set(v.size() - 2, y);
            v.set(v.size() - 1, z);
            return this;
        }
    }

    private static final class Scene implements BlockAndTintGetter {
        private final Map<BlockPos, BlockState> blocks;
        private final Minecraft mc;

        Scene(Map<BlockPos, BlockState> blocks, Minecraft mc) {
            this.blocks = blocks;
            this.mc = mc;
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return mc.level.getShade(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return mc.level.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return mc.level.getBlockTint(mc.player.blockPosition(), resolver);
        }

        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            return 15;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int darkening) {
            return 15;
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState st = blocks.get(pos);
            return st == null ? Blocks.AIR.defaultBlockState() : st;
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return mc.level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return mc.level.getMinBuildHeight();
        }
    }
}
