package com.sqc.nuclearsq.apps.client;

import java.text.NumberFormat;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class AppUi {
    private AppUi() {}

    public static int BG = 0xFF202022, HEAD = 0xFF19191B, CARD = 0xFF2A2A2D, HI = 0xFF30323C, EDGE = 0xFF38383C, FIELD = 0xFF161618;
    public static int TEXT = 0xFFDDDDE0, MUTED = 0xFF8E8E96, SOFT = 0xFF6E6E76, WHITE = 0xFFFFFFFF, ON = 0xFFFFFFFF;
    public static int GREEN = 0xFF46C46A, AMBER = 0xFFE8A33D, RED = 0xFFE05A5A, BLUE = 0xFF4C7DF0, BLUE_HI = 0xFF6A93F5;
    public static int BTN = 0xFF3A3B42, BTN_HI = 0xFF474852, RED_DARK = 0xFF5A2A2C, RED_HI = 0xFF6E3234, RED_TEXT = 0xFFFFB4B4, OFF = 0xFF2F2F33;
    public static int ROW_HI = 0xFF2E2E32, SLOT = 0xFF18181C, SLOT_EDGE = 0xFF3A3A42, LINE = 0xFFFFFFFF, NOTE = 0xFFF0D9A8;
    public static boolean LIGHT;

    public static void skin() {
        com.sqc.nuclearsq.client.Skins.Palette p = com.sqc.nuclearsq.client.Skins.now();
        boolean dark = com.sqc.nuclearsq.NuclearClientConfig.skins() && com.sqc.nuclearsq.NuclearClientConfig.style() == com.sqc.nuclearsq.NuclearClientConfig.TerminalStyle.MODERN;
        LIGHT = p.light();
        BG = p.bg(); HEAD = p.head(); CARD = p.card(); HI = p.active(); EDGE = p.edge(); FIELD = p.track();
        TEXT = p.text(); MUTED = p.muted(); SOFT = p.soft(); WHITE = p.white();
        GREEN = p.green(); AMBER = p.gold(); RED = p.red();
        if (dark) {
            ON = p.ink(); BLUE = p.gold(); BLUE_HI = mix(BLUE, 0xFFFFFFFF, 0.25f); BTN = 0xFF3A3B42; BTN_HI = 0xFF474852;
            RED_DARK = 0xFF5A2A2C; RED_HI = 0xFF6E3234; RED_TEXT = 0xFFFFB4B4; OFF = 0xFF2F2F33;
            ROW_HI = 0xFF2E2E32; SLOT = 0xFF18181C; SLOT_EDGE = 0xFF3A3A42; LINE = 0xFFFFFFFF; NOTE = 0xFFF0D9A8;
            return;
        }
        int ink = LIGHT ? 0xFF000000 : 0xFFFFFFFF;
        ON = p.ink(); BLUE = p.gold(); BLUE_HI = mix(BLUE, ink, 0.18f);
        BTN = mix(CARD, TEXT, LIGHT ? 0.10f : 0.12f); BTN_HI = mix(CARD, TEXT, LIGHT ? 0.18f : 0.20f);
        RED_DARK = mix(CARD, RED, LIGHT ? 0.18f : 0.30f); RED_HI = mix(CARD, RED, LIGHT ? 0.28f : 0.42f);
        RED_TEXT = LIGHT ? mix(RED, 0xFF000000, 0.2f) : mix(RED, 0xFFFFFFFF, 0.45f);
        OFF = mix(CARD, BG, 0.5f); ROW_HI = mix(CARD, TEXT, 0.06f);
        SLOT = FIELD; SLOT_EDGE = EDGE; LINE = TEXT; NOTE = AMBER;
    }

    public static int tone(int c) {
        return switch (c | 0xFF000000) {
            case 0xFFFFFFFF -> WHITE;
            case 0xFFDDDDE0 -> TEXT;
            case 0xFF8E8E96 -> MUTED;
            case 0xFF6E6E76 -> SOFT;
            case 0xFF46C46A -> GREEN;
            case 0xFFE05A5A -> RED;
            case 0xFFE8A33D -> AMBER;
            case 0xFF6A93F5 -> BLUE_HI;
            case 0xFF4C7DF0 -> BLUE;
            default -> c;
        };
    }

    public static Component tone(Component c) {
        net.minecraft.network.chat.TextColor t = c.getStyle().getColor();
        if (t == null) return c;
        int m = tone(t.getValue());
        return (m & 0xFFFFFF) == t.getValue() ? c : c.copy().withStyle(st -> st.withColor(m & 0xFFFFFF));
    }

    public static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gr = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gr << 8 | bl;
    }

    public static final int BAR = 18;

    private static int[] barX(Font font, int x, int w, int[] order) {
        int n = order.length, sum = 0;
        int[] lw = new int[n];
        for (int i = 0; i < n; i++) sum += lw[i] = font.width(Component.translatable("gui.nuclearsq.app_view." + order[i]));
        int[] out = new int[n + 1];
        int room = w - 4 - sum;
        out[0] = x + 2;
        for (int i = 0; i < n; i++) {
            int seg = room >= 0 ? lw[i] + room / n + (i < room % n ? 1 : 0) : (w - 4) / n;
            out[i + 1] = out[i] + seg;
        }
        return out;
    }

    public static void bar(GuiGraphics g, Font font, int x, int y, int w, int[] order, int view, double mx, double my) {
        g.fill(x, y, x + w, y + 1, EDGE);
        g.fill(x, y + 1, x + w, y + BAR, FIELD);
        int[] bx = barX(font, x, w, order);
        for (int i = 0; i < order.length; i++) {
            int sx = bx[i], sw = bx[i + 1] - bx[i];
            boolean active = order[i] == view, hover = !active && over(mx, my, sx, y + 1, sw, BAR - 1);
            if (active || hover) g.fill(sx, y + 1, sx + sw, y + BAR, active ? HI : CARD);
            if (active) g.fill(sx, y + BAR - 2, sx + sw, y + BAR, AMBER);
            String t = Component.translatable("gui.nuclearsq.app_view." + order[i]).getString();
            if (font.width(t) > sw - 4) t = font.plainSubstrByWidth(t, sw - 7) + "...";
            g.drawString(font, t, sx + (sw - font.width(t)) / 2, y + 5, active ? WHITE : hover ? TEXT : MUTED, false);
        }
    }

    public static boolean barClick(double mx, double my, int x, int y, int w, int[] order, int view, net.minecraft.core.BlockPos pos) {
        if (my < y + 1 || my >= y + BAR) return false;
        int[] bx = barX(net.minecraft.client.Minecraft.getInstance().font, x, w, order);
        for (int k = 0; k < order.length; k++) {
            if (mx < bx[k] || mx >= bx[k + 1]) continue;
            if (order[k] != view) net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.sqc.nuclearsq.data.DataPayloads.NetView(pos, order[k]));
            return true;
        }
        return false;
    }

    public static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    public static void box(GuiGraphics g, int x, int y, int w, int h, int edge, int fill) {
        round(g, x, y, w, h, 1, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    public static void head(GuiGraphics g, int x, int y, int w) {
        g.fill(x + 1, y + 1, x + w - 1, y + 22, HEAD);
        g.fill(x + 1, y + 22, x + w - 1, y + 23, AMBER);
    }

    private static int toolX, toolY, toolW;
    private static float toolScale = 1f;

    public static int tools(GuiGraphics g, Font font, int xr, int y, double mx, double my, float scale) {
        Component sk = com.sqc.nuclearsq.hub.client.Ui.t("skin"), pc = Component.literal(com.sqc.nuclearsq.NuclearClientConfig.hubScale() + " %");
        boolean skins = com.sqc.nuclearsq.NuclearClientConfig.skins();
        int sw = skins ? font.width(sk) + 20 : -4, pw = Math.max(30, font.width(pc) + 6), w = sw + 4 + 13 + pw + 13;
        toolX = xr - w;
        toolY = y;
        toolW = w;
        toolScale = scale;
        int bx = toolX;
        if (skins) {
            tool(g, font, bx, y, sw, Component.empty(), mx, my);
            box(g, bx + 5, y + 3, 7, 7, EDGE, AMBER);
            g.drawString(font, sk, bx + 15, y + 3, TEXT, false);
        }
        bx += sw + 4;
        tool(g, font, bx, y, 13, Component.literal("-"), mx, my);
        g.drawString(font, pc, bx + 13 + (pw - font.width(pc)) / 2, y + 3, WHITE, false);
        tool(g, font, bx + 13 + pw, y, 13, Component.literal("+"), mx, my);
        return toolX;
    }

    private static void tool(GuiGraphics g, Font font, int x, int y, int w, Component c, double mx, double my) {
        boolean hv = over(mx, my, x, y, w, 13);
        box(g, x, y, w, 13, hv ? AMBER : EDGE, hv ? HI : CARD);
        if (!c.getString().isEmpty()) g.drawString(font, c, x + (w - font.width(c)) / 2, y + 3, hv ? WHITE : TEXT, false);
    }

    public static boolean toolsClick(double mx, double my) {
        if (toolW <= 0 || my < toolY || my >= toolY + 13 || mx < toolX || mx >= toolX + toolW) return false;
        Minecraft mc = Minecraft.getInstance();
        Component sk = com.sqc.nuclearsq.hub.client.Ui.t("skin");
        int sw = com.sqc.nuclearsq.NuclearClientConfig.skins() ? mc.font.width(sk) + 20 : -4, pw = toolW - sw - 4 - 26;
        com.sqc.nuclearsq.hub.client.Ui.click();
        if (mx < toolX + sw) {
            com.sqc.nuclearsq.client.Skins.toggle(Math.round((toolX + toolW) * toolScale), Math.round((toolY + 15) * toolScale));
            return true;
        }
        int bx = toolX + sw + 4;
        if (mx >= bx && mx < bx + 13) com.sqc.nuclearsq.NuclearClientConfig.stepHubScale(-1);
        else if (mx >= bx + 13 + pw) com.sqc.nuclearsq.NuclearClientConfig.stepHubScale(1);
        else return true;
        mc.resizeDisplay();
        return true;
    }

    public static void window(GuiGraphics g, int x, int y, int w, int h) {
        skin();
        toolW = 0;
        g.fillGradient(-4000, -4000, 8000, 8000, 0xC0101010, 0xD0101010);
        com.sqc.nuclearsq.client.Skins.back(g, x - 1, y - 1, w + 2, h + 2);
        box(g, x - 1, y - 1, w + 2, h + 2, EDGE, BG);
    }

    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        box(g, x, y, w, h, EDGE, CARD);
    }

    public static void face(GuiGraphics g, int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerFaceRenderer.draw(g, mc.player.getSkin(), x, y, size);
    }

    public static int text(GuiGraphics g, Font font, Component c, int x, int y, int color) {
        return g.drawString(font, tone(c), x, y, tone(color), false);
    }

    public static void right(GuiGraphics g, Font font, Component c, int xRight, int y, int color) {
        g.drawString(font, c, xRight - font.width(c), y, color, false);
    }

    public static void center(GuiGraphics g, Font font, Component c, int cx, int y, int color) {
        g.drawString(font, c, cx - font.width(c) / 2, y, color, false);
    }

    public static void fit(GuiGraphics g, Font font, Component c, int x, int y, int w, int color) {
        if (font.width(c) <= w) {
            text(g, font, c, x, y, color);
            return;
        }
        String s = font.plainSubstrByWidth(c.getString(), Math.max(0, w - font.width("..."))) + "...";
        g.drawString(font, s, x, y, tone(color), false);
    }

    public static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int w, int maxLines, int color) {
        var lines = font.split(c, w);
        int n = Math.min(maxLines, lines.size());
        for (int i = 0; i < n; i++) g.drawString(font, lines.get(i), x, y + i * 10, color, false);
        return n;
    }

    public static void big(GuiGraphics g, Font font, Component c, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(2f, 2f, 1f);
        g.drawString(font, c, 0, 0, color, false);
        g.pose().popPose();
    }

    public enum Kind { PRIMARY, NORMAL, DANGER }

    public static void button(GuiGraphics g, Font font, int x, int y, int w, int h, Component label, Kind kind, boolean enabled, boolean hover) {
        hover &= enabled;
        if (kind == Kind.PRIMARY && enabled) round(g, x, y, w, h, 1, hover ? WHITE : AMBER);
        else if (kind == Kind.DANGER && enabled) box(g, x, y, w, h, RED, hover ? RED_DARK : CARD);
        else box(g, x, y, w, h, hover ? AMBER : EDGE, hover ? HI : CARD);
        int color = !enabled ? SOFT : kind == Kind.DANGER ? RED_TEXT : kind == Kind.PRIMARY ? (hover ? BG : ON) : hover ? WHITE : TEXT;
        String s = label.getString();
        if (font.width(s) > w - 6) s = font.plainSubstrByWidth(s, w - 9) + "...";
        g.drawString(font, s, x + (w - font.width(s)) / 2, y + (h - 8) / 2, color, false);
    }

    public static void link(GuiGraphics g, Font font, Component c, int x, int y, boolean hover) {
        g.drawString(font, c, x, y, hover ? AMBER : MUTED, false);
        if (hover) g.fill(x, y + 9, x + font.width(c), y + 10, AMBER);
    }

    public static void pill(GuiGraphics g, Font font, Component c, int xRight, int y, int color) {
        int w = font.width(c) + 10;
        box(g, xRight - w, y, w, 12, EDGE, CARD);
        g.drawString(font, c, xRight - w + 5, y + 2, color, false);
    }

    public static void chip(GuiGraphics g, Font font, Component c, int x, int y, boolean active, boolean hover) {
        int w = font.width(c) + 10;
        box(g, x, y, w, 12, active || hover ? AMBER : EDGE, active ? HI : hover ? HI : CARD);
        g.drawString(font, c, x + 5, y + 2, active ? WHITE : hover ? WHITE : MUTED, false);
    }

    public static int chipWidth(Font font, Component c) {
        return font.width(c) + 10;
    }

    public static void field(GuiGraphics g, int x, int y, int w, int h, boolean focus, boolean error) {
        box(g, x, y, w, h, error ? RED : focus ? AMBER : EDGE, FIELD);
    }

    public static EditBox box(Font font, int x, int y, int w, int max, String filter) {
        skin();
        EditBox f = new EditBox(font, x + 4, y + 4, w - 8, 10, Component.empty());
        f.setBordered(false);
        f.setMaxLength(max);
        f.setTextColor(TEXT);
        if (filter != null) f.setFilter(s -> s.matches(filter));
        return f;
    }

    public static void place(EditBox b, int x, int y, int w, boolean visible) {
        b.setX(x + 4);
        b.setY(y + 4);
        b.setWidth(w - 8);
        b.visible = visible;
        b.active = visible;
    }

    public static int tabs(GuiGraphics g, Font font, Component[] labels, int active, int x, int y, double mx, double my) {
        int hover = -1, cx = x;
        for (int i = 0; i < labels.length; i++) {
            int w = font.width(labels[i]) + 14;
            boolean hv = over(mx, my, cx, y, w, 14);
            if (hv) hover = i;
            if (i == active) g.fill(cx, y + 12, cx + w, y + 14, AMBER);
            g.drawString(font, labels[i], cx + 7, y + 2, i == active ? WHITE : hv ? TEXT : MUTED, false);
            cx += w;
        }
        return hover;
    }

    public static int tabAt(Font font, Component[] labels, int x, int y, double mx, double my) {
        int cx = x;
        for (int i = 0; i < labels.length; i++) {
            int w = font.width(labels[i]) + 14;
            if (over(mx, my, cx, y, w, 14)) return i;
            cx += w;
        }
        return -1;
    }

    public static void toggle(GuiGraphics g, int x, int y, boolean on) {
        g.fill(x, y, x + 18, y + 10, on ? BLUE : BTN);
        int k = on ? x + 10 : x + 2;
        g.fill(k, y + 2, k + 6, y + 8, on ? ON : TEXT);
    }

    public static void scrollbar(GuiGraphics g, int x, int y, int h, int first, int visible, int total) {
        if (total <= visible) return;
        g.fill(x, y, x + 2, y + h, FIELD);
        int bh = Math.max(8, h * visible / total);
        int by = y + (h - bh) * first / Math.max(1, total - visible);
        g.fill(x, by, x + 2, by + bh, SOFT);
    }

    public static String num(long v) {
        Minecraft mc = Minecraft.getInstance();
        String lang = mc.getLanguageManager() == null ? "en_us" : mc.getLanguageManager().getSelected();
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag(lang.replace('_', '-'))).format(v);
    }

    public static Component coins(long v) {
        return Component.translatable("gui.nuclearsq.app_ui.coins", num(v));
    }

    public static Component time(long ticks) {
        long min = Math.max(0, ticks) / 1200;
        if (min < 1) return Component.translatable("gui.nuclearsq.app_ui.time.now");
        if (min < 60) return Component.translatable("gui.nuclearsq.app_ui.time.min", min);
        long h = min / 60;
        if (h < 48) return Component.translatable("gui.nuclearsq.app_ui.time.hours", h);
        return Component.translatable("gui.nuclearsq.app_ui.time.days", h / 24);
    }

    public static long parse(EditBox b) {
        try {
            return b.getValue().isEmpty() ? 0 : Long.parseLong(b.getValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static int clampScroll(int s, int total, int visible) {
        return Mth.clamp(s, 0, Math.max(0, total - visible));
    }
}
