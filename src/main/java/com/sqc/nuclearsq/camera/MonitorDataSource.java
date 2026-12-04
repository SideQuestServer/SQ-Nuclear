package com.sqc.nuclearsq.camera;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class MonitorDataSource implements DataSource {
    private final MonitorBlockEntity cell;
    private final MonitorBlockEntity be;

    public MonitorDataSource(MonitorBlockEntity cell) {
        this.cell = cell;
        MonitorBlockEntity o = cell.origin();
        this.be = o != null ? o : cell;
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
        return be.getBlockState().getBlock().getName();
    }

    @Override
    public String type() {
        return "camera_monitor";
    }

    @Override
    public int state() {
        return !be.powered() ? ALARM : be.camera() == null ? OFF : OK;
    }

    @Override
    public Component stateText() {
        return Component.translatable("data.nuclearsq.state." + (!be.powered() ? "no_power" : be.camera() == null ? "camera_none" : "camera_live"));
    }

    @Override
    public List<DataValue> values() {
        List<DataValue> out = new ArrayList<>();
        out.add(new DataValue("energy", label("energy"), be.energy().getEnergyStored(), MonitorBlockEntity.BUFFER, "FE"));
        out.add(new DataValue("camera_channel", label("camera_channel"), be.channel(), Math.max(1, be.cameras().size()), ""));
        return out;
    }

    @Override
    public List<String> settable() {
        return List.of("camera_channel");
    }

    @Nullable
    @Override
    public Component set(String key, double value) {
        if (!key.equals("camera_channel")) return Component.translatable("data.nuclearsq.err.readonly", key);
        be.selectChannel((int) Math.round(value));
        return null;
    }

    @Override
    public void open(ServerPlayer player) {
        MonitorBlock.Screen s = be.screen();
        if (s != null) be.openFor(player, s);
    }
}
