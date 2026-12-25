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
import net.minecraft.world.item.ItemStack;

public final class BankPayloads {
    private BankPayloads() {}

    public static final int OPEN = 0, CLAIM = 1, DEPOSIT = 2, WITHDRAW = 3, TRANSFER = 4, REQUEST = 5, ANSWER_REQ = 6, CANCEL_REQ = 7,
            LOAN_OFFER = 8, ANSWER_LOAN = 9, CANCEL_LOAN = 10, REPAY = 11, SELL = 12;

    private static final StreamCodec<io.netty.buffer.ByteBuf, String> S32 = ByteBufCodecs.stringUtf8(32);
    private static final StreamCodec<io.netty.buffer.ByteBuf, String> S64 = ByteBufCodecs.stringUtf8(64);

    public record Action(BlockPos pos, int op, String name, long amount, int x, int y) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "app_bank_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Action::pos, ByteBufCodecs.VAR_INT, Action::op, ByteBufCodecs.stringUtf8(64), Action::name,
                ByteBufCodecs.VAR_LONG, Action::amount, ByteBufCodecs.VAR_INT, Action::x, ByteBufCodecs.VAR_INT, Action::y, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Req(int id, String other, long amount, String note, boolean incoming) {}

    public record Loan(int id, String other, long amount, long owed, int interest, int days, long left, boolean lender, boolean active) {}

    public record Line(long ago, String kind, String other, long delta) {}

    public record Price(ItemStack item, long price) {}

    public record State(BlockPos pos, boolean loggedIn, int link, long balance, long proceeds, int pickups, long coins, List<Req> requests,
                        List<Loan> loans, List<Line> ledger, List<Price> prices, long buybackLeft, long handPrice, String message, boolean ok)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "app_bank_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public State decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                boolean in = buf.readBoolean();
                int link = ByteBufCodecs.VAR_INT.decode(buf);
                long balance = ByteBufCodecs.VAR_LONG.decode(buf);
                long proceeds = ByteBufCodecs.VAR_LONG.decode(buf);
                int pickups = ByteBufCodecs.VAR_INT.decode(buf);
                long coins = ByteBufCodecs.VAR_LONG.decode(buf);
                int n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 300);
                List<Req> reqs = new ArrayList<>();
                for (int i = 0; i < n; i++)
                    reqs.add(new Req(ByteBufCodecs.VAR_INT.decode(buf), S32.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf), S64.decode(buf),
                            buf.readBoolean()));
                n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 300);
                List<Loan> loans = new ArrayList<>();
                for (int i = 0; i < n; i++)
                    loans.add(new Loan(ByteBufCodecs.VAR_INT.decode(buf), S32.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf),
                            ByteBufCodecs.VAR_LONG.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                            ByteBufCodecs.VAR_LONG.decode(buf), buf.readBoolean(), buf.readBoolean()));
                n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 100);
                List<Line> ledger = new ArrayList<>();
                for (int i = 0; i < n; i++)
                    ledger.add(new Line(ByteBufCodecs.VAR_LONG.decode(buf), S32.decode(buf), S32.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf)));
                n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 200);
                List<Price> prices = new ArrayList<>();
                for (int i = 0; i < n; i++) prices.add(new Price(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf)));
                long left = ByteBufCodecs.VAR_LONG.decode(buf);
                long hand = ByteBufCodecs.VAR_LONG.decode(buf);
                return new State(pos, in, link, balance, proceeds, pickups, coins, reqs, loans, ledger, prices, left, hand, S32.decode(buf),
                        buf.readBoolean());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, State s) {
                BlockPos.STREAM_CODEC.encode(buf, s.pos());
                buf.writeBoolean(s.loggedIn());
                ByteBufCodecs.VAR_INT.encode(buf, s.link());
                ByteBufCodecs.VAR_LONG.encode(buf, s.balance());
                ByteBufCodecs.VAR_LONG.encode(buf, s.proceeds());
                ByteBufCodecs.VAR_INT.encode(buf, s.pickups());
                ByteBufCodecs.VAR_LONG.encode(buf, s.coins());
                ByteBufCodecs.VAR_INT.encode(buf, s.requests().size());
                for (Req r : s.requests()) {
                    ByteBufCodecs.VAR_INT.encode(buf, r.id());
                    S32.encode(buf, r.other());
                    ByteBufCodecs.VAR_LONG.encode(buf, r.amount());
                    S64.encode(buf, r.note());
                    buf.writeBoolean(r.incoming());
                }
                ByteBufCodecs.VAR_INT.encode(buf, s.loans().size());
                for (Loan l : s.loans()) {
                    ByteBufCodecs.VAR_INT.encode(buf, l.id());
                    S32.encode(buf, l.other());
                    ByteBufCodecs.VAR_LONG.encode(buf, l.amount());
                    ByteBufCodecs.VAR_LONG.encode(buf, l.owed());
                    ByteBufCodecs.VAR_INT.encode(buf, l.interest());
                    ByteBufCodecs.VAR_INT.encode(buf, l.days());
                    ByteBufCodecs.VAR_LONG.encode(buf, l.left());
                    buf.writeBoolean(l.lender());
                    buf.writeBoolean(l.active());
                }
                ByteBufCodecs.VAR_INT.encode(buf, s.ledger().size());
                for (Line l : s.ledger()) {
                    ByteBufCodecs.VAR_LONG.encode(buf, l.ago());
                    S32.encode(buf, l.kind());
                    S32.encode(buf, l.other());
                    ByteBufCodecs.VAR_LONG.encode(buf, l.delta());
                }
                ByteBufCodecs.VAR_INT.encode(buf, s.prices().size());
                for (Price p : s.prices()) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.item());
                    ByteBufCodecs.VAR_LONG.encode(buf, p.price());
                }
                ByteBufCodecs.VAR_LONG.encode(buf, s.buybackLeft());
                ByteBufCodecs.VAR_LONG.encode(buf, s.handPrice());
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
