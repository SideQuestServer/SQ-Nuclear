package com.sqc.nuclearsq.hub.client.map;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.function.IntBinaryOperator;

import com.mojang.blaze3d.platform.NativeImage;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.reactor.ReactorProps;

import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

final class MapColors {
    private static final int SAMPLES = 64;
    private static final String PARTICLE = "_particle_sqc";
    private static final ResourceLocation HULL = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block/containment" + PARTICLE);
    private static final long NONE = Long.MIN_VALUE;
    private static final Reference2LongOpenHashMap<BlockState> BASE = new Reference2LongOpenHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    static {
        BASE.defaultReturnValue(NONE);
    }

    private MapColors() {}

    static void clear() {
        BASE.clear();
    }

    static int of(BlockState state, ClientLevel level, BlockPos pos) {
        long base = BASE.getLong(state);
        if (base == NONE) BASE.put(state, base = compute(state, level, pos));
        int tint = (int) (base >> 32) - 1;
        if (tint < 0) return (int) base;
        int c = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, tint);
        return c == -1 ? (int) base : multiply((int) base, c);
    }

    static int multiply(int a, int b) {
        return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
    }

    static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) out |= Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return out;
    }

    private static long compute(BlockState state, ClientLevel level, BlockPos pos) {
        try {
            BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
            int skin = machine(state.getOptionalValue(ReactorProps.FORMED).orElse(false) ? HULL : model.getParticleIcon().contents().name());
            if (skin >= 0) return skin;
            BakedQuad top = null;
            for (Direction side : new Direction[] {Direction.UP, null}) {
                RANDOM.setSeed(42);
                List<BakedQuad> quads = model.getQuads(state, side, RANDOM);
                for (BakedQuad q : quads) if (top == null || q.getDirection() == Direction.UP && top.getDirection() != Direction.UP) top = q;
                if (top != null && top.getDirection() == Direction.UP) break;
            }
            int c = average(top == null ? model.getParticleIcon() : top.getSprite());
            if (c >= 0) return (top != null && top.isTinted() ? top.getTintIndex() + 1L : 0L) << 32 | c;
        } catch (RuntimeException ignored) {
        }
        return state.getMapColor(level, pos).col;
    }

    private static int machine(ResourceLocation id) {
        if (!id.getPath().endsWith(PARTICLE)) return -1;
        ResourceLocation skin = id.withPath(p -> "textures/" + p.substring(0, p.length() - PARTICLE.length()) + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(skin); NativeImage img = NativeImage.read(in)) {
            return average(img.getWidth(), img.getHeight(), img::getPixelRGBA);
        } catch (IOException e) {
            return -1;
        }
    }

    private static int average(TextureAtlasSprite sprite) {
        return average(sprite.contents().width(), sprite.contents().height(), (x, y) -> sprite.getPixelRGBA(0, x, y));
    }

    private static int average(int w, int h, IntBinaryOperator pixel) {
        int sx = Math.max(1, w / SAMPLES), sy = Math.max(1, h / SAMPLES);
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = sy / 2; y < h; y += sy) for (int x = sx / 2; x < w; x += sx) {
            int c = pixel.applyAsInt(x, y), a = c >>> 24;
            r += (long) (c & 255) * a;
            g += (long) (c >> 8 & 255) * a;
            b += (long) (c >> 16 & 255) * a;
            n += a;
        }
        return n == 0 ? -1 : (int) (r / n << 16 | g / n << 8 | b / n);
    }
}
