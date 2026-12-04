package com.sqc.nuclearsq.camera;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class CameraDataSource implements DataSource {
    private final CameraBlockEntity be;

    public CameraDataSource(CameraBlockEntity be) {
        this.be = be;
    }

    public CameraBlockEntity camera() {
        return be;
    }

    private static Component label(String key) {
        return Component.translatable("data.nuclearsq.val." + key);
    }

    @Override
    public BlockPos pos() {
        return be.getBlockPos();
    }

    @Override
    public Component name() {
        return be.name().isEmpty() ? be.getBlockState().getBlock().getName() : Component.literal(be.name());
    }

    @Override
    public String type() {
        return "security_camera";
    }

    @Override
    public int state() {
        return be.powered() ? OK : ALARM;
    }

    @Override
    public Component stateText() {
        return Component.translatable("data.nuclearsq.state." + (be.powered() ? "camera_live" : "no_power"));
    }

    @Override
    public List<DataValue> values() {
        List<DataValue> out = new ArrayList<>();
        out.add(new DataValue("camera_yaw", label("camera_yaw"), be.yaw(), CameraBlockEntity.MAX_YAW, "°"));
        out.add(new DataValue("camera_pitch", label("camera_pitch"), be.pitch(), CameraBlockEntity.MAX_PITCH, "°"));
        out.add(new DataValue("camera_fov", label("camera_fov"), be.fov(), CameraBlockEntity.MAX_FOV, "°"));
        out.add(new DataValue("camera_sweep", label("camera_sweep"), be.sweep() ? 1 : 0, 1, ""));
        return out;
    }

    @Override
    public List<String> settable() {
        return List.of("camera_yaw", "camera_pitch", "camera_fov", "camera_sweep");
    }

    @Nullable
    @Override
    public Component set(String key, double value) {
        int v = (int) Math.round(value);
        switch (key) {
            case "camera_yaw" -> be.apply(be.name(), v, be.pitch(), be.fov(), be.sweep());
            case "camera_pitch" -> be.apply(be.name(), be.yaw(), v, be.fov(), be.sweep());
            case "camera_fov" -> be.apply(be.name(), be.yaw(), be.pitch(), v, be.sweep());
            case "camera_sweep" -> be.apply(be.name(), be.yaw(), be.pitch(), be.fov(), v != 0);
            default -> {
                return Component.translatable("data.nuclearsq.err.readonly", key);
            }
        }
        return null;
    }

    @Override
    public void open(ServerPlayer player) {
        CameraOpenPayload.send(player, be.getBlockPos(), CameraOpenPayload.CAMERA, List.of(), -1);
    }
}
