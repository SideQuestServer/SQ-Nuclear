package com.sqc.nuclearsq.hub.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.client.ScrollbarDrag;
import com.sqc.nuclearsq.client.Skins;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class Ui {
    public static final class Scroll {
        private final ScrollbarDrag bar = new ScrollbarDrag();
        private int x, y, w, h;
        public int at, max;

        public void area(int x, int y, int w, int h, int total) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            max = Math.max(0, total - h);
            at = Math.max(0, Math.min(at, max));
        }
    }

    private record Hit(int x, int y, int w, int h, Runnable run) {}

    private static final Map<UUID, PlayerSkin> SKINS = new HashMap<>();

    public final Minecraft mc = Minecraft.getInstance();
    public final Font font = mc.font;
    public GuiGraphics g;
    public Skins.Palette p = Skins.now();
    public int mx, my;
    public boolean tube;
    private final List<Hit> hits = new ArrayList<>();
    private final List<Scroll> scrolls = new ArrayList<>();
    private Scroll held;
    private Component tip;

    private static final Skins.Palette TUBE = new Skins.Palette(TermKit.SCREEN, TermKit.SCREEN, TermKit.DIM, TermKit.SCREEN, TermKit.FAINT, TermKit.SCREEN, TermKit.GREEN, TermKit.GREEN,
            TermKit.MID, TermKit.DIM, TermKit.GREEN, TermKit.CYAN, TermKit.GREEN, TermKit.SCREEN, TermKit.DIM, TermKit.RED, TermKit.VIOLET, false);

    public static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.hub." + key, args);
    }

    public void begin(GuiGraphics g, int mx, int my) {
        this.g = g;
        this.mx = mx;
        this.my = my;
        p = Skins.now();
        tube = false;
        hits.clear();
        scrolls.clear();
        tip = null;
    }

    public void end() {
        if (tip != null) g.renderTooltip(font, font.split(tip, 200), mx, my);
    }

    public void tip(Component c) {
        tip = c;
    }

    public boolean over(int x, int y, int w, int h) {
        return !Skins.open() && mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public void hit(int x, int y, int w, int h, Runnable run) {
        hits.add(new Hit(x, y, w, h, run));
    }

    public static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    public boolean press(double x, double y) {
        for (Scroll s : scrolls) {
            int to = s.bar.press(x, y, s.at);
            if (to < 0) continue;
            s.at = to;
            held = s;
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x < h.x || x >= h.x + h.w || y < h.y || y >= h.y + h.h) continue;
            h.run.run();
            return true;
        }
        return false;
    }

    public boolean drag(double y) {
        if (held == null) return false;
        int to = held.bar.drag(y);
        if (to >= 0) held.at = to;
        return true;
    }

    public void release() {
        if (held != null) held.bar.release();
        held = null;
    }

    public boolean wheel(double x, double y, double by) {
        for (Scroll s : scrolls) {
            if (x < s.x || x >= s.x + s.w || y < s.y || y >= s.y + s.h) continue;
            s.at = Math.max(0, Math.min(s.max, s.at - (int) Math.round(by * 20)));
            return true;
        }
        return false;
    }

    public void scroll(Scroll s, int x, int y, int w, int h, int total) {
        s.area(x, y, w, h, total);
        scrolls.add(s);
        s.bar.clear();
        if (s.max <= 0) return;
        int bx = x + w - 6, th = Math.max(14, h * h / total), ty = y + Math.round((h - th) * s.at / (float) s.max);
        s.bar.track(bx, y, 6, h, th, s.max);
        fill(bx, y, bx + 6, y + h, p.track());
        fill(bx, ty, bx + 6, ty + th, held == s || over(bx, ty, 6, th) ? p.gold() : p.muted());
        for (int k = 0; k < 3; k++) fill(bx + 2, ty + th / 2 - 2 + k * 2, bx + 4, ty + th / 2 - 1 + k * 2, p.track());
    }

    public void fill(int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y1, c);
    }

    public void box(int x, int y, int w, int h, int edge, int fill) {
        int r = tube ? 0 : 1;
        fill(x + 1, y, x + w - 1, y + h, edge);
        fill(x, y + r, x + 1, y + h - r, edge);
        fill(x + w - 1, y + r, x + w, y + h - r, edge);
        fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    public void rule(int x, int y, int w) {
        fill(x, y, x + w, y + 1, p.edge());
    }

    public void text(Object s, int x, int y, int c) {
        g.drawString(font, comp(s), x, y, c, false);
    }

    public int width(Object s) {
        return font.width(comp(s));
    }

    public void right(Object s, int xr, int y, int c) {
        text(s, xr - font.width(comp(s)), y, c);
    }

    public void center(Object s, int xm, int y, int c) {
        text(s, xm - font.width(comp(s)) / 2, y, c);
    }

    public void fit(Object s, int x, int y, int w, int c) {
        Component full = comp(s);
        if (font.width(full) <= w) {
            text(full, x, y, c);
            return;
        }
        text(font.substrByWidth(full, Math.max(0, w - font.width(comp("...")))).getString() + "...", x, y, c);
        if (over(x, y - 1, w, 10)) tip = full;
    }

    public int wrap(Object s, int x, int y, int w, int lines, int c) {
        for (var l : font.split(comp(s), w)) {
            if (lines-- <= 0) break;
            g.drawString(font, l, x, y, c, false);
            y += 11;
        }
        return y;
    }

    private Component comp(Object s) {
        Component c = s instanceof Component k ? k : Component.literal(String.valueOf(s));
        return tube ? TermKit.mono(c) : c;
    }

    public void field(int x, int y, int w, Object label, Object value, int c) {
        if (tube) {
            TermKit.field(g, font, x, y, w, comp(label), comp(value), c);
            return;
        }
        text(label, x, y, p.muted());
        int lw = font.width(comp(label)) + 6, vw = Math.min(font.width(comp(value)), w - lw);
        fit(value, x + w - vw, y, vw, c);
    }

    public void bar(int x, int y, int w, int h, double frac, int c) {
        if (tube) {
            TermKit.bar(g, x, y, w, h, (float) frac, c);
            return;
        }
        fill(x, y, x + w, y + h, p.track());
        fill(x, y, x + (int) Math.round(w * Math.max(0, Math.min(1, frac))), y + h, c);
    }

    public void button(int x, int y, int w, int h, Object label, int accent, boolean on, boolean enabled, Runnable run) {
        boolean hv = enabled && over(x, y, w, h);
        Component c = comp(label);
        int tw = Math.min(font.width(c), w - 4);
        boolean term = tube && !c.getString().isEmpty();
        if (term) TermKit.button(g, font, x, y, w, h, c, accent, enabled, hv, on);
        else box(x, y, w, h, tube || hv || on ? accent : p.edge(), hv || on ? p.active() : p.card());
        if (!term) fit(c, x + (w - tw) / 2, y + (h - 8) / 2 + (h % 2), tw, !enabled ? p.dim() : hv || on ? p.white() : p.text());
        if (enabled) hit(x, y, w, h, () -> {
            click();
            run.run();
        });
    }

    public void button(int x, int y, int w, int h, Object label, int accent, Runnable run) {
        button(x, y, w, h, label, accent, false, true, run);
    }

    public void primary(int x, int y, int w, int h, Object label, boolean enabled, Runnable run) {
        fill(x, y, x + w, y + h, enabled ? over(x, y, w, h) ? p.white() : p.gold() : p.dim());
        center(label, x + w / 2, y + (h - 8) / 2 + (h % 2), p.ink());
        if (enabled) hit(x, y, w, h, () -> {
            click();
            run.run();
        });
    }

    public void tabs(int x, int y, int w, int h, Component[] labels, int pos, IntConsumer pick) {
        box(x, y, w, h, p.edge(), p.track());
        int sum = 0, wide = 0;
        for (Component c : labels) {
            sum += font.width(comp(c));
            wide = Math.max(wide, font.width(comp(c)));
        }
        boolean even = wide + 8 <= w / labels.length;
        int next = x;
        for (int i = 0; i < labels.length; i++) {
            int sx = next, k = i, ex = even ? x + (i + 1) * w / labels.length : i == labels.length - 1 ? x + w : sx + font.width(comp(labels[i])) + (w - sum) / labels.length;
            next = ex;
            boolean on = i == pos, hv = over(sx, y, ex - sx, h);
            if (on || hv) fill(sx + 1, y + 1, ex - 1, y + h - 1, on ? p.active() : p.card());
            if (on) fill(sx + 1, y + h - 3, ex - 1, y + h - 1, p.gold());
            if (i > 0) fill(sx, y + 3, sx + 1, y + h - 3, p.edge());
            center(labels[i], (sx + ex) / 2, y + (h - 8) / 2 - (on ? 1 : 0), on ? p.white() : p.muted());
            hit(sx, y, ex - sx, h, () -> {
                click();
                pick.accept(k);
            });
        }
    }

    public void check(int x, int y, boolean on, Object label, Runnable run) {
        int w = 16 + font.width(comp(label));
        box(x, y, 10, 10, over(x, y, w, 10) ? p.gold() : on ? p.green() : p.edge(), p.track());
        if (on) fill(x + 3, y + 3, x + 7, y + 7, p.green());
        text(label, x + 16, y + 1, p.text());
        hit(x, y, w, 10, () -> {
            click();
            run.run();
        });
    }

    public void face(UUID id, String name, int x, int y, int s) {
        PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
        PlayerSkin skin = i != null ? i.getSkin() : SKINS.computeIfAbsent(id, k -> mc.getSkinManager().getInsecureSkin(new GameProfile(k, name.isEmpty() ? "?" : name)));
        if (i != null) SKINS.put(id, skin);
        PlayerFaceRenderer.draw(g, skin, x, y, s);
    }

    public void badge(int x, int y, int n) {
        String s = n > 99 ? "99" : String.valueOf(n);
        int w = font.width(s) + 4;
        fill(x, y + 1, x + w + 1, y + 10, p.red());
        fill(x + 1, y, x + w, y + 11, p.red());
        g.drawString(font, s, x + 3, y + 2, 0xFFFFFFFF, false);
    }

    public void gear(int x, int y, int c) {
        int[] rows = {0x048, 0x1FE, 0x0FC, 0x3CF, 0x186, 0x186, 0x3CF, 0x0FC, 0x1FE, 0x048};
        for (int r = 0; r < 10; r++) for (int k = 0; k < 10; k++) if ((rows[r] >> k & 1) == 1) fill(x + k, y + r, x + k + 1, y + r + 1, c);
    }

    public void mail(int x, int y, int c, int back) {
        fill(x, y, x + 14, y + 10, c);
        fill(x + 1, y + 1, x + 13, y + 9, back);
        for (int k = 0; k < 6; k++) {
            int d = k * 5 / 6;
            fill(x + 1 + k, y + 1 + d, x + 2 + k, y + 2 + d, c);
            fill(x + 12 - k, y + 1 + d, x + 13 - k, y + 2 + d, c);
        }
    }

    public void arrow(int x, int y, boolean open, int c) {
        for (int k = 0; k < 4; k++) {
            if (open) fill(x + k, y + k + 1, x + 7 - k, y + k + 2, c);
            else fill(x + k + 1, y + k, x + k + 2, y + 7 - k, c);
        }
    }

    public void skinBar(int xr, int y, int percent, IntConsumer step) {
        button(xr - 14, y, 14, 14, "+", p.gold(), () -> step.accept(1));
        center(percent + " %", xr - 31, y + 3, p.white());
        button(xr - 62, y, 14, 14, "-", p.gold(), () -> step.accept(-1));
        if (!com.sqc.nuclearsq.NuclearClientConfig.skins()) return;
        Component s = t("skin");
        int w = font.width(s) + 22;
        button(xr - 66 - w, y, w, 14, "", p.gold(), () -> Skins.toggle(xr, y + 16));
        fill(xr - 61 - w, y + 3, xr - 53 - w, y + 11, p.edge());
        fill(xr - 60 - w, y + 4, xr - 54 - w, y + 10, p.gold());
        text(s, xr - 48 - w, y + 3, p.text());
    }

    public void tube(int x, int y, int w, int h) {
        tube = true;
        p = TUBE;
        TermKit.tube(g, x - 5, y - 5, w + 10, h + 10);
    }

    public void scan(int x, int y, int w, int h) {
        if (com.sqc.nuclearsq.NuclearClientConfig.modern()) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        for (int yy = y + 1; yy < y + h - 1; yy += 2) fill(x + 1, yy, x + w - 1, yy + 1, tube ? 0x2A000000 : 0x22000000);
        if (!tube) g.fillGradient(x + 1, y + 1, x + w - 1, y + h / 2, 0x105CFF92, 0x00000000);
        g.pose().popPose();
    }
}
