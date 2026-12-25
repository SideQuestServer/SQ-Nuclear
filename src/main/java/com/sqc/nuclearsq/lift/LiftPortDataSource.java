package com.sqc.nuclearsq.lift;

import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class LiftPortDataSource implements DataSource {
    private final LiftStopBlockEntity be;

    public LiftPortDataSource(LiftStopBlockEntity be) {
        this.be = be;
    }

    @Override
    public BlockPos pos() {
        return be.getBlockPos();
    }

    @Override
    public Component name() {
        return Component.translatable("block.nuclearsq.lift_port_rail_sqc");
    }

    @Override
    public String type() {
        return "lift_port";
    }

    @Override
    public int state() {
        return be.drive() == null ? WARN : OK;
    }

    @Override
    public Component stateText() {
        return Component.translatable("data.nuclearsq.state." + (be.drive() == null ? "lift_unlinked" : "idle"));
    }

    @Override
    public List<DataValue> values() {
        return List.of(new DataValue("call", Component.translatable("data.nuclearsq.val.lift_call"), be.cabinHere() ? 1 : 0, 1, ""));
    }

    @Override
    public List<String> settable() {
        return List.of("call");
    }

    @Nullable
    @Override
    public Component set(String key, double value) {
        if (!key.equals("call")) return Component.translatable("data.nuclearsq.err.readonly", key);
        if (value > 0) be.call();
        return null;
    }

    @Override
    public void open(ServerPlayer player) {
        LiftDriveBlockEntity d = be.drive() == null ? null : LiftDriveBlockEntity.find(be.drive());
        if (d != null) d.openTerminal(player);
    }
}
