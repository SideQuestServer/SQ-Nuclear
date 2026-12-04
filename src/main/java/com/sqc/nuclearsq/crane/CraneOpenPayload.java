package com.sqc.nuclearsq.crane;

import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CraneOpenPayload(UUID id, boolean hud, BlockPos anchor) implements CustomPacketPayload {
    public static final Type<CraneOpenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "crane_open"));
    public static final StreamCodec<ByteBuf, CraneOpenPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CraneOpenPayload::id,
            ByteBufCodecs.BOOL, CraneOpenPayload::hud,
            BlockPos.STREAM_CODEC, CraneOpenPayload::anchor,
            CraneOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraneOpenPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!FMLEnvironment.dist.isClient()) return;
            if (msg.hud()) com.sqc.nuclearsq.crane.client.CraneHud.start(msg.id(), msg.anchor());
            else com.sqc.nuclearsq.crane.client.CraneClient.openRemote(msg.id());
        });
    }
}
