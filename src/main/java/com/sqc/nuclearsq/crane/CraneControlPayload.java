package com.sqc.nuclearsq.crane;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CraneControlPayload(UUID id, int axis, int dir) implements CustomPacketPayload {
    public static final Type<CraneControlPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "crane_control"));
    public static final StreamCodec<ByteBuf, CraneControlPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CraneControlPayload::id,
            ByteBufCodecs.VAR_INT, CraneControlPayload::axis,
            ByteBufCodecs.VAR_INT, CraneControlPayload::dir,
            CraneControlPayload::new);

    private record Access(UUID crane, ResourceKey<Level> dim, BlockPos anchor) {}

    private static final Map<UUID, Access> PANEL = new HashMap<>();
    private static final int PANEL_RANGE = 12;

    public static void openFor(ServerPlayer p, UUID crane, BlockPos anchor, boolean hud) {
        PANEL.put(p.getUUID(), new Access(crane, p.level().dimension(), anchor.immutable()));
        PacketDistributor.sendToPlayer(p, new CraneOpenPayload(crane, hud, anchor.immutable()));
    }

    private static boolean panel(Player p, UUID crane) {
        Access a = PANEL.get(p.getUUID());
        return a != null && a.crane().equals(crane) && a.dim().equals(p.level().dimension())
                && p.blockPosition().distSqr(a.anchor()) <= PANEL_RANGE * PANEL_RANGE;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraneControlPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            boolean holds = false;
            for (InteractionHand h : InteractionHand.values()) holds |= msg.id().equals(CraneRemoteItem.linked(p.getItemInHand(h)));
            boolean panel = !holds && panel(p, msg.id());
            if (!holds && !panel) return;
            CraneEndBlockEntity c = CraneEndBlockEntity.find(p.level(), msg.id());
            if (c == null) {
                if (msg.dir() != 0 || msg.axis() == CraneEndBlockEntity.GRAB) p.displayClientMessage(Component.translatable("message.nuclearsq.crane.not_found"), true);
                return;
            }
            if (!panel && p.blockPosition().distSqr(c.getBlockPos()) > (double) CraneEndBlockEntity.RANGE * CraneEndBlockEntity.RANGE) {
                p.displayClientMessage(Component.translatable("message.nuclearsq.crane.range", CraneEndBlockEntity.RANGE), true);
                c.command(msg.axis(), 0);
                return;
            }
            c.command(msg.axis(), msg.dir());
        });
    }
}
