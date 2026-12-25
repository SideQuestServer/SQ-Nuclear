package com.sqc.nuclearsq.camera.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.sqc.nuclearsq.camera.MonitorBlockEntity;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.crane.client.CraneRenderer;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.client.BigMachineRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CameraModels {
    static final float NEAR = 0.05f;
    static final int STATIC = 1, DYNAMIC = 2;
    private static final int MAX_ENTITIES = 96;
    private static ByteBufferBuilder bytes;
    private static MultiBufferSource.BufferSource buffers;

    private static final CraneRenderer CRANE = new CraneRenderer(null);

    private static final RenderType PANEL = RenderType.create("nuclearsq_camera_panel", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
            VertexFormat.Mode.QUADS, 1536, false, true, RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> Minecraft.getInstance().gameRenderer.getShader("rendertype_text_background")))
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .createCompositeState(false));

    private static MultiBufferSource feed(MultiBufferSource.BufferSource inner) {
        return type -> inner.getBuffer(type.format() == DefaultVertexFormat.POSITION_COLOR_LIGHTMAP && type.mode() == VertexFormat.Mode.QUADS ? PANEL : type);
    }

    private final List<BlockEntity> machines = new ArrayList<>();
    private long scannedAt;
    private int version;

    long signature() {
        long h = version;
        for (BlockEntity be : machines) {
            if (!(be instanceof BigMachineBlockEntity bm)) continue;
            h = h * 31 + bm.cherenkov();
            for (com.sqc.nuclearsq.machine.big.RodShaft s : bm.shafts()) h = h * 31 + Float.floatToIntBits(s.open()) * 17L + Float.floatToIntBits(s.shown());
        }
        return h;
    }

    private void scan(ClientLevel level, VoxelVolume volume, Vec3 eye, float far) {
        long now = System.nanoTime();
        if (now - scannedAt < 1_000_000_000L) return;
        scannedAt = now;
        List<BlockEntity> old = new ArrayList<>(machines);
        machines.clear();
        var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        int reach = (int) Math.ceil(far) + 16;
        int ex = (int) Math.floor(eye.x), ez = (int) Math.floor(eye.z);
        BlockPos o = volume.origin;
        AABB area = new AABB(o.getX(), o.getY(), o.getZ(), o.getX() + VoxelVolume.SX, o.getY() + VoxelVolume.SY, o.getZ() + VoxelVolume.SZ);
        for (int cx = (ex - reach) >> 4; cx <= (ex + reach) >> 4; cx++)
            for (int cz = (ez - reach) >> 4; cz <= (ez + reach) >> 4; cz++) {
                LevelChunk c = level.getChunkSource().getChunk(cx, cz, false);
                if (c == null) continue;
                for (BlockEntity be : c.getBlockEntities().values()) {
                    BlockEntityRenderer<BlockEntity> r = dispatcher.getRenderer(be);
                    if (r == null) continue;
                    AABB box = r.getRenderBoundingBox(be);
                    boolean wanted = be instanceof BigMachineBlockEntity m ? m.formedRot() >= 0 && box.intersects(area)
                            : !(be instanceof MonitorBlockEntity) && volume.contains(be.getBlockPos());
                    if (wanted && near(box, eye, far)) machines.add(be);
                }
            }
        if (!old.equals(machines)) version++;
    }

    private static boolean near(AABB box, Vec3 eye, float far) {
        double dx = Math.max(Math.max(box.minX - eye.x, eye.x - box.maxX), 0);
        double dy = Math.max(Math.max(box.minY - eye.y, eye.y - box.maxY), 0);
        double dz = Math.max(Math.max(box.minZ - eye.z, eye.z - box.maxZ), 0);
        return dx * dx + dy * dy + dz * dz <= (double) far * far;
    }

    void draw(ClientLevel level, VoxelVolume volume, ModelMeshes meshes, float partial, Vec3 eye, Vec3 fwd, Vec3 up, float tanHalf, float aspect, float far,
              float[] fog, int pass) {
        scan(level, volume, eye, far);
        boolean statics = (pass & STATIC) != 0, dynamics = (pass & DYNAMIC) != 0;
        Minecraft mc = Minecraft.getInstance();
        if (buffers == null) {
            bytes = new ByteBufferBuilder(1 << 20);
            buffers = MultiBufferSource.immediate(bytes);
        }
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        float[] fogColor = RenderSystem.getShaderFogColor().clone();
        FogShape fogShape = RenderSystem.getShaderFogShape();
        RenderSystem.backupProjectionMatrix();
        Matrix4f projection = new Matrix4f().perspective(2f * (float) Math.atan(tanHalf), aspect, NEAR, far);
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity();
        mv.lookAlong((float) fwd.x, (float) fwd.y, (float) fwd.z, (float) up.x, (float) up.y, (float) up.z);
        RenderSystem.applyModelViewMatrix();
        Frustum frustum = new Frustum(new Matrix4f(mv), projection);
        frustum.prepare(eye.x, eye.y, eye.z);
        RenderSystem.setShaderFogStart(far * 0.55f);
        RenderSystem.setShaderFogEnd(far);
        RenderSystem.setShaderFogColor(fog[0], fog[1], fog[2]);
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        Lighting.setupLevel();
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        mc.gameRenderer.overlayTexture().setupOverlayColor();
        MultiBufferSource buffers = feed(CameraModels.buffers);
        PoseStack pose = new PoseStack();
        EntityRenderDispatcher entities = mc.getEntityRenderDispatcher();
        try {
            if (statics) meshes.draw(eye, mv, projection, frustum);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            for (BlockEntity be : machines) {
                if (be.isRemoved() || be instanceof BigMachineBlockEntity bm && bm.formedRot() < 0) continue;
                if (!dynamics && !(be instanceof BigMachineBlockEntity)) continue;
                BlockPos p = be.getBlockPos();
                BlockEntityRenderer<BlockEntity> r = mc.getBlockEntityRenderDispatcher().getRenderer(be);
                if (r == null) continue;
                AABB box = r.getRenderBoundingBox(be);
                if (!near(box, eye, far) || !frustum.isVisible(box)) continue;
                pose.pushPose();
                pose.translate(p.getX() - eye.x, p.getY() - eye.y, p.getZ() - eye.z);
                try {
                    if (be instanceof BigMachineBlockEntity bm && (Object) r instanceof BigMachineRenderer big) big.renderOffscreen(bm, partial, pose, buffers, statics, dynamics);
                    else r.render(be, partial, pose, buffers, LevelRenderer.getLightColor(level, p), OverlayTexture.NO_OVERLAY);
                } catch (RuntimeException ex) {
                    scannedAt = 0;
                } finally {
                    pose.popPose();
                }
            }
            if (dynamics) for (CraneEndBlockEntity crane : CraneEndBlockEntity.clientCranes(level)) {
                AABB box = CRANE.getRenderBoundingBox(crane);
                if (!near(box, eye, far) || !frustum.isVisible(box)) continue;
                BlockPos p = crane.getBlockPos();
                pose.pushPose();
                pose.translate(p.getX() - eye.x, p.getY() - eye.y, p.getZ() - eye.z);
                try {
                    CRANE.render(crane, partial, pose, buffers, 0, OverlayTexture.NO_OVERLAY);
                } catch (RuntimeException ex) {
                    scannedAt = 0;
                } finally {
                    pose.popPose();
                }
            }
            if (dynamics && entities.camera != null) {
                BlockPos o = volume.origin;
                AABB area = new AABB(o.getX(), o.getY(), o.getZ(), o.getX() + VoxelVolume.SX, o.getY() + VoxelVolume.SY, o.getZ() + VoxelVolume.SZ);
                entities.overrideCameraOrientation(new Quaternionf().rotationYXZ((float) (Math.PI - Math.atan2(-fwd.x, fwd.z)), (float) Math.asin(fwd.y), 0f));
                entities.setRenderShadow(false);
                try {
                    int n = 0;
                    for (Entity e : level.getEntities((Entity) null, area, e -> !e.isSpectator() && !e.isInvisible())) {
                        if (n++ >= MAX_ENTITIES) break;
                        double x = Mth.lerp(partial, e.xOld, e.getX()), y = Mth.lerp(partial, e.yOld, e.getY()), z = Mth.lerp(partial, e.zOld, e.getZ());
                        if (eye.distanceToSqr(x, y, z) > (double) far * far || !frustum.isVisible(e.getBoundingBoxForCulling().inflate(0.5))) continue;
                        try {
                            entities.render(e, x - eye.x, y - eye.y, z - eye.z, Mth.lerp(partial, e.yRotO, e.getYRot()), partial, pose, buffers,
                                    entities.getPackedLightCoords(e, partial));
                        } catch (RuntimeException ex) {
                            scannedAt = 0;
                        }
                    }
                } finally {
                    entities.setRenderShadow(true);
                    entities.overrideCameraOrientation(mc.gameRenderer.getMainCamera().rotation());
                }
            }
            CameraModels.buffers.endBatch();
        } finally {
            mc.gameRenderer.overlayTexture().teardownOverlayColor();
            mc.gameRenderer.lightTexture().turnOffLightLayer();
            RenderSystem.restoreProjectionMatrix();
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogColor(fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
            RenderSystem.setShaderFogShape(fogShape);
        }
    }
}
