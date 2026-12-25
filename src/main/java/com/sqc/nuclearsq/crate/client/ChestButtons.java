package com.sqc.nuclearsq.crate.client;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.sqc.nuclearsq.crate.ChestMenu;
import com.sqc.nuclearsq.crate.ChestSortPayload;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ChestButtons {
    private ChestButtons() {}

    private static final int H = 14;
    private static final int[][] BOX = {{0, 10, 25}, {27, 10, 35}, {0, 34, ChestMenu.PANEL}, {0, 52, ChestMenu.PANEL}};
    private static final String[] KEY = {"name", "value", "take", "store"};
    private static final int[] COLOR = {TermKit.CYAN, TermKit.AMBER, TermKit.GREEN, TermKit.GREEN};

    private static Component t(String key) {
        return Component.translatable("gui.nuclearsq.chest." + key);
    }

    private static int at(ChestMenu m, int left, int top, double mx, double my) {
        double x = mx - left - m.width() + ChestMenu.PANEL + 8, y = my - top - m.invY();
        for (int i = 0; i < BOX.length; i++) if (x >= BOX[i][0] && x < BOX[i][0] + BOX[i][2] && y >= BOX[i][1] && y < BOX[i][1] + H) return i;
        return -1;
    }

    public static void draw(GuiGraphics g, Font font, ChestMenu m, int left, int top, int mx, int my) {
        int x = left + m.width() - ChestMenu.PANEL - 8, y = top + m.invY(), hover = at(m, left, top, mx, my);
        TermKit.fit(g, font, t("sort"), x, y, ChestMenu.PANEL, TermKit.MID);
        for (int i = 0; i < BOX.length; i++) {
            int bx = x + BOX[i][0], by = y + BOX[i][1];
            TermKit.button(g, font, bx, by, BOX[i][2], H, t(KEY[i]), COLOR[i], true, hover == i, false);
            TermKit.tip(bx, by, BOX[i][2], H, t(KEY[i] + ".title"), t(KEY[i] + ".tip"));
        }
    }

    public static boolean click(ChestMenu m, int left, int top, double mx, double my) {
        int i = at(m, left, top, mx, my);
        Minecraft mc = Minecraft.getInstance();
        if (i < 0 || mc.gameMode == null) return false;
        if (i > 1) mc.gameMode.handleInventoryButtonClick(m.containerId, i == 2 ? ChestMenu.BTN_TAKE : ChestMenu.BTN_STORE);
        else PacketDistributor.sendToServer(new ChestSortPayload(m.containerId, i == 1, names(m)));
        return true;
    }

    private static List<Item> names(ChestMenu m) {
        Collator c = Collator.getInstance(Locale.forLanguageTag(Minecraft.getInstance().getLanguageManager().getSelected().replace('_', '-')));
        return m.slots.subList(0, m.capacity).stream().filter(s -> s.hasItem()).map(s -> s.getItem().getItem()).distinct()
                .sorted(Comparator.comparing(i -> i.getDescription().getString(), c)).toList();
    }
}
