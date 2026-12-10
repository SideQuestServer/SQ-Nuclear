package com.sqc.nuclearsq.transport.client;

import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.transport.PipeFilterItem;
import com.sqc.nuclearsq.transport.PipeFilterMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class PipeFilterScreen extends AbstractContainerScreen<PipeFilterMenu> {
    public PipeFilterScreen(PipeFilterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = PipeFilterMenu.WIDTH;
        imageHeight = menu.height();
    }

    private static Component t(String key) {
        return Component.translatable("gui.nuclearsq.pipe_filter." + key);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8, 20);
        TermKit.header(g, font, title, Component.empty(), x + 8, y + 7, w - 16, TermKit.MID);
        TermKit.fit(g, font, t(menu.empty() ? "empty" : "items"), x + 8, y + PipeFilterMenu.FILTER_Y - 11, w - 16, TermKit.MID);
        for (int i = 0; i < PipeFilterItem.SLOTS; i++) {
            Slot s = menu.slots.get(i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.CYAN);
            TermKit.tip(x + s.x - 1, y + s.y - 1, 18, 18, t("slot"), t("slot.tip"));
        }
        TermKit.fit(g, font, t("hint"), x + 8, y + PipeFilterMenu.FILTER_Y + 22, w - 16, TermKit.MID);
        TermKit.rule(g, x + 8, y + PipeFilterMenu.INV_Y - 6, w - 16, TermKit.FAINT);
        for (int i = PipeFilterItem.SLOTS; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.FAINT);
        }
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        if ((hoveredSlot != null && hoveredSlot.hasItem()) || !TermKit.renderTip(g, font, mx, my)) renderTooltip(g, mx, my);
    }
}
