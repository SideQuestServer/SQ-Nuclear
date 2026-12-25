package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.MachineAccess;
import com.sqc.nuclearsq.network.PacketLimit;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class RbmkDeskReach {
    public static final double RANGE = 9.0;

    private RbmkDeskReach() {}

    public record Press(BlockPos pos, int id, boolean sneak, float z) implements CustomPacketPayload {
        public static final Type<Press> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "rbmk_press"));
        public static final StreamCodec<ByteBuf, Press> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Press::pos,
                ByteBufCodecs.VAR_INT, Press::id,
                ByteBufCodecs.BOOL, Press::sneak,
                ByteBufCodecs.FLOAT, Press::z,
                Press::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(Press.TYPE, Press.STREAM_CODEC, RbmkDeskReach::handle);
    }

    public static AABB area(BigMachineBlockEntity be) {
        int rot = Math.max(be.formedRot(), 0);
        BigMachine m = be.machine();
        return AABB.encapsulatingFullBlocks(m.structure.world(be.getBlockPos(), rot, 0, 0, 0),
                m.structure.world(be.getBlockPos(), rot, m.w - 1, m.h - 1, m.d - 1));
    }

    public static Vec3 center(BigMachineBlockEntity be, int g) {
        RbmkLayout L = RbmkLayout.of(be.machine());
        int i = L == null ? -1 : L.local(g);
        if (i < 0) return Vec3.atCenterOf(be.getBlockPos());
        float[] b = L.box;
        double[] p = RbmkDesk.tilted(L, Math.max(0, L.region[i]), (b[i * 6] + b[i * 6 + 3]) / 2, (b[i * 6 + 1] + b[i * 6 + 4]) / 2, (b[i * 6 + 2] + b[i * 6 + 5]) / 2);
        double[] r = com.sqc.nuclearsq.machine.MonitorTerminal.rotate(p[0], p[2], be.formedRot());
        BlockPos c = be.getBlockPos();
        return new Vec3(c.getX() + r[0], c.getY() + p[1], c.getZ() + r[1]);
    }

    private static void handle(Press msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator() || !PacketLimit.allow(sp, "rbmk_press", 10)) return;
            Level level = sp.level();
            if (!level.isLoaded(msg.pos()) || !(level.getBlockEntity(msg.pos()) instanceof BigMachineBlockEntity be)
                    || be.rbmkPanelDesk() == null || be.formedRot() < 0) return;
            RbmkLayout L = RbmkLayout.of(be.machine());
            if (L == null || L.local(msg.id()) < 0) return;
            if (center(be, msg.id()).distanceTo(sp.getEyePosition()) > RANGE + 1.5) return;
            if (!level.mayInteract(sp, be.getBlockPos())) return;
            if (!be.access().can(sp, be.owner(), MachineAccess.USE)) {
                sp.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
                return;
            }
            be.rbmkPanelDesk().click(sp, be, msg.id(), msg.sneak(), new double[] {0, 0, msg.z()});
        });
    }
}
