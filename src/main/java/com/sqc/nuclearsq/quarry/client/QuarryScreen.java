package com.sqc.nuclearsq.quarry.client;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.QuarryCore;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.network.DeviceControlPayload;
import com.sqc.nuclearsq.quarry.QuarryMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public class QuarryScreen extends AbstractContainerScreen<QuarryMenu> {
    private static final int W = QuarryMenu.W, SEG_X = 104, SEG_Y = 116, SEG_W = 76, SEG_H = 14, RIGHTS_X = W - 52, FILL_X = 92, FILL_Y = 87, FILL_W = 64;

    public QuarryScreen(QuarryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = QuarryMenu.INV_Y + 84;
    }

    private static Component q(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.quarry." + key, args);
    }

    private static Component c(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.big_crafter." + key, args);
    }

    private boolean in(double mx, double my, int rx, int ry, int rw, int rh) {
        return mx >= leftPos + rx && mx < leftPos + rx + rw && my >= topPos + ry && my < topPos + ry + rh;
    }

    private void tip(int rx, int ry, int rw, int rh, Component... lines) {
        TermKit.tip(leftPos + rx, topPos + ry, rw, rh, lines);
    }

    @Override
    protected void init() {
        super.init();
        topPos = Math.max(topPos, Math.min(16, height - imageHeight - 4));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button == 0 && in(mx, my, RIGHTS_X, SEG_Y + 1, 44, 12)) {
            com.sqc.nuclearsq.machine.client.AccessScreen.request(menu.pos);
            return true;
        }
        if (button == 0 && menu.data(12) != 0 && in(mx, my, FILL_X, FILL_Y, FILL_W, 12) && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            return true;
        }
        if (button == 0 && in(mx, my, SEG_X, SEG_Y, SEG_W, SEG_H)) {
            int v = Mth.clamp((int) (mx - leftPos - SEG_X) * 2 / SEG_W, 0, 1);
            PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.BIG_ENABLE, v));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, W + 8, h + 8);
        TermKit.title(g, font, title, x + 8, y + 8, W - 16);
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);
        int si = menu.data(0);
        String state = si < 0 || si >= BigMachineBlockEntity.STATES.length ? "unformed" : BigMachineBlockEntity.STATES[si];
        int sc = state.equals("running") ? TermKit.GREEN : state.equals("no_power") || state.equals("frame_blocked") ? TermKit.RED : TermKit.AMBER;
        Component sv = Component.translatable("gui.nuclearsq.device.big.state." + state);
        TermKit.field(g, font, x + 8, y + 26, W - 16, c("state"), sv, sc);
        tip(8, 25, W - 16, 10, sv, Component.translatable("gui.nuclearsq.device.big.tip.state." + state));

        int fe = menu.data32(6), cap = Math.max(1, menu.data32(8));
        float frac = Math.min(1f, fe / (float) cap);
        boolean powerOk = !state.equals("no_power");
        TermKit.field(g, font, x + 8, y + 40, 148, c("power"), Component.literal(Math.round(frac * 100) + "%"), powerOk ? TermKit.AMBER : TermKit.RED);
        TermKit.bar(g, x + 8, y + 51, 148, 5, frac, powerOk ? TermKit.AMBER : TermKit.RED);
        tip(8, 39, 148, 18, c("power"), c("tip.power", fe, cap), c("tip.power2"));
        boolean area = menu.data(1) > 0;
        TermKit.field(g, font, x + 8, y + 64, 148, q("area"), area ? q("area_value", menu.data(1), menu.data(2)) : Component.literal("-"), TermKit.MID);
        TermKit.field(g, font, x + 8, y + 76, 148, q("layer"), area ? Component.literal("Y " + menu.data(3)) : Component.literal("-"), TermKit.MID);
        TermKit.field(g, font, x + 8, y + 88, FILL_X - 12, q("mined"), Component.literal(String.valueOf(menu.data32(4))), TermKit.MID);
        int fill = menu.data(12);
        Component fl = q(fill == 2 ? "fill.stop" : "fill");
        TermKit.button(g, font, x + FILL_X, y + FILL_Y, FILL_W, 12, fl, TermKit.CYAN, fill != 0, fill != 0 && in(mx, my, FILL_X, FILL_Y, FILL_W, 12), fill == 2);
        tip(FILL_X, FILL_Y, FILL_W, 12, fl, q(fill == 0 ? "fill.tip.off" : fill == 2 ? "fill.tip.stop" : "fill.tip"));
        TermKit.text(g, font, q("output"), x + QuarryMenu.OUT_X - 1, y + QuarryMenu.OUT_Y - 11, TermKit.MID);

        for (Slot s : menu.slots) {
            boolean own = s.index < QuarryMenu.OWN;
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, own ? TermKit.MID : TermKit.FAINT);
        }
        TermKit.text(g, font, q("chips"), x + 8, y + QuarryMenu.CHIP_Y - 12, TermKit.MID);
        TermKit.text(g, font, q("stock"), x + QuarryMenu.INV_X - 1, y + QuarryMenu.STOCK_Y - 11, TermKit.MID);
        tip(QuarryMenu.INV_X - 1, QuarryMenu.STOCK_Y - 12, 9 * 18, 10, q("stock"), q("stock.tip"));
        for (int i = 0; i < QuarryMenu.CHIP_SLOTS; i++) {
            Slot s = menu.getSlot(i);
            String key = QuarryCore.CHIPS[i].key;
            if (!s.hasItem()) {
                TermKit.text(g, font, q("chip." + key + ".short"), x + s.x + 5, y + s.y + 4, TermKit.FAINT);
                tip(s.x - 1, s.y - 1, 18, 18, q("chip." + key), q("chip." + key + ".tip"), q("chip.max", menu.data(10)));
            }
        }

        boolean on = menu.data(11) == 1;
        int hv = in(mx, my, SEG_X, SEG_Y, SEG_W, SEG_H) ? Mth.clamp((mx - x - SEG_X) * 2 / SEG_W, 0, 1) : -1;
        TermKit.segments(g, font, x + SEG_X, y + SEG_Y, SEG_W, SEG_H, new Component[] {c("off"), c("on")}, on ? 1 : 0, on ? TermKit.GREEN : TermKit.AMBER, hv);
        tip(SEG_X, SEG_Y, SEG_W / 2, SEG_H, c("off"), c("tip.off"));
        tip(SEG_X + SEG_W / 2, SEG_Y, SEG_W / 2, SEG_H, c("on"), c("tip.on"));
        TermKit.button(g, font, x + RIGHTS_X, y + SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), TermKit.CYAN, true,
                in(mx, my, RIGHTS_X, SEG_Y + 1, 44, 12), false);
        tip(RIGHTS_X, SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), Component.translatable("gui.nuclearsq.access.button.tip"));
        TermKit.rule(g, x + 8, y + QuarryMenu.INV_Y - 8, W - 16, TermKit.FAINT);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, h + 8);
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
