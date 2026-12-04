package com.sqc.nuclearsq.portal;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PortalOpenPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<PortalOpenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "portal_open"));
    public static final StreamCodec<ByteBuf, PortalOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PortalOpenPayload::pos, PortalOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private record Access(ResourceKey<Level> dim, BlockPos portal, BlockPos anchor) {}

    private static final Map<UUID, Access> ACCESS = new HashMap<>();
    private static final int ANCHOR_RANGE = 12;

    public static void openFor(ServerPlayer p, BlockPos pos, BlockPos anchor) {
        ACCESS.put(p.getUUID(), new Access(p.level().dimension(), pos.immutable(), anchor.immutable()));
        PacketDistributor.sendToPlayer(p, new PortalOpenPayload(pos.immutable()));
    }

    public static boolean allowed(Player p, BlockPos portal) {
        Access a = ACCESS.get(p.getUUID());
        return a != null && a.portal().equals(portal) && a.dim().equals(p.level().dimension())
                && p.blockPosition().distSqr(a.anchor()) <= ANCHOR_RANGE * ANCHOR_RANGE;
    }

    public static void handle(PortalOpenPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!FMLEnvironment.dist.isClient()) return;
            com.sqc.nuclearsq.portal.client.PortalClient.openDial(msg.pos());
        });
    }
}
