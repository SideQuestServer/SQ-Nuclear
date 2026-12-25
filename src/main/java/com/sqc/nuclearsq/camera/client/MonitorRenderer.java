package com.sqc.nuclearsq.camera.client;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.camera.CameraBlockEntity;
import com.sqc.nuclearsq.camera.CameraConfig;
import com.sqc.nuclearsq.camera.MonitorBlock;
import com.sqc.nuclearsq.camera.MonitorBlockEntity;
import com.sqc.nuclearsq.camera.MonitorControlPayload;
import com.sqc.nuclearsq.compat.sable.SableCompat;
import com.sqc.nuclearsq.monitor.client.MonitorOcclusion;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class MonitorRenderer implements BlockEntityRenderer<MonitorBlockEntity> {
    private static final float PX = 1 / 16f;
    private static float Z = 12 / 16f - 0.003f;
    private static final float FEED_ASPECT = 16f / 9f;
    private static final int BEZEL = 0xFF383D44, SCREEN = 0xFF030A06, GREEN = 0xFF46F07A, GREEN_DIM = 0xFF1E8A4A, RED = 0xFFFF5050;

    private static final String[] LABELS = {"\u25C0", "\u25B6", "\u25B2", "\u25BC", "Z+", "Z-", "CAM", ""};
    private static final String[] SCALE_LABELS = {"1x", "FIT", "2x"};
    private static int pressed = -1;
    private static long pressedAt;
    private static BlockPos pressedPos;

    public MonitorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(MonitorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        MonitorBlock.Screen s = be.screen();
        if (s == null || !s.origin().equals(be.getBlockPos())) return;
        BlockPos corner = s.origin().relative(s.right(), s.width() - 1).above(s.height() - 1);
        AABB box = new AABB(s.origin()).minmax(new AABB(corner));
        Vec3 eye = SableCompat.toShip(be.getLevel(), be.getBlockPos(), Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        double dist = box.distanceToSqr(eye);
        int view = CameraConfig.viewDistance();
        if (dist > 128 * 128 || MonitorOcclusion.hidden(be, box)) return;

        Z = (be.getBlockState().getBlock() instanceof MonitorBlock m && !m.panel ? 0f : 12 / 16f) - 0.003f;
        float w = s.width(), h = s.height();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - s.facing().toYRot()));
        pose.translate(-0.5, -0.5, -0.5);
        float left = 1 - PX, top = h - PX, sw = w - 2 * PX, sh = h - 2 * PX;
        float k = Math.min(w, h * FEED_ASPECT);
        float f = frame(k), head = 0.2f + 0.07f * k, line = Math.max(0.012f, 0.006f * k);
        float by1 = sh - f, by0 = by1 - bar(k);
        float px0 = f, py0 = head, px1 = sw - f, py1 = be.powered() ? by0 - f * 0.6f : by1;
        if (dist > (double) view * view) {
            VertexConsumer dark = buffers.getBuffer(RenderType.debugQuads());
            rect(dark, pose.last(), left, top, 0, 0, sw, sh, 0.0f, BEZEL);
            rect(dark, pose.last(), left, top, line, line, sw - line, sh - line, 0.0005f, SCREEN);
            pose.popPose();
            return;
        }

        BlockPos cam = be.camera();
        CameraBlockEntity camBe = cam != null && be.getLevel().isLoaded(cam) && be.getLevel().getBlockEntity(cam) instanceof CameraBlockEntity c ? c : null;
        boolean front = front(s, eye);
        CameraFeed feed = be.powered() && camBe != null && camBe.powered() && dist <= (double) view * view && CameraConfig.enabled()
                ? front ? CameraFeeds.request(cam, dist, wantedHeight(s, dist, be.scale())) : CameraFeeds.peek(cam) : null;
        PoseStack.Pose last = pose.last();
        VertexConsumer fill = buffers.getBuffer(RenderType.debugQuads());
        rect(fill, last, left, top, 0, 0, sw, sh, 0.0f, BEZEL);
        rect(fill, last, left, top, line, line, sw - line, sh - line, 0.0005f, SCREEN);
        dashes(fill, last, left, top, f, head - f * 0.6f, sw - f, line, k);
        boolean flash = be.getBlockPos().equals(pressedPos) && Util.getMillis() - pressedAt < 200;
        int heldField = -1;
        for (int i = 0; i < MonitorControlPayload.COUNT; i++) if (CameraHold.held(be.getBlockPos(), i)) heldField = i;
        if (be.powered()) {
            float bw = (sw - 2 * f) / MonitorControlPayload.COUNT, gap = Math.min(line, bw * 0.08f);
            for (int i = 0; i < MonitorControlPayload.COUNT; i++) {
                float x0 = f + i * bw + gap, x1 = f + (i + 1) * bw - gap;
                boolean on = flash && pressed == i || heldField == i;
                rect(fill, last, left, top, x0, by0, x1, by1, 0.001f, on ? GREEN : GREEN_DIM);
                if (!on) rect(fill, last, left, top, x0 + line * 0.6f, by0 + line * 0.6f, x1 - line * 0.6f, by1 - line * 0.6f, 0.0015f, SCREEN);
            }
        }
        Component status = null;
        if (feed != null && feed.hasFrame()) {
            rect(fill, last, left, top, px0 - line, py0 - line, px1 + line, py1 + line, 0.001f, GREEN_DIM);
            float a = (px1 - px0) / (py1 - py0);
            float u0 = 0, u1 = 1, v0 = 0, v1 = 1;
            float qx0 = px0, qy0 = py0, qx1 = px1, qy1 = py1;
            if (be.scale() == 1) {
                rect(fill, last, left, top, px0, py0, px1, py1, 0.0012f, SCREEN);
                if (a > FEED_ASPECT) {
                    float half = (py1 - py0) * FEED_ASPECT / 2, mid = (px0 + px1) / 2;
                    qx0 = mid - half;
                    qx1 = mid + half;
                } else {
                    float half = (px1 - px0) / FEED_ASPECT / 2, mid = (py0 + py1) / 2;
                    qy0 = mid - half;
                    qy1 = mid + half;
                }
            } else if (a > FEED_ASPECT) {
                float q = FEED_ASPECT / a;
                v0 = 0.5f - q / 2;
                v1 = 0.5f + q / 2;
            } else {
                float q = a / FEED_ASPECT;
                u0 = 0.5f - q / 2;
                u1 = 0.5f + q / 2;
            }
            if (be.scale() == 2) {
                float du = (u1 - u0) / 4, dv = (v1 - v0) / 4;
                u0 += du;
                u1 -= du;
                v0 += dv;
                v1 -= dv;
            }
            VertexConsumer vc = buffers.getBuffer(RenderType.text(feed.location));
            vertex(vc, last, left - qx0, top - qy0, Z - 0.0015f, u0, v1);
            vertex(vc, last, left - qx0, top - qy1, Z - 0.0015f, u0, v0);
            vertex(vc, last, left - qx1, top - qy1, Z - 0.0015f, u1, v0);
            vertex(vc, last, left - qx1, top - qy0, Z - 0.0015f, u1, v1);
            if (feed.progress() < 1f) status = Component.translatable("gui.nuclearsq.camera.loading", Math.round(feed.progress() * 100));
        } else if (!be.powered()) {
            status = Component.translatable("gui.nuclearsq.camera.no_power");
        } else if (cam == null) {
            status = Component.translatable("gui.nuclearsq.camera.no_camera");
        } else if (camBe == null || !camBe.powered()) {
            status = Component.translatable("gui.nuclearsq.camera.no_signal");
        } else if (FeedShader.failed() || !CameraConfig.enabled()) {
            status = Component.translatable("gui.nuclearsq.camera.off");
        } else {
            status = Component.translatable("gui.nuclearsq.camera.connecting");
        }

        Font font = Minecraft.getInstance().font;
        float scale = (head - f) * 0.55f / 9f;
        pose.pushPose();
        pose.translate(left - f, top - f * 1.2f, Z - 0.003f);
        pose.scale(-scale, -scale, -scale);
        String name = camBe != null ? camBe.label() : cam != null ? "CAM" : "";
        String title = "> " + (name.isEmpty() ? Component.translatable("gui.nuclearsq.camera.monitor_title").getString() : name);
        float rx = (sw - 2 * f) / scale;
        boolean live = feed != null && feed.hasFrame();
        String mark = !live ? "" : font.width(title) + font.width("[ LIVE ]") + 6 <= rx ? "[ LIVE ]" : "\u25CF";
        if (font.width(title) + font.width(mark) + 4 > rx) title = font.plainSubstrByWidth(title, Math.max(0, (int) rx - font.width(mark) - 4));
        font.drawInBatch(title, 0, 0, GREEN, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        if (live && (be.getLevel().getGameTime() / 10) % 2 == 0) {
            font.drawInBatch(mark, rx - font.width(mark), 0, RED, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                    LightTexture.FULL_BRIGHT);
        }
        if (status != null) {
            float cx = (sw - 2 * f) / scale / 2f, cy = ((py0 + py1) / 2f - f * 1.2f) / scale - 4;
            font.drawInBatch(status, cx - font.width(status) / 2f, cy, GREEN, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                    LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
        if (be.powered()) {
            float bw = (sw - 2 * f) / MonitorControlPayload.COUNT, gap = Math.min(line, bw * 0.08f);
            for (int i = 0; i < MonitorControlPayload.COUNT; i++) {
                float x0 = f + i * bw + gap, x1 = f + (i + 1) * bw - gap;
                boolean on = flash && pressed == i || heldField == i;
                String label = i == MonitorControlPayload.SCALE ? SCALE_LABELS[be.scale()] : LABELS[i];
                float ls = Math.min((by1 - by0) * 0.62f / 9f, (x1 - x0) * 0.8f / font.width(label));
                pose.pushPose();
                pose.translate(left - (x0 + x1) / 2, top - (by0 + by1) / 2, Z - 0.003f);
                pose.scale(-ls, -ls, -ls);
                font.drawInBatch(label, -font.width(label) / 2f, -3.5f, on ? SCREEN : GREEN, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                        LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static boolean front(MonitorBlock.Screen s, Vec3 eye) {
        Direction n = s.facing();
        Vec3 c = Vec3.atCenterOf(s.origin());
        return (eye.x - c.x) * n.getStepX() + (eye.z - c.z) * n.getStepZ() > -0.25;
    }

    private static int wantedHeight(MonitorBlock.Screen s, double distSq, int scale) {
        Minecraft mc = Minecraft.getInstance();
        double d = Math.max(1.0, Math.sqrt(distSq));
        double tan = Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        double px = s.height() / (2 * d * tan) * mc.getWindow().getHeight();
        if (scale == 2) px *= 2;
        return (int) Math.ceil(px);
    }

    private static float frame(float k) {
        return 0.04f + 0.012f * k;
    }

    private static float bar(float k) {
        return Math.min(0.3f, 0.06f + 0.035f * k);
    }

    public record Hit(BlockPos origin, int field) {}

    @Nullable
    static Hit hit(BlockPos pos, Vec3 hit) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return null;
        MonitorBlock.Screen s = MonitorBlock.screen(level, pos);
        if (s == null || !(level.getBlockEntity(s.origin()) instanceof MonitorBlockEntity be) || !be.powered()) return null;
        Vec3 c = Vec3.atCenterOf(s.origin());
        Direction r = s.right();
        float x = (float) ((hit.x - c.x) * r.getStepX() + (hit.z - c.z) * r.getStepZ() + 0.5) - PX;
        float y = (float) (s.origin().getY() + s.height() - PX - hit.y);
        float sw = s.width() - 2 * PX, sh = s.height() - 2 * PX, k = Math.min(s.width(), s.height() * FEED_ASPECT), f = frame(k);
        if (y < sh - f - bar(k) || y > sh - f || x < f || x >= sw - f) return null;
        int b = Math.min(MonitorControlPayload.COUNT - 1, (int) ((x - f) / ((sw - 2 * f) / MonitorControlPayload.COUNT)));
        return new Hit(s.origin(), b);
    }

    public static boolean click(BlockPos pos, Vec3 hit) {
        Hit h = hit(pos, hit);
        if (h == null) return false;
        if (CameraHold.held(h.origin(), h.field())) return true;
        pressed = h.field();
        pressedAt = Util.getMillis();
        pressedPos = h.origin();
        Level level = Minecraft.getInstance().level;
        if (h.field() == MonitorControlPayload.NEXT || h.field() == MonitorControlPayload.SCALE) {
            CameraHold.latch(h.origin(), h.field());
            PacketDistributor.sendToServer(new MonitorControlPayload(h.origin(), h.field(), 0));
            return true;
        }
        if (level.getBlockEntity(h.origin()) instanceof MonitorBlockEntity be && be.camera() != null && level.isLoaded(be.camera())
                && level.getBlockEntity(be.camera()) instanceof CameraBlockEntity c) {
            CameraHold.start(h.origin(), h.field(), c);
        }
        return true;
    }

    private static void rect(VertexConsumer vc, PoseStack.Pose pose, float left, float top, float x0, float y0, float x1, float y1, float lift, int argb) {
        float z = Z - lift;
        vc.addVertex(pose, left - x0, top - y0, z).setColor(argb);
        vc.addVertex(pose, left - x0, top - y1, z).setColor(argb);
        vc.addVertex(pose, left - x1, top - y1, z).setColor(argb);
        vc.addVertex(pose, left - x1, top - y0, z).setColor(argb);
    }

    private static void dashes(VertexConsumer vc, PoseStack.Pose pose, float left, float top, float x0, float y, float x1, float t, float k) {
        float step = 0.05f + 0.01f * k;
        for (float x = x0; x < x1; x += step * 2) rect(vc, pose, left, top, x, y, Math.min(x + step, x1), y + t, 0.001f, GREEN_DIM);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
    }

    @Override
    public AABB getRenderBoundingBox(MonitorBlockEntity be) {
        MonitorBlock.Screen s = be.screen();
        if (s == null || !s.origin().equals(be.getBlockPos())) return new AABB(be.getBlockPos());
        BlockPos corner = s.origin().relative(s.right(), s.width() - 1).above(s.height() - 1);
        return new AABB(s.origin()).minmax(new AABB(corner));
    }

    @Override
    public boolean shouldRenderOffScreen(MonitorBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
