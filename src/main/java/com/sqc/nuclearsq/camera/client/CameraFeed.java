package com.sqc.nuclearsq.camera.client;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.sqc.nuclearsq.camera.CameraBlock;
import com.sqc.nuclearsq.camera.CameraBlockEntity;
import com.sqc.nuclearsq.camera.CameraConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class CameraFeed {
    static final int SLOW_W = 128, SLOW_H = 72;
    private static final int[] STEPS = {144, 240, 360, 480, 720};
    private static final double FAR_SQ = 16 * 16;
    private static final float SCALE = 0.7f;
    private static final long REFRESH_NS = 2_000_000_000L;
    private static int counter;

    private static final class FeedTexture extends AbstractTexture {
        void use(int glId) {
            this.id = glId;
        }

        @Override
        public void load(ResourceManager manager) {}

        @Override
        public void setFilter(boolean blur, boolean mipmap) {
            super.setFilter(false, true);
        }

        @Override
        public void releaseId() {
            this.id = -1;
        }
    }

    final BlockPos camera;
    final ResourceLocation location;
    private final VoxelVolume volume;
    private final FeedTexture texture = new FeedTexture();
    private final ModelMeshes meshes;
    private TextureTarget target, cache;
    private long cacheKey, cachedAt;
    private int cacheVolume;
    private long cacheModels;
    private boolean queryFull;
    private long lastFrame, lastWanted;
    private static final float FAR = VoxelVolume.SX * 0.7f;
    private final CameraModels models = new CameraModels();
    private boolean hasFrame, slow, freed;
    private int query = -1, query2 = -1, query3 = -1, slowFrames, mipFor = -1;
    private long cpuNs, gpuNs;
    private int height = -1, lower;
    private double distSq;
    private boolean queryPending;

    CameraFeed(BlockPos camera) {
        this.camera = camera.immutable();
        this.volume = new VoxelVolume(this.camera);
        this.meshes = new ModelMeshes(volume, this.camera);
        this.location = ResourceLocation.fromNamespaceAndPath("nuclearsq", "camera_feed/" + counter++);
        Minecraft.getInstance().getTextureManager().register(location, texture);
        lastWanted = System.nanoTime();
    }

    boolean hasFrame() {
        return hasFrame;
    }

    float progress() {
        return volume.progress();
    }

    VoxelVolume volume() {
        return volume;
    }

    void want(double distSq, int px) {
        lastWanted = System.nanoTime();
        this.distSq = distSq;
        int max = CameraConfig.height(), h = max;
        for (int step : STEPS) {
            if (step >= px) {
                h = Math.min(step, max);
                break;
            }
        }
        if (height < 0 || h > height) {
            height = h;
            lower = 0;
        } else if (h < height) {
            if (++lower > 60) {
                height = h;
                lower = 0;
            }
        } else {
            lower = 0;
        }
    }

    long lastFrame() {
        return lastFrame;
    }

    long lastWanted() {
        return lastWanted;
    }

    long cost() {
        return Math.max(cpuNs, gpuNs);
    }

    boolean due(long now) {
        boolean hold = CameraHold.active(camera);
        int fps = distSq > FAR_SQ && !hold ? Math.max(1, CameraConfig.fps() / 2) : CameraConfig.fps();
        return now - lastFrame >= Math.max(1_000_000_000L / Math.max(1, fps), 2 * CameraFeeds.frameNs());
    }

    private void ensureTarget() {
        int h = slow ? SLOW_H : Math.max(SLOW_H, Math.round((height > 0 ? height : CameraConfig.height()) * SCALE));
        int w = slow ? SLOW_W : Math.round(h * 16f / 9f);
        if (target == null) {
            target = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_NEAREST);
            target.setClearColor(0f, 0f, 0f, 1f);
        } else if (target.width != w || target.height != h) {
            target.resize(w, h, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_NEAREST);
        }
        if (mipFor != target.getColorTextureId()) {
            mipFor = target.getColorTextureId();
            GlStateManager._bindTexture(mipFor);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 31 - Integer.numberOfLeadingZeros(Math.max(w, h)));
        }
        texture.use(target.getColorTextureId());
    }

    boolean render(ClientLevel level, float partial, long now) {
        if (!(level.getBlockEntity(camera) instanceof CameraBlockEntity be) || !be.powered()) return false;
        int program = FeedShader.program();
        if (program < 0) return false;
        long cpu0 = System.nanoTime();
        readQuery();
        ensureTarget();
        lastFrame = now;

        BlockState state = be.getBlockState();
        float t = (level.getGameTime() + partial) / 20f;
        float yaw = CameraBlock.baseYaw(state) + CameraHold.yaw(be, partial) + (be.sweep() ? 45f * Mth.sin(t * Mth.TWO_PI / 12f) : 0f);
        float pitch = Mth.clamp(CameraBlock.basePitch(state) + CameraHold.pitch(be, partial), -89f, 89f);
        float yr = yaw * Mth.DEG_TO_RAD, pr = pitch * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yr) * Mth.cos(pr), Mth.sin(pr), Mth.cos(yr) * Mth.cos(pr));
        Vec3 right = fwd.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(fwd).normalize();
        Vec3 eye = Vec3.atCenterOf(camera).add(fwd.scale(0.3));
        BlockPos o = volume.origin;

        meshes.work(level);
        float tanHalf = (float) Math.tan(CameraHold.fov(be, partial) * Mth.DEG_TO_RAD / 2);
        float day = level.dimensionType().hasSkyLight() ? (level.getSkyDarken(partial) - 0.2f) / 0.8f : 0f;
        float fogDim = 0.55f + 0.45f * Mth.clamp(day, 0f, 1f);
        boolean still = !be.sweep() && !CameraHold.active(camera);
        long key = (long) Float.floatToIntBits(yaw) * 31L + Float.floatToIntBits(pitch) * 961L + Float.floatToIntBits(tanHalf) + ((long) target.width << 40) + ((long) target.height << 20);
        boolean reuse = still && cache != null && cache.width == target.width && cache.height == target.height && cacheKey == key
                && cacheVolume == volume.version() && cacheModels == models.signature() && now - cachedAt < REFRESH_NS;
        boolean timed = !slow && !queryPending && GL.getCapabilities().OpenGL33;
        if (timed) {
            if (query < 0) {
                query = GL15.glGenQueries();
                query2 = GL15.glGenQueries();
                query3 = GL15.glGenQueries();
            }
            GL33.glQueryCounter(query, GL33.GL_TIMESTAMP);
        }
        if (timed) queryFull = !reuse;
        target.bindWrite(true);
        if (reuse) {
            copy(cache, target);
            target.bindWrite(true);
            if (timed) GL33.glQueryCounter(query2, GL33.GL_TIMESTAMP);
        } else {
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_ALWAYS);
            RenderSystem.depthMask(true);
            RenderSystem.disableCull();
            GlStateManager._glUseProgram(program);
            int atlas = Minecraft.getInstance().getTextureManager().getTexture(InventoryMenu.BLOCK_ATLAS).getId();
            int prevActive = GlStateManager._getActiveTexture();
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(atlas);
            GlStateManager._activeTexture(GL13.GL_TEXTURE3);
            GlStateManager._bindTexture(SpriteTable.texture());
            GlStateManager._activeTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, volume.texA());
            GlStateManager._activeTexture(GL13.GL_TEXTURE2);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, volume.texB());
            GlStateManager._activeTexture(GL13.GL_TEXTURE4);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, volume.texBricks());
            GL20.glUniform1i(FeedShader.loc("Atlas"), 0);
            GL20.glUniform1i(FeedShader.loc("Bricks"), 4);
            GL20.glUniform1i(FeedShader.loc("Vox"), 1);
            GL20.glUniform1i(FeedShader.loc("Tint"), 2);
            GL20.glUniform1i(FeedShader.loc("Sprites"), 3);
            GL20.glUniform3f(FeedShader.loc("CamPos"), (float) (eye.x - o.getX()), (float) (eye.y - o.getY()), (float) (eye.z - o.getZ()));
            GL20.glUniform3f(FeedShader.loc("Fwd"), (float) fwd.x, (float) fwd.y, (float) fwd.z);
            GL20.glUniform3f(FeedShader.loc("Right"), (float) right.x, (float) right.y, (float) right.z);
            GL20.glUniform3f(FeedShader.loc("Up"), (float) up.x, (float) up.y, (float) up.z);
            GL20.glUniform1f(FeedShader.loc("TanHalf"), tanHalf);
            GL20.glUniform1f(FeedShader.loc("Aspect"), target.width / (float) target.height);
            GL20.glUniform3i(FeedShader.loc("SkipCell"), camera.getX() - o.getX(), camera.getY() - o.getY(), camera.getZ() - o.getZ());
            GL20.glUniform1f(FeedShader.loc("Daylight"), Mth.clamp(day, 0.08f, 1f));
            Vec3 sky = level.getSkyColor(eye, partial);
            GL20.glUniform3f(FeedShader.loc("SkyColor"), (float) sky.x, (float) sky.y, (float) sky.z);
            GL20.glUniform3f(FeedShader.loc("FogColor"), 0.62f * fogDim, 0.7f * fogDim, 0.82f * fogDim);
            GL20.glUniform1f(FeedShader.loc("FarDist"), FAR);
            GL20.glUniform3i(FeedShader.loc("VolSize"), VoxelVolume.SX, VoxelVolume.SY, VoxelVolume.SZ);
            GL20.glUniform1f(FeedShader.loc("Near"), CameraModels.NEAR);
            GL20.glUniform1f(FeedShader.loc("Seed"), (now / 40_000_000L) % 977);
            GL20.glUniform1i(FeedShader.loc("EntCount"), 0);
            GlStateManager._glBindVertexArray(FeedShader.vao());
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
            if (timed) {
                GL33.glQueryCounter(query2, GL33.GL_TIMESTAMP);
            }
            GlStateManager._glBindVertexArray(0);
            com.mojang.blaze3d.vertex.BufferUploader.invalidate();
            GlStateManager._activeTexture(GL13.GL_TEXTURE4);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
            GlStateManager._activeTexture(GL13.GL_TEXTURE2);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
            GlStateManager._activeTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
            GlStateManager._activeTexture(prevActive);
            GlStateManager._glUseProgram(0);
            var reset = GameRenderer.getPositionShader();
            if (reset != null) reset.clear();
        }
        float[] fog = {0.62f * fogDim, 0.7f * fogDim, 0.82f * fogDim};
        if (!reuse) {
            models.draw(level, volume, meshes, partial, eye, fwd, up, tanHalf, target.width / (float) target.height, FAR, fog,
                    still ? CameraModels.STATIC : CameraModels.STATIC | CameraModels.DYNAMIC);
            if (still) {
                if (cache == null) cache = new TextureTarget(target.width, target.height, true, Minecraft.ON_OSX);
                else if (cache.width != target.width || cache.height != target.height) cache.resize(target.width, target.height, Minecraft.ON_OSX);
                copy(target, cache);
                target.bindWrite(true);
                cacheKey = key;
                cacheVolume = volume.version();
                cacheModels = models.signature();
                cachedAt = now;
            }
        }
        if (still) models.draw(level, volume, meshes, partial, eye, fwd, up, tanHalf, target.width / (float) target.height, FAR, fog, CameraModels.DYNAMIC);
        if (timed) {
            GL33.glQueryCounter(query3, GL33.GL_TIMESTAMP);
            queryPending = true;
        }
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        GlStateManager._bindTexture(target.getColorTextureId());
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        hasFrame = true;
        cpuNs = System.nanoTime() - cpu0;
        return true;
    }

    private static void copy(TextureTarget from, TextureTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    private void readQuery() {
        if (!queryPending || query < 0) return;
        if (GL15.glGetQueryObjecti(query3, GL15.GL_QUERY_RESULT_AVAILABLE) == 0) return;
        long start = GL33.glGetQueryObjecti64(query, GL15.GL_QUERY_RESULT);
        long ns = GL33.glGetQueryObjecti64(query2, GL15.GL_QUERY_RESULT) - start;
        gpuNs = GL33.glGetQueryObjecti64(query3, GL15.GL_QUERY_RESULT) - start;
        queryPending = false;
        if (!queryFull) return;
        if (ns / 1000 > CameraConfig.slowGpuMicros()) {
            if (++slowFrames >= 10) slow = true;
        } else {
            slowFrames = Math.max(0, slowFrames - 1);
        }
    }

    void free() {
        if (freed) return;
        freed = true;
        Minecraft.getInstance().getTextureManager().release(location);
        if (target != null) target.destroyBuffers();
        if (cache != null) cache.destroyBuffers();
        if (query >= 0) {
            GL15.glDeleteQueries(query);
            GL15.glDeleteQueries(query2);
            GL15.glDeleteQueries(query3);
        }
        volume.free();
        meshes.free();
    }
}
