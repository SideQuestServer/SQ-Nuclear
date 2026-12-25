package com.sqc.nuclearsq.machine.big.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

public final class OreWasherContents {
    private OreWasherContents() {}

    private static final double CONTENT_DIST = 96, GRAIN_DIST = 32;
    private static final float CYCLE = 4.8f, TOP = 16.12f, FALL = 0.42f;
    private static final int CLUMPS = 56, METAL = 16;
    private static final float[][] HOPPER = {{10, 37.5f, 16, 16, 6.5f, 18}, {12, 44, 18.5f, 12, 1.75f, 13}, {14.5f, 45.75f, 21, 7, 1.5f, 8}};
    private static final float[][] TAILINGS = {{-37, 12, 16, 11, 2, 21}, {-35.5f, 14, 18.5f, 8.5f, 2, 14}, {-34, 16, 21, 6, 1.25f, 8}};
    private static final float[][] CLUMP_SIZE = {{1.2f, 0.9f, 1.1f}, {1.4f, 1f, 0.9f}, {0.9f, 0.8f, 1f}, {0.7f, 0.6f, 0.8f}, {1.1f, 0.7f, 1.3f}};
    private static final float[][] METAL_SIZE = {{0.5f, 0.45f, 0.62f}, {0.52f, 0.62f, 0.47f}, {0.62f, 0.52f, 0.5f}};
    private static final ResourceLocation WATER = mc("water_still");
    private static final Map<String, ResourceLocation> LOOK = Map.ofEntries(
            Map.entry("minecraft:iron_nugget", mc("raw_iron_block")),
            Map.entry("minecraft:gold_nugget", mc("raw_gold_block")),
            Map.entry("minecraft:redstone", mc("redstone_block")),
            Map.entry("minecraft:quartz", mc("quartz_block_side")),
            Map.entry("minecraft:clay_ball", mc("clay")),
            Map.entry("nuclearsq:copper_nugget_sqc", mc("raw_copper_block")),
            Map.entry("nuclearsq:tailings_sqc", mc("coarse_dirt")),
            Map.entry("nuclearsq:tin_nugget_sqc", own("block/washed_tin_sqc")),
            Map.entry("nuclearsq:rutile_dust_sqc", own("block/washed_rutile_sqc")),
            Map.entry("nuclearsq:zircon_sqc", own("block/washed_zircon_sqc")),
            Map.entry("nuclearsq:heavy_mineral_sand_sqc", own("block/heavy_mineral_sand_sqc")));
    private static final Grain[] GRAINS = grains();

    private static ResourceLocation mc(String name) {
        return ResourceLocation.withDefaultNamespace("block/" + name);
    }

    private static ResourceLocation own(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, path);
    }

    private record Grain(int bin, float[] size, float x, float y, float z, float x1, float z1, float life, float phase, float f1, float f2,
                         float g1, float g2, float w1, float w2, float speed, float hop, float slip, float yaw, float[] hops, float u, float v) {
        float q() {
            return bin < 0 ? (size[0] + size[1] + size[2]) / 3f : 0.55f;
        }
    }

    private static Grain[] grains() {
        Grain[] out = new Grain[CLUMPS + 3 * METAL];
        Random r = new Random(3);
        for (int i = 0; i < out.length; i++) {
            int bin = i < CLUMPS ? -1 : (i - CLUMPS) % 3;
            float life = bin < 0 ? in(r, 2.1f, 3.3f) : in(r, 4.1f, 4.7f), z = in(r, -3f, 9f);
            float[] hops = {in(r, 0.8f, life - 0.5f), in(r, 0.8f, life - 0.5f), in(r, 0.8f, life - 0.5f)};
            out[i] = new Grain(bin, bin < 0 ? CLUMP_SIZE[i % 5] : METAL_SIZE[bin], in(r, 12.6f, 14.4f), in(r, 19.1f, 21f), z,
                    bin < 0 ? in(r, -3f, 3.5f) : -20.1f, bin < 0 ? z + in(r, -0.8f, 0.8f) : -3.4f + bin * 6.25f + in(r, -1.1f, 1.1f),
                    life, i * 0.6180339f % 1f * CYCLE, in(r, 0, 6.28f), in(r, 0, 6.28f), in(r, 0, 6.28f), in(r, 0, 6.28f), in(r, 2.2f, 3.6f),
                    in(r, 5f, 8f), in(r, 1.2f, 2.6f), in(r, 0.7f, 1.5f), in(r, 0.45f, 0.75f), in(r, -260f, 260f), hops, r.nextInt(12), r.nextInt(12));
        }
        return out;
    }

    private static float in(Random r, float a, float b) {
        return a + (b - a) * r.nextFloat();
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(id);
    }

    private static TextureAtlasSprite look(ItemStack stack) {
        ResourceLocation id = LOOK.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return id != null ? sprite(id) : Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(stack).getParticleIcon();
    }

    static void render(BigMachineBlockEntity be, int rot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        double far = NuclearClientConfig.cameraDistSq(be.getBlockPos());
        if (far > CONTENT_DIST * CONTENT_DIST) return;
        BigMachine m = be.machine();
        BlockPos pos = be.getBlockPos(), off = m.structure.world(pos, rot, m.ax, m.ay, m.az).subtract(pos);
        pose.pushPose();
        pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        ItemStack in = be.shown();
        ReprocessingRecipe recipe = BigCrafter.findReprocessing(be.getLevel(), m, in);
        if (recipe != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
            List<ReprocessingRecipe.Result> out = recipe.results();
            TextureAtlasSprite raw = look(in);
            TextureAtlasSprite[] bins = new TextureAtlasSprite[3];
            for (float[] b : HOPPER) box(pose, vc, raw, light, b);
            if (!out.isEmpty()) {
                TextureAtlasSprite rest = look(out.get(0).stack());
                for (float[] b : TAILINGS) box(pose, vc, rest, light, b);
            }
            for (int k = 0; k < 3 && out.size() > 1; k++) {
                bins[k] = look(out.get(1 + k % (out.size() - 1)).stack());
                float z = -5.5f + k * 6.25f;
                box(pose, vc, bins[k], light, new float[] {-30.5f, 12, z + 0.75f, 9.5f, 0.75f, 4.5f});
                box(pose, vc, bins[k], light, new float[] {-29, 12.75f, z + 1.5f, 6.5f, 1.25f, 3});
                box(pose, vc, bins[k], light, new float[] {-32, 5, z + 1.5f, 0.5f, 4, 3});
            }
            if (be.isRunning() && far <= GRAIN_DIST * GRAIN_DIST) {
                float t = (be.getLevel().getGameTime() % 9600L + partialTick) / 20f;
                for (Grain g : GRAINS) {
                    TextureAtlasSprite s = g.bin() < 0 ? raw : bins[g.bin()];
                    if (s != null) grain(pose, vc, s, light, g, ((t - g.phase()) % CYCLE + CYCLE) % CYCLE);
                }
            }
        }
        int tint = BiomeColors.getAverageWaterColor(be.getLevel(), pos);
        VertexConsumer water = buffers.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite still = sprite(WATER);
        for (float x = -25; x < 27; x += 16) face(pose, water, still, 0xFF000000 | tint & 0xFFFFFF, light, 0, 1, 0,
                x, 28.5f, 18, 0, 0, 13, Math.min(16, 27 - x), 0, 0, 0, 0, 13, Math.min(16, 27 - x));
        pose.popPose();
    }

    private static void grain(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, Grain g, float a) {
        float life = g.life();
        if (a >= life) return;
        boolean metal = g.bin() >= 0;
        float q = g.q(), end = life - (metal ? 0.35f : 0.25f), slide = g.speed() * FALL * 1.2f, total = g.x() - g.x1(), floor = TOP - g.y() + q * 0.12f, x, y;
        if (a < FALL) {
            x = slide * a / FALL;
            y = Math.max(floor, -(g.y() - TOP) * a * a / (FALL * FALL));
        } else {
            float u = Math.min(1f, (a - FALL) / (end - FALL)), w = g.w1();
            float wave = u >= 1f ? 0f : 0.045f * (sin(w * a + g.f1()) - sin(w * FALL + g.f1()) * (1 - u) - sin(w * end + g.f1()) * u);
            x = slide + (total - slide) * (u + wave);
            float b = a - FALL;
            y = floor + (b < 0.3f ? arc(b / 0.3f) * g.hop() : b < 0.48f ? arc((b - 0.3f) / 0.18f) * g.hop() * 0.35f : 0f);
            for (float h : g.hops()) if (a > h && a - h < 0.22f) y += 0.45f * arc((a - h) / 0.22f);
        }
        float v = Math.clamp((a - 0.5f) / (life * 0.62f), 0f, 1f), early = Math.min(1f, a);
        float z = (g.z1() - g.z()) * v * v * (3 - 2 * v) + (0.42f * sin(g.w1() * a * 1.3f + g.g1()) + 0.16f * sin(g.w2() * a + g.g2())) * early;
        float scale = Math.min(1f, a / 0.08f);
        if (a > end) {
            float k = (a - end) / (life - end);
            if (metal) {
                x += 2 * k;
                y = floor - 3.4f * k * k;
            } else scale = 1f - k;
        }
        float roll = 57.29578f * g.slip() / (q * 0.6f);
        float[] d = g.size();
        pose.pushPose();
        pose.translate(g.x() - x + d[0] / 2, g.y() + y + d[1] / 2, g.z() + z + d[2] / 2);
        pose.mulPose(Axis.ZP.rotationDegrees(a < FALL ? a * 280f : FALL * 280f + (x - slide) * roll));
        pose.mulPose(Axis.YP.rotationDegrees(g.yaw() * a / life + 25f * sin(g.w1() * a)));
        pose.mulPose(Axis.XP.rotationDegrees(z * roll));
        pose.scale(scale, scale, scale);
        cube(pose, vc, s, light, d[0], d[1], d[2], g.u(), g.v());
        if (!metal) {
            pose.mulPose(Axis.YP.rotationDegrees(35f));
            pose.mulPose(Axis.ZP.rotationDegrees(28f));
            pose.translate(0.24f, 0.2f, -0.22f);
            cube(pose, vc, s, light, d[0] * 0.75f, d[1] * 0.8f, d[2] * 0.7f, g.v(), g.u());
        }
        pose.popPose();
    }

    private static float arc(float t) {
        return 4 * t * (1 - t);
    }

    private static void cube(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float sx, float sy, float sz, float u, float v) {
        sides(pose, vc, s, light, -sx / 2, -sy / 2, -sz / 2, sx, sy, sz, u, v, 3f);
        face(pose, vc, s, -1, light, 0, -1, 0, -sx / 2, -sy / 2, -sz / 2, sx, 0, 0, 0, 0, sz, u, v, sx * 3, sz * 3);
    }

    private static void box(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float[] b) {
        for (float z = 0; z < b[5]; z += 16)
            sides(pose, vc, s, light, b[0], b[1], b[2] + z, b[3], b[4], Math.min(16, b[5] - z), 0, 0, 1f);
    }

    private static void sides(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float x, float y, float z,
                              float sx, float sy, float sz, float u, float v, float k) {
        face(pose, vc, s, -1, light, 0, 1, 0, x, y + sy, z, 0, 0, sz, sx, 0, 0, u, v, sz * k, sx * k);
        face(pose, vc, s, -1, light, 0, 0, -1, x + sx, y + sy, z, 0, -sy, 0, -sx, 0, 0, u, v, sy * k, sx * k);
        face(pose, vc, s, -1, light, 0, 0, 1, x, y + sy, z + sz, 0, -sy, 0, sx, 0, 0, u, v, sy * k, sx * k);
        face(pose, vc, s, -1, light, -1, 0, 0, x, y + sy, z, 0, -sy, 0, 0, 0, sz, u, v, sy * k, sz * k);
        face(pose, vc, s, -1, light, 1, 0, 0, x + sx, y + sy, z + sz, 0, -sy, 0, 0, 0, -sz, u, v, sy * k, sz * k);
    }

    private static void face(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int color, int light, float nx, float ny, float nz,
                             float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float u, float v, float dv, float du) {
        float u1 = Math.min(16f, u + du) / 16f, v1 = Math.min(16f, v + dv) / 16f, u0 = u / 16f, v0 = v / 16f;
        var p = pose.last();
        vertex(p, vc, s, color, light, nx, ny, nz, x, y, z, u0, v0);
        vertex(p, vc, s, color, light, nx, ny, nz, x + ax, y + ay, z + az, u0, v1);
        vertex(p, vc, s, color, light, nx, ny, nz, x + ax + bx, y + ay + by, z + az + bz, u1, v1);
        vertex(p, vc, s, color, light, nx, ny, nz, x + bx, y + by, z + bz, u1, v0);
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer vc, TextureAtlasSprite s, int color, int light, float nx, float ny, float nz,
                               float x, float y, float z, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(color).setUv(s.getU(u), s.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
