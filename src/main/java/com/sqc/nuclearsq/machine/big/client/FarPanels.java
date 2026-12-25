package com.sqc.nuclearsq.machine.big.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.iris.IrisCompat;
import com.sqc.nuclearsq.machine.MonitorTerminal;
import com.sqc.nuclearsq.machine.shapes.FarScreens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class FarPanels {
    public static final double DIST = 32;
    private static final float WIDE = 1.75f;
    private static final ResourceLocation[] TEXTURES = {texture("far_panel"), texture("far_panel_wide")};
    private static final List<List<Quad>> QUEUE = List.of(new ArrayList<>(), new ArrayList<>());
    private static boolean registered;

    private record Quad(Vector3f tl, Vector3f bl, Vector3f br, Vector3f tr, int light) {}

    private FarPanels() {}

    public static boolean far(BlockPos pos) {
        return NuclearClientConfig.cameraDistSq(pos) > NuclearClientConfig.detailSq(DIST);
    }

    public static void machine(String id, Level level, BlockPos pos, int rot, PoseStack pose, boolean on, int light) {
        double[][] screens = FarScreens.ALL.get(id);
        if (screens == null || level != Minecraft.getInstance().level || IrisCompat.shadowPass() || !far(pos)) return;
        Matrix4f m = pose.last().pose();
        double out = 0.004 + 0.0003 * Math.sqrt(NuclearClientConfig.cameraDistSq(pos));
        for (double[] s : screens) {
            double[] l, r;
            switch ((int) s[0]) {
                case 0 -> {
                    l = new double[] {s[4], s[3] - out};
                    r = new double[] {s[1], s[3] - out};
                }
                case 1 -> {
                    l = new double[] {s[1], s[6] + out};
                    r = new double[] {s[4], s[6] + out};
                }
                case 2 -> {
                    l = new double[] {s[1] - out, s[3]};
                    r = new double[] {s[1] - out, s[6]};
                }
                default -> {
                    l = new double[] {s[4] + out, s[6]};
                    r = new double[] {s[4] + out, s[3]};
                }
            }
            float w = (float) (Math.abs(l[0] - r[0]) + Math.abs(l[1] - r[1])), h = (float) (s[5] - s[2]);
            l = MonitorTerminal.rotate(l[0], l[1], rot);
            r = MonitorTerminal.rotate(r[0], r[1], rot);
            add(m, new Vector3f((float) l[0], (float) s[5], (float) l[1]), new Vector3f((float) l[0], (float) s[2], (float) l[1]),
                    new Vector3f((float) r[0], (float) s[2], (float) r[1]), new Vector3f((float) r[0], (float) s[5], (float) r[1]),
                    w / h, on ? LightTexture.FULL_BRIGHT : light);
        }
    }

    public static void screen(PoseStack pose, double x, double y, double z, float w, float h) {
        if (IrisCompat.shadowPass()) return;
        float r = (float) x, t = (float) y, f = (float) z;
        add(pose.last().pose(), new Vector3f(r, t, f), new Vector3f(r, t - h, f), new Vector3f(r - w, t - h, f), new Vector3f(r - w, t, f),
                w / h, LightTexture.FULL_BRIGHT);
    }

    private static void add(Matrix4f m, Vector3f tl, Vector3f bl, Vector3f br, Vector3f tr, float aspect, int light) {
        QUEUE.get(aspect > WIDE ? 1 : 0).add(new Quad(m.transformPosition(tl), m.transformPosition(bl), m.transformPosition(br), m.transformPosition(tr), light));
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (int i = 0; i < TEXTURES.length; i++) {
            List<Quad> quads = QUEUE.get(i);
            if (quads.isEmpty()) continue;
            register();
            RenderType type = RenderType.textPolygonOffset(TEXTURES[i]);
            VertexConsumer vc = buffers.getBuffer(type);
            for (Quad q : quads) {
                vertex(vc, q.tl, 0, 0, q.light);
                vertex(vc, q.bl, 0, 1, q.light);
                vertex(vc, q.br, 1, 1, q.light);
                vertex(vc, q.tr, 1, 0, q.light);
            }
            buffers.endBatch(type);
            quads.clear();
        }
    }

    private static void vertex(VertexConsumer vc, Vector3f p, float u, float v, int light) {
        vc.addVertex(p.x, p.y, p.z).setColor(-1).setUv(u, v).setLight(light);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/" + name + ".png");
    }

    private static void register() {
        if (registered) return;
        registered = true;
        for (ResourceLocation id : TEXTURES) Minecraft.getInstance().getTextureManager().register(id, new Mipped(id));
    }

    private static final class Mipped extends AbstractTexture {
        private final ResourceLocation source;

        Mipped(ResourceLocation source) {
            this.source = source;
        }

        @Override
        public void load(ResourceManager manager) throws IOException {
            try (InputStream in = manager.open(source); NativeImage img = NativeImage.read(in)) {
                TextureUtil.prepareImage(getId(), 4, img.getWidth(), img.getHeight());
                img.upload(0, 0, 0, false);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            }
        }

        @Override
        public void setFilter(boolean blur, boolean mipmap) {
            super.setFilter(true, true);
        }
    }
}
