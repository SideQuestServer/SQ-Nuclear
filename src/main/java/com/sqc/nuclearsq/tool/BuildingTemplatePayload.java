package com.sqc.nuclearsq.tool;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record BuildingTemplatePayload(UUID id, int sx, int sy, int sz, List<BlockState> palette, int[] at, int[] idx) implements CustomPacketPayload {
    public static final Type<BuildingTemplatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "building_template"));
    public static final StreamCodec<FriendlyByteBuf, BuildingTemplatePayload> STREAM_CODEC = StreamCodec.of(BuildingTemplatePayload::write, BuildingTemplatePayload::read);

    public static BuildingTemplatePayload of(UUID id, BuildingTemplate t) {
        int[][] s = t.sparse();
        return new BuildingTemplatePayload(id, t.sx, t.sy, t.sz, t.palette, s[0], s[1]);
    }

    private static void write(FriendlyByteBuf buf, BuildingTemplatePayload p) {
        buf.writeUUID(p.id);
        buf.writeVarInt(p.sx);
        buf.writeVarInt(p.sy);
        buf.writeVarInt(p.sz);
        buf.writeVarInt(p.palette.size());
        for (BlockState s : p.palette) buf.writeVarInt(Block.getId(s));
        buf.writeVarIntArray(p.at);
        buf.writeVarIntArray(p.idx);
    }

    private static BuildingTemplatePayload read(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        int sx = buf.readVarInt(), sy = buf.readVarInt(), sz = buf.readVarInt(), n = buf.readVarInt();
        List<BlockState> palette = new ArrayList<>(n);
        for (int i = 0; i < n; i++) palette.add(Block.stateById(buf.readVarInt()));
        return new BuildingTemplatePayload(id, sx, sy, sz, palette, buf.readVarIntArray(), buf.readVarIntArray());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
