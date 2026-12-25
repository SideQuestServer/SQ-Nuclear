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

public record MonitorControlPayload(BlockPos pos, int action, int value) implements CustomPacketPayload {
    public static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3, ZOOM_IN = 4, ZOOM_OUT = 5, NEXT = 6, SCALE = 7, COUNT = 8;
    public static final int STEP = 5;
    public static final Type<MonitorControlPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "camera_monitor_control"));
    public static final StreamCodec<ByteBuf, MonitorControlPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MonitorControlPayload::pos,
            ByteBufCodecs.VAR_INT, MonitorControlPayload::action,
            ByteBufCodecs.VAR_INT, MonitorControlPayload::value,
            MonitorControlPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MonitorControlPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (SableCompat.distSqr(p.level(), p.blockPosition(), msg.pos()) > 16 * 16 || !p.level().isLoaded(msg.pos())) return;
            if (!(p.level().getBlockEntity(msg.pos()) instanceof MonitorBlockEntity be)) return;
            MonitorBlockEntity o = be.origin();
            if (o == null || !o.powered()) return;
            if (msg.action() == SCALE) {
                o.cycleScale();
                return;
            }
            if (msg.action() == NEXT) {
                int n = o.cameras().size();
                if (n > 0) o.selectChannel(o.channel() % n + 1);
                return;
            }
            BlockPos cam = o.camera();
            if (cam == null || !p.level().isLoaded(cam) || !(p.level().getBlockEntity(cam) instanceof CameraBlockEntity c)) return;
            int yaw = c.yaw(), pitch = c.pitch(), fov = c.fov();
            switch (msg.action()) {
                case LEFT, RIGHT -> yaw = msg.value();
                case UP, DOWN -> pitch = msg.value();
                case ZOOM_IN, ZOOM_OUT -> fov = msg.value();
                default -> {
                    return;
                }
            }
            c.apply(c.name(), yaw, pitch, fov, c.sweep());
        });
    }
}
