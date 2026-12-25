package com.sqc.nuclearsq.camera;

import java.util.Optional;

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

public record MonitorSelectPayload(BlockPos pos, Optional<BlockPos> camera) implements CustomPacketPayload {
    public static final Type<MonitorSelectPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "camera_monitor_select"));
    public static final StreamCodec<ByteBuf, MonitorSelectPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MonitorSelectPayload::pos,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MonitorSelectPayload::camera,
            MonitorSelectPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MonitorSelectPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (SableCompat.distSqr(p.level(), p.blockPosition(), msg.pos()) > 16 * 16 || !p.level().isLoaded(msg.pos())) return;
            if (p.level().getBlockEntity(msg.pos()) instanceof MonitorBlockEntity be) {
                MonitorBlockEntity o = be.origin();
                (o != null ? o : be).select(msg.camera().orElse(null));
            }
        });
    }
}
