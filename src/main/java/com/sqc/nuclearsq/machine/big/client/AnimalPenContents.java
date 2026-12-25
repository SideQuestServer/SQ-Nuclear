package com.sqc.nuclearsq.machine.big.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.machine.big.AnimalPen.Kind;
import com.sqc.nuclearsq.machine.big.AnimalPenCore;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

public final class AnimalPenContents {
    private AnimalPenContents() {}

    private static final double GROUND_DIST = 96, DETAIL_DIST = 48, SCREEN_DIST = 24;
    private static final int MUD_WATER = 0xFF6A5236, SCREEN = 0xFF7DF0A0, BAR = 0xFF43E88D, BAR_BACK = 0xFF1F4A30;
    private static final int[][] TRODDEN = {{-56, 24, 32, 32}, {-24, 0, 16, 32}, {-16, -72, 32, 32}, {40, -56, 16, 48}},
            BARE = {{-56, 0, 16, 56}}, PUDDLES = {{-24, -24, 32, 16}, {-8, -40, 32, 16}, {-8, -56, 16, 16}}, SCRATCHED = {{8, -56, 32, 32}, {-40, -40, 32, 16}};
    private static final float[][] TUFTS = scatter(30, 11), STRAW = scatter(46, 23);

    private static float[][] scatter(int n, int seed) {
        Random r = new Random(seed);
        float[][] out = new float[n][];
        for (int i = 0; i < n; i++) out[i] = new float[] {r.nextFloat() * 124 - 62, r.nextFloat() * 88 - 66, r.nextFloat() * 180, r.nextFloat()};
        return out;
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(ResourceLocation.withDefaultNamespace(name));
    }

    static void render(BigMachineBlockEntity be, int rot, PoseStack pose, MultiBufferSource buffers, int light) {
        BlockPos pos = be.getBlockPos();
        double far = Math.sqrt(NuclearClientConfig.cameraDistSq(pos));
        AnimalPenCore pen = be.pen();
        if (far > GROUND_DIST || pen == null || be.getLevel() == null) return;
        BigMachine m = be.machine();
        BlockPos off = m.structure.world(pos, rot, m.ax, m.ay, m.az).subtract(pos);
        pose.pushPose();
        pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        Kind kind = pen.kind();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        float y = 0.16f + (float) far * 0.012f, step = 0.05f + (float) far * 0.006f;
        int grass = 0xFF000000 | BiomeColors.getAverageGrassColor(be.getLevel(), pos);
        if (kind != null) ground(kind, pose, vc, light, grass, y, step);
        if (far < DETAIL_DIST) {
            if (kind == Kind.SHEEP || kind == Kind.COW) plants(kind, pose, vc, light, grass);
            if (kind == Kind.CHICKEN) for (int i = 0; i < STRAW.length; i++) flat(pose, vc, sprite(i % 3 == 0 ? "item/wheat_seeds" : "item/wheat"), light, STRAW[i][0], y + step * 2 + i * 0.004f, STRAW[i][1], 7, STRAW[i][2]);
            if (pen.feedLevel() > 0 && !pen.shownFeed().isEmpty()) feed(pen, kind, pose, vc, light);
        }
        int water = 0xFF000000 | BiomeColors.getAverageWaterColor(be.getLevel(), pos);
        VertexConsumer wet = buffers.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite still = sprite("block/water_still");
        for (int i = 0; i < 2; i++) tile(pose, wet, still, water, light, 57, 6.4f, -45.5f + i * 15.75f, 10, 15.75f);
        if (far < SCREEN_DIST) screen(pen, kind, pose, buffers);
        pose.popPose();
    }

    private static void ground(Kind kind, PoseStack pose, VertexConsumer vc, int light, int grass, float y, float step) {
        TextureAtlasSprite base = sprite(switch (kind) {
            case PIG -> "block/mud";
            case CHICKEN -> "block/sand";
            default -> "block/grass_block_top";
        });
        area(pose, vc, base, kind == Kind.PIG || kind == Kind.CHICKEN ? -1 : grass, light, y, -72, -72, 144, 144);
        int[][] spots = switch (kind) {
            case COW -> TRODDEN;
            case SHEEP, PIG -> BARE;
            case CHICKEN -> SCRATCHED;
        };
        TextureAtlasSprite patch = sprite(kind == Kind.COW || kind == Kind.SHEEP ? "block/dirt_path_top" : "block/coarse_dirt");
        for (int[] s : spots) area(pose, vc, patch, -1, light, y + step, s[0], s[1], s[2], s[3]);
        if (kind == Kind.PIG) for (int[] s : PUDDLES) area(pose, vc, sprite("block/water_still"), MUD_WATER, light, y + step, s[0], s[1], s[2], s[3]);
    }

    private static void area(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int color, int light, float y, int x0, int z0, int w, int d) {
        for (int x = x0; x < x0 + w; x += 16) for (int z = z0; z < z0 + d; z += 16) tile(pose, vc, s, color, light, x, y, z, Math.min(16, x0 + w - x), Math.min(16, z0 + d - z));
    }

    private static void tile(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int color, int light, float x, float y, float z, float w, float d) {
        var p = pose.last();
        vertex(p, vc, s, color, light, x, y, z, 0, 0);
        vertex(p, vc, s, color, light, x, y, z + d, 0, d / 16);
        vertex(p, vc, s, color, light, x + w, y, z + d, w / 16, d / 16);
        vertex(p, vc, s, color, light, x + w, y, z, w / 16, 0);
    }

    private static void plants(Kind kind, PoseStack pose, VertexConsumer vc, int light, int grass) {
        for (int i = 0; i < TUFTS.length; i++) {
            float x = TUFTS[i][0], z = TUFTS[i][1];
            boolean edge = Math.abs(x) > 57 || z < -60;
            if (z > 18 || Math.abs(x) < 20 && z < -40 || x < -36 && z > -8 || kind == Kind.COW && !edge) continue;
            boolean daisy = kind == Kind.SHEEP && i % 5 == 1, yellow = i % 7 == 2;
            TextureAtlasSprite s = sprite(daisy ? "block/oxeye_daisy" : yellow ? "block/dandelion" : "block/short_grass");
            for (int turn = 45; turn < 180; turn += 90) {
                pose.pushPose();
                pose.translate(x, 0, z);
                pose.mulPose(Axis.YP.rotationDegrees(turn));
                var p = pose.last();
                int c = daisy || yellow ? -1 : grass;
                vertex(p, vc, s, c, light, -6, 12, 0, 0, 0);
                vertex(p, vc, s, c, light, -6, 0, 0, 0, 1);
                vertex(p, vc, s, c, light, 6, 0, 0, 1, 1);
                vertex(p, vc, s, c, light, 6, 12, 0, 1, 0);
                pose.popPose();
            }
        }
    }

    private static void feed(AnimalPenCore pen, Kind kind, PoseStack pose, VertexConsumer vc, int light) {
        ItemStack st = pen.shownFeed();
        TextureAtlasSprite s = Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(st).getParticleIcon();
        int n = 4 + pen.feedLevel() * 3;
        for (int i = 0; i < n; i++) {
            float turn = i * 137.5f;
            if (kind == Kind.CHICKEN) {
                double a = Math.toRadians(turn);
                float r = 5.4f + i * 0.37f % 1 * 1.2f;
                flat(pose, vc, s, light, -48 + (float) Math.cos(a) * r, 2.3f + i * 0.01f, 32 + (float) Math.sin(a) * r, 3, turn);
            } else flat(pose, vc, s, light, -62 + (i * 0.618f % 1 - 0.5f) * 3.6f, 3.6f + i * 0.035f, 22 + ((i * 0.3819f + 0.3f) % 1 - 0.5f) * 42, 7, turn);
        }
    }

    private static void flat(PoseStack pose, VertexConsumer vc, TextureAtlasSprite s, int light, float x, float y, float z, float size, float turn) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        float h = size / 2;
        var p = pose.last();
        vertex(p, vc, s, -1, light, -h, 0, -h, 0, 0);
        vertex(p, vc, s, -1, light, -h, 0, h, 0, 1);
        vertex(p, vc, s, -1, light, h, 0, h, 1, 1);
        vertex(p, vc, s, -1, light, h, 0, -h, 1, 0);
        pose.popPose();
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer vc, TextureAtlasSprite s, int color, int light, float x, float y, float z, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(color).setUv(s.getU(u), s.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 1, 0);
    }

    private static void screen(AnimalPenCore pen, Kind kind, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(-88.02f, 25, 31);
        pose.mulPose(Axis.YP.rotationDegrees(-90));
        float k = 0.125f;
        pose.scale(k, -k, k);
        Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(8, 8, 0);
        pose.scale(3, 3, 1);
        text(font, Component.literal(pen.adults() + "/" + pen.maxAdults()), pose, buffers);
        pose.popPose();
        if (kind != null) {
            Component name = kind.type.getDescription();
            float s = Math.min(1.8f, 112f / Math.max(1, font.width(name)));
            pose.pushPose();
            pose.translate(8, 38, 0);
            pose.scale(s, s, 1);
            text(font, name, pose, buffers);
            pose.popPose();
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        bar(vc, pose, 8, 60, 112, 0, BAR_BACK);
        if (pen.feedLevel() > 0) bar(vc, pose, 8, 60, 112 * pen.feedLevel() / 16f, 0.05f, BAR);
        pose.popPose();
    }

    private static void text(Font font, Component text, PoseStack pose, MultiBufferSource buffers) {
        font.drawInBatch(text, 0, 0, SCREEN, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
    }

    private static void bar(VertexConsumer vc, PoseStack pose, float x, float y, float w, float z, int color) {
        var p = pose.last();
        vc.addVertex(p, x, y, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(p, x, y + 12, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(p, x + w, y + 12, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(p, x + w, y, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }
}
