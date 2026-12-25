package com.sqc.nuclearsq.data.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.client.ScrollbarDrag;
import com.sqc.nuclearsq.data.DataEntry;
import com.sqc.nuclearsq.data.DataGroups;
import com.sqc.nuclearsq.data.DataPayloads;
import com.sqc.nuclearsq.data.DataSearch;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataTerminalMenu;
import com.sqc.nuclearsq.data.DataValue;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.storage.StorageFormat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class DataTerminalScreen extends TermScreen<DataTerminalMenu> {
    private static final int LONG_LIST = 8;
    private static final int ROWS = 14, ROW_H = 12, TOP = 38, INDENT = 10;
    private static final int ALL = 0, PRODUCTION = 1, ALARMS = 2, STORAGE = 3, OPEN_W = 110, LOCATE_W = 60, SEG = 252, KNOB = 30, ALL_W = 62;

    private static final Map<BlockPos, Set<String>> OPEN = new HashMap<>();
    private static final Map<BlockPos, Integer> FILTER = new HashMap<>();

    private enum Kind { MACHINE, ALL, TEAM, GROUP, ACTIONS, VALUE, SWITCH, STEP, SLOT, ITEM, MORE, NONE }

    private record Row(Kind kind, int depth, String id, DataEntry e, Component label, DataEntry.Line line, DataEntry.Slot slot,
                       DataEntry.Stock stock, int count) {}

    private final Set<String> open;
    private int scroll, filter;
    private final ScrollbarDrag bar = new ScrollbarDrag();
    private EditBox search;
    private List<Row> rows = List.of();
    private long armed;
    private String armedFor = "", edit;
    private final Set<BlockPos> picked = new HashSet<>();
    private EditBox name;

    public DataTerminalScreen(DataTerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 396;
        this.imageHeight = TOP + ROWS * ROW_H + 28;
        boolean first = !OPEN.containsKey(menu.pos);
        this.open = OPEN.computeIfAbsent(menu.pos.immutable(), p -> new HashSet<>());
        this.filter = FILTER.getOrDefault(menu.pos, ALL);
        if (first && menu.entries.size() == 1) openAll(open, menu.entries.get(0));
    }

    @Override
    protected void init() {
        super.init();
        search = new EditBox(font, leftPos + SEG + 56, topPos + 23, imageWidth - SEG - 66, 9, Component.empty());
        search.setBordered(false);
        search.setMaxLength(40);
        search.setTextColor(TermKit.tcol(TermKit.GREEN));
        search.setFormatter((s, pos) -> FormattedCharSequence.forward(s, TermKit.mono(s).getStyle()));
        search.setResponder(s -> scroll = 0);
        addRenderableWidget(search);
        String old = name == null ? "" : name.getValue();
        name = new EditBox(font, leftPos + 12, topPos + 23, SEG + 32, 9, Component.empty());
        name.setBordered(false);
        name.setMaxLength(DataGroups.MAX_NAME);
        name.setTextColor(TermKit.tcol(TermKit.GREEN));
        name.setFormatter((s, pos) -> FormattedCharSequence.forward(s, TermKit.mono(s).getStyle()));
        name.setValue(old);
        name.setVisible(edit != null);
        addRenderableWidget(name);
        if (menu.entries.size() > LONG_LIST && edit == null) {
            search.setFocused(true);
            setFocused(search);
        }
    }

    private static String machineId(DataEntry e) {
        return e.pos().getX() + "," + e.pos().getY() + "," + e.pos().getZ();
    }

    private String query() {
        return search == null ? "" : search.getValue().trim();
    }

    private static boolean nameMatch(DataEntry e, List<String> terms) {
        return DataSearch.hasAll(e.name().getString() + " " + e.type() + " " + e.group(), terms);
    }

    private static boolean itemMatch(DataEntry.Stock s, List<String> terms) {
        return DataSearch.hasAll(s.item().getHoverName().getString(), terms);
    }

    private boolean shown(DataEntry e) {
        return switch (filter) {
            case PRODUCTION -> e.production();
            case ALARMS -> e.state() == DataSource.WARN || e.state() == DataSource.ALARM;
            case STORAGE -> e.rack();
            default -> true;
        };
    }

    private List<Row> build() {
        List<Row> out = new ArrayList<>();
        List<String> q = DataSearch.terms(query());
        List<DataEntry> hits = menu.entries.stream().filter(e -> shown(e) && (q.isEmpty() || nameMatch(e, q) || hasItem(e, q))).toList();
        if (hits.isEmpty() && edit == null) return out;
        out.add(new Row(Kind.ALL, 0, "", null, Component.empty(), null, null, null, 0));
        if (edit != null) {
            for (DataEntry e : hits) out.add(new Row(Kind.MACHINE, 0, machineId(e), e, e.name(), null, null, null, 0));
            return out;
        }
        java.util.TreeSet<String> names = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER.thenComparing(java.util.Comparator.naturalOrder()));
        for (DataEntry e : hits) if (!e.group().isEmpty()) names.add(e.group());
        for (String n : names) {
            out.add(new Row(Kind.TEAM, 0, "team/" + n, null, Component.literal(n), null, null, null, 0));
            if (!q.isEmpty() || open.contains("team/" + n)) for (DataEntry e : hits) if (e.group().equals(n)) machine(out, e, q, 1);
        }
        for (DataEntry e : hits) if (e.group().isEmpty()) machine(out, e, q, 0);
        return out;
    }

    private static boolean hasItem(DataEntry e, List<String> q) {
        for (DataEntry.Slot s : e.slots()) for (DataEntry.Stock st : s.items()) if (itemMatch(st, q)) return true;
        return false;
    }

    private void machine(List<Row> out, DataEntry e, List<String> q, int d) {
        boolean itemHit = !q.isEmpty() && !nameMatch(e, q);
        String id = machineId(e);
        out.add(new Row(Kind.MACHINE, d, id, e, e.name(), null, null, null, 0));
        if (!itemHit && !open.contains(id)) return;
        if (itemHit) {
            for (int i = 0; i < e.slots().size(); i++) {
                DataEntry.Slot s = e.slots().get(i);
                List<DataEntry.Stock> hits = s.items().stream().filter(st -> itemMatch(st, q)).toList();
                if (hits.isEmpty()) continue;
                out.add(new Row(Kind.SLOT, d + 1, "", e, slotLabel(i, s), null, s, null, i));
                for (DataEntry.Stock st : hits) out.add(new Row(Kind.ITEM, d + 2, "", e, st.item().getHoverName(), null, s, st, 0));
            }
            return;
        }
        group(out, e, d, id + "/values", Component.translatable("gui.nuclearsq.data.terminal.group.values"), e.values().size());
        if (open.contains(id + "/values")) {
            if (e.values().isEmpty()) out.add(new Row(Kind.NONE, d + 2, "", e, Component.translatable("gui.nuclearsq.data.terminal.none"), null, null, null, 0));
            for (DataEntry.Line l : e.values()) out.add(new Row(Kind.VALUE, d + 2, "", e, l.label(), l, null, null, 0));
        }
        if (!e.controls().isEmpty()) {
            group(out, e, d, id + "/controls", Component.translatable("gui.nuclearsq.data.terminal.group.controls"), e.controls().size());
            if (open.contains(id + "/controls")) for (DataEntry.Line l : e.controls()) {
                out.add(new Row(l.kind() == DataEntry.SWITCH ? Kind.SWITCH : Kind.STEP, d + 2, "", e, l.label(), l, null, null, 0));
            }
        }
        if (e.rack()) {
            int used = 0;
            for (DataEntry.Slot s : e.slots()) if (s.kind() != DataEntry.EMPTY) used++;
            group(out, e, d, id + "/slots", Component.translatable("gui.nuclearsq.data.terminal.group.slots"), used, e.slots().size());
            if (open.contains(id + "/slots")) for (int i = 0; i < e.slots().size(); i++) {
                DataEntry.Slot s = e.slots().get(i);
                String sid = id + "/slot/" + i;
                out.add(new Row(Kind.SLOT, d + 2, sid, e, slotLabel(i, s), null, s, null, i));
                if (!open.contains(sid) || s.kind() != DataEntry.DRIVE) continue;
                if (s.items().isEmpty()) out.add(new Row(Kind.NONE, d + 3, "", e, Component.translatable("gui.nuclearsq.data.terminal.drive_empty"), null, s, null, 0));
                for (DataEntry.Stock st : s.items()) out.add(new Row(Kind.ITEM, d + 3, "", e, st.item().getHoverName(), null, s, st, 0));
                if (s.more() > 0) out.add(new Row(Kind.MORE, d + 3, "", e, Component.translatable("gui.nuclearsq.data.terminal.more", s.more()), null, s, null, 0));
            }
        }
        out.add(new Row(Kind.ACTIONS, d + 1, "", e, Component.empty(), null, null, null, 0));
    }

    private List<DataEntry> switches() {
        List<DataEntry> out = new ArrayList<>();
        List<String> q = DataSearch.terms(query());
        for (DataEntry e : menu.entries) if (e.power() != null && shown(e) && (q.isEmpty() || nameMatch(e, q) || hasItem(e, q))) out.add(e);
        return out;
    }

    private List<DataEntry> team(String name) {
        return menu.entries.stream().filter(e -> e.group().equals(name)).toList();
    }

    private static int worst(List<DataEntry> of) {
        for (int s : new int[] {DataSource.ALARM, DataSource.WARN, DataSource.OK}) for (DataEntry e : of) if (e.state() == s) return s;
        return DataSource.OFF;
    }

    private void switchAll(List<DataEntry> of, boolean on) {
        List<BlockPos> at = of.stream().filter(e -> e.power() != null && e.power().value() != 0 != on).map(DataEntry::pos).limit(1024).toList();
        if (!at.isEmpty()) send(new DataPayloads.ControlAll(at, on));
    }

    private boolean sure(String what) {
        return armed > net.minecraft.Util.getMillis() && what.equals(armedFor);
    }

    private void switchOff(String what, List<DataEntry> of, boolean ask) {
        if (ask && !sure(what)) {
            armedFor = what;
            armed = net.minecraft.Util.getMillis() + 3000;
            return;
        }
        armed = 0;
        switchAll(of, false);
    }

    private void edit(String group) {
        edit = group;
        picked.clear();
        if (group != null && !group.isEmpty()) for (DataEntry e : team(group)) picked.add(e.pos());
        scroll = 0;
        search.setFocused(false);
        name.setVisible(group != null);
        name.setValue(group == null ? "" : group);
        name.setFocused(group != null);
        setFocused(group != null ? name : null);
    }

    private boolean canSave() {
        return !picked.isEmpty() && !DataGroups.clean(name.getValue()).isEmpty();
    }

    private void save() {
        if (!canSave()) return;
        send(new DataPayloads.Group(edit, DataGroups.clean(name.getValue()), picked.stream().limit(1024).toList()));
        edit(null);
    }

    private void group(List<Row> out, DataEntry e, int d, String id, Component label, int count) {
        out.add(new Row(Kind.GROUP, d + 1, id, e, label.copy().append(" (" + count + ")"), null, null, null, count));
    }

    private void group(List<Row> out, DataEntry e, int d, String id, Component label, int used, int total) {
        out.add(new Row(Kind.GROUP, d + 1, id, e, label.copy().append(" (" + used + "/" + total + ")"), null, null, null, used));
    }

    private static Component slotLabel(int i, DataEntry.Slot s) {
        return Component.literal((i + 1) + ": ").append(s.name());
    }

    private static boolean folder(Row r) {
        return r.kind == Kind.MACHINE || r.kind == Kind.GROUP || r.kind == Kind.TEAM
                || (r.kind == Kind.SLOT && !r.id.isEmpty() && r.slot.kind() == DataEntry.DRIVE);
    }

    private int maxScroll() {
        return Math.max(0, rows.size() - ROWS);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        rows = build();
        scroll = Mth.clamp(scroll, 0, maxScroll());
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8);
        Component count = Component.translatable("gui.nuclearsq.data.terminal.count", menu.entries.size());
        if (!query().isEmpty()) {
            int hits = 0;
            List<String> q = DataSearch.terms(query());
            for (DataEntry e : menu.entries) if (shown(e) && (nameMatch(e, q) || hasItem(e, q))) hits++;
            count = Component.translatable("gui.nuclearsq.data.terminal.count_hits", hits, menu.entries.size());
        }
        TermKit.header(g, font, title, count, x + 8, y + 7, w - 16, TermKit.MID);
        TermKit.rule(g, x + 8, y + 18, w - 16, TermKit.DIM);
        toolbar(g, x, y, mx, my);
        for (int r = 0; r < ROWS; r++) {
            int i = r == 0 ? 0 : r + scroll;
            if (i >= rows.size()) break;
            row(g, rows.get(i), x, y + TOP + r * ROW_H, w, mx, my);
        }
        if (rows.isEmpty()) {
            TermKit.center(g, font, Component.translatable(query().isEmpty() ? "gui.nuclearsq.data.terminal.empty_filter" : "gui.nuclearsq.data.terminal.no_hits"),
                    x + w / 2, y + TOP + 20, TermKit.DIM);
        }
        bar.clear();
        if (maxScroll() > 0) {
            int bh = ROWS * ROW_H;
            float f = scroll / (float) maxScroll();
            TermKit.vbar(g, x + w - 6, y + TOP - 2, 3, bh, 1f, TermKit.FAINT);
            int knob = Math.max(8, bh * ROWS / rows.size());
            int ky = y + TOP - 2 + Math.round((bh - knob) * f);
            bar.track(x + w - 6, y + TOP - 2, 3, bh, knob, maxScroll());
            TermKit.fill(g, x + w - 6, ky, x + w - 3, ky + knob, TermKit.MID);
        }
        footer(g, x, y + h - 26, w);
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }

    private static final Component[] FILTERS = {
            Component.translatable("gui.nuclearsq.data.terminal.filter.all"),
            Component.translatable("gui.nuclearsq.data.terminal.filter.production"),
            Component.translatable("gui.nuclearsq.data.terminal.filter.alarms"),
            Component.translatable("gui.nuclearsq.data.terminal.filter.storage")};

    private void toolbar(GuiGraphics g, int x, int y, int mx, int my) {
        int sy = y + 21, segW = SEG;
        if (edit != null) {
            TermKit.frame(g, font, x + 8, sy, SEG + 38, 12, null, name.isFocused() ? TermKit.MID : TermKit.DIM);
            if (name.getValue().isEmpty()) TermKit.text(g, font, t("group.name"), x + 14, sy + 2, TermKit.DIM);
            searchField(g, x, sy);
            return;
        }
        int hover = mx >= x + 8 && mx < x + 8 + segW && my >= sy && my < sy + 12 ? (int) ((mx - x - 8) * FILTERS.length / segW) : -1;
        TermKit.segments(g, font, x + 8, sy, segW, 12, FILTERS, filter, TermKit.GREEN, hover);
        boolean hOpen = in(mx, my, x + SEG + 12, sy, 16, 12), hClose = in(mx, my, x + SEG + 30, sy, 16, 12);
        TermKit.button(g, font, x + SEG + 12, sy, 16, 12, Component.literal("+"), TermKit.GREEN, true, hOpen, false);
        TermKit.button(g, font, x + SEG + 30, sy, 16, 12, Component.literal("-"), TermKit.GREEN, true, hClose, false);
        TermKit.tip(x + SEG + 12, sy, 16, 12, Component.translatable("gui.nuclearsq.data.terminal.expand_all"));
        TermKit.tip(x + SEG + 30, sy, 16, 12, Component.translatable("gui.nuclearsq.data.terminal.collapse_all"));
        searchField(g, x, sy);
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.data.terminal." + key, args);
    }

    private void searchField(GuiGraphics g, int x, int sy) {
        TermKit.frame(g, font, x + SEG + 52, sy, imageWidth - SEG - 60, 12, null, search.isFocused() ? TermKit.MID : TermKit.DIM);
        if (search.getValue().isEmpty() && !search.isFocused()) {
            TermKit.text(g, font, Component.translatable("gui.nuclearsq.data.terminal.search"), x + SEG + 56, sy + 2, TermKit.DIM);
        }
        TermKit.tip(x + SEG + 52, sy, imageWidth - SEG - 60, 12, Component.translatable("gui.nuclearsq.data.terminal.search"),
                Component.translatable("gui.nuclearsq.data.terminal.search.tip"));
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void arrow(GuiGraphics g, int x, int y, boolean opened, int color) {
        int c = TermKit.col(color);
        if (opened) for (int i = 0; i < 3; i++) g.fill(x + i, y + 2 + i, x + 6 - i, y + 3 + i, c);
        else for (int i = 0; i < 3; i++) g.fill(x + 1 + i, y + i, x + 2 + i, y + 6 - i, c);
    }

    private Component fit(Component c, int w) {
        if (TermKit.width(font, c) <= w) return c;
        String s = c.getString();
        while (s.length() > 1 && TermKit.width(font, Component.literal(s + "..")) > w) s = s.substring(0, s.length() - 1);
        return Component.literal(s + "..");
    }

    private void row(GuiGraphics g, Row r, int x, int ry, int w, int mx, int my) {
        int x0 = x + 8, xr = x + w - 10, cx = x0 + r.depth * INDENT + 8;
        boolean hover = in(mx, my, x + 6, ry - 2, w - 12, ROW_H);
        for (int d = 1; d <= r.depth; d++) {
            int lx = x0 + (d - 1) * INDENT + 2;
            TermKit.fill(g, lx, ry - 2, lx + 1, ry + ROW_H - 2, TermKit.FAINT);
            if (d == r.depth) TermKit.fill(g, lx, ry + 3, lx + INDENT - 3, ry + 4, TermKit.FAINT);
        }
        if (folder(r)) {
            if (hover) TermKit.fill(g, x + 6, ry - 2, x + w - 6, ry + ROW_H - 2, TermKit.FAINT);
            if (edit == null) arrow(g, x0 + r.depth * INDENT, ry + 1, open.contains(r.id), r.kind == Kind.MACHINE ? TermKit.GREEN : r.kind == Kind.TEAM ? TermKit.CYAN : TermKit.MID);
            else {
                TermKit.fill(g, x0 - 1, ry, x0 + 7, ry + 8, TermKit.MID);
                TermKit.fill(g, x0, ry + 1, x0 + 6, ry + 7, TermKit.FAINT);
                if (picked.contains(r.e.pos())) TermKit.fill(g, x0 + 1, ry + 2, x0 + 5, ry + 6, TermKit.GREEN);
            }
        }
        switch (r.kind) {
            case MACHINE -> {
                DataEntry e = r.e;
                g.fill(cx, ry + 1, cx + 6, ry + 7, TermKit.col(DataEntry.color(e.state())));
                DataEntry.Line power = e.power();
                if (power != null && edit == null) {
                    boolean on = power.value() != 0;
                    TermKit.button(g, font, xr - KNOB, ry - 2, KNOB, 11, Component.translatable("gui.nuclearsq.data.terminal.knob." + (on ? "on" : "off")),
                            on ? TermKit.GREEN : TermKit.AMBER, true, in(mx, my, xr - KNOB, ry - 2, KNOB, 11), on);
                    TermKit.tip(xr - KNOB, ry - 2, KNOB, 11, e.name(), Component.translatable("gui.nuclearsq.data.terminal.tip.switch"));
                }
                Component dist = Component.literal(e.dist() + " m");
                int distRight = xr - KNOB - 6;
                TermKit.right(g, font, dist, distRight, ry, TermKit.DIM);
                int stateRight = distRight - TermKit.width(font, dist) - 8;
                Component state = fit(e.stateText(), 110);
                TermKit.right(g, font, state, stateRight, ry, e.state() == DataSource.OK ? TermKit.MID : DataEntry.color(e.state()));
                TermKit.text(g, font, fit(edit == null || e.group().isEmpty() ? e.name() : e.name().copy().append(" (" + e.group() + ")"), stateRight - TermKit.width(font, state) - 8 - (cx + 9)), cx + 9, ry, TermKit.GREEN);
                TermKit.tip(x + 10, ry - 2, distRight - x - 10, ROW_H, e.name(), e.stateText(),
                        Component.translatable("gui.nuclearsq.data.terminal.tip", e.type(), e.pos().getX(), e.pos().getY(), e.pos().getZ()),
                        edit != null ? t("group.picked", picked.size()) : Component.translatable(open.contains(r.id) ? "gui.nuclearsq.data.terminal.tip.collapse" : "gui.nuclearsq.data.terminal.tip.expand"));
            }
            case ALL -> {
                int b2 = xr - ALL_W, b1 = b2 - ALL_W - 4, b0 = b1 - ALL_W - 4;
                if (edit != null) {
                    TermKit.text(g, font, t("group.picked", picked.size()), x0, ry, TermKit.CYAN);
                    if (!edit.isEmpty()) button(g, b0, ry, ALL_W, "group.drop", TermKit.AMBER, true, false, mx, my);
                    button(g, b1, ry, ALL_W, "group.save", TermKit.GREEN, canSave(), false, mx, my);
                    button(g, b2, ry, ALL_W, "group.cancel", TermKit.AMBER, true, false, mx, my);
                    if (!edit.isEmpty()) TermKit.tip(b0, ry - 2, ALL_W, 11, t("group.drop"), t("group.drop.tip"));
                    return;
                }
                List<DataEntry> of = switches();
                TermKit.text(g, font, t("running", of.stream().filter(e -> e.power().value() != 0).count(), of.size()), x0, ry, TermKit.CYAN);
                int nb = filter == PRODUCTION ? b0 : b2;
                button(g, nb, ry, ALL_W, "group.new", TermKit.CYAN, true, false, mx, my);
                TermKit.tip(nb, ry - 2, ALL_W, 11, t("group.new"), t("group.new.tip"));
                if (filter != PRODUCTION) return;
                button(g, b1, ry, ALL_W, "all_on", TermKit.GREEN, true, false, mx, my);
                button(g, b2, ry, ALL_W, sure("") ? "sure" : "all_off", sure("") ? TermKit.RED : TermKit.AMBER, true, sure(""), mx, my);
                TermKit.tip(b1, ry - 2, xr - b1, 11, t("all.tip"));
            }
            case TEAM -> {
                List<DataEntry> of = team(r.label.getString());
                long can = of.stream().filter(e -> e.power() != null).count(), on = of.stream().filter(e -> e.power() != null && e.power().value() != 0).count();
                boolean sure = sure(r.id);
                int off = xr - KNOB, onX = off - KNOB - 4, ed = onX - ALL_W - 4;
                button(g, ed, ry, ALL_W, "group.edit", TermKit.CYAN, true, false, mx, my);
                if (can > 0) {
                    button(g, onX, ry, KNOB, "knob.on", TermKit.GREEN, true, on == can, mx, my);
                    button(g, off, ry, KNOB, sure ? "group.sure" : "knob.off", sure ? TermKit.RED : TermKit.AMBER, true, sure || on == 0, mx, my);
                    TermKit.tip(onX, ry - 2, xr - onX, 11, r.label, t(sure ? "sure" : "group.switch.tip"));
                }
                Component n = t("group.count", of.size(), on, can);
                TermKit.right(g, font, n, ed - 6, ry, TermKit.MID);
                TermKit.text(g, font, fit(r.label, ed - 21 - TermKit.width(font, n) - cx), cx + 9, ry, TermKit.CYAN);
                g.fill(cx, ry + 1, cx + 6, ry + 7, TermKit.col(DataEntry.color(worst(of))));
            }
            case GROUP -> TermKit.text(g, font, r.label, cx, ry, TermKit.MID);
            case VALUE -> {
                DataEntry.Line l = r.line;
                Component v = Component.literal(l.text());
                int vw = TermKit.width(font, v);
                TermKit.right(g, font, v, xr, ry, TermKit.GREEN);
                int barX = Math.min(xr - 116, xr - vw - 54);
                if (l.frac() >= 0) TermKit.bar(g, barX, ry + 1, 48, 6, l.frac(), barColor(l));
                TermKit.text(g, font, fit(l.label(), (l.frac() >= 0 ? barX : xr - vw) - 6 - cx), cx, ry, TermKit.MID);
                TermKit.tip(cx, ry - 2, xr - cx, ROW_H, l.label(), Component.literal(l.text()), Component.literal(l.key()));
            }
            case SWITCH -> {
                DataEntry.Line l = r.line;
                boolean on = l.value() != 0;
                int bx = xr - 40;
                TermKit.button(g, font, bx, ry - 2, 40, 11, Component.translatable(on ? "gui.nuclearsq.data.terminal.on" : "gui.nuclearsq.data.terminal.off"),
                        on ? TermKit.GREEN : TermKit.AMBER, true, in(mx, my, bx, ry - 2, 40, 11), on);
                TermKit.text(g, font, fit(l.label(), bx - 6 - cx), cx, ry, TermKit.MID);
                TermKit.tip(bx, ry - 2, 40, 11, l.label(), Component.translatable("gui.nuclearsq.data.terminal.tip.switch"));
            }
            case STEP -> {
                DataEntry.Line l = r.line;
                int plus = xr - 12, minus = xr - 70;
                TermKit.button(g, font, minus, ry - 2, 12, 11, Component.literal("-"), TermKit.GREEN, l.value() > 0, in(mx, my, minus, ry - 2, 12, 11), false);
                TermKit.button(g, font, plus, ry - 2, 12, 11, Component.literal("+"), TermKit.GREEN, l.value() < l.max(), in(mx, my, plus, ry - 2, 12, 11), false);
                TermKit.center(g, font, Component.literal(l.text()), (minus + 12 + plus) / 2, ry, TermKit.GREEN);
                TermKit.bar(g, minus - 54, ry + 1, 48, 6, (float) (l.value() / l.max()), TermKit.CYAN);
                TermKit.text(g, font, fit(l.label(), minus - 60 - cx), cx, ry, TermKit.MID);
                TermKit.tip(minus, ry - 2, plus + 12 - minus, 11, l.label(),
                        Component.translatable("gui.nuclearsq.data.terminal.tip.step", DataValue.number(l.step()), DataValue.number(l.max())));
            }
            case SLOT -> {
                DataEntry.Slot s = r.slot;
                int color = s.kind() == DataEntry.EMPTY ? TermKit.DIM : s.kind() == DataEntry.MODULE ? TermKit.CYAN : TermKit.GREEN;
                Component t = Component.literal(s.text());
                int tw = TermKit.width(font, t);
                TermKit.right(g, font, t, xr, ry, color);
                int barX = Math.min(xr - 116, xr - tw - 54);
                if (s.frac() >= 0) TermKit.bar(g, barX, ry + 1, 48, 6, s.frac(), s.frac() > 0.95f ? TermKit.RED : s.frac() > 0.8f ? TermKit.AMBER : TermKit.GREEN);
                TermKit.text(g, font, fit(r.label, (s.frac() >= 0 ? barX : xr - tw) - 6 - cx), cx, ry, color == TermKit.GREEN ? TermKit.MID : color);
                if (s.kind() == DataEntry.DRIVE) {
                    TermKit.tip(x + 10, ry - 2, w - 20, ROW_H, s.name(), Component.translatable("gui.nuclearsq.data.terminal.tip.drive", s.text(), s.items().size() + s.more()));
                }
            }
            case ITEM -> {
                DataEntry.Stock st = r.stock;
                g.pose().pushPose();
                g.pose().translate(cx, ry - 2, 0);
                g.pose().scale(0.625f, 0.625f, 1f);
                g.renderItem(st.item(), 0, 0);
                g.pose().popPose();
                Component n = Component.literal(StorageFormat.count(st.count()));
                TermKit.right(g, font, n, xr, ry, TermKit.GREEN);
                TermKit.text(g, font, fit(r.label, xr - TermKit.width(font, n) - 6 - (cx + 13)), cx + 13, ry, TermKit.MID);
                TermKit.tip(cx, ry - 2, xr - cx, ROW_H, r.label, Component.translatable("gui.nuclearsq.data.terminal.tip.item", st.count()));
            }
            case MORE, NONE -> TermKit.text(g, font, r.label, cx, ry, TermKit.DIM);
            case ACTIONS -> {
                int ox = cx, ow = OPEN_W, lx = ox + ow + 4, lw = LOCATE_W;
                TermKit.button(g, font, ox, ry - 2, ow, 11, Component.translatable("gui.nuclearsq.data.terminal.open"), TermKit.GREEN, true, in(mx, my, ox, ry - 2, ow, 11), false);
                TermKit.button(g, font, lx, ry - 2, lw, 11, Component.translatable("gui.nuclearsq.data.terminal.locate"), TermKit.CYAN, true, in(mx, my, lx, ry - 2, lw, 11), false);
                TermKit.tip(ox, ry - 2, ow, 11, Component.translatable("gui.nuclearsq.data.terminal.open"), Component.translatable("gui.nuclearsq.data.terminal.tip.click"));
                TermKit.tip(lx, ry - 2, lw, 11, Component.translatable("gui.nuclearsq.data.terminal.locate"), Component.translatable("gui.nuclearsq.data.terminal.tip.locate"));
            }
        }
    }

    private void button(GuiGraphics g, int x, int ry, int w, String key, int color, boolean enabled, boolean active, int mx, int my) {
        TermKit.button(g, font, x, ry - 2, w, 11, t(key), color, enabled, in(mx, my, x, ry - 2, w, 11), active);
    }

    private static int barColor(DataEntry.Line l) {
        boolean fill = l.key().equals("storage_used") || l.key().equals("types") || l.key().equals("drives") || l.key().equals("heat")
                || l.key().equals("pressure") || l.key().equals("wear");
        if (!fill) return TermKit.GREEN;
        float f = l.frac();
        return f > 0.95f ? TermKit.RED : f > 0.8f ? TermKit.AMBER : TermKit.GREEN;
    }

    private void footer(GuiGraphics g, int x, int fy, int w) {
        TermKit.rule(g, x + 8, fy, w - 16, TermKit.FAINT);
        int warn = 0, alarm = 0;
        long used = 0, cap = 0;
        for (DataEntry e : menu.entries) {
            if (e.state() == DataSource.ALARM) alarm++;
            else if (e.state() == DataSource.WARN) warn++;
            DataEntry.Line s = e.line("storage_used");
            if (s != null) {
                used += (long) s.value();
                cap += (long) s.max();
            }
        }
        int ty = fy + 4;
        Component a = Component.translatable("gui.nuclearsq.data.terminal.sum.alarms", alarm, warn);
        TermKit.text(g, font, a, x + 8, ty, alarm > 0 ? TermKit.RED : warn > 0 ? TermKit.AMBER : TermKit.MID);
        if (cap > 0) {
            Component s = Component.translatable("gui.nuclearsq.data.terminal.sum.storage", StorageFormat.count(used), StorageFormat.count(cap));
            TermKit.text(g, font, s, x + 8, fy + 15, TermKit.MID);
        }
        DataTerminalMenu.Summary c = menu.summary;
        Component cc = Component.translatable("gui.nuclearsq.data.terminal.sum.compute", c.cpuUsed(), c.cpu(), com.sqc.nuclearsq.storage.StorageValues.gb(c.ramUsed()), com.sqc.nuclearsq.storage.StorageValues.gb(c.ram()));
        TermKit.right(g, font, cc, x + w - 8, ty, c.cpu() == 0 && c.ram() == 0 ? TermKit.DIM : TermKit.CYAN);
        TermKit.tip(x + w - 8 - TermKit.width(font, cc), ty - 1, TermKit.width(font, cc), 10, Component.translatable("gui.nuclearsq.data.terminal.sum.compute.tip"));
        TermKit.right(g, font, Component.translatable("gui.nuclearsq.data.terminal.hint"), x + w - 8, fy + 15, TermKit.DIM);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        int bs = button == 0 ? bar.press(mx, my, scroll) : -1;
        if (bs >= 0) {
            scroll = bs;
            return true;
        }
        int x = leftPos, y = topPos, w = imageWidth, sy = y + 21;
        name.setFocused(false);
        if (edit != null && in(mx, my, x + 8, sy, SEG + 38, 12)) {
            search.setFocused(false);
            name.setFocused(true);
            setFocused(name);
            name.mouseClicked(mx, my, 0);
            return true;
        }
        if (button == 0 && in(mx, my, x + 8, sy, SEG, 12)) {
            filter = Mth.clamp((int) ((mx - x - 8) * FILTERS.length / SEG), 0, FILTERS.length - 1);
            FILTER.put(menu.pos.immutable(), filter);
            scroll = 0;
            return true;
        }
        if (button == 0 && in(mx, my, x + SEG + 12, sy, 16, 12)) {
            expandAll();
            return true;
        }
        if (button == 0 && in(mx, my, x + SEG + 30, sy, 16, 12)) {
            open.clear();
            scroll = 0;
            return true;
        }
        if (in(mx, my, x + SEG + 52, sy, w - SEG - 60, 12)) {
            search.setFocused(true);
            setFocused(search);
            if (button == 1) search.setValue("");
            search.mouseClicked(mx, my, 0);
            return true;
        }
        search.setFocused(false);
        if (button == 0) {
            for (int r = 0; r < ROWS; r++) {
                int i = r == 0 ? 0 : r + scroll, ry = y + TOP + r * ROW_H;
                if (i < rows.size() && in(mx, my, x + 6, ry - 2, w - 12, ROW_H)) {
                    click(rows.get(i), mx, my, ry);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void click(Row r, double mx, double my, int ry) {
        int xr = leftPos + imageWidth - 10, cx = leftPos + 8 + r.depth * INDENT + 8;
        if (r.kind == Kind.ALL) {
            int b2 = xr - ALL_W, b1 = b2 - ALL_W - 4, b0 = b1 - ALL_W - 4;
            boolean h0 = in(mx, my, b0, ry - 2, ALL_W, 11), h1 = in(mx, my, b1, ry - 2, ALL_W, 11), h2 = in(mx, my, b2, ry - 2, ALL_W, 11);
            if (edit != null) {
                if (h1) save();
                else if (h2) edit(null);
                else if (h0 && !edit.isEmpty()) {
                    send(new DataPayloads.Group(edit, "", List.of()));
                    edit(null);
                }
            } else if (filter == PRODUCTION ? h0 : h2) edit("");
            else if (filter == PRODUCTION && h1) switchAll(switches(), true);
            else if (filter == PRODUCTION && h2) switchOff("", switches(), true);
            return;
        }
        if (edit != null) {
            if (!picked.remove(r.e.pos())) picked.add(r.e.pos());
            return;
        }
        if (r.kind == Kind.TEAM) {
            int off = xr - KNOB, on = off - KNOB - 4;
            List<DataEntry> of = team(r.label.getString());
            if (in(mx, my, off, ry - 2, KNOB, 11)) switchOff(r.id, of, of.stream().anyMatch(e -> e.power() != null && !e.production()));
            else if (in(mx, my, on, ry - 2, KNOB, 11)) switchAll(of, true);
            else if (in(mx, my, on - ALL_W - 4, ry - 2, ALL_W, 11)) edit(r.label.getString());
            else if (!open.remove(r.id)) open.add(r.id);
            return;
        }
        BlockPos src = r.e.pos();
        if (r.kind == Kind.MACHINE && r.e.power() != null && in(mx, my, xr - KNOB, ry - 2, KNOB, 11)) {
            send(new DataPayloads.Control(src, r.e.power().key(), r.e.power().value() != 0 ? 0 : 1));
            return;
        }
        switch (r.kind) {
            case SWITCH -> {
                if (in(mx, my, xr - 40, ry - 2, 40, 11)) send(new DataPayloads.Control(src, r.line.key(), r.line.value() != 0 ? 0 : 1));
            }
            case STEP -> {
                DataEntry.Line l = r.line;
                if (in(mx, my, xr - 70, ry - 2, 12, 11) && l.value() > 0) send(new DataPayloads.Control(src, l.key(), Math.max(0, l.value() - l.step())));
                if (in(mx, my, xr - 12, ry - 2, 12, 11) && l.value() < l.max()) send(new DataPayloads.Control(src, l.key(), Math.min(l.max(), l.value() + l.step())));
            }
            case ACTIONS -> {
                if (in(mx, my, cx, ry - 2, OPEN_W, 11)) send(new DataPayloads.Select(src));
                else if (in(mx, my, cx + OPEN_W + 4, ry - 2, LOCATE_W, 11)) send(new DataPayloads.Locate(src));
            }
            default -> {
                if (folder(r) && !r.id.isEmpty() && !open.remove(r.id)) {
                    open.add(r.id);
                    if (r.kind == Kind.MACHINE && open.stream().noneMatch(s -> s.startsWith(r.id + "/"))) openAll(open, r.e);
                }
            }
        }
    }

    private void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload p) {
        PacketDistributor.sendToServer(p);
        net.minecraft.client.Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance
                .forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private void expandAll() {
        for (DataEntry e : menu.entries) if (shown(e)) {
            openAll(open, e);
            if (!e.group().isEmpty()) open.add("team/" + e.group());
        }
    }

    private static void openAll(Set<String> open, DataEntry e) {
        String id = machineId(e);
        open.add(id);
        open.add(id + "/values");
        open.add(id + "/controls");
        if (!e.rack()) return;
        open.add(id + "/slots");
        for (int i = 0; i < e.slots().size(); i++) if (e.slots().get(i).kind() == DataEntry.DRIVE) open.add(id + "/slot/" + i);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (edit != null) {
                edit(null);
                return true;
            }
            if (search.isFocused()) {
                search.setFocused(false);
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }
        if (edit != null && name.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) save();
            else name.keyPressed(key, scan, mods);
            return true;
        }
        if (search.isFocused()) return search.keyPressed(key, scan, mods) || search.canConsumeInput();
        if (key == GLFW.GLFW_KEY_F && (mods & GLFW.GLFW_MOD_CONTROL) != 0) {
            search.setFocused(true);
            setFocused(search);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        int bs = bar.drag(my);
        if (bs >= 0) {
            scroll = bs;
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        bar.release();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Mth.clamp(scroll - (int) Math.signum(sy) * 2, 0, maxScroll());
        return true;
    }
}
