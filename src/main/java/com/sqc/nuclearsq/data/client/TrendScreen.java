package com.sqc.nuclearsq.data.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.data.TrendMenu;
import com.sqc.nuclearsq.data.TrendRecorderBlockEntity;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class TrendScreen extends TermScreen<TrendMenu> {
    private static final int TOP = 24, ROW_H = 16, BW = 16, BH = 12;

    public TrendScreen(TrendMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 250;
        this.imageHeight = TOP + TrendMenu.ROWS * ROW_H + 20;
    }

    private int hit(double mx, double my, boolean wheel, int dir) {
        int r = (int) Math.floor((my - topPos - TOP) / ROW_H);
        if (r < 0 || r >= TrendMenu.ROWS || my - topPos - TOP - r * ROW_H >= BH + 2) return -1;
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
        TrendRecorderBlockEntity be = minecraft.level.getBlockEntity(menu.pos) instanceof TrendRecorderBlockEntity b ? b : null;
        TermKit.title(g, font, title, x + 8, y + 7, w - 16);
        TermKit.rule(g, x + 8, y + 18, w - 16, TermKit.DIM);
        int hover = hit(mx, my, false, 0), fx = x + 8 + BW + 6, fw = w - 2 * (8 + BW + 6);
        for (int r = 0; r < TrendMenu.ROWS; r++) {
            int ry = y + TOP + r * ROW_H;
            int ch = (r - 1) / 2;
            TrendRecorderBlockEntity.Channel c = be == null || r == 0 ? null : be.channel(ch);
            boolean act = be != null && (r == 0 || r % 2 == 1 || c.on());
            int color = r == 0 ? TermKit.GREEN : TrendRenderer.COLORS[ch];
            TermKit.button(g, font, x + 8, ry, BW, BH, Component.literal("<"), TermKit.GREEN, act, hover == r * 2, false);
            TermKit.button(g, font, x + w - 8 - BW, ry, BW, BH, Component.literal(">"), TermKit.GREEN, act, hover == r * 2 + 1, false);
            Component label = r == 0 ? Component.translatable("gui.nuclearsq.trend.range")
                    : Component.translatable(r % 2 == 1 ? "gui.nuclearsq.trend.plant" : "gui.nuclearsq.trend.value", ch + 1);
            Component val;
            if (be == null) val = Component.literal("-");
            else if (r == 0) val = Component.translatable("gui.nuclearsq.trend.range." + be.range());
            else if (!c.on()) val = Component.translatable("gui.nuclearsq.trend.off");
            else if (!c.linked()) val = Component.translatable("data.nuclearsq.screen.no_signal");
            else val = r % 2 == 1 ? c.name() : Component.empty().append(c.label()).append(": " + c.text());
            boolean warn = c != null && c.on() && !c.linked();
            TermKit.field(g, font, fx, ry + 2, fw, label, val, warn ? TermKit.AMBER : c != null && !c.on() ? TermKit.DIM : color);
        }
        TermKit.rule(g, x + 8, y + h - 15, w - 16, TermKit.FAINT);
        TermKit.text(g, font, Component.translatable("gui.nuclearsq.trend.hint"), x + 10, y + h - 12, TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }
}
