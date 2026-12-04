package com.sqc.nuclearsq.portal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class PortalDataSource implements DataSource {
    private final PortalBlockEntity be;

    public PortalDataSource(PortalBlockEntity be) {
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
        return Component.translatable("block.nuclearsq.portal_sqc");
    }

    @Override
    public String type() {
        return "portal";
    }

    @Override
    public int state() {
        if (!be.formed()) return ALARM;
        return switch (be.state()) {
            case PortalBlockEntity.OPEN, PortalBlockEntity.INCOMING, PortalBlockEntity.DIALING, PortalBlockEntity.RINGING -> OK;
            case PortalBlockEntity.FAILED -> WARN;
            default -> be.stored() < PortalBlockEntity.DIAL_COST ? WARN : OFF;
        };
    }

    @Override
    public Component stateText() {
        if (!be.formed()) return Component.translatable("data.nuclearsq.state.unformed");
        return Component.translatable("data.nuclearsq.state." + switch (be.state()) {
            case PortalBlockEntity.DIALING -> "portal_dialing";
            case PortalBlockEntity.OPEN -> "portal_open";
            case PortalBlockEntity.INCOMING, PortalBlockEntity.RINGING -> "portal_incoming";
            case PortalBlockEntity.FAILED -> "portal_failed";
            default -> be.stored() < PortalBlockEntity.DIAL_COST ? "no_power" : "idle";
        });
    }

    @Override
    public List<DataValue> values() {
        List<DataValue> out = new ArrayList<>();
        long now = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        boolean open = be.state() == PortalBlockEntity.OPEN || be.state() == PortalBlockEntity.INCOMING;
        out.add(new DataValue("energy", label("energy"), be.stored(), PortalBlockEntity.BUFFER, "FE"));
        out.add(new DataValue("open", label("open"), open ? 1 : 0, 1, ""));
        out.add(new DataValue("portal_locked", label("portal_locked"), be.locked(now), PortalNetwork.LENGTH, ""));
        out.add(new DataValue("portal_time", label("portal_time"), be.state() == PortalBlockEntity.OPEN ? (now - be.stateStart()) / 20 : 0, PortalBlockEntity.MAX_OPEN / 20, "s"));
        out.add(new DataValue("portal_address", label("portal_address"), Math.max(0, be.code()), 0, ""));
        out.add(new DataValue("portal_dial", label("portal_dial"), 0, 0, ""));
        return out;
    }

    @Override
    public List<String> priority() {
        return List.of("open", "portal_locked", "energy");
    }

    @Override
    public List<String> settable() {
        return List.of("portal_dial", "open");
    }

    @Nullable
    @Override
    public Component set(String key, double value) {
        long v = Math.round(value);
        switch (key) {
            case "portal_dial" -> {
                if (v < 0) return Component.translatable("message.nuclearsq.portal.bad_address");
                Component r = be.dial(PortalNetwork.decode(v));
                return be.state() == PortalBlockEntity.DIALING ? null : r;
            }
            case "open" -> {
                if (v == 0) be.close();
                else return Component.translatable("data.nuclearsq.err.readonly", key);
            }
            default -> {
                return Component.translatable("data.nuclearsq.err.readonly", key);
            }
        }
        return null;
    }

    @Override
    public void open(ServerPlayer player) {
        PortalOpenPayload.openFor(player, be.getBlockPos(), player.blockPosition());
    }
}
