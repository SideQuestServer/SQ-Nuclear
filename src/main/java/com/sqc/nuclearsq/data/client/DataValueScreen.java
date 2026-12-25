package com.sqc.nuclearsq.data.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.data.DataEntry;
import com.sqc.nuclearsq.data.DataInstrumentBlockEntity;
import com.sqc.nuclearsq.data.DataValueMenu;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class DataValueScreen extends TermScreen<DataValueMenu> {
    private static final int TOP = 24, ROW_H = 20, BW = 16, BH = 12;

    public DataValueScreen(DataValueMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 240;
        this.imageHeight = 100;
    }

    private int hit(double mx, double my, boolean wheel, int dir) {
        int r = (int) Math.floor((my - topPos - TOP) / ROW_H);
        if (r < 0 || r >= DataValueMenu.ROWS || my - topPos - TOP - r * ROW_H >= BH + 4) return -1;
        if (wheel) return mx >= leftPos + 8 && mx < leftPos + imageWidth - 8 ? r * 2 + (dir > 0 ? 1 : 0) : -1;
        if (my - topPos - TOP - r * ROW_H >= BH) return -1;
        if (mx >= leftPos + 8 && mx < leftPos + 8 + BW) return r * 2;
        if (mx >= leftPos + imageWidth - 8 - BW && mx < leftPos + imageWidth - 8) return r * 2 + 1;
        return -1;
    }

    private boolean press(int id) {
        if (id < 0) return false;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && (TermKit.styleClick(mx, my) || press(hit(mx, my, false, 0)))) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return sy != 0 && press(hit(mx, my, true, sy < 0 ? 1 : -1));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8);
        DataInstrumentBlockEntity be = minecraft.level.getBlockEntity(menu.pos) instanceof DataInstrumentBlockEntity b ? b : null;
        boolean on = be != null && be.linked();
        TermKit.title(g, font, title, x + 8, y + 7, w - 16);
        TermKit.rule(g, x + 8, y + 18, w - 16, TermKit.DIM);
        int hover = hit(mx, my, false, 0), fx = x + 8 + BW + 6, fw = w - 2 * (8 + BW + 6);
        for (int r = 0; r < DataValueMenu.ROWS; r++) {
            int ry = y + TOP + r * ROW_H;
            boolean act = be != null && (on || r == 0 || r == 2);
            TermKit.button(g, font, x + 8, ry, BW, BH, Component.literal("<"), TermKit.GREEN, act, hover == r * 2, false);
            TermKit.button(g, font, x + w - 8 - BW, ry, BW, BH, Component.literal(">"), TermKit.GREEN, act, hover == r * 2 + 1, false);
            Component label = Component.translatable("gui.nuclearsq.data_value.row." + r);
            Component val;
            if (r == 2) val = be == null ? Component.literal("-") : Component.translatable("gui.nuclearsq.data_value.mode." + be.mode());
            else if (!on) val = Component.translatable("data.nuclearsq.screen.no_signal");
            else val = r == 0 ? be.name() : Component.empty().append(be.label()).append(": " + be.text());
            TermKit.field(g, font, fx, ry + 2, fw, label, val, r == 0 && on ? DataEntry.color(be.state()) : on || r == 2 ? TermKit.GREEN : TermKit.AMBER);
            if (r == 1 && on && be.scaled()) TermKit.bar(g, fx, ry + 13, fw, 3, be.frac(), TermKit.MID);
        }
        TermKit.rule(g, x + 8, y + h - 15, w - 16, TermKit.FAINT);
        TermKit.text(g, font, Component.translatable("gui.nuclearsq.data_value.hint"), x + 10, y + h - 12, TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }
}
