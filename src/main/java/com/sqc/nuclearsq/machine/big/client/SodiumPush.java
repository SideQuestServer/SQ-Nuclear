package com.sqc.nuclearsq.machine.big.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.NuclearSQ;

final class SodiumPush {
    private SodiumPush() {}

    static final int STRIDE = 36;
    private static final MethodHandle TRY_OF, PUSH;
    private static boolean broken;
    private static long mem;
    private static int cap;

    static {
        MethodHandle t = null, p = null;
        try {
            if (net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("sodium")) {
                Class<?> w = Class.forName("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter");
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                t = l.findStatic(w, "tryOf", MethodType.methodType(w, VertexConsumer.class))
                        .asType(MethodType.methodType(Object.class, VertexConsumer.class));
                p = l.findVirtual(w, "push", MethodType.methodType(void.class, MemoryStack.class, long.class, int.class, VertexFormat.class))
                        .asType(MethodType.methodType(void.class, Object.class, MemoryStack.class, long.class, int.class, VertexFormat.class));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            NuclearSQ.LOGGER.warn("Sodium gefunden, aber VertexBufferWriter nicht lesbar; Maschinen werden einzeln gesendet", e);
            t = null;
            p = null;
        }
        TRY_OF = t;
        PUSH = p;
    }

    static Object writer(VertexConsumer vc) {
        if (TRY_OF == null || broken) return null;
        try {
            return (Object) TRY_OF.invokeExact(vc);
        } catch (Throwable e) {
            broken = true;
            return null;
        }
    }

    static long memory(int vertices) {
        int bytes = Math.max(vertices, 4) * STRIDE;
        if (bytes > cap) {
            int n = Math.max(bytes, cap * 2);
            mem = mem == 0L ? MemoryUtil.nmemAlloc(n) : MemoryUtil.nmemRealloc(mem, n);
            cap = n;
        }
        return mem;
    }

    static void put(long p, float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        MemoryUtil.memPutFloat(p, x);
        MemoryUtil.memPutFloat(p + 4, y);
        MemoryUtil.memPutFloat(p + 8, z);
        MemoryUtil.memPutInt(p + 12, argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16);
        MemoryUtil.memPutFloat(p + 16, u);
        MemoryUtil.memPutFloat(p + 20, v);
        MemoryUtil.memPutInt(p + 24, overlay);
        MemoryUtil.memPutInt(p + 28, light);
        MemoryUtil.memPutInt(p + 32, norm(nz) << 16 | norm(ny) << 8 | norm(nx));
    }

    private static int norm(float f) {
        return (int) (Math.max(-1f, Math.min(1f, f)) * 127f) & 255;
    }

    static boolean push(Object writer, long ptr, int vertices) {
        if (vertices <= 0) return true;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PUSH.invokeExact(writer, stack, ptr, vertices, DefaultVertexFormat.NEW_ENTITY);
            return true;
        } catch (Throwable e) {
            broken = true;
            NuclearSQ.LOGGER.warn("Maschinen-Eckpunkte per Sodium nicht sendbar, ab jetzt einzeln", e);
            return false;
        }
    }
}
