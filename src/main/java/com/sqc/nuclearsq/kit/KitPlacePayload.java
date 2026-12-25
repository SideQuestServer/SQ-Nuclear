package com.sqc.nuclearsq.kit;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record KitPlacePayload(boolean offhand, BlockPos target, int rot) implements CustomPacketPayload {
    public static final Type<KitPlacePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "kit_place"));
    public static final StreamCodec<ByteBuf, KitPlacePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, KitPlacePayload::offhand,
            BlockPos.STREAM_CODEC, KitPlacePayload::target,
            ByteBufCodecs.VAR_INT, KitPlacePayload::rot,
            KitPlacePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(KitPlacePayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && !sp.isSpectator()) MachineKitItem.buildFar(sp, msg.offhand(), msg.target(), msg.rot());
        });
    }
}
