package com.sqc.nuclearsq.hub.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.Util;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringUtil;

public final class TextArea {
    private final int limit, lines;
    private MultilineTextField field;
    private int width, first;
    public boolean focused;

    public TextArea(int limit, int lines) {
        this.limit = limit;
        this.lines = lines;
    }

    public String value() {
        return field == null ? "" : field.value();
    }

    public void set(String s) {
        if (field != null) field.setValue(s);
    }

    public void draw(Ui ui, int x, int y, int w, int h, Object hint, Runnable onFocus) {
        if (field == null || width != w) {
            String old = value();
            width = w;
            field = new MultilineTextField(ui.font, lines == 1 ? 10_000 : w - 12);
            field.setCharacterLimit(limit);
            field.setValue(old);
        }
        ui.box(x, y, w, h, focused ? ui.p.gold() : ui.p.edge(), ui.p.track());
        ui.hit(x, y, w, h, () -> {
            onFocus.run();
            focused = true;
            field.setSelecting(false);
            field.seekCursorToPoint(ui.mx - x - 6, ui.my - y - 5 + first * 9);
        });
        String v = value();
        if (v.isEmpty() && !focused) ui.fit(hint, x + 6, y + (lines == 1 ? (h - 8) / 2 : 5), w - 12, ui.p.soft());
        int cur = field.getLineAtCursor(), n = field.getLineCount();
        first = Math.max(0, Math.min(Math.max(first, cur - lines + 1), Math.min(cur, Math.max(0, n - lines))));
        int ty = y + (lines == 1 ? (h - 8) / 2 : 5);
        ui.g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        List<int[]> rows = new ArrayList<>();
        ui.font.getSplitter().splitLines(v, lines == 1 ? 10_000 : w - 12, Style.EMPTY, false, (st, a, b) -> rows.add(new int[] {a, b}));
        if (v.isEmpty() || v.endsWith("\n")) rows.add(new int[] {v.length(), v.length()});
        String mark = field.getSelectedText();
        int from = v.startsWith(mark, field.cursor()) ? field.cursor() : field.cursor() - mark.length();
        for (int i = first; i < Math.min(rows.size(), first + lines); i++) {
            int begin = rows.get(i)[0], end = rows.get(i)[1];
            String s = v.substring(begin, end);
            int at = Math.max(0, Math.min(s.length(), field.cursor() - begin)), before = ui.font.width(s.substring(0, at));
            int shift = lines == 1 ? Math.max(0, before - w + 16) : 0;
            int a = Math.max(from, begin), b = Math.min(from + mark.length(), end);
            if (focused && a < b) ui.fill(x + 6 - shift + ui.font.width(v.substring(begin, a)), ty - 1, x + 6 - shift + ui.font.width(v.substring(begin, b)), ty + 9, ui.p.edge());
            ui.text(s, x + 6 - shift, ty, ui.p.text());
            if (focused && i == cur && Util.getMillis() / 500 % 2 == 0) ui.fill(x + 6 - shift + before, ty - 1, x + 7 - shift + before, ty + 9, ui.p.white());
            ty += 9;
        }
        ui.g.disableScissor();
    }

    public boolean key(int key) {
        if (!focused || field == null) return false;
        if (lines == 1 && (key == 257 || key == 335)) return false;
        field.setSelecting(net.minecraft.client.gui.screens.Screen.hasShiftDown());
        return field.keyPressed(key);
    }

    public boolean type(char c) {
        if (!focused || field == null || !StringUtil.isAllowedChatCharacter(c)) return false;
        field.insertText(String.valueOf(c));
        return true;
    }
}
