package com.sqc.nuclearsq.data.client;

import com.sqc.nuclearsq.data.DataPayloads;
import com.sqc.nuclearsq.data.NetMonitor;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NetViewBar {
    private NetViewBar() {}

    private static final int H = 12, GAP = 8;

    private static int[] identity(int n) {
        int[] o = new int[n];
        for (int i = 0; i < n; i++) o[i] = i;
        return o;
    }

    private static int width(Font font, Component[] labels) {
        int m = 0;
        for (Component c : labels) m = Math.max(m, font.width(c));
        int n = labels.length;
        return Math.max(210, Math.min(n * Math.max(48, m + 14), Minecraft.getInstance().getWindow().getGuiScaledWidth() - 8));
    }

    private static Component[] labels(String key, int[] order) {
        Component[] out = new Component[order.length];
        for (int i = 0; i < out.length; i++) out[i] = Component.translatable(key + order[i]);
        return out;
    }

    private static int top(int y, int h) {
        int by = y + h + GAP;
        return by + H > Minecraft.getInstance().getWindow().getGuiScaledHeight() ? y - 4 - GAP - H : by;
    }

    private static int at(double mx, double my, int x, int y, int w, int h, int bw, int n) {
        int bx = x + (w - bw) / 2, by = top(y, h);
        if (mx < bx || mx >= bx + bw || my < by || my >= by + H) return -1;
        return Math.min(n - 1, (int) ((mx - bx) * n / bw));
    }

    private static int slot(int[] order, int view) {
        for (int i = 0; i < order.length; i++) if (order[i] == view) return i;
        return -1;
    }

    public static void draw(GuiGraphics g, Font font, int x, int y, int w, int h, int view, int mx, int my) {
        draw(g, font, x, y, w, h, "gui.nuclearsq.net_view.", NetMonitor.VIEWS, view, mx, my);
    }

    public static void draw(GuiGraphics g, Font font, int x, int y, int w, int h, String key, int n, int view, int mx, int my) {
        draw(g, font, x, y, w, h, key, identity(n), view, mx, my);
    }

    public static void draw(GuiGraphics g, Font font, int x, int y, int w, int h, String key, int[] order, int view, int mx, int my) {
        Component[] l = labels(key, order);
        int bw = width(font, l);
        TermKit.segments(g, font, x + (w - bw) / 2, top(y, h), bw, H, l, slot(order, view), TermKit.CYAN, at(mx, my, x, y, w, h, bw, order.length));
    }

    public static boolean click(double mx, double my, int x, int y, int w, int h, int view, BlockPos pos) {
        return click(mx, my, x, y, w, h, NetMonitor.VIEWS, view, pos);
    }

    public static boolean click(double mx, double my, int x, int y, int w, int h, int n, int view, BlockPos pos) {
        return click(mx, my, x, y, w, h, "gui.nuclearsq.net_view.", identity(n), view, pos);
    }

    public static boolean click(double mx, double my, int x, int y, int w, int h, String key, int[] order, int view, BlockPos pos) {
        Font font = Minecraft.getInstance().font;
        int k = at(mx, my, x, y, w, h, width(font, labels(key, order)), order.length);
        if (k < 0) return false;
        if (order[k] != view) PacketDistributor.sendToServer(new DataPayloads.NetView(pos, order[k]));
        return true;
    }
}
