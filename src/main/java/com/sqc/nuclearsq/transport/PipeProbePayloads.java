package com.sqc.nuclearsq.transport;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.network.PacketLimit;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PipeProbePayloads {
    private PipeProbePayloads() {}

    public record Ask(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "pipe_probe_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Ask::pos, Ask::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Info(BlockPos pos, int kind, FluidStack fluid, ItemStack item, int amount, int capacity, int moved, int flow) implements CustomPacketPayload {
        public static final Type<Info> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "pipe_probe_info"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Info> STREAM_CODEC = StreamCodec.of((buf, p) -> {
            BlockPos.STREAM_CODEC.encode(buf, p.pos());
            buf.writeVarInt(p.kind());
            FluidStack.OPTIONAL_STREAM_CODEC.encode(buf, p.fluid());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.item());
            buf.writeVarInt(p.amount());
            buf.writeVarInt(p.capacity());
            buf.writeVarInt(p.moved());
            buf.writeVarInt(p.flow());
        }, buf -> new Info(BlockPos.STREAM_CODEC.decode(buf), buf.readVarInt(), FluidStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void answer(ServerPlayer sp, BlockPos pos) {
        if (!PacketLimit.allow(sp, "pipe_probe", 10)) return;
        if (sp.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64 * 64 || !sp.level().isLoaded(pos)) return;
        if (!(sp.level().getBlockEntity(pos) instanceof ConduitBlockEntity c)) return;
        int kind = c.kind();
        if (kind == 3) return;
        FluidStack fluid = kind == 0 ? c.fluid().copy() : FluidStack.EMPTY;
        ItemStack item = kind == 1 ? c.item().copy() : ItemStack.EMPTY;
        int amount = kind == 0 ? fluid.getAmount() : kind == 1 ? item.getCount() : c.energy();
        PacketDistributor.sendToPlayer(sp, new Info(pos, kind, fluid, item, amount, c.rate(), c.movedLast(), c.flow()));
    }
}
