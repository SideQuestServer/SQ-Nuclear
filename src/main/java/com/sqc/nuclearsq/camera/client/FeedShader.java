package com.sqc.nuclearsq.camera.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.logging.LogUtils;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

final class FeedShader {
    private static int program = -1, vao = -1;
    private static boolean failed;
    private static final Map<String, Integer> UNIFORMS = new HashMap<>();

    private FeedShader() {}

    static boolean failed() {
        return failed;
    }

    static int program() {
        if (program >= 0 || failed) return program;
        try {
            int vs = compile(GL20.GL_VERTEX_SHADER, read("feed.vsh"));
            int fs = compile(GL20.GL_FRAGMENT_SHADER, read("feed.fsh"));
            int p = GlStateManager.glCreateProgram();
            GlStateManager.glAttachShader(p, vs);
            GlStateManager.glAttachShader(p, fs);
            GlStateManager.glLinkProgram(p);
            GlStateManager.glDeleteShader(vs);
            GlStateManager.glDeleteShader(fs);
            if (GlStateManager.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                String log = GlStateManager.glGetProgramInfoLog(p, 32768);
                GlStateManager.glDeleteProgram(p);
                throw new IllegalStateException(log);
            }
            program = p;
            vao = GL30.glGenVertexArrays();
            UNIFORMS.clear();
        } catch (Exception e) {
            failed = true;
            LogUtils.getLogger().warn("Camera feed shader unavailable, camera monitors show no picture: {}", e.getMessage());
        }
        return program;
    }

    static int vao() {
        return vao;
    }

    static int loc(String name) {
        return UNIFORMS.computeIfAbsent(name, n -> GlStateManager._glGetUniformLocation(program, n));
    }

    private static String read(String file) throws IOException {
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "camera/" + file);
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(rl)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static int compile(int type, String src) {
        int s = GlStateManager.glCreateShader(type);
        GlStateManager.glShaderSource(s, List.of(src));
        GlStateManager.glCompileShader(s);
        if (GlStateManager.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            String log = GlStateManager.glGetShaderInfoLog(s, 32768);
            GlStateManager.glDeleteShader(s);
            throw new IllegalStateException(log);
        }
        return s;
    }

    static void reset() {
        if (program >= 0) GlStateManager.glDeleteProgram(program);
        if (vao >= 0) GL30.glDeleteVertexArrays(vao);
        program = -1;
        vao = -1;
        failed = false;
        UNIFORMS.clear();
    }
}
