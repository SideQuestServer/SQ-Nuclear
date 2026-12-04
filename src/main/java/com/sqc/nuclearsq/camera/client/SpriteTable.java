package com.sqc.nuclearsq.camera.client;

import java.nio.FloatBuffer;
import java.util.IdentityHashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.GlStateManager;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

final class SpriteTable {
    static final int W = 1024, H = 16, MAX = W * H;

    private static final Map<TextureAtlasSprite, Integer> IDS = new IdentityHashMap<>();
    private static int texture = -1;
    private static int next = 1;

    private SpriteTable() {}

    static int texture() {
        if (texture < 0) {
            texture = GlStateManager._genTexture();
            GlStateManager._bindTexture(texture);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, W, H, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (FloatBuffer) null);
            IDS.clear();
            next = 1;
        }
        return texture;
    }

    static int id(TextureAtlasSprite sprite) {
        Integer known = IDS.get(sprite);
        if (known != null) return known;
        if (next >= MAX) return 0;
        int id = next++;
        IDS.put(sprite, id);
        GlStateManager._bindTexture(texture());
        VoxelVolume.resetUnpack();
        FloatBuffer buf = MemoryUtil.memAllocFloat(4);
        try {
            buf.put(sprite.getU0()).put(sprite.getV0()).put(sprite.getU1()).put(sprite.getV1()).flip();
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, id % W, id / W, 1, 1, GL11.GL_RGBA, GL11.GL_FLOAT, buf);
        } finally {
            MemoryUtil.memFree(buf);
        }
        return id;
    }

    static void reset() {
        if (texture >= 0) GlStateManager._deleteTexture(texture);
        texture = -1;
        IDS.clear();
        next = 1;
    }
}
