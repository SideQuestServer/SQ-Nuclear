package com.sqc.nuclearsq.network;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record LidFlightPayload(Vec3 at, Vec3 speed, byte[] inserts) implements CustomPacketPayload {
    public static final Type<LidFlightPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "lid_flight"));

    public static final StreamCodec<ByteBuf, LidFlightPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                write(buf, p.at);
                write(buf, p.speed);
                ByteBufCodecs.BYTE_ARRAY.encode(buf, p.inserts);
            },
            buf -> new LidFlightPayload(read(buf), read(buf), ByteBufCodecs.byteArray(4096).decode(buf)));

    private static void write(ByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x);
        buf.writeDouble(v.y);
        buf.writeDouble(v.z);
    }

    private static Vec3 read(ByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
