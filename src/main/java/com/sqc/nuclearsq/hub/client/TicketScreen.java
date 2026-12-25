package com.sqc.nuclearsq.hub.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.TicketData;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class TicketScreen extends SkinScreen {
    private static final int W = 560, H = 312, LW = 160;

    private final TextArea input = new TextArea(TicketData.MAX_TEXT, 4), note = new TextArea(TicketData.MAX_TEXT, 3);
    private final Chat chat = new Chat(true);
    private final Ui.Scroll tickets = new Ui.Scroll(), notes = new Ui.Scroll();
    private static final Set<Integer> OPEN = new HashSet<>();
    private int filter, id, wait, confirm;
    private boolean writing;

    public TicketScreen(int id) {
        super(Ui.t("ticket.title"), W, H);
        this.id = id;
    }

    @Override
    protected void init() {
        super.init();
        HubClient.send(Op.LIST, 0, "s", "");
        if (id > 0) open(id);
    }

    private void open(int id) {
        this.id = id;
        HubClient.send(Op.OPEN, id, "s", "");
    }

    void changed(int ticket) {
        HubClient.send(Op.LIST, 0, "s", "");
        if (ticket == id && ticket > 0) open(id);
    }

    @Override
    protected List<TextArea> areas() {
        return List.of(input, note);
    }

    @Override
    public void tick() {
        if (++wait % 100 == 0) HubClient.send(Op.LIST, 0, "s", "");
    }

    @Override
    protected void draw() {
        var p = ui.p;
        ui.box(x, y, W, H, p.edge(), p.bg());
        com.sqc.nuclearsq.client.Skins.back(ui.g, x, y, W, H);
        ui.fill(x + 1, y + 1, x + W - 1, y + 23, p.head());
        ui.fill(x + 1, y + 23, x + W - 1, y + 24, p.gold());
        ui.mail(x + 9, y + 7, p.gold(), p.head());
        ui.text(title, x + 29, y + 8, p.white());
        int un = HubClient.unread() - HubClient.own();
        if (un > 0) ui.badge(x + 34 + font.width(title), y + 6, un);
        ui.skinBar(x + W - 26, y + 5, percent(), this::step);
        ui.button(x + W - 226, y + 5, 60, 14, Ui.t("tab.admin"), p.gold(), () -> minecraft.setScreen(new HubScreen(HubScreen.ADMIN, 0)));
        ui.button(x + W - 21, y + 5, 14, 14, "x", p.red(), this::onClose);
        boolean all = NuclearClientConfig.notesOpen();
        String[] f = {"open", "mine", "all"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            ui.button(x + 8 + i * 54, y + 30, 52, 14, Ui.t("ticket.filter." + f[i]), p.gold(), filter == i, true, () -> {
                filter = k;
                tickets.at = 0;
            });
        }
        list(x + 8, y + 49, LW, all ? 104 : 218);
        notes(x + 8, all ? y + 158 : y + 272, LW, all ? 134 : 20, all);
        ui.fit(Ui.t("ticket.kept"), x + 10, y + H - 14, LW, p.soft());
        int cx = x + 174, cw = W - 182;
        ui.box(cx, y + 30, cw, H - 38, p.edge(), p.card());
        CompoundTag t = HubClient.ticket;
        if (id == 0 || t.getInt("id") != id) {
            ui.center(Ui.t(id == 0 ? "ticket.pick" : "ticket.loading"), cx + cw / 2, y + 150, p.soft());
            return;
        }
        ticket(t, cx, cw);
    }

    private void list(int lx, int ly, int lw, int lh) {
        List<CompoundTag> show = new ArrayList<>();
        for (Tag e : HubClient.list.getList("tickets", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            boolean mine = t.hasUUID("staff") && t.getUUID("staff").equals(minecraft.player.getUUID());
            if (filter == 0 && t.getBoolean("done") || filter == 1 && !mine) continue;
            show.add(t);
        }
        if (show.isEmpty()) ui.wrap(Ui.t("ticket.none"), lx + 4, ly + 6, lw - 8, 3, ui.p.soft());
        int total = show.size() * 33;
        tickets.area(lx, ly, lw, lh, total);
        ui.g.enableScissor(lx, ly, lx + lw, ly + lh);
        for (int i = 0; i < show.size(); i++) {
            int ty = ly + i * 33 - tickets.at;
            if (ty < ly - 33 || ty > ly + lh) continue;
            entry(show.get(i), lx, ty, lw - 10, ly, ly + lh);
        }
        ui.g.disableScissor();
        ui.scroll(tickets, lx, ly, lw, lh, total);
    }

    private void entry(CompoundTag t, int bx, int by, int bw, int from, int to) {
        var p = ui.p;
        int n = t.getInt("id"), un = t.getInt("unread");
        boolean sel = n == id;
        ui.box(bx, by, bw, 29, sel ? p.gold() : p.edge(), sel ? p.active() : p.card());
        ui.text(HubClient.number(n), bx + 6, by + 5, p.gold());
        ui.fit(t.getString("subject"), bx + 38, by + 5, bw - 56, p.white());
        ui.face(t.getUUID("player"), t.getString("name"), bx + 6, by + 16, 9);
        ui.fit(t.getString("name"), bx + 19, by + 17, bw - 60, t.getBoolean("on") ? p.text() : p.muted());
        if (t.getBoolean("done")) ui.right(Ui.t("ticket.done"), bx + bw - 5, by + 17, p.green());
        if (un > 0) ui.badge(bx + bw - 14, by + 4, un);
        int top = Math.max(from, by), bot = Math.min(to, by + 29);
        if (bot > top) ui.hit(bx, top, bw, bot - top, () -> {
            Ui.click();
            open(n);
        });
    }

    private void ticket(CompoundTag t, int cx, int cw) {
        var p = ui.p;
        boolean done = t.getBoolean("done"), on = t.getBoolean("on"), back = HubClient.list.getBoolean("back");
        String name = t.getString("name");
        ui.text(HubClient.number(id), cx + 8, y + 37, p.gold());
        ui.fit(t.getString("subject"), cx + 42, y + 37, cw - 130, p.white());
        ui.right(Ui.t(done ? "ticket.done" : "ticket.open"), cx + cw - 8, y + 37, done ? p.muted() : p.green());
        ui.face(t.getUUID("player"), name, cx + 8, y + 49, 12);
        ui.text(name, cx + 24, y + 51, p.white());
        var info = Ui.t(on ? "online" : "offline").copy();
        if (t.contains("team")) info.append(", ").append(Ui.t("team", t.getString("team")));
        info.append(", ").append(Ui.t("cat." + t.getString("cat")));
        ui.fit(info, cx + 32 + font.width(name), y + 51, cw - 44 - font.width(name), p.muted());
        int bw = (cw - 25) / 4, by = y + 66;
        ui.button(cx + 8, by, bw, 15, Ui.t("ticket.whisper"), p.blue(), false, on, () -> HubClient.chat("/msg " + name + " "));
        boolean self = t.getUUID("player").equals(minecraft.player.getUUID());
        if (back) ui.button(cx + 11 + bw, by, bw, 15, Ui.t("ticket.back"), p.gold(), true, true, () -> HubClient.send(Op.BACK));
        else ui.button(cx + 11 + bw, by, bw, 15, Ui.t("ticket.goto"), p.blue(), false, !self && (on || t.contains("pos")), () -> HubClient.send(Op.GOTO, id, "", ""));
        if (ui.over(cx + 11 + bw, by, bw, 15) && !back) ui.tip(Ui.t(on ? "ticket.goto.tip" : "ticket.goto.off"));
        ui.button(cx + 14 + bw * 2, by, bw, 15, Ui.t("ticket.pos"), p.blue(), false, t.contains("pos"), () -> minecraft.keyboardHandler.setClipboard(t.getString("pos")));
        if (ui.over(cx + 14 + bw * 2, by, bw, 15)) ui.tip(t.contains("pos") ? Ui.t("ticket.pos.tip", t.getString("pos")) : Ui.t("ticket.pos.none"));
        ui.button(cx + 17 + bw * 3, by, bw, 15, Ui.t(done ? "ticket.reopen" : "ticket.finish"), p.green(), () -> HubClient.send(done ? Op.REOPEN : Op.DONE, id, "", ""));
        ui.rule(cx + 1, y + 86, cw - 2);
        chat.draw(ui, t, cx + 8, y + 91, cw - 16, 128);
        input.draw(ui, cx + 8, y + 226, cw - 72, 47, Ui.t("ticket.write"), focus());
        ui.center(input.value().length() + " / " + TicketData.MAX_TEXT, cx + cw - 34, y + 231, p.soft());
        ui.primary(cx + cw - 60, y + 255, 52, 18, Ui.t("ticket.send"), !input.value().isBlank(), this::reply);
        ui.button(cx + 8, y + 280, 134, 15, Ui.t("ticket.sendlink"), p.blue(), false, !HubClient.list.getString("issue").isEmpty(), () -> HubClient.send(Op.LINK, id, "", ""));
        int n = chat.marked.size();
        if (n == 0) {
            ui.right(Ui.t("ticket.mark"), cx + cw - 8, y + 284, p.soft());
            return;
        }
        int sx = cx + cw - 149;
        ui.right(Ui.t("ticket.marked", n), sx - 6, y + 284, p.gold());
        ui.button(sx, y + 280, 122, 15, Ui.t("ticket.savenote"), p.gold(), () -> {
            HubClient.send(Op.NOTE, id, "", chat.marked.stream().map(String::valueOf).collect(Collectors.joining(",")));
            chat.marked.clear();
            NuclearClientConfig.setNotesOpen(true);
        });
        ui.button(cx + cw - 23, y + 280, 15, 15, "x", p.red(), chat.marked::clear);
    }

    private void reply() {
        HubClient.send(Op.REPLY, id, "s", input.value());
        input.set("");
        chat.scroll.at = chat.scroll.max;
    }

    private void notes(int nx, int ny, int nw, int nh, boolean open) {
        var p = ui.p;
        var all = HubClient.list.getList("notes", Tag.TAG_COMPOUND);
        ui.box(nx, ny, nw, nh, open ? p.edge() : p.gold(), open ? p.card() : p.active());
        ui.arrow(nx + 7, ny + 7, open, p.gold());
        ui.text(Ui.t("notes"), nx + 18, ny + 7, p.gold());
        ui.right(all.size(), nx + nw - 8, ny + 7, p.muted());
        ui.hit(nx, ny, nw, 18, () -> {
            Ui.click();
            NuclearClientConfig.setNotesOpen(!open);
        });
        if (!open) return;
        if (writing) {
            note.draw(ui, nx + 5, ny + 20, nw - 10, 37, Ui.t("notes.write"), focus());
            ui.button(nx + 5, ny + 61, 72, 14, Ui.t("cancel"), p.edge(), () -> writing = false);
            ui.button(nx + 83, ny + 61, 72, 14, Ui.t("save"), p.gold(), false, !note.value().isBlank(), () -> {
                HubClient.send(Op.NOTE_OWN, 0, "", note.value());
                note.set("");
                writing = false;
            });
            return;
        }
        ui.button(nx + 5, ny + 116, nw - 10, 14, Ui.t("notes.own"), p.gold(), () -> writing = true);
        int top = ny + 20, h = 92, w = nw - 10, total = 0;
        if (all.isEmpty()) ui.wrap(Ui.t("notes.empty"), nx + 8, top + 4, w - 6, 5, p.soft());
        int tw = w - 18;
        for (Tag e : all) total += height((CompoundTag) e, tw);
        notes.area(nx + 5, top, w, h, total);
        ui.g.enableScissor(nx + 5, top, nx + 5 + w, top + h);
        int yy = top - notes.at, iw = total > h ? w - 8 : w;
        for (Tag e : all) {
            CompoundTag n = (CompoundTag) e;
            int hh = height(n, tw), nid = n.getInt("id"), tk = n.getInt("ticket");
            boolean on = OPEN.contains(nid);
            if (yy + hh > top && yy < top + h) {
                ui.box(nx + 5, yy, iw, hh - 1, on ? p.gold() : p.edge(), p.track());
                ui.arrow(nx + 9, yy + 4, on, on ? p.gold() : p.muted());
                int tx = nx + 20;
                if (tk > 0) {
                    ui.text(HubClient.number(tk), tx, yy + 4, p.blue());
                    tx += 33;
                }
                ui.fit(n.getString("title"), tx, yy + 4, nx + iw - tx, on ? p.white() : p.text());
                row(nx + 5, yy, iw, 14, top, h, () -> {
                    if (!OPEN.remove(nid)) OPEN.add(nid);
                });
                if (on) {
                    int ty = yy + 17;
                    for (var l : font.split(net.minecraft.network.chat.Component.literal(n.getString("text")), tw)) {
                        ui.g.drawString(font, l, nx + 10, ty, p.text(), false);
                        ty += 10;
                    }
                    if (tk > 0) {
                        ui.text(Ui.t("notes.goto"), nx + 10, ty + 3, p.blue());
                        row(nx + 8, ty + 1, font.width(Ui.t("notes.goto")) + 4, 11, top, h, () -> {
                            open(tk);
                            chat.jump(n.getInt("msg"));
                        });
                    }
                    var del = Ui.t(confirm == nid ? "notes.sure" : "notes.delete");
                    ui.right(del, nx + iw, ty + 3, p.red());
                    row(nx + iw - font.width(del) - 2, ty + 1, font.width(del) + 4, 11, top, h, () -> {
                        if (confirm != nid) confirm = nid;
                        else HubClient.send(Op.NOTE_DELETE, nid, "", "");
                    });
                }
            }
            yy += hh;
        }
        ui.g.disableScissor();
        ui.scroll(notes, nx + 5, top, w, h, total);
    }

    private void row(int rx, int ry, int rw, int rh, int top, int h, Runnable run) {
        int a = Math.max(ry, top), b = Math.min(ry + rh, top + h);
        if (b > a) ui.hit(rx, a, rw, b - a, () -> {
            Ui.click();
            run.run();
        });
    }

    private int height(CompoundTag n, int w) {
        return OPEN.contains(n.getInt("id")) ? 32 + 10 * font.split(net.minecraft.network.chat.Component.literal(n.getString("text")), w).size() : 16;
    }
}
