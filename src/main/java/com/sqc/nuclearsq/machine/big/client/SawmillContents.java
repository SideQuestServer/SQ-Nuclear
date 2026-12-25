package com.sqc.nuclearsq.machine.big.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class SawmillContents {
    private SawmillContents() {}

    private static final double CONTENT_DIST = 96, DUST_DIST = 32;
    private static final float CYCLE = 6.4f, START = 0.1f, STOP = 4.6f, SHIFT = 15, TRAVEL = 52.25f, DROP = 4.9f, DOWN = 5.8f, FALL = 13;
    private static final float LEN = 23, LEFT = -38, BOX = -37, RING = -13.5f, CUT = -1, Y = 23.5f, Z = 15, BUNDLE_Y = 22.9f;
    private static final float[][] BOARDS = {{8.3f, 1.45f}, {10.25f, 2.85f}, {13.6f, 2.8f}, {16.9f, 2.85f}, {20.25f, 1.45f}};
    private static final float[][] LAYERS = {{17.2f, 3.65f}, {21.05f, 3.65f}, {24.9f, 3.7f}};
    private static final float[][] RODS = {{10.35f, 2.8f}, {13.6f, 2.8f}, {16.85f, 2.8f}};
    private static final int BARK = 60, CHIPS = 110;
    private static final Speck[] SPECKS = specks();
    private static final Map<Item, Look> LOOKS = new HashMap<>();
    private static BakedModel anyModel;

    private record Look(TextureAtlasSprite side, TextureAtlasSprite end, TextureAtlasSprite bare, TextureAtlasSprite board, boolean log) {}

    private record Speck(float at, float life, float x, float y, float z, float vx, float vy, float vz, float fall, float size, boolean bark, float u, float v, float spin) {}

    private static Speck[] specks() {
        Speck[] out = new Speck[240];
        Random r = new Random(7);
        for (int i = 0; i < out.length; i++) {
            float a = in(r, 0, 6.2832f), s = (float) Math.sin(a), c = (float) Math.cos(a);
            float u = r.nextInt(13), v = r.nextInt(13), spin = in(r, -420, 420);
            if (i < BARK)
                out[i] = new Speck(in(r, 1.2f, 2.75f), in(r, 0.5f, 1), -15, Y + 9.4f * s, Z + 9.4f * c, in(r, -8, 0), 8 * s + in(r, 2, 9), 13 * c + in(r, -3, 3), 28, in(r, 0.7f, 1.3f), true, u, v, spin);
            else if (i < BARK + CHIPS)
                out[i] = new Speck(in(r, 2.05f, 3.6f), in(r, 0.6f, 1.2f), in(r, -3, 3), Y + 8 * s, Z + 8 * c, in(r, -3, 8), 6 * s + in(r, -2, 5), 12 * c + in(r, -3, 3), 16, in(r, 0.5f, 0.95f), false, u, v, spin);
            else
                out[i] = new Speck(in(r, 2.1f, 3.8f), in(r, 1.6f, 2.8f), in(r, -5, 7), 24 + in(r, 8, 11) * s, Z + in(r, 8, 12) * c, in(r, -1.5f, 4), 2.5f * s + in(r, -0.4f, 1.8f), 4 * c + in(r, -1, 1), 0.6f, in(r, 0.3f, 0.6f), false, u, v, spin);
        }
        return out;
    }

    private static float in(Random r, float a, float b) {
        return a + (b - a) * r.nextFloat();
    }

    static float time(BigMachineBlockEntity be, float partialTick) {
        return (be.getLevel().getGameTime() % BigCrafter.SAW_TIME + partialTick) / BigCrafter.SAW_TIME * CYCLE;
    }

    static float lift(float t) {
        if (t < DROP) return 0;
        if (t < DOWN) return -12 * (t - DROP) / (DOWN - DROP);
        return t < 5.9f ? -12 : t < 6.35f ? -12 * (6.35f - t) / 0.45f : 0;
    }

    private static TextureAtlasSprite sprite(Block block, Direction side) {
        var state = block.defaultBlockState();
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        for (BakedQuad q : model.getQuads(state, side, RandomSource.create(42), ModelData.EMPTY, null)) return q.getSprite();
        return model.getParticleIcon(ModelData.EMPTY);
    }

    private static Look look(ItemStack in, ReprocessingRecipe recipe) {
        BakedModel now = Minecraft.getInstance().getModelManager().getMissingModel();
        if (anyModel != now) {
            anyModel = now;
            LOOKS.clear();
        }
        return LOOKS.computeIfAbsent(in.getItem(), i -> {
            Block raw = i instanceof BlockItem b ? b.getBlock() : Blocks.OAK_PLANKS;
            Item cut = recipe.results().isEmpty() ? i : recipe.results().get(0).stack().getItem();
            Block board = in.is(ItemTags.PLANKS) ? raw : cut instanceof BlockItem b ? b.getBlock() : raw;
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(raw);
            Block peeled = BuiltInRegistries.BLOCK.getOptional(id.withPrefix("stripped_")).orElse(id.getPath().startsWith("stripped_") ? raw : board);
            return new Look(sprite(raw, Direction.NORTH), sprite(raw, Direction.UP), sprite(peeled, Direction.NORTH), sprite(board, Direction.NORTH), !in.is(ItemTags.PLANKS));
        });
    }

    static void render(BigMachineBlockEntity be, int rot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        double far = NuclearClientConfig.cameraDistSq(be.getBlockPos());
        if (far > CONTENT_DIST * CONTENT_DIST) return;
        BigMachine m = be.machine();
        ItemStack in = be.shown();
        ReprocessingRecipe recipe = BigCrafter.findReprocessing(be.getLevel(), m, in);
        if (recipe == null) return;
        Look look = look(in, recipe);
        float t = time(be, partialTick);
        BlockPos pos = be.getBlockPos(), off = m.structure.world(pos, rot, m.ax, m.ay, m.az).subtract(pos);
        pose.pushPose();
        pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        load(pose, vc, look, light, t);
        if (far <= DUST_DIST * DUST_DIST) for (Speck s : SPECKS) speck(pose, vc, s.bark() ? look.side() : look.board(), light, s, (t - s.at() + CYCLE) % CYCLE);
        pose.popPose();
    }

    private static void load(PoseStack pose, VertexConsumer vc, Look look, int light, float t) {
        float a = LEFT - SHIFT + (TRAVEL + SHIFT) * Math.clamp((t - START) / (STOP - START), 0f, 1f), b = a + LEN;
        if (t >= DOWN) return;
        pose.pushPose();
        if (t > DROP) {
            pose.translate(0, -FALL * (t - DROP) / (DOWN - DROP), 0);
            if (t > 5.5f) {
                pose.translate(0, 17.2f, 0);
                pose.scale(1, Math.max(0.01f, (DOWN - t) / (DOWN - 5.5f)), 1);
                pose.translate(0, -17.2f, 0);
            }
        }
        if (look.log()) {
            log(pose, vc, look.side(), look.end(), light, 7, Math.max(a, BOX), Math.min(b, RING), a);
            log(pose, vc, look.bare(), look.end(), light, 6.6f, Math.max(a, RING), Math.min(b, CUT), a);
            for (float[] z : BOARDS) {
                float far = Math.max(Math.abs(z[0] - Z), Math.abs(z[0] + z[1] - Z)), h = Math.min(6.6f, 9.3f - far);
                box(pose, vc, look.board(), light, Math.max(a, CUT), b, a, Y - h, 2 * h, z[0], z[1]);
            }
        } else {
            for (float[] y : LAYERS) {
                box(pose, vc, look.board(), light, Math.max(a, BOX), Math.min(b, CUT), a, y[0], y[1], 10.2f, 9.6f);
                for (float[] z : RODS) box(pose, vc, look.board(), light, Math.max(a, CUT), b, a, y[0] + 0.4f, 2.8f, z[0], z[1]);
            }
        }
        pose.popPose();
    }

    private static void log(PoseStack pose, VertexConsumer vc, TextureAtlasSprite side, TextureAtlasSprite end, int light, float r, float x0, float x1, float from) {
        if (x1 - x0 < 0.01f) return;
        float h = r * 0.41421f;
        float[][] p = {{-h, r}, {h, r}, {r, h}, {r, -h}, {h, -r}, {-h, -r}, {-r, -h}, {-r, h}};
        for (float x = x0; x < x1 - 0.001f; ) {
            float v = (x - from) % 16, n = Math.min(x1 - x, 16 - v);
            for (int i = 0; i < 8; i++) {
                float[] c = p[i], d = p[(i + 1) % 8];
                float nz = (c[0] + d[0]) / 2 / r, ny = (c[1] + d[1]) / 2 / r, len = 1 / (float) Math.sqrt(nz * nz + ny * ny), u = i * 5 % 10;
                quad(pose, vc, side, light, 0, ny * len, nz * len,
                        x, Y + c[1], Z + c[0], u, v, x + n, Y + c[1], Z + c[0], u, v + n, x + n, Y + d[1], Z + d[0], u + 2 * h, v + n, x, Y + d[1], Z + d[0], u + 2 * h, v);
            }
            x += n;
        }
        for (int k = 0; k < 2; k++) {
            float x = k == 0 ? x0 : x1, n = k == 0 ? -1 : 1;
            cap(pose, vc, end, light, n, x, r, -h, r, h, r, r, h, -r, h);
            cap(pose, vc, end, light, n, x, r, -r, h, r, h, r, -h, -r, -h);
            cap(pose, vc, end, light, n, x, r, -r, -h, r, -h, h, -r, -h, -r);
        }
    }

    private static void cap(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float n, float x, float r,
                            float z0, float y0, float z1, float y1, float z2, float y2, float z3, float y3) {
        float k = 8 / r;
        quad(pose, vc, s, light, n, 0, 0, x, Y + y0, Z + z0, 8 + z0 * k, 8 - y0 * k, x, Y + y1, Z + z1, 8 + z1 * k, 8 - y1 * k,
                x, Y + y2, Z + z2, 8 + z2 * k, 8 - y2 * k, x, Y + y3, Z + z3, 8 + z3 * k, 8 - y3 * k);
    }

    private static void box(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float x0, float x1, float from, float y, float h, float z, float w) {
        if (x1 - x0 < 0.01f) return;
        float yt = y + h, zt = z + w, v0 = Math.floorMod((int) (z * 3), 4), v1 = 2 + v0;
        for (float x = x0; x < x1 - 0.001f; ) {
            float u = (x - from) % 16, n = Math.min(x1 - x, 16 - u), e = x + n, g = u + n;
            quad(pose, vc, s, light, 0, 1, 0, x, yt, z, u, v0, x, yt, zt, u, v0 + w, e, yt, zt, g, v0 + w, e, yt, z, g, v0);
            quad(pose, vc, s, light, 0, -1, 0, x, y, z, u, v1, e, y, z, g, v1, e, y, zt, g, v1 + w, x, y, zt, u, v1 + w);
            quad(pose, vc, s, light, 0, 0, -1, x, yt, z, u, 0, e, yt, z, g, 0, e, y, z, g, h, x, y, z, u, h);
            quad(pose, vc, s, light, 0, 0, 1, x, yt, zt, u, 0, x, y, zt, u, h, e, y, zt, g, h, e, yt, zt, g, 0);
            x += n;
        }
        for (int k = 0; k < 2; k++) {
            float x = k == 0 ? x0 : x1;
            quad(pose, vc, s, light, k == 0 ? -1 : 1, 0, 0, x, yt, z, v0, 0, x, yt, zt, v0 + w, 0, x, y, zt, v0 + w, h, x, y, z, v0, h);
        }
    }

    private static void speck(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, Speck d, float a) {
        if (a > d.life()) return;
        float u = a / d.life(), e = (1 - (float) Math.exp(-1.6f * a)) / 1.6f, k = d.size() * Math.min(1f, Math.min(u * 8, (1 - u) * 2.5f)) / 2;
        if (k <= 0) return;
        pose.pushPose();
        pose.translate(d.x() + d.vx() * e, Math.max(2.3f, d.y() + d.vy() * e - d.fall() * a * a / 2), d.z() + d.vz() * e);
        pose.mulPose(Axis.YP.rotationDegrees(d.spin() * a));
        pose.mulPose(Axis.XP.rotationDegrees(d.spin() * a * 0.7f + 40));
        float h = k * 0.6f, u0 = d.u(), v0 = d.v(), u1 = u0 + 2, v1 = v0 + 2;
        quad(pose, vc, s, light, 0, 1, 0, -k, h, -k, u0, v0, -k, h, k, u0, v1, k, h, k, u1, v1, k, h, -k, u1, v0);
        quad(pose, vc, s, light, 0, -1, 0, -k, -h, -k, u0, v0, k, -h, -k, u1, v0, k, -h, k, u1, v1, -k, -h, k, u0, v1);
        quad(pose, vc, s, light, 0, 0, -1, -k, h, -k, u0, v0, k, h, -k, u1, v0, k, -h, -k, u1, v1, -k, -h, -k, u0, v1);
        quad(pose, vc, s, light, 0, 0, 1, -k, h, k, u0, v0, -k, -h, k, u0, v1, k, -h, k, u1, v1, k, h, k, u1, v0);
        quad(pose, vc, s, light, -1, 0, 0, -k, h, -k, u0, v0, -k, -h, -k, u0, v1, -k, -h, k, u1, v1, -k, h, k, u1, v0);
        quad(pose, vc, s, light, 1, 0, 0, k, h, -k, u0, v0, k, h, k, u1, v0, k, -h, k, u1, v1, k, -h, -k, u0, v1);
        pose.popPose();
    }

    private static void quad(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float nx, float ny, float nz,
                             float x0, float y0, float z0, float u0, float v0, float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2, float x3, float y3, float z3, float u3, float v3) {
        var p = pose.last();
        vertex(p, vc, s, light, nx, ny, nz, x0, y0, z0, u0, v0);
        vertex(p, vc, s, light, nx, ny, nz, x1, y1, z1, u1, v1);
        vertex(p, vc, s, light, nx, ny, nz, x2, y2, z2, u2, v2);
        vertex(p, vc, s, light, nx, ny, nz, x3, y3, z3, u3, v3);
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer vc, TextureAtlasSprite s, int light, float nx, float ny, float nz, float x, float y, float z, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(-1).setUv(s.getU(Math.clamp(u, 0f, 16f) / 16f), s.getV(Math.clamp(v, 0f, 16f) / 16f))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
