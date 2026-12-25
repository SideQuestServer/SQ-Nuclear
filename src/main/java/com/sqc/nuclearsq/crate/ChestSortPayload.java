package com.sqc.nuclearsq.crate;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ChestSortPayload(int menu, boolean value, List<Item> names) implements CustomPacketPayload {
    public static final Type<ChestSortPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "chest_sort"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChestSortPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChestSortPayload::menu, ByteBufCodecs.BOOL, ChestSortPayload::value,
            ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list(128)), ChestSortPayload::names, ChestSortPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ChestSortPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> payload.apply(ctx.player()));
    }

    public void apply(Player p) {
        if (p.isSpectator() || !(p.containerMenu instanceof ChestMenu m) || m.containerId != menu || !m.stillValid(p)) return;
        m.sort(names, value ? p.getServer() : null);
        m.broadcastChanges();
    }
}
