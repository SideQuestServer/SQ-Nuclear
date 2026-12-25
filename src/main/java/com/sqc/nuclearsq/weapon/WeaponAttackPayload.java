package com.sqc.nuclearsq.weapon;

import com.sqc.nuclearsq.NuclearSQ;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WeaponAttackPayload(boolean skill) implements CustomPacketPayload {
    public static final Type<WeaponAttackPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "weapon_attack"));
    public static final StreamCodec<ByteBuf, WeaponAttackPayload> STREAM_CODEC = ByteBufCodecs.BOOL.map(WeaponAttackPayload::new, WeaponAttackPayload::skill);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
