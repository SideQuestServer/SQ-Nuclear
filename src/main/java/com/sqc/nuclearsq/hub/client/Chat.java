package com.sqc.nuclearsq.hub.client;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class Chat {
    private final boolean staff;
    final Ui.Scroll scroll = new Ui.Scroll();
    final Set<Integer> marked = new LinkedHashSet<>();
    private int ticket, seen, jump;

    Chat(boolean staff) {
        this.staff = staff;
    }

    static String clock(long ms) {
        boolean today = System.currentTimeMillis() - ms < 86_400_000L && new Date(ms).getDate() == new Date().getDate();
        return new SimpleDateFormat(today ? "h:mm a" : "d.M. h:mm a", Locale.ENGLISH).format(new Date(ms));
    }

    void jump(int msg) {
        jump = msg;
    }

    void draw(Ui ui, CompoundTag t, int x, int y, int w, int h) {
        if (ticket != t.getInt("id")) {
            ticket = t.getInt("id");
            seen = 0;
            marked.clear();
        }
        var msgs = t.getList("msgs", Tag.TAG_COMPOUND);
        int last = msgs.isEmpty() ? 0 : msgs.getCompound(msgs.size() - 1).getInt("id"), textW = Math.min(230, w - 60), total = 0;
        boolean bottom = seen == 0 || scroll.at >= scroll.max - 4;
        int[] tops = new int[msgs.size()];
        for (int i = 0; i < msgs.size(); i++) {
            tops[i] = total;
            total += 20 + 10 * lines(ui, msgs.getCompound(i), textW).size();
        }
        scroll.area(x, y, w, h, total);
        if (bottom) scroll.at = scroll.max;
        seen = last;
        for (int i = 0; i < msgs.size() && jump > 0; i++) if (msgs.getCompound(i).getInt("id") == jump) {
            scroll.at = Math.min(scroll.max, tops[i]);
            jump = 0;
        }
        ui.g.enableScissor(x, y - 1, x + w, y + h);
        int bw = w - 10;
        for (int i = 0; i < msgs.size(); i++) {
            int by = y + tops[i] - scroll.at;
            if (by > y + h || by < y - 200) continue;
            CompoundTag m = msgs.getCompound(i);
            boolean mine = m.getBoolean("staff") == staff;
            List<FormattedCharSequence> ls = lines(ui, m, textW);
            String name = m.getString("name"), time = clock(m.getLong("time"));
            int ww = ui.font.width(name) + ui.font.width(time) + 8, hh = 15 + ls.size() * 10, id = m.getInt("id");
            for (var l : ls) ww = Math.max(ww, ui.font.width(l));
            ww += 12;
            int px = mine ? x + bw - ww - 14 : x + 14;
            ui.face(m.getUUID("from"), name, mine ? x + bw - 11 : x, by + 2, 11);
            boolean on = marked.contains(id), inside = ui.my >= y && ui.my < y + h, hv = staff && inside && ui.over(px, by, ww, hh);
            if (on || hv) ui.fill(px - 1, by - 1, px + ww + 1, by + hh + 1, on ? ui.p.gold() : ui.p.edge());
            ui.fill(px, by, px + ww, by + hh, mine ? ui.p.active() : ui.p.track());
            int c = mine ? ui.p.gold() : ui.p.blue();
            ui.fill(mine ? px + ww - 2 : px, by, mine ? px + ww : px + 2, by + hh, c);
            ui.text(name, px + 6, by + 3, c);
            ui.right(time, px + ww - 6, by + 3, ui.p.soft());
            for (int k = 0; k < ls.size(); k++) ui.g.drawString(ui.font, ls.get(k), px + 6, by + 14 + k * 10, ui.p.text(), false);
            int top = Math.max(y, by), bot = Math.min(y + h, by + hh);
            if (staff && bot > top) ui.hit(px, top, ww, bot - top, () -> {
                if (!marked.remove(id)) marked.add(id);
            });
            if (m.getBoolean("link")) {
                int lx = px + 6 + ui.font.width(Ui.t("ticket.linktext")), lw = ui.font.width(Ui.t("ticket.link"));
                ui.text(Ui.t("ticket.link"), lx, by + 14, ui.p.blue());
                ui.fill(lx, by + 23, lx + lw, by + 24, ui.p.blue());
                if (bot > top) ui.hit(lx, top, lw, bot - top, () -> HubClient.link(HubClient.list.getString("issue")));
            }
            if (on) {
                int hx = mine ? px - 15 : px + ww + 4, hy = by + hh / 2 - 5;
                ui.fill(hx, hy, hx + 11, hy + 11, ui.p.gold());
                int[][] tick = {{2, 5}, {3, 6}, {4, 7}, {5, 6}, {6, 5}, {7, 4}, {8, 3}};
                for (int[] k : tick) ui.fill(hx + k[0], hy + k[1] - 1, hx + k[0] + 1, hy + k[1] + 1, ui.p.ink());
            }
        }
        ui.g.disableScissor();
        ui.scroll(scroll, x, y, w, h, total);
    }

    private static List<FormattedCharSequence> lines(Ui ui, CompoundTag m, int w) {
        return ui.font.split(m.getBoolean("link") ? Component.empty().append(Ui.t("ticket.linktext")).append(Ui.t("ticket.link")) : Component.literal(m.getString("text")), w);
    }
}
