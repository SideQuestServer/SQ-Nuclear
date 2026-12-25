package com.sqc.nuclearsq.apps;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class ChatPayloads {
    private ChatPayloads() {}

    public static final int OPEN = 0, SEND = 1, LOGOUT = 2, SHOW = 100;

    private static final StreamCodec<io.netty.buffer.ByteBuf, String> S32 = ByteBufCodecs.stringUtf8(32);
    private static final StreamCodec<io.netty.buffer.ByteBuf, String> TEXT = ByteBufCodecs.stringUtf8(com.sqc.nuclearsq.economy.ChatData.MAX_TEXT * 4);

    public record Action(BlockPos pos, int op, String to, String text) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "app_chat_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Action::pos, ByteBufCodecs.VAR_INT, Action::op, ByteBufCodecs.stringUtf8(32), Action::to,
                ByteBufCodecs.stringUtf8(com.sqc.nuclearsq.economy.ChatData.MAX_TEXT * 4), Action::text, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Line(long ago, String from, String to, String text, boolean mine) {}

    public record State(BlockPos pos, boolean loggedIn, int link, List<Line> lines, List<String> online, String message, boolean ok)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "app_chat_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public State decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                boolean in = buf.readBoolean();
                int link = ByteBufCodecs.VAR_INT.decode(buf);
                int n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), SHOW);
                List<Line> lines = new ArrayList<>();
                for (int i = 0; i < n; i++)
                    lines.add(new Line(ByteBufCodecs.VAR_LONG.decode(buf), S32.decode(buf), S32.decode(buf), TEXT.decode(buf), buf.readBoolean()));
                n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 200);
                List<String> online = new ArrayList<>();
                for (int i = 0; i < n; i++) online.add(S32.decode(buf));
                return new State(pos, in, link, lines, online, S32.decode(buf), buf.readBoolean());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, State s) {
                BlockPos.STREAM_CODEC.encode(buf, s.pos());
                buf.writeBoolean(s.loggedIn());
                ByteBufCodecs.VAR_INT.encode(buf, s.link());
                ByteBufCodecs.VAR_INT.encode(buf, Math.min(s.lines().size(), SHOW));
                for (int i = 0; i < s.lines().size() && i < SHOW; i++) {
                    Line l = s.lines().get(i);
                    ByteBufCodecs.VAR_LONG.encode(buf, l.ago());
                    S32.encode(buf, l.from());
                    S32.encode(buf, l.to());
                    TEXT.encode(buf, l.text());
                    buf.writeBoolean(l.mine());
                }
                ByteBufCodecs.VAR_INT.encode(buf, Math.min(s.online().size(), 200));
                for (int i = 0; i < s.online().size() && i < 200; i++) S32.encode(buf, s.online().get(i));
                S32.encode(buf, s.message());
                buf.writeBoolean(s.ok());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
