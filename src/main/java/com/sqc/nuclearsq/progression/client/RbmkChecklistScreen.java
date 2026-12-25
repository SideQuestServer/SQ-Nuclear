package com.sqc.nuclearsq.progression.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

public class RbmkChecklistScreen extends Screen {
    private static final String P = "gui.nuclearsq.rbmk_checklist.";
    private static final String[] TABS = {"check", "start", "run", "stop", "az5"};
    private static final int[] NEXT = {1, 2, 3, 0, 0};
    private static final int BG = 0xFF202022, EDGE = 0xFF38383C, ACCENT = 0xFFE8A33D, CYAN = 0xFFB4C2FF, TEXT = 0xFFDDDDE0, MUTED = 0xFF8E8E96;
    private static final int CARD = 0xFF2A2A2D, HOVER = 0xFF323238, GREEN = 0xFF46C46A, RED = 0xFFE0443A;
    private static final Map<String, Set<Integer>> DONE = new HashMap<>();
    private static int lastTab;

    private record Row(int step, List<FormattedCharSequence> lines, int y, int h) {}

    private final List<Row> rows = new ArrayList<>();
    private int tab = lastTab, scroll, total, px, py, pw, ph, bodyY, bodyH;
    private List<FormattedCharSequence> intro = List.of();

    public RbmkChecklistScreen() {
        super(Component.translatable(P + "title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        pw = Math.min(380, width - 16);
        ph = Math.min(250, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rebuild();
    }

    private static int steps(int t) {
        int n = 0;
        while (I18n.exists(P + TABS[t] + "." + (n + 1))) n++;
        return n;
    }

    private static Set<Integer> done(int t) {
        return DONE.computeIfAbsent(TABS[t], k -> new HashSet<>());
    }

    private static MutableComponent rich(String s, boolean off) {
        MutableComponent out = Component.empty();
        String[] parts = s.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) continue;
            boolean b = i % 2 == 1;
            out.append(Component.literal(parts[i]).withStyle(Style.EMPTY.withColor(off ? MUTED : b ? CYAN : TEXT).withBold(b && !off)));
        }
        return out;
    }

    private void rebuild() {
        rows.clear();
        int tw = pw - 34;
        intro = font.split(Component.literal(Language.getInstance().getOrDefault(P + TABS[tab] + ".intro")).withStyle(Style.EMPTY.withColor(MUTED)), pw - 20);
        bodyY = py + 40 + intro.size() * 10 + 4;
        bodyH = py + ph - 26 - bodyY;
        Set<Integer> d = done(tab);
        int y = 0;
        for (int i = 1; i <= steps(tab); i++) {
            String raw = Language.getInstance().getOrDefault(P + TABS[tab] + "." + i);
            int bar = raw.indexOf('|');
            String where = bar < 0 ? "" : raw.substring(0, bar).trim(), what = bar < 0 ? raw : raw.substring(bar + 1).trim();
            boolean off = d.contains(i);
            MutableComponent c = Component.literal(i + ". ").withStyle(Style.EMPTY.withColor(off ? MUTED : ACCENT));
            if (!where.isEmpty()) c.append(Component.literal(where + ": ").withStyle(Style.EMPTY.withColor(off ? MUTED : ACCENT).withBold(!off)));
            c.append(rich(what, off));
            List<FormattedCharSequence> lines = font.split(c, tw);
            int h = lines.size() * 10 + 6;
            rows.add(new Row(i, lines, y, h));
            y += h + 2;
        }
        total = y;
        scroll = Mth.clamp(scroll, 0, Math.max(0, total - bodyH));
    }

    private int tabW() {
        return (pw - 20) / TABS.length;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, EDGE);
        g.fill(px, py, px + pw, py + ph, BG);
        g.drawString(font, title.copy().withStyle(Style.EMPTY.withBold(true)), px + 10, py + 8, ACCENT, false);
        Set<Integer> d = done(tab);
        int n = rows.size();
        Component count = Component.translatable(P + "count", d.size(), n);
        g.drawString(font, count, px + pw - 10 - font.width(count), py + 8, d.size() == n && n > 0 ? GREEN : MUTED, false);
        int tw = tabW();
        for (int t = 0; t < TABS.length; t++) {
            int x = px + 10 + t * tw, y = py + 22;
            boolean hov = mx >= x && mx < x + tw - 2 && my >= y && my < y + 14;
            g.fill(x, y, x + tw - 2, y + 14, t == tab ? 0xFF30323C : hov ? HOVER : CARD);
            if (t == tab) g.fill(x, y + 13, x + tw - 2, y + 14, t == 4 ? RED : ACCENT);
            int k = steps(t);
            boolean full = k > 0 && done(t).size() >= k;
            String name = font.plainSubstrByWidth(I18n.get(P + "tab." + TABS[t]), tw - 8);
            g.drawString(font, name, x + 4, y + 3, full ? GREEN : t == 4 ? RED : t == tab ? 0xFFFFFFFF : TEXT, false);
        }
        int iy = py + 40;
        for (FormattedCharSequence s : intro) {
            g.drawString(font, s, px + 10, iy, MUTED, false);
            iy += 10;
        }
        g.enableScissor(px + 4, bodyY, px + pw - 4, bodyY + bodyH);
        for (Row r : rows) {
            int y = bodyY + r.y() - scroll;
            if (y + r.h() < bodyY || y > bodyY + bodyH) continue;
            boolean on = d.contains(r.step());
            boolean hov = mx >= px + 6 && mx < px + pw - 6 && my >= Math.max(y, bodyY) && my < Math.min(y + r.h(), bodyY + bodyH);
            g.fill(px + 6, y, px + pw - 6, y + r.h(), hov ? HOVER : CARD);
            int bx = px + 11, by = y + 4;
            g.fill(bx, by, bx + 9, by + 9, on ? GREEN : EDGE);
            g.fill(bx + 1, by + 1, bx + 8, by + 8, on ? 0xFF1E5A30 : BG);
            if (on) g.drawString(font, "\u2714", bx + 1, by, GREEN, false);
            int ly = y + 4;
            for (FormattedCharSequence s : r.lines()) {
                g.drawString(font, s, px + 26, ly, TEXT, false);
                ly += 10;
            }
        }
        g.disableScissor();
        if (total > bodyH) {
            int bh = Math.max(12, bodyH * bodyH / total), by = bodyY + (bodyH - bh) * scroll / Math.max(1, total - bodyH);
            g.fill(px + pw - 4, by, px + pw - 2, by + bh, EDGE);
        }
        int fy = py + ph - 18;
        Component reset = Component.translatable(P + "reset");
        int rw = font.width(reset) + 10, rx = px + pw - 10 - rw;
        boolean rh = mx >= rx && mx < rx + rw && my >= fy - 3 && my < fy + 11;
        g.fill(rx, fy - 3, rx + rw, fy + 11, rh ? HOVER : CARD);
        g.drawString(font, reset, rx + 5, fy, TEXT, false);
        if (n > 0 && d.size() >= n) {
            Component next = Component.translatable(P + "done", I18n.get(P + "tab." + TABS[NEXT[tab]]));
            g.drawString(font, font.plainSubstrByWidth(next.getString(), rx - px - 20), px + 10, fy, GREEN, false);
        } else {
            g.drawString(font, font.plainSubstrByWidth(I18n.get(P + "hint"), rx - px - 20), px + 10, fy, MUTED, false);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        int tw = tabW();
        for (int t = 0; t < TABS.length; t++) {
            int x = px + 10 + t * tw, y = py + 22;
            if (mx >= x && mx < x + tw - 2 && my >= y && my < y + 14) {
                select(t);
                return true;
            }
        }
        int fy = py + ph - 18;
        Component reset = Component.translatable(P + "reset");
        int rw = font.width(reset) + 10, rx = px + pw - 10 - rw;
        if (mx >= rx && mx < rx + rw && my >= fy - 3 && my < fy + 11) {
            done(tab).clear();
            rebuild();
            return true;
        }
        Set<Integer> d = done(tab);
        if (!rows.isEmpty() && d.size() >= rows.size() && mx >= px + 10 && mx < rx && my >= fy - 3 && my < fy + 11) {
            select(NEXT[tab]);
            return true;
        }
        if (my >= bodyY && my < bodyY + bodyH && mx >= px + 6 && mx < px + pw - 6) {
            for (Row r : rows) {
                int y = bodyY + r.y() - scroll;
                if (my >= y && my < y + r.h()) {
                    if (!d.remove(r.step())) d.add(r.step());
                    rebuild();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void select(int t) {
        tab = t;
        lastTab = t;
        scroll = 0;
        rebuild();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Mth.clamp(scroll - (int) Math.round(sy * 20), 0, Math.max(0, total - bodyH));
        return true;
    }
}
