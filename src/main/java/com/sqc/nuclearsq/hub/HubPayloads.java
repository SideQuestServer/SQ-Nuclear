package com.sqc.nuclearsq.hub;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class HubPayloads {
    private HubPayloads() {}

    public enum Op {
        HUB, RULES, LIST, OPEN, NEW, REPLY, DONE, REOPEN, LINK, GOTO, BACK, NOTE, NOTE_OWN, NOTE_DELETE,
        ADMIN, MUTE, UNMUTE, TIMEOUT, KICK, BAN, UNBAN,
        SORT, STORE_ALL, REFILL, STORE_SLOT, TRASH, COUNT
    }

    public record Action(int op, int id, String a, String b) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "hub_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Action::op, ByteBufCodecs.VAR_INT, Action::id,
                ByteBufCodecs.stringUtf8(TicketData.MAX_SUBJECT * 4), Action::a, ByteBufCodecs.stringUtf8(TicketData.MAX_TEXT * 4), Action::b, Action::new);

        public Action(Op op, int id, String a, String b) {
            this(op.ordinal(), id, a, b);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record State(String kind, CompoundTag data) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "hub_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(16), State::kind, ByteBufCodecs.TRUSTED_COMPOUND_TAG, State::data, State::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
