package com.sqc.nuclearsq.network;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WreckDebrisPayload(List<Piece> pieces) implements CustomPacketPayload {
    public record Piece(int state, float x, float y, float z, float vx, float vy, float vz, float size, boolean lands) {}

    public static final Type<WreckDebrisPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "wreck_debris"));

    public static final StreamCodec<ByteBuf, WreckDebrisPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                ByteBufCodecs.VAR_INT.encode(buf, p.pieces.size());
                for (Piece c : p.pieces) {
                    ByteBufCodecs.VAR_INT.encode(buf, c.state);
                    buf.writeFloat(c.x); buf.writeFloat(c.y); buf.writeFloat(c.z);
                    buf.writeFloat(c.vx); buf.writeFloat(c.vy); buf.writeFloat(c.vz);
                    buf.writeFloat(c.size);
                    buf.writeBoolean(c.lands);
                }
            },
            buf -> {
                int n = Math.min(4096, ByteBufCodecs.VAR_INT.decode(buf));
                List<Piece> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++)
                    list.add(new Piece(ByteBufCodecs.VAR_INT.decode(buf), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                            buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readBoolean()));
                return new WreckDebrisPayload(list);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
