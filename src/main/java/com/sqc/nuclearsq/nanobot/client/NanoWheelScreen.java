package com.sqc.nuclearsq.nanobot.client;

import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.nanobot.GadgetKeyPayload;
import com.sqc.nuclearsq.nanobot.NanoCanisterItem;
import com.sqc.nuclearsq.nanobot.NanoGadget;
import com.sqc.nuclearsq.nanobot.NanoTask;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class NanoWheelScreen extends Screen {
    private static final int RX = 150, RY = 84, BW = 120, BH = 14, CW = 104, CH = 24, SW = 140, SH = 14;
    private static final int NONE = -9, TOGGLE = -1, SWITCH = -2, SETTINGS = -3;
    private boolean gadget;

    private NanoWheelScreen() {
        super(Component.translatable("gui.nuclearsq.nanobots.title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new NanoWheelScreen());
    }

    private static Component k(String key) {
        return Component.translatable("gui.nuclearsq.nanobots." + key);
    }

    public static Component desc(NanoTask t) {
        return k("desc." + t.id);
    }

    private int first() {
        return gadget ? NanoTask.autoCount() : 0;
    }

    private int count() {
        return gadget ? NanoTask.values().length - NanoTask.autoCount() : NanoTask.autoCount();
    }

    private int cx() {
        return width / 2;
    }

    private int cy() {
        return height / 2 - 14;
    }

    private int bottomY() {
        return Math.min(height - SH - 4, cy() + RY + 34);
    }

    private boolean inBox(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int hovered(double mx, double my) {
        int cx = cx(), cy = cy(), by = bottomY();
        if (inBox(mx, my, cx - CW / 2, cy - CH / 2, CW, CH)) return TOGGLE;
        if (inBox(mx, my, cx - SW - 4, by, SW, SH)) return SWITCH;
        if (inBox(mx, my, cx + 4, by, SW, SH)) return SETTINGS;
        double dx = mx - cx, dy = my - cy;
        if (my >= by - 16 || dx * dx / (RX * RX) + dy * dy / (RY * RY) < 0.12) return NONE;
        int n = count();
        return first() + Math.floorMod((int) Math.round(Math.atan2(dx / RX, -dy / RY) / (2 * Math.PI) * n), n);
    }

    private ItemStack canister() {
        var p = Minecraft.getInstance().player;
        if (p == null) return ItemStack.EMPTY;
        return p.getMainHandItem().getItem() instanceof NanoCanisterItem ? p.getMainHandItem() : p.getOffhandItem();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = cx(), cy = cy(), by = bottomY(), hov = hovered(mx, my), n = count();
        ItemStack can = canister();
        int cur = can.getItem() instanceof NanoCanisterItem ? NanoCanisterItem.task(can).ordinal() : -99;
        for (int i = 0; i < n; i++) {
            int v = first() + i;
            NanoTask t = NanoTask.byOrdinal(v);
            double a = 2 * Math.PI * i / n;
            int x = cx + (int) Math.round(Math.sin(a) * RX), y = cy - (int) Math.round(Math.cos(a) * RY);
            if (v == hov) TermKit.line(g, cx, cy, x, y, TermKit.GREEN);
            int color = gadget ? (t == NanoTask.GADGET_COPY || t == NanoTask.GADGET_PASTE ? TermKit.CYAN : TermKit.AMBER) : TermKit.GREEN;
            int bw = Math.min(BW, Math.max(60, font.width(t.label()) + 12));
            TermKit.button(g, font, x - bw / 2, y - BH / 2, bw, BH, t.label(), color, true, v == hov, v == cur);
        }
        g.fill(cx - CW / 2 - 1, cy - CH / 2 - 1, cx + CW / 2 + 1, cy + CH / 2 + 1, 0xE0000000);
        TermKit.button(g, font, cx - CW / 2, cy - CH / 2, CW, CH, k("wheel.toggle"), TermKit.AMBER, true, hov == TOGGLE, false);
        TermKit.center(g, font, k("wheel.center"), cx, cy + CH / 2 + 3, TermKit.MID);
        NanoTask shown = hov >= 0 ? NanoTask.byOrdinal(hov) : cur >= 0 ? NanoTask.byOrdinal(cur) : null;
        if (shown != null) {
            Component d = shown.label().copy().append(": ").append(desc(shown));
            int dw = Math.min(width - 16, TermKit.width(font, d) + 12);
            g.fill(cx - dw / 2, by - 16, cx + dw / 2, by - 4, 0xC0000000);
            TermKit.fit(g, font, d, cx - dw / 2 + 6, by - 14, dw - 12, TermKit.GREEN);
        }
        TermKit.button(g, font, cx - SW - 4, by, SW, SH, k(gadget ? "wheel.near" : "wheel.area"), gadget ? TermKit.GREEN : TermKit.AMBER, true, hov == SWITCH, false);
        TermKit.button(g, font, cx + 4, by, SW, SH, k("wheel.window"), TermKit.CYAN, true, hov == SETTINGS, false);
    }

    private boolean select(double mx, double my, boolean release) {
        int v = hovered(mx, my);
        if (v == NONE || release && v == TOGGLE) return false;
        if (v == SWITCH) {
            gadget = !gadget;
            return true;
        }
        PacketDistributor.sendToServer(new GadgetKeyPayload(v >= 0 ? NanoGadget.KEY_TASK : v == TOGGLE ? NanoGadget.KEY_TOGGLE : NanoGadget.KEY_MENU, v));
        if (v != SETTINGS) onClose();
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return button == 0 ? select(mx, my, false) : super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return button == 1 ? select(mx, my, true) : super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
