package com.sqc.nuclearsq.lift;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class LiftDataSource implements DataSource {
    private final LiftDriveBlockEntity be;

    public LiftDataSource(LiftDriveBlockEntity be) {
        this.be = be;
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
        return Component.translatable("block.nuclearsq.lift_power_rail_sqc");
    }

    @Override
    public String type() {
        return "lift";
    }

    @Override
    public int state() {
        return switch (be.problem()) {
            case "" -> OK;
            case "power" -> ALARM;
            default -> WARN;
        };
    }

    @Override
    public Component stateText() {
        return Component.translatable("data.nuclearsq.state." + switch (be.problem()) {
            case "" -> "idle";
            case "power" -> "no_power";
            default -> "lift_blocked";
        });
    }

    @Override
    public List<DataValue> values() {
        List<DataValue> out = new ArrayList<>();
        out.add(new DataValue("energy", label("energy"), be.stored(), LiftDriveBlockEntity.BUFFER, "FE"));
        out.add(new DataValue("stop", label("lift_stop"), be.at() + 1, be.stops().size(), ""));
        out.add(new DataValue("speed", label("lift_speed"), be.speed(), LiftDriveBlockEntity.MAX_SPEED, "B/s"));
        out.add(new DataValue("stops", label("lift_stops"), be.stops().size(), LiftDriveBlockEntity.MAX_STOPS, ""));
        return out;
    }

    @Override
    public List<String> settable() {
        return List.of("stop", "speed");
    }

    @Nullable
    @Override
    public Component set(String key, double value) {
        if (key.equals("speed")) {
            be.setSpeed((int) Math.round(value));
            return null;
        }
        if (!key.equals("stop")) return Component.translatable("data.nuclearsq.err.readonly", key);
        be.go((int) Math.round(value) - 1);
        return null;
    }

    @Override
    public void open(ServerPlayer player) {
        be.openTerminal(player);
    }
}
