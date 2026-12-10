package com.sqc.nuclearsq.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class MeteorSky extends DimensionSpecialEffects {
    public static final int STARS = 2600, BAND = 2400;
    private static VertexBuffer stars;

    private MeteorSky() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @SubscribeEvent
    public static void onRegister(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "meteor"), new MeteorSky());
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return Vec3.ZERO;
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        if (stars == null) {
            stars = new VertexBuffer(VertexBuffer.Usage.STATIC);
            stars.bind();
            stars.upload(mesh());
            VertexBuffer.unbind();
        }
        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        pose.mulPose(Axis.XP.rotationDegrees(23.0f));
        pose.mulPose(Axis.YP.rotationDegrees(((ticks % 360000) + partialTick) * 0.001f));
        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        stars.bind();
        stars.drawWithShader(pose.last().pose(), projectionMatrix, GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        setupFog.run();
        return true;
    }

    private static MeshData mesh() {
        RandomSource rnd = RandomSource.create(20261208L);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Vector3f back = new Vector3f(0.0f, 0.0f, -1.0f);
        for (int i = 0; i < STARS + BAND; i++) {
            boolean band = i >= STARS;
            Vector3f dir;
            if (band) {
                float a = rnd.nextFloat() * Mth.TWO_PI;
                dir = new Vector3f(Mth.cos(a), (float) rnd.nextGaussian() * 0.09f, Mth.sin(a));
            } else {
                dir = new Vector3f((float) rnd.nextGaussian(), (float) rnd.nextGaussian(), (float) rnd.nextGaussian());
            }
            if (dir.lengthSquared() < 1.0E-4f) continue;
            dir.normalize(100.0f);
            float big = rnd.nextFloat();
            float size = band ? 0.07f + rnd.nextFloat() * 0.11f : 0.1f + big * big * big * 0.42f;
            float light = band ? 0.22f + rnd.nextFloat() * 0.33f : 0.45f + rnd.nextFloat() * 0.55f;
            float r = light, g = light, bl = light;
            int tint = rnd.nextInt(10);
            if (tint == 0) {
                r *= 0.72f;
                g *= 0.84f;
            } else if (tint == 1) {
                g *= 0.92f;
                bl *= 0.7f;
            } else if (tint == 2) {
                g *= 0.72f;
                bl *= 0.58f;
            }
            Quaternionf q = new Quaternionf().rotateTo(back, dir).rotateZ(rnd.nextFloat() * Mth.TWO_PI);
            corner(b, q, dir, size, -size, r, g, bl);
            corner(b, q, dir, size, size, r, g, bl);
            corner(b, q, dir, -size, size, r, g, bl);
            corner(b, q, dir, -size, -size, r, g, bl);
        }
        return b.buildOrThrow();
    }

    private static void corner(BufferBuilder b, Quaternionf q, Vector3f dir, float x, float y, float r, float g, float bl) {
        Vector3f v = new Vector3f(x, y, 0.0f).rotate(q).add(dir);
        b.addVertex(v.x, v.y, v.z).setColor(r, g, bl, 1.0f);
    }
}
