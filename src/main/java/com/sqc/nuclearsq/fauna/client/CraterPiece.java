package com.sqc.nuclearsq.fauna.client;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class CraterPiece extends CraterChip {
    private static final Map<ResourceLocation, Sheet> SHEETS = new HashMap<>();

    private final Sheet sheet;
    private final float[][] quads;
    private final float mx, my, mz;

    CraterPiece(ClientLevel level, ResourceLocation texture, float[][] quads, float[] bounds, Vec3 p, Vec3 push, Quaternionf turn) {
        super(level, null, p, push, (bounds[3] - bounds[0]) / 16, (bounds[4] - bounds[1]) / 16, (bounds[5] - bounds[2]) / 16);
        sheet = SHEETS.computeIfAbsent(texture, Sheet::new);
        this.quads = quads;
        mx = (bounds[0] + bounds[3]) / 2;
        my = (bounds[1] + bounds[4]) / 2;
        mz = (bounds[2] + bounds[5]) / 2;
        Quaternionf flat = new Quaternionf().rotationX(Mth.PI);
        float w = half.x, h = half.y, d = half.z, thin = Math.min(w, Math.min(h, d));
        if (thin == w) rest.rotateZ(Mth.HALF_PI);
        else if (thin == d) rest.rotateX(Mth.HALF_PI);
        rest.mul(flat);
        at.set(turn);
        before.set(turn);
        setSize(0.2f, thin * 2);
        spin = (5 + 7 * random.nextFloat()) / 20;
        stays = true;
    }

    private record Sheet(ResourceLocation texture) implements ParticleRenderType {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.setShader(GameRenderer::getParticleShader);
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }
    }

    @Override
    public void render(VertexConsumer vc, Camera camera, float pt) {
        float s = Mth.lerp(pt, growBefore, grow) / 16;
        if (s <= 0) return;
        Vec3 c = camera.getPosition();
        Matrix4f m = new Matrix4f().translation((float) (Mth.lerp(pt, xo, x) - c.x), (float) (Mth.lerp(pt, yo, y) - c.y) + bbHeight / 2, (float) (Mth.lerp(pt, zo, z) - c.z)).rotate(before.slerp(at, pt, new Quaternionf())).scale(s).translate(-mx, -my, -mz);
        int light = getLightColor(pt);
        Vector3f v = new Vector3f();
        for (float[] q : quads) for (int i = 0; i < q.length; i += FaunaMesh.STRIDE) {
            m.transformDirection(v.set(q[i], q[i + 1], q[i + 2])).normalize();
            float shade = 0.72f + 0.28f * v.y - 0.08f * Math.abs(v.x);
            for (int j = i + 3; j < i + FaunaMesh.STRIDE; j += 5) {
                m.transformPosition(v.set(q[j], q[j + 1], q[j + 2]));
                vc.addVertex(v.x, v.y, v.z).setUv(q[j + 3], q[j + 4]).setColor(shade, shade, shade, 1).setLight(light);
            }
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return sheet;
    }
}
