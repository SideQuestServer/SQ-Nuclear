package com.sqc.nuclearsq.camera.client;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.camera.CameraBlockEntity;
import com.sqc.nuclearsq.camera.MonitorControlPayload;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CameraHold {
    private static final float TURN_RATE = 40f, ZOOM_RATE = 30f;
    private static final long DELAY_MS = 250, SETTLE_MS = 1000;

    @Nullable
    private static BlockPos monitor, camera;
    private static int action = -1, sent;
    private static boolean held;
    private static long startAt, releasedAt;
    private static float yaw, pitch, fov, prevYaw, prevPitch, prevFov;

    private CameraHold() {}

    static boolean held(BlockPos origin, int field) {
        return held && field == action && origin.equals(monitor);
    }

    static void latch(BlockPos origin, int field) {
        monitor = origin;
        camera = null;
        action = field;
        held = true;
    }

    static void start(BlockPos origin, int field, CameraBlockEntity c) {
        monitor = origin;
        camera = c.getBlockPos().immutable();
        action = field;
        held = true;
        startAt = Util.getMillis();
        yaw = prevYaw = c.yaw();
        pitch = prevPitch = c.pitch();
        fov = prevFov = c.fov();
        sent = Integer.MIN_VALUE;
        step(MonitorControlPayload.STEP);
        send();
    }

    static boolean active(BlockPos cam) {
        return cam.equals(camera);
    }

    static float yaw(CameraBlockEntity be, float partial) {
        return active(be.getBlockPos()) ? Mth.lerp(partial, prevYaw, yaw) : be.yaw();
    }

    static float pitch(CameraBlockEntity be, float partial) {
        return active(be.getBlockPos()) ? Mth.lerp(partial, prevPitch, pitch) : be.pitch();
    }

    static float fov(CameraBlockEntity be, float partial) {
        return active(be.getBlockPos()) ? Mth.lerp(partial, prevFov, fov) : be.fov();
    }

    private static boolean zoom() {
        return action == MonitorControlPayload.ZOOM_IN || action == MonitorControlPayload.ZOOM_OUT;
    }

    private static void step(float a) {
        switch (action) {
            case MonitorControlPayload.LEFT -> yaw -= a;
            case MonitorControlPayload.RIGHT -> yaw += a;
            case MonitorControlPayload.UP -> pitch += a;
            case MonitorControlPayload.DOWN -> pitch -= a;
            case MonitorControlPayload.ZOOM_IN -> fov -= a;
            case MonitorControlPayload.ZOOM_OUT -> fov += a;
            default -> {}
        }
        yaw = Mth.clamp(yaw, CameraBlockEntity.MIN_YAW, CameraBlockEntity.MAX_YAW);
        pitch = Mth.clamp(pitch, CameraBlockEntity.MIN_PITCH, CameraBlockEntity.MAX_PITCH);
        fov = Mth.clamp(fov, CameraBlockEntity.MIN_FOV, CameraBlockEntity.MAX_FOV);
    }

    private static float value() {
        return switch (action) {
            case MonitorControlPayload.LEFT, MonitorControlPayload.RIGHT -> yaw;
            case MonitorControlPayload.UP, MonitorControlPayload.DOWN -> pitch;
            default -> fov;
        };
    }

    private static void send() {
        int v = Math.round(value());
        if (v == sent || monitor == null) return;
        sent = v;
        PacketDistributor.sendToServer(new MonitorControlPayload(monitor, action, v));
    }

    private static void reset() {
        monitor = null;
        camera = null;
        action = -1;
        held = false;
    }

    private static boolean aimed(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        MonitorRenderer.Hit h = MonitorRenderer.hit(hit.getBlockPos(), hit.getLocation());
        return h != null && h.field() == action && h.origin().equals(monitor);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (action < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        long now = Util.getMillis();
        prevYaw = yaw;
        prevPitch = pitch;
        prevFov = fov;
        if (held && (!mc.options.keyUse.isDown() || mc.player.isSecondaryUseActive() || !aimed(mc))) {
            held = false;
            releasedAt = now;
            if (camera == null) {
                reset();
                return;
            }
            yaw = Math.round(yaw);
            pitch = Math.round(pitch);
            fov = Math.round(fov);
            send();
        }
        if (camera == null) return;
        if (held) {
            if (now - startAt >= DELAY_MS) {
                step((zoom() ? ZOOM_RATE : TURN_RATE) / 20f);
                send();
            }
            return;
        }
        boolean synced = mc.level.getBlockEntity(camera) instanceof CameraBlockEntity c && c.yaw() == Math.round(yaw) && c.pitch() == Math.round(pitch)
                && c.fov() == Math.round(fov);
        if (synced || now - releasedAt > SETTLE_MS) reset();
    }
}
