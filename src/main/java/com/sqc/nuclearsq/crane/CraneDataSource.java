package com.sqc.nuclearsq.crane;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class CraneDataSource implements DataSource {
    private final CraneDataPortBlockEntity port;
    @Nullable
    private final CraneEndBlockEntity crane;

    public CraneDataSource(CraneDataPortBlockEntity port) {
        this.port = port;
        this.crane = port.crane();
    }

    @Nullable
    public CraneEndBlockEntity crane() {
        return crane;
    }

    private static Component label(String key) {
        return Component.translatable("data.nuclearsq.val." + key);
    }

    @Override
    public BlockPos pos() {
        return crane != null ? crane.getBlockPos() : port.getBlockPos();
    }

    @Override
    public Component name() {
        return Component.translatable("compendium.plant.crane.name");
    }

    @Override
    public String type() {
        return "crane";
    }

    @Override
    public int state() {
        if (crane == null) return OFF;
        String p = crane.problem();
        return p.isEmpty() ? OK : p.equals("power") ? ALARM : WARN;
    }

    @Override
    public Component stateText() {
        String p = crane == null ? "off" : crane.problem();
        return Component.translatable("data.nuclearsq.state." + switch (p) {
            case "" -> "idle";
            case "power" -> "no_power";
            case "clamped" -> "clamped";
            case "off" -> "off";
            default -> "hook_blocked";
        });
    }

    @Override
    public List<DataValue> values() {
        List<DataValue> out = new ArrayList<>();
        if (crane == null) return out;
        out.add(new DataValue("energy", label("energy"), crane.stored(), CraneEndBlockEntity.BUFFER, "FE"));
        out.add(new DataValue("span", label("span"), crane.span(), CraneEndBlockEntity.MAX_SPAN, ""));
        out.add(new DataValue("bridge", label("bridge"), crane.bridgePos(), 0, ""));
        out.add(new DataValue("trolley", label("trolley"), crane.trolley(), Math.max(2, crane.span() - 1), ""));
        out.add(new DataValue("hook", label("hook"), crane.depth(), CraneEndBlockEntity.MAX_DEPTH, ""));
        out.add(new DataValue("load", label("load"), crane.load().size(), CraneEndBlockEntity.ROD_CELLS, ""));
        out.add(new DataValue("grip", label("grip"), crane.holding() ? 1 : 0, 1, ""));
        out.add(new DataValue("docker", label("docker"), crane.head().isEmpty() ? 0 : 1, 1, ""));
        return out;
    }

    @Override
    public List<String> settable() {
        return crane == null ? List.of() : List.of("trolley", "hook", "bridge", "grip");
    }

    @Nullable
    @Override
    public Component set(String key, double value) {
        if (crane == null) return Component.translatable("message.nuclearsq.crane.not_found");
        int v = (int) Math.round(value);
        switch (key) {
            case "trolley" -> crane.setTarget(CraneEndBlockEntity.TROLLEY, v);
            case "hook" -> crane.setTarget(CraneEndBlockEntity.HOOK, v);
            case "bridge" -> crane.setTarget(CraneEndBlockEntity.BRIDGE, v);
            case "grip" -> crane.setGrip(v != 0);
            default -> {
                return Component.translatable("data.nuclearsq.err.readonly", key);
            }
        }
        return null;
    }

    @Override
    public void open(ServerPlayer player) {
        if (crane != null && crane.id() != null) CraneControlPayload.openFor(player, crane.id(), player.blockPosition(), false);
    }
}
