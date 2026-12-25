package com.sqc.nuclearsq.fauna;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CraterPayload(BlockPos at, int look, int seed, float scale, List<Integer> torn) implements CustomPacketPayload {
    public static final Type<CraterPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "creeper_crater"));
    public static final StreamCodec<ByteBuf, CraterPayload> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, CraterPayload::at, ByteBufCodecs.VAR_INT, CraterPayload::look, ByteBufCodecs.INT, CraterPayload::seed,
            ByteBufCodecs.FLOAT, CraterPayload::scale, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(8)), CraterPayload::torn, CraterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
