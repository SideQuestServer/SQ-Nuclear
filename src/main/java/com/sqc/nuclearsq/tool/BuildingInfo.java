package com.sqc.nuclearsq.tool;

import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record BuildingInfo(UUID id, int sx, int sy, int sz, int count) {
    public static final Codec<BuildingInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(BuildingInfo::id),
            Codec.INT.fieldOf("sx").forGetter(BuildingInfo::sx),
            Codec.INT.fieldOf("sy").forGetter(BuildingInfo::sy),
            Codec.INT.fieldOf("sz").forGetter(BuildingInfo::sz),
            Codec.INT.fieldOf("count").forGetter(BuildingInfo::count)).apply(i, BuildingInfo::new));

    public static final StreamCodec<ByteBuf, BuildingInfo> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BuildingInfo::id, ByteBufCodecs.VAR_INT, BuildingInfo::sx, ByteBufCodecs.VAR_INT, BuildingInfo::sy,
            ByteBufCodecs.VAR_INT, BuildingInfo::sz, ByteBufCodecs.VAR_INT, BuildingInfo::count, BuildingInfo::new);
}
