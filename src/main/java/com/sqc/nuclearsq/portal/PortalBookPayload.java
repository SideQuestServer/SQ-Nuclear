package com.sqc.nuclearsq.portal;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PortalBookPayload(BlockPos pos, int action, long code, String name) implements CustomPacketPayload {
    public static final int ADD = 0, REMOVE = 1;
    public static final Type<PortalBookPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "portal_book"));
    public static final StreamCodec<ByteBuf, PortalBookPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PortalBookPayload::pos,
            ByteBufCodecs.VAR_INT, PortalBookPayload::action,
            ByteBufCodecs.VAR_LONG, PortalBookPayload::code,
            ByteBufCodecs.stringUtf8(64), PortalBookPayload::name,
            PortalBookPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PortalBookPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (!PortalOpenPayload.allowed(p, msg.pos())) return;
            if (!(p.level().getBlockEntity(msg.pos()) instanceof PortalBlockEntity be)) return;
            if (msg.action() == REMOVE) be.removeEntry((int) msg.code());
            else p.displayClientMessage(be.addEntry(msg.code(), msg.name()), true);
        });
    }
}
