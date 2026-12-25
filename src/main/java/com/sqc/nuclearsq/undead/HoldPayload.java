package com.sqc.nuclearsq.undead;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HoldPayload(int ticks, boolean down) implements CustomPacketPayload {
    public static final Type<HoldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "undead_hold"));
    public static final StreamCodec<ByteBuf, HoldPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, HoldPayload::ticks, ByteBufCodecs.BOOL, HoldPayload::down, HoldPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
