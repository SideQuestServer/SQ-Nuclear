package com.sqc.nuclearsq.hub.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.Moderation;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

final class AdminPage {
    private static final int[] MINUTES = {10, 30, 60, 360, 1440, 4320, 10080, 43200, 0};
    private static final String[] VIEWS = {"players", "banned", "tickets"};
    private static final int LW = 230, ROW = 25;

    final TextArea search = new TextArea(16, 1), reason = new TextArea(Moderation.MAX_REASON, 1);
    private final Ui.Scroll scroll = new Ui.Scroll();
    private int view, time = 2, ticket;
    private UUID player;
    private Op confirm;

    static void refresh() {
        HubClient.send(Op.LIST, 0, "s", "");
        HubClient.send(Op.ADMIN);
    }

    private static List<CompoundTag> all(CompoundTag from, String key) {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag t : from.getList(key, Tag.TAG_COMPOUND)) out.add((CompoundTag) t);
        return out;
    }

    void draw(HubScreen s, int x, int y, int w) {
        Ui ui = s.ui;
        for (int i = 0; i < 3; i++) {
            int k = i;
            ui.button(x + 10 + i * 78, y + 57, 74, 14, Ui.t("admin." + VIEWS[i]), ui.p.gold(), view == i, true, () -> {
                view = k;
                scroll.at = 0;
                confirm = null;
            });
        }
        search.draw(ui, x + 10, y + 75, LW, 14, Ui.t(view == 2 ? "admin.search" : "search"), s.focus());
        ui.box(x + 250, y + 57, w - 260, 201, ui.p.edge(), ui.p.card());
        if (view == 2) tickets(s, ui, x, y, x + 250, w - 260);
        else players(s, ui, x, y, x + 250, w - 260);
    }

    private interface Line {
        void draw(CompoundTag t, int yy, int w, boolean on);
    }

    private void list(HubScreen s, Ui ui, List<CompoundTag> l, int x, int y, java.util.function.Predicate<CompoundTag> chosen, Line line, java.util.function.Consumer<CompoundTag> pick) {
        int h = 164, total = l.size() * ROW, w = total > h ? LW - 8 : LW;
        scroll.area(x, y, LW, h, total);
        if (l.isEmpty()) ui.text(Ui.t("admin.none"), x + 4, y + 6, ui.p.soft());
        ui.g.enableScissor(x, y, x + LW, y + h);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.get(i);
            int yy = y + i * ROW - scroll.at;
            if (yy < y - ROW || yy > y + h) continue;
            boolean sel = chosen.test(t), on = sel || ui.my >= y && ui.my < y + h && ui.over(x, yy, w, 22);
            ui.fill(x, yy, x + w, yy + 22, on ? ui.p.active() : ui.p.card());
            if (sel) ui.fill(x, yy, x + 2, yy + 22, ui.p.gold());
            line.draw(t, yy, w, on);
            s.row(x, yy, w, 22, y, h, () -> {
                confirm = null;
                pick.accept(t);
            });
        }
        ui.g.disableScissor();
        ui.scroll(scroll, x, y, LW, h, total);
    }

    private static Component left(long minutes) {
        return minutes < 0 ? Ui.t("admin.forever") : Moderation.time(minutes);
    }

    private static Component state(CompoundTag t) {
        return t.contains("ban") ? Ui.t("admin.is.banned") : t.contains("mute") ? Ui.t("admin.is.muted") : Ui.t(t.getBoolean("on") ? "online" : "offline");
    }

    private static int color(Ui ui, CompoundTag t) {
        return t.contains("ban") ? ui.p.red() : t.contains("mute") ? ui.p.gold() : t.getBoolean("on") ? ui.p.green() : ui.p.muted();
    }

    private void players(HubScreen s, Ui ui, int x, int y, int dx, int dw) {
        var p = ui.p;
        List<CompoundTag> l = all(HubClient.admin, "players");
        CompoundTag sel = null;
        for (CompoundTag t : l) if (t.getUUID("id").equals(player)) sel = t;
        String q = search.value().toLowerCase();
        l.removeIf(t -> !t.getString("name").toLowerCase().contains(q) || view == 1 && !t.contains("ban") && !t.contains("mute"));
        list(s, ui, l, x + 10, y + 94, t -> t.getUUID("id").equals(player), (t, yy, w, on) -> {
            ui.face(t.getUUID("id"), t.getString("name"), x + 17, yy + 4, 14);
            ui.text(t.getString("name"), x + 37, yy + 3, t.getBoolean("on") ? p.white() : p.text());
            ui.text(state(t), x + 37, yy + 13, color(ui, t));
            if (t.getInt("level") >= Moderation.CHAT_LEVEL) ui.right(Ui.t("admin.team"), x + 4 + w, yy + 3, p.blue());
        }, t -> player = t.getUUID("id"));
        if (sel == null) {
            ui.wrap(Ui.t("admin.pick"), dx + 8, y + 66, dw - 16, 4, p.soft());
            return;
        }
        card(s, ui, sel, dx + 8, y + 57, dw - 16);
    }

    private void card(HubScreen s, Ui ui, CompoundTag t, int cx, int cy, int cw) {
        var p = ui.p;
        String name = t.getString("name");
        boolean ban = t.contains("ban"), mute = t.contains("mute");
        ui.face(t.getUUID("id"), name, cx, cy + 8, 24);
        ui.fit(name, cx + 30, cy + 10, cw - 30, p.white());
        ui.fit(state(t), cx + 30, cy + 22, cw - 30, color(ui, t));
        if (ban || mute) {
            String why = t.getString("why");
            ui.field(cx, cy + 38, cw, Ui.t("admin.left"), left(t.getLong(ban ? "ban" : "mute")), p.text());
            ui.field(cx, cy + 50, cw, Ui.t("admin.by"), t.getString("by"), p.text());
            ui.field(cx, cy + 62, cw, Ui.t("admin.reason"), why.isEmpty() ? "-" : why, p.text());
        } else ui.field(cx, cy + 38, cw, Ui.t("f.play"), HubScreen.time(t.getLong("play") * 50), p.text());
        boolean can = t.getBoolean("can"), high = HubClient.admin.getInt("level") >= Moderation.BAN_LEVEL;
        reason.draw(ui, cx, cy + 78, cw, 15, Ui.t("admin.reason.hint"), s.focus());
        ui.text(Ui.t("admin.time"), cx, cy + 102, p.muted());
        ui.button(cx + cw - 94, cy + 98, 15, 15, "-", p.gold(), false, time > 0, () -> time--);
        ui.center(left(MINUTES[time] == 0 ? -1 : MINUTES[time]), cx + cw - 47, cy + 102, p.white());
        ui.button(cx + cw - 15, cy + 98, 15, 15, "+", p.gold(), false, time < MINUTES.length - 1, () -> time++);
        int bw = (cw - 6) / 2, bx = cx + bw + 6;
        act(ui, t, mute ? Op.UNMUTE : Op.MUTE, cx, cy + 119, bw, can, false);
        act(ui, t, Op.TIMEOUT, bx, cy + 119, bw, can && high && !ban && MINUTES[time] > 0, true);
        act(ui, t, Op.KICK, cx, cy + 139, bw, can && high && t.getBoolean("on"), true);
        act(ui, t, ban ? Op.UNBAN : Op.BAN, bx, cy + 139, bw, can && high, !ban);
        ui.wrap(Ui.t(!can ? "admin.note.rank" : !high ? "admin.note.level" : "admin.note"), cx, cy + 161, cw, 3, p.soft());
    }

    private void act(Ui ui, CompoundTag t, Op op, int bx, int by, int bw, boolean enabled, boolean ask) {
        String key = "admin." + op.name().toLowerCase();
        ui.button(bx, by, bw, 16, Ui.t(confirm == op ? "notes.sure" : key), op == Op.UNMUTE || op == Op.UNBAN ? ui.p.green() : op == Op.MUTE ? ui.p.gold() : ui.p.red(), confirm == op, enabled, () -> {
            if (ask && confirm != op) {
                confirm = op;
                return;
            }
            confirm = null;
            HubClient.send(op, MINUTES[time], t.getUUID("id").toString(), reason.value());
            reason.set("");
        });
        if (ui.over(bx, by, bw, 16)) ui.tip(Ui.t(key + ".tip"));
    }

    private void tickets(HubScreen s, Ui ui, int x, int y, int dx, int dw) {
        var p = ui.p;
        List<CompoundTag> l = HubClient.list.getBoolean("staff") ? all(HubClient.list, "tickets") : new ArrayList<>();
        String q = search.value().toLowerCase();
        l.removeIf(t -> !(t.getString("name") + " " + t.getString("subject")).toLowerCase().contains(q));
        CompoundTag sel = null;
        for (CompoundTag t : l) if (t.getInt("id") == ticket) sel = t;
        list(s, ui, l, x + 10, y + 94, t -> t.getInt("id") == ticket, (t, yy, w, on) -> {
            boolean done = t.getBoolean("done");
            ui.text(HubClient.number(t.getInt("id")), x + 17, yy + 3, p.gold());
            ui.fit(t.getString("subject"), x + 50, yy + 3, w - 58, done ? p.muted() : p.white());
            ui.fit(t.getString("name"), x + 50, yy + 13, 110, p.muted());
            ui.right(Ui.t(done ? "ticket.done" : "ticket.open"), x + 4 + w, yy + 13, done ? p.muted() : p.green());
            if (t.getInt("unread") > 0) ui.badge(x + 24, yy + 11, t.getInt("unread"));
        }, t -> ticket = t.getInt("id"));
        if (sel == null) {
            ui.wrap(Ui.t("ticket.pick"), dx + 8, y + 66, dw - 16, 4, p.soft());
            return;
        }
        int cx = dx + 8, cy = y + 57, cw = dw - 16, id = ticket;
        boolean done = sel.getBoolean("done");
        ui.text(HubClient.number(id), cx, cy + 9, p.gold());
        ui.right(Ui.t(done ? "ticket.done" : "ticket.open"), cx + cw, cy + 9, done ? p.muted() : p.green());
        ui.wrap(sel.getString("subject"), cx, cy + 22, cw, 2, p.white());
        ui.face(sel.getUUID("player"), sel.getString("name"), cx, cy + 48, 12);
        ui.fit(sel.getString("name"), cx + 17, cy + 50, cw - 17, sel.getBoolean("on") ? p.white() : p.muted());
        ui.field(cx, cy + 66, cw, Ui.t("admin.cat"), Ui.t("cat." + sel.getString("cat")), p.text());
        ui.rule(cx, cy + 80, cw);
        ui.wrap(sel.getString("last"), cx, cy + 87, cw, 6, p.text());
        ui.button(cx, cy + 159, cw, 16, Ui.t("admin.ticket"), p.blue(), () -> Minecraft.getInstance().setScreen(new TicketScreen(id)));
        ui.button(cx, cy + 179, cw, 16, Ui.t(done ? "admin.reopen" : "admin.close"), done ? p.gold() : p.green(), () -> HubClient.send(done ? Op.REOPEN : Op.DONE, id, "", ""));
    }
}
