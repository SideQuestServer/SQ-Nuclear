package com.sqc.nuclearsq.robotics.pet;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.registry.ModSounds;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BallSqueakPayload() implements CustomPacketPayload {
    public static final Type<BallSqueakPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "ball_squeak"));
    public static final StreamCodec<ByteBuf, BallSqueakPayload> STREAM_CODEC = StreamCodec.unit(new BallSqueakPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BallSqueakPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> squeak(ctx.player()));
    }

    public static boolean squeak(Player p) {
        if (p.isSpectator() || !p.getMainHandItem().is(RoboPetRegistry.BALL) || p.swinging && p.swingTime < 3) return false;
        p.swing(InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, p.getX(), p.getEyeY() - 0.4, p.getZ(), ModSounds.BALL_SQUEAK.get(), SoundSource.PLAYERS, 0.8f, 0.92f + p.getRandom().nextFloat() * 0.16f);
        return true;
    }
}
