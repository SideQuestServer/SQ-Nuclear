package com.sqc.nuclearsq.door;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

public record DoorPaintPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<DoorPaintPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "door_paint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DoorPaintPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeBlockPos(p.pos),
            buf -> new DoorPaintPayload(buf.readBlockPos()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer sp, BlockPos pos) {
        if (!sp.canInteractWithBlock(pos, 1) || !sp.level().isLoaded(pos)) return;
        BlockState state = sp.level().getBlockState(pos);
        if (!(state.getBlock() instanceof DoorPanelBlock) || state.getValue(DoorPanelBlock.PHASE) == DoorPanelBlock.Phase.RAW) return;
        DoorBlockEntity door = DoorBlockEntity.controllerOf(sp.level(), pos);
        if (door == null) sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.nuclearsq.door.no_controller"), true);
        else if (door.mayUse(sp)) sp.displayClientMessage(door.cyclePaint(), true);
    }
}
