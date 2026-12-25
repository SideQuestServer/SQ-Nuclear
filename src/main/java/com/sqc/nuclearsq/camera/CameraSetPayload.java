package com.sqc.nuclearsq.camera;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.sable.SableCompat;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CameraSetPayload(BlockPos pos, String name, int yaw, int pitch, int fov, boolean sweep) implements CustomPacketPayload {
    public static final Type<CameraSetPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "camera_set"));
    public static final StreamCodec<ByteBuf, CameraSetPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CameraSetPayload::pos,
            ByteBufCodecs.stringUtf8(CameraBlockEntity.MAX_NAME * 4), CameraSetPayload::name,
            ByteBufCodecs.VAR_INT, CameraSetPayload::yaw,
            ByteBufCodecs.VAR_INT, CameraSetPayload::pitch,
            ByteBufCodecs.VAR_INT, CameraSetPayload::fov,
            ByteBufCodecs.BOOL, CameraSetPayload::sweep,
            CameraSetPayload::new);

    static final int RANGE = 8;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CameraSetPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (SableCompat.distSqr(p.level(), p.blockPosition(), msg.pos()) > RANGE * RANGE || !p.level().isLoaded(msg.pos())) return;
            if (p.level().getBlockEntity(msg.pos()) instanceof CameraBlockEntity be) be.apply(msg.name(), msg.yaw(), msg.pitch(), msg.fov(), msg.sweep());
        });
    }
}
