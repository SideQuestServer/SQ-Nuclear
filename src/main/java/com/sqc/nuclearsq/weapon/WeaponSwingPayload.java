package com.sqc.nuclearsq.weapon;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WeaponSwingPayload(int entity, int swing) implements CustomPacketPayload {
    public static final int HIT = 2, STOP = 3, GUARD = 4, GO = 5;
    public static final Type<WeaponSwingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "weapon_swing"));
    public static final StreamCodec<ByteBuf, WeaponSwingPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WeaponSwingPayload::entity,
            ByteBufCodecs.VAR_INT, WeaponSwingPayload::swing, WeaponSwingPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
