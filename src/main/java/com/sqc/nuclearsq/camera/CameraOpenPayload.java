package com.sqc.nuclearsq.camera;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CameraOpenPayload(BlockPos pos, int kind, List<Entry> cameras, int selected) implements CustomPacketPayload {
    public static final int CAMERA = 0, MONITOR = 1, MAX_LIST = 64;

    public record Entry(BlockPos pos, String name) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Entry::pos,
                ByteBufCodecs.stringUtf8(64), Entry::name,
                Entry::new);
    }

    public static final Type<CameraOpenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "camera_open"));
    public static final StreamCodec<ByteBuf, CameraOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CameraOpenPayload::pos,
            ByteBufCodecs.VAR_INT, CameraOpenPayload::kind,
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LIST)), CameraOpenPayload::cameras,
            ByteBufCodecs.VAR_INT, CameraOpenPayload::selected,
            CameraOpenPayload::new);

    public static void send(ServerPlayer player, BlockPos pos, int kind, List<Entry> cameras, int selected) {
        List<Entry> list = cameras.size() > MAX_LIST ? cameras.subList(0, MAX_LIST) : cameras;
        PacketDistributor.sendToPlayer(player, new CameraOpenPayload(pos.immutable(), kind, List.copyOf(list), selected < list.size() ? selected : -1));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CameraOpenPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) com.sqc.nuclearsq.camera.client.CameraClient.open(msg);
        });
    }
}
