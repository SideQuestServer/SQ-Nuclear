package com.sqc.nuclearsq.crane;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CraneMonitorPayload(BlockPos pos, int action, int a, int b) implements CustomPacketPayload {
    public static final int MOVE = 0, STOP = 1, HOOK = 2, GRAB = 3, MODE = 4, MAP = 5, LIST = 6;
    private static final double RANGE = 16;
    public static final Type<CraneMonitorPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "crane_monitor"));
    public static final StreamCodec<ByteBuf, CraneMonitorPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CraneMonitorPayload::pos,
            ByteBufCodecs.VAR_INT, CraneMonitorPayload::action,
            ByteBufCodecs.VAR_INT, CraneMonitorPayload::a,
            ByteBufCodecs.VAR_INT, CraneMonitorPayload::b,
            CraneMonitorPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static int ahead(float v, int dir) {
        return dir > 0 ? (int) Math.floor(v + 1.5f) : (int) Math.ceil(v - 1.5f);
    }

    public static void handle(CraneMonitorPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (!p.level().isLoaded(msg.pos())) return;
            if (p.distanceToSqr(msg.pos().getCenter()) > RANGE * RANGE) {
                p.displayClientMessage(Component.translatable("message.nuclearsq.crane.monitor_range", (int) RANGE), true);
                return;
            }
            CraneEndBlockEntity c = p.level().getBlockEntity(msg.pos()) instanceof CraneMonitorBlockEntity be && be.crane() != null
                    ? CraneEndBlockEntity.find(p.level(), be.crane()) : null;
            if (c == null) {
                p.displayClientMessage(Component.translatable("message.nuclearsq.crane.not_found"), true);
                return;
            }
            switch (msg.action()) {
                case MOVE -> {
                    Direction d = Direction.from3DDataValue(msg.a());
                    if (d.getAxis() == c.railDir().getAxis())
                        c.setTarget(CraneEndBlockEntity.BRIDGE, ahead(c.motionValue(CraneEndBlockEntity.BRIDGE), d.getAxisDirection().getStep()));
                    else if (d.getAxis() == c.spanDir().getAxis())
                        c.setTarget(CraneEndBlockEntity.TROLLEY, ahead(c.motionValue(CraneEndBlockEntity.TROLLEY), d == c.spanDir() ? 1 : -1));
                }
                case STOP -> {
                    c.setTarget(CraneEndBlockEntity.BRIDGE, c.bridgePos());
                    c.setTarget(CraneEndBlockEntity.TROLLEY, c.trolley());
                    c.setTarget(CraneEndBlockEntity.HOOK, c.depth());
                }
                case HOOK -> c.setTarget(CraneEndBlockEntity.HOOK, ahead(c.motionValue(CraneEndBlockEntity.HOOK), msg.a() > 0 ? 1 : -1));
                case GRAB -> c.command(CraneEndBlockEntity.GRAB, 1);
                case MODE -> {
                    if (c.grid() != (msg.a() == 1)) c.command(CraneEndBlockEntity.MODE, 1);
                }
                case LIST -> p.displayClientMessage(c.toggleList(), true);
                case MAP -> {
                    BlockPos m = c.getBlockPos();
                    Direction sd = c.spanDir();
                    int t = (msg.a() - m.getX()) * sd.getStepX() + (msg.b() - m.getZ()) * sd.getStepZ();
                    c.setTarget(CraneEndBlockEntity.BRIDGE, c.railDir().getAxis() == Direction.Axis.X ? msg.a() : msg.b());
                    c.setTarget(CraneEndBlockEntity.TROLLEY, t);
                    p.displayClientMessage(Component.translatable("message.nuclearsq.crane.monitor_target", msg.a(), msg.b()), true);
                }
                default -> {
                }
            }
        });
    }
}
