package com.sqc.nuclearsq.apps;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class PagePayloads {
    private PagePayloads() {}

    public static final int MAX_ROWS = 120, MAX_COLS = 6, MAX_BTNS = 4, MAX_FIELDS = 4, MAX_TABS = 6, FIELD_LEN = 64, MAX_CHART = 720;
    public static final int NORMAL = 0, PRIMARY = 1, DANGER = 2;

    private static final StreamCodec<io.netty.buffer.ByteBuf, String> S64 = ByteBufCodecs.stringUtf8(FIELD_LEN * 4);
    private static final StreamCodec<RegistryFriendlyByteBuf, Component> C = ComponentSerialization.STREAM_CODEC;

    public record Btn(String op, String arg, Component label, int kind) {}

    public record Row(List<Component> cols, int color, List<Btn> btns, String icon) {
        public Row(List<Component> cols, int color, List<Btn> btns) {
            this(cols, color, btns, "");
        }
    }

    public record Field(String id, Component hint, int max, boolean num) {}

    public record Action(BlockPos pos, int view, int tab, String op, String arg, List<String> fields) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "app_page_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Action::pos, ByteBufCodecs.VAR_INT, Action::view, ByteBufCodecs.VAR_INT, Action::tab,
                ByteBufCodecs.stringUtf8(32), Action::op, S64, Action::arg, S64.apply(ByteBufCodecs.list(MAX_FIELDS)), Action::fields, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record State(BlockPos pos, int view, boolean login, boolean loggedIn, int link, Component info, List<Component> tabs, int tab,
                        List<Integer> widths, List<Row> rows, List<Field> fields, List<Btn> form, Component message, boolean ok,
                        Component chartTitle, Component chartSub, String chartIcon, int range, List<Long> chart)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "app_page_state"));

        private static Btn btn(RegistryFriendlyByteBuf buf) {
            return new Btn(S64.decode(buf), S64.decode(buf), C.decode(buf), buf.readByte());
        }

        private static void btn(RegistryFriendlyByteBuf buf, Btn b) {
            S64.encode(buf, b.op());
            S64.encode(buf, b.arg());
            C.encode(buf, b.label());
            buf.writeByte(b.kind());
        }

        private static List<Btn> btns(RegistryFriendlyByteBuf buf) {
            int n = Math.min(buf.readVarInt(), MAX_BTNS);
            List<Btn> out = new ArrayList<>();
            for (int i = 0; i < n; i++) out.add(btn(buf));
            return out;
        }

        private static void btns(RegistryFriendlyByteBuf buf, List<Btn> l) {
            int n = Math.min(l.size(), MAX_BTNS);
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++) btn(buf, l.get(i));
        }

        private static List<Component> comps(RegistryFriendlyByteBuf buf, int max) {
            int n = Math.min(buf.readVarInt(), max);
            List<Component> out = new ArrayList<>();
            for (int i = 0; i < n; i++) out.add(C.decode(buf));
            return out;
        }

        private static void comps(RegistryFriendlyByteBuf buf, List<Component> l, int max) {
            int n = Math.min(l.size(), max);
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++) C.encode(buf, l.get(i));
        }

        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public State decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                int view = buf.readVarInt();
                boolean login = buf.readBoolean(), in = buf.readBoolean();
                int link = buf.readVarInt();
                Component info = C.decode(buf);
                List<Component> tabs = comps(buf, MAX_TABS);
                int tab = buf.readVarInt();
                int nw = Math.min(buf.readVarInt(), MAX_COLS);
                List<Integer> widths = new ArrayList<>();
                for (int i = 0; i < nw; i++) widths.add(buf.readVarInt());
                int nr = Math.min(buf.readVarInt(), MAX_ROWS);
                List<Row> rows = new ArrayList<>();
                for (int i = 0; i < nr; i++) rows.add(new Row(comps(buf, MAX_COLS), buf.readInt(), btns(buf), S64.decode(buf)));
                int nf = Math.min(buf.readVarInt(), MAX_FIELDS);
                List<Field> fields = new ArrayList<>();
                for (int i = 0; i < nf; i++) fields.add(new Field(S64.decode(buf), C.decode(buf), buf.readVarInt(), buf.readBoolean()));
                List<Btn> form = btns(buf);
                Component message = C.decode(buf);
                boolean ok = buf.readBoolean();
                Component title = C.decode(buf);
                Component sub = C.decode(buf);
                String icon = S64.decode(buf);
                int range = buf.readVarInt();
                int nc = Math.min(buf.readVarInt(), MAX_CHART);
                List<Long> chart = new ArrayList<>();
                for (int i = 0; i < nc; i++) chart.add(buf.readVarLong());
                return new State(pos, view, login, in, link, info, tabs, tab, widths, rows, fields, form, message, ok, title, sub, icon, range, chart);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, State s) {
                BlockPos.STREAM_CODEC.encode(buf, s.pos());
                buf.writeVarInt(s.view());
                buf.writeBoolean(s.login());
                buf.writeBoolean(s.loggedIn());
                buf.writeVarInt(s.link());
                C.encode(buf, s.info());
                comps(buf, s.tabs(), MAX_TABS);
                buf.writeVarInt(s.tab());
                int nw = Math.min(s.widths().size(), MAX_COLS);
                buf.writeVarInt(nw);
                for (int i = 0; i < nw; i++) buf.writeVarInt(s.widths().get(i));
                int nr = Math.min(s.rows().size(), MAX_ROWS);
                buf.writeVarInt(nr);
                for (int i = 0; i < nr; i++) {
                    Row r = s.rows().get(i);
                    comps(buf, r.cols(), MAX_COLS);
                    buf.writeInt(r.color());
                    btns(buf, r.btns());
                    S64.encode(buf, r.icon());
                }
                int nf = Math.min(s.fields().size(), MAX_FIELDS);
                buf.writeVarInt(nf);
                for (int i = 0; i < nf; i++) {
                    Field f = s.fields().get(i);
                    S64.encode(buf, f.id());
                    C.encode(buf, f.hint());
                    buf.writeVarInt(f.max());
                    buf.writeBoolean(f.num());
                }
                btns(buf, s.form());
                C.encode(buf, s.message());
                buf.writeBoolean(s.ok());
                C.encode(buf, s.chartTitle());
                C.encode(buf, s.chartSub());
                S64.encode(buf, s.chartIcon());
                buf.writeVarInt(s.range());
                int nc = Math.min(s.chart().size(), MAX_CHART);
                buf.writeVarInt(nc);
                for (int i = 0; i < nc; i++) buf.writeVarLong(Math.max(0, s.chart().get(i)));
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
