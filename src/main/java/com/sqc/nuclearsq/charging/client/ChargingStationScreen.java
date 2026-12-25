package com.sqc.nuclearsq.charging.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.charging.ChargingBays;
import com.sqc.nuclearsq.charging.ChargingStationMenu;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class ChargingStationScreen extends TermScreen<ChargingStationMenu> {
    public ChargingStationScreen(ChargingStationMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = ChargingStationMenu.WIDTH;
        imageHeight = menu.height();
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.charging_station." + key, args);
    }

    private static String fe(int v) {
        return String.format("%,d", v);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return button == 0 && TermKit.styleClick(mx, my) || super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight, cap = BigMachine.CHARGING_STATION.energy.capacity();
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8, 20);
        TermKit.header(g, font, title, Component.empty(), x + 8, y + 7, w - 16, TermKit.MID);
        TermKit.fit(g, font, t("stored", fe(menu.stored()), fe(cap)), x + 8, y + 22, w - 16, menu.stored() > 0 ? TermKit.GREEN : TermKit.AMBER);
        TermKit.bar(g, x + 8, y + 33, w - 16, 6, menu.stored() / (float) cap, TermKit.CYAN);
        TermKit.tip(x + 8, y + 22, w - 16, 18, t("buffer"), t("buffer.tip"));
        for (int i = 0; i < ChargingBays.BAYS; i++) {
            Slot s = menu.slots.get(i);
            int sx = x + s.x, sy = y + s.y;
            TermKit.frame(g, font, sx - 1, sy - 1, 18, 18, null, TermKit.CYAN);
            IEnergyStorage e = s.getItem().getCapability(Capabilities.EnergyStorage.ITEM);
            if (e == null) {
                TermKit.fit(g, font, t("free"), sx + 23, sy + 4, w - 40, TermKit.DIM);
                TermKit.tip(sx - 1, sy - 1, 18, 18, t("slot"), t("slot.tip"));
                continue;
            }
            int have = e.getEnergyStored(), max = Math.max(1, e.getMaxEnergyStored());
            boolean full = have >= max;
            TermKit.fit(g, font, full ? t("full") : t("bay", (int) (100L * have / max), fe(have)), sx + 23, sy, w - 40, full ? TermKit.GREEN : menu.stored() > 0 || menu.rate() > 0 ? TermKit.CYAN : TermKit.AMBER);
            TermKit.bar(g, sx + 23, sy + 10, w - 40, 5, have / (float) max, full ? TermKit.GREEN : TermKit.CYAN);
        }
        TermKit.fit(g, font, menu.rate() > 0 ? t("rate", fe(menu.rate())) : t(menu.stored() > 0 ? "idle" : "no_power"), x + 8, y + ChargingStationMenu.INV_Y - 13,
                w - 16, menu.rate() > 0 || menu.stored() > 0 ? TermKit.MID : TermKit.AMBER);
        TermKit.rule(g, x + 8, y + ChargingStationMenu.INV_Y - 3, w - 16, TermKit.FAINT);
        for (int i = ChargingBays.BAYS; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, TermKit.FAINT);
        }
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }
}
