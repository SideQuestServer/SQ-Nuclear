package com.sqc.nuclearsq.tool;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.sable.SableCompat;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BuildingToolPayload(int action, BlockPos a, BlockPos b) implements CustomPacketPayload {
    public static final int COPY = 0, PASTE = 1, SIZE = 2, ANCHOR = 3, TEMPLATE = 4, PICK = 5, BUILD = 6, MENU = 7, RANGE = 160, SYNC_MAX = 32768;
    public static final Type<BuildingToolPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "building_tool"));
    public static final StreamCodec<ByteBuf, BuildingToolPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BuildingToolPayload::action,
            BlockPos.STREAM_CODEC, BuildingToolPayload::a,
            BlockPos.STREAM_CODEC, BuildingToolPayload::b,
            BuildingToolPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static boolean near(ServerPlayer sp, BlockPos p) {
        return SableCompat.distSqr(sp.level(), sp.blockPosition(), p) < (double) RANGE * RANGE;
    }

    public static void handle(BuildingToolPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel level)) return;
            ItemStack stack = BuildingToolMenu.tool(sp);
            if (stack.isEmpty()) return;
            if (msg.action() == SIZE) {
                BuildingToolItem.set(stack, BuildingToolItem.resize(sp, BuildingToolItem.settings(stack), msg.a().getX(), msg.a().getY(), msg.a().getZ()));
                return;
            }
            if (msg.action() == MENU) {
                BuildingToolMenu.click(sp, msg.a().getX());
                return;
            }
            if (msg.action() == TEMPLATE) {
                BuildingInfo info = BuildingToolItem.info(stack);
                BuildingTemplate t = info == null || info.count() > SYNC_MAX ? null : BuildingStore.get(sp.server).get(info.id());
                if (t != null) PacketDistributor.sendToPlayer(sp, BuildingTemplatePayload.of(info.id(), t));
                return;
            }
            if (!near(sp, msg.a()) || msg.action() == COPY && !near(sp, msg.b())) {
                sp.displayClientMessage(Component.translatable("message.nuclearsq.building_tool.too_far", RANGE), true);
                return;
            }
            if (msg.action() == COPY) {
                BuildingToolItem.copyArea(sp, level, stack, msg.a(), msg.b());
            } else if (msg.action() == PASTE) {
                BuildingToolItem.paste(sp, level, stack, BuildingToolItem.settings(stack), msg.a());
            } else if (msg.action() == PICK) {
                BuildingToolItem.pick(sp, level, stack, BuildingToolItem.settings(stack), msg.a());
            } else if (msg.action() == BUILD) {
                BuildingToolItem.build(sp, level, stack, BuildingToolItem.settings(stack), msg.a(), Direction.from3DDataValue(msg.b().getX()));
            } else if (msg.action() == ANCHOR) {
                BuildingToolItem.setAnchor(sp, stack, msg.a());
            }
        });
    }
}
