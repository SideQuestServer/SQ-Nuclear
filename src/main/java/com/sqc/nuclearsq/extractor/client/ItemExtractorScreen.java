package com.sqc.nuclearsq.extractor.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.extractor.ItemExtractorMenu;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class ItemExtractorScreen extends TermScreen<ItemExtractorMenu> {
    private static final int ROW_Y = 22, BTN_H = 12;
    private static final int[][] BUTTONS = {{8, 90}, {118, 50}};

    public ItemExtractorScreen(ItemExtractorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = ItemExtractorMenu.WIDTH;
        imageHeight = menu.height();
    }

    static Component t(String key) {
        return Component.translatable("gui.nuclearsq.item_extractor." + key);
    }

    private boolean over(int i, double mx, double my) {
        int x = leftPos + BUTTONS[i][0], y = topPos + ROW_Y;
        return mx >= x && mx < x + BUTTONS[i][1] && my >= y && my < y + BTN_H;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (button == 0 && over(i, mx, my) && minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8, 20);
        TermKit.header(g, font, title, Component.empty(), x + 8, y + 7, w - 16, TermKit.MID);
        Component[] labels = {t(menu.output() ? "mode.out" : "mode.in"), t("clear")};
        Component[] tips = {t("mode.tip"), t("clear.tip")};
        for (int i = 0; i < BUTTONS.length; i++) {
            TermKit.button(g, font, x + BUTTONS[i][0], y + ROW_Y, BUTTONS[i][1], BTN_H, labels[i], i == 0 && menu.output() ? TermKit.AMBER : TermKit.CYAN, true, over(i, mx, my), i == 0);
            TermKit.tip(x + BUTTONS[i][0], y + ROW_Y, BUTTONS[i][1], BTN_H, labels[i], tips[i]);
        }
        TermKit.fit(g, font, menu.hasFilter() ? t("filter") : t("filter.none"), x + 8, y + ItemExtractorMenu.FILTER_Y - 11, w - 16, TermKit.MID);
        for (int i = 0; i < menu.filterCount(); i++) {
            Slot s = menu.slots.get(menu.filterStart() + i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.CYAN);
            TermKit.tip(x + s.x - 1, y + s.y - 1, 18, 18, t("slot"), t("slot.tip"));
        }
        Component state = menu.powered() ? t("state.locked") : t(menu.output() ? "state.out" : "state.in");
        TermKit.fit(g, font, state, x + 8, y + ItemExtractorMenu.FILTER_Y + 22, w - 16, menu.powered() ? TermKit.AMBER : TermKit.GREEN);
        TermKit.rule(g, x + 8, y + ItemExtractorMenu.INV_Y - 6, w - 16, TermKit.FAINT);
        for (int i = menu.invStart(); i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.FAINT);
        }
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }
}
