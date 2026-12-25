package com.sqc.nuclearsq.extractor.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.extractor.VacuumHopperMenu;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class VacuumHopperScreen extends TermScreen<VacuumHopperMenu> {
    private static final int BTN_X = 118, BTN_W = 50, BTN_H = 12;

    public VacuumHopperScreen(VacuumHopperMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = VacuumHopperMenu.WIDTH;
        imageHeight = menu.height();
    }

    private static Component t(String key) {
        return Component.translatable("gui.nuclearsq.vacuum_hopper." + key);
    }

    private boolean over(double mx, double my) {
        int x = leftPos + BTN_X, y = topPos + VacuumHopperMenu.FILTER_Y - 13;
        return mx >= x && mx < x + BTN_W && my >= y && my < y + BTN_H;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button == 0 && over(mx, my) && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, VacuumHopperMenu.BTN_CLEAR);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8, 20);
        TermKit.header(g, font, title, Component.empty(), x + 8, y + 7, w - 16, TermKit.MID);
        TermKit.fit(g, font, t("buffer"), x + 8, y + VacuumHopperMenu.BUFFER_Y - 11, w - 16, TermKit.MID);
        for (int i = 0; i < menu.filterStart(); i++) {
            Slot s = menu.slots.get(i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.GREEN);
        }
        TermKit.fit(g, font, menu.hasFilter() ? t("filter") : t("filter.none"), x + 8, y + VacuumHopperMenu.FILTER_Y - 11, BTN_X - 12, TermKit.MID);
        Component clear = t("clear");
        TermKit.button(g, font, x + BTN_X, y + VacuumHopperMenu.FILTER_Y - 13, BTN_W, BTN_H, clear, TermKit.CYAN, true, over(mx, my), false);
        TermKit.tip(x + BTN_X, y + VacuumHopperMenu.FILTER_Y - 13, BTN_W, BTN_H, clear, t("clear.tip"));
        for (int i = 0; i < menu.filterCount(); i++) {
            Slot s = menu.slots.get(menu.filterStart() + i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.CYAN);
            TermKit.tip(x + s.x - 1, y + s.y - 1, 18, 18, t("slot"), t("slot.tip"));
        }
        TermKit.fit(g, font, t(menu.powered() ? "state.locked" : "state.on"), x + 8, y + VacuumHopperMenu.FILTER_Y + 21, w - 16, menu.powered() ? TermKit.AMBER : TermKit.GREEN);
        TermKit.rule(g, x + 8, y + VacuumHopperMenu.INV_Y - 6, w - 16, TermKit.FAINT);
        for (int i = menu.invStart(); i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.FAINT);
        }
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }
}
