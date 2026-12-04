package com.sqc.nuclearsq.portal;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PortalDialPayload(BlockPos pos, int action, long code) implements CustomPacketPayload {
    public static final int DIAL = 0, CLOSE = 1;
    public static final Type<PortalDialPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "portal_dial"));
    public static final StreamCodec<ByteBuf, PortalDialPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PortalDialPayload::pos,
            ByteBufCodecs.VAR_INT, PortalDialPayload::action,
            ByteBufCodecs.VAR_LONG, PortalDialPayload::code,
            PortalDialPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PortalDialPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (!PortalOpenPayload.allowed(p, msg.pos())) return;
            if (!(p.level().getBlockEntity(msg.pos()) instanceof PortalBlockEntity be)) return;
            if (msg.action() == CLOSE) {
                be.close();
                return;
            }
            if (msg.code() < 0) {
                p.displayClientMessage(Component.translatable("message.nuclearsq.portal.bad_address"), true);
                return;
            }
            p.displayClientMessage(be.dial(PortalNetwork.decode(msg.code())), true);
        });
    }
}
