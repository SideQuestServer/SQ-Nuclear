package com.sqc.nuclearsq.camera.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

final class ModelMeshes {
    private static final int PER_FRAME = 2;
    private static ByteBufferBuilder bytesSolid, bytesTranslucent;

    private final VoxelVolume volume;
    private final BlockPos skip;
    private final VertexBuffer[] solid = new VertexBuffer[VoxelVolume.SECTIONS];
    private final VertexBuffer[] translucent = new VertexBuffer[VoxelVolume.SECTIONS];
    private final RandomSource random = RandomSource.create();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private int next;

    ModelMeshes(VoxelVolume volume, BlockPos skip) {
        this.volume = volume;
        this.skip = skip;
    }

    void work(ClientLevel level) {
        int built = 0;
        for (int i = 0; i < VoxelVolume.SECTIONS && built < PER_FRAME; i++) {
            int s = (next + i) % VoxelVolume.SECTIONS;
            if (!volume.takeMeshDirty(s)) continue;
            build(level, s);
            built++;
            if (built == PER_FRAME) next = (s + 1) % VoxelVolume.SECTIONS;
        }
        if (built > 0) VertexBuffer.unbind();
    }

    private void build(ClientLevel level, int s) {
        if (bytesSolid == null) {
            bytesSolid = new ByteBufferBuilder(1 << 18);
            bytesTranslucent = new ByteBufferBuilder(1 << 16);
        }
        BufferBuilder a = null, b = null;
        if (volume.modelCount(s) > 0) {
            int x0 = VoxelVolume.sectionX(s) * 16, y0 = VoxelVolume.sectionY(s) * 16, z0 = VoxelVolume.sectionZ(s) * 16;
            BlockRenderDispatcher renderer = Minecraft.getInstance().getBlockRenderer();
            PoseStack pose = new PoseStack();
            BlockPos o = volume.origin;
            for (int x = 0; x < 16; x++)
                for (int y = 0; y < 16; y++)
                    for (int z = 0; z < 16; z++) {
                        if (!volume.modelAt(x0 + x, y0 + y, z0 + z)) continue;
                        cursor.set(o.getX() + x0 + x, o.getY() + y0 + y, o.getZ() + z0 + z);
                        if (cursor.equals(skip)) continue;
                        BlockState state = level.getBlockState(cursor);
                        if (state.getRenderShape() != RenderShape.MODEL) continue;
                        BakedModel model = renderer.getBlockModel(state);
                        ModelData data = model.getModelData(level, cursor, state, level.getModelData(cursor));
                        long seed = state.getSeed(cursor);
                        random.setSeed(seed);
                        pose.pushPose();
                        pose.translate(x, y, z);
                        try {
                            for (RenderType type : model.getRenderTypes(state, random, data)) {
                                BufferBuilder to;
                                if (type == RenderType.translucent()) {
                                    if (b == null) b = new BufferBuilder(bytesTranslucent, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                                    to = b;
                                } else {
                                    if (a == null) a = new BufferBuilder(bytesSolid, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                                    to = a;
                                }
                                random.setSeed(seed);
                                renderer.renderBatched(state, cursor, level, pose, to, false, random, data, type);
                            }
                        } catch (RuntimeException ignored) {
                        }
                        pose.popPose();
                    }
        }
        upload(solid, s, a);
        upload(translucent, s, b);
    }

    private static void upload(VertexBuffer[] buffers, int s, BufferBuilder builder) {
        MeshData mesh = null;
        if (builder != null) {
            try {
                mesh = builder.build();
            } catch (RuntimeException ignored) {
            }
        }
        if (mesh == null) {
            if (buffers[s] != null) buffers[s].close();
            buffers[s] = null;
            return;
        }
        if (buffers[s] == null) buffers[s] = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffers[s].bind();
        buffers[s].upload(mesh);
    }

    void draw(Vec3 eye, Matrix4f view, Matrix4f projection, Frustum frustum) {
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        boolean any = pass(solid, GameRenderer.getRendertypeCutoutShader(), eye, view, projection, frustum);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        any |= pass(translucent, GameRenderer.getRendertypeTranslucentShader(), eye, view, projection, frustum);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        if (any) VertexBuffer.unbind();
    }

    private boolean pass(VertexBuffer[] buffers, ShaderInstance shader, Vec3 eye, Matrix4f view, Matrix4f projection, Frustum frustum) {
        if (shader == null) return false;
        boolean any = false;
        BlockPos o = volume.origin;
        Matrix4f mv = new Matrix4f();
        for (int s = 0; s < VoxelVolume.SECTIONS; s++) {
            VertexBuffer vb = buffers[s];
            if (vb == null) continue;
            int bx = o.getX() + VoxelVolume.sectionX(s) * 16, by = o.getY() + VoxelVolume.sectionY(s) * 16, bz = o.getZ() + VoxelVolume.sectionZ(s) * 16;
            if (!frustum.isVisible(new AABB(bx, by, bz, bx + 16, by + 16, bz + 16))) continue;
            if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0f, 0f, 0f);
            mv.set(view).translate((float) (o.getX() + VoxelVolume.sectionX(s) * 16 - eye.x), (float) (o.getY() + VoxelVolume.sectionY(s) * 16 - eye.y),
                    (float) (o.getZ() + VoxelVolume.sectionZ(s) * 16 - eye.z));
            vb.bind();
            vb.drawWithShader(mv, projection, shader);
            any = true;
        }
        return any;
    }

    void free() {
        for (int s = 0; s < VoxelVolume.SECTIONS; s++) {
            if (solid[s] != null) solid[s].close();
            if (translucent[s] != null) translucent[s].close();
            solid[s] = translucent[s] = null;
        }
    }

    static void close() {
        if (bytesSolid != null) bytesSolid.close();
        if (bytesTranslucent != null) bytesTranslucent.close();
        bytesSolid = bytesTranslucent = null;
    }
}
