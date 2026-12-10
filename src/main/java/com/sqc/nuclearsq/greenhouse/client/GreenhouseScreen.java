package com.sqc.nuclearsq.greenhouse.client;

import com.sqc.nuclearsq.greenhouse.GreenhouseMenu;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public class GreenhouseScreen extends AbstractContainerScreen<GreenhouseMenu> {
    private static final int W = GreenhouseMenu.W, SEG_Y = 152, SEG_H = 14, ON_X = 8, ON_W = 76, AUTO_X = 92, AUTO_W = 138, RIGHTS_X = W - 52;
    private static final int HALF = (W - 24) / 2, RIGHT_X = 16 + HALF;

    public GreenhouseScreen(GreenhouseMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = GreenhouseMenu.INV_Y + 84;
    }

    private static Component g(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.greenhouse." + key, args);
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
        if (button == 0 && in(mx, my, ON_X, SEG_Y, ON_W, SEG_H)) {
            int v = Mth.clamp((int) (mx - leftPos - ON_X) * 2 / ON_W, 0, 1);
            PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.BIG_ENABLE, v));
            return true;
        }
        if (button == 0 && in(mx, my, AUTO_X, SEG_Y, AUTO_W, SEG_H)) {
            int v = Mth.clamp((int) (mx - leftPos - AUTO_X) * 2 / AUTO_W, 0, 1);
            if (v == 0 || menu.data(2) == 1) PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.GREENHOUSE_AUTO, v));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics gr, float pt, int mx, int my) {
        int x = leftPos, y = topPos, h = imageHeight;
        TermKit.monitor(gr, x - 4, y - 4, W + 8, h + 8);
        TermKit.title(gr, font, title, x + 8, y + 8, W - 16);
        TermKit.rule(gr, x + 8, y + 20, W - 16, TermKit.DIM);
        int si = menu.data(0);
        String state = si < 0 || si >= BigMachineBlockEntity.STATES.length ? "unformed" : BigMachineBlockEntity.STATES[si];
        int sc = state.equals("running") ? TermKit.GREEN : state.equals("no_power") || state.equals("no_water") ? TermKit.RED : TermKit.AMBER;
        int hint = menu.data(18);
        Component sv = Component.translatable("gui.nuclearsq.device.big.state." + state);
        if (hint > 0 && state.equals("running")) {
            sv = g("hint." + hint);
            sc = TermKit.AMBER;
        }
        TermKit.field(gr, font, x + 8, y + 26, W - 16, c("state"), sv, sc);
        tip(8, 25, W - 16, 10, sv, hint > 0 && state.equals("running") ? g("tip.hint." + hint)
                : state.equals("output_full") ? g("tip.output_full") : Component.translatable("gui.nuclearsq.device.big.tip.state." + state));

        int fe = menu.data32(4), cap = Math.max(1, menu.data32(6));
        float frac = Math.min(1f, fe / (float) cap);
        boolean powerOk = !state.equals("no_power");
        TermKit.field(gr, font, x + 8, y + 38, HALF, c("power"), Component.literal(Math.round(frac * 100) + "%"), powerOk ? TermKit.AMBER : TermKit.RED);
        TermKit.bar(gr, x + 8, y + 49, HALF, 4, frac, powerOk ? TermKit.AMBER : TermKit.RED);
        tip(8, 37, HALF, 17, c("power"), c("tip.power", fe, cap), g("tip.use", menu.data(16)));
        int mb = menu.data(8), mbCap = Math.max(1, menu.data(9));
        float wf = Math.min(1f, mb / (float) mbCap);
        boolean waterOk = !state.equals("no_water");
        TermKit.field(gr, font, x + RIGHT_X, y + 38, HALF, g("water"), Component.literal(mb + " mB"), waterOk ? TermKit.CYAN : TermKit.RED);
        TermKit.bar(gr, x + RIGHT_X, y + 49, HALF, 4, wf, waterOk ? TermKit.CYAN : TermKit.RED);
        tip(RIGHT_X, 37, HALF, 17, g("water"), g("tip.water", menu.data(17)));

        int factor = menu.data(3);
        TermKit.field(gr, font, x + 8, y + 58, HALF, g("factor"), factor > 0 ? g("factor_value", factor) : Component.literal("-"),
                factor > 0 ? TermKit.GREEN : TermKit.MID);
        tip(8, 57, HALF, 10, g("factor"), g("tip.factor"));
        int fs = menu.data(10);
        TermKit.field(gr, font, x + RIGHT_X, y + 58, HALF, g("fert"), fs > 0 ? g("fert_value", fs / 60, fs % 60) : Component.literal("-"),
                fs > 0 ? TermKit.GREEN : TermKit.MID);
        tip(RIGHT_X, 57, HALF, 10, g("fert"), g("tip.fert"));
        TermKit.field(gr, font, x + 8, y + 70, HALF, g("plants"), g("plants_value", menu.data(12), menu.data(11)), TermKit.MID);
        tip(8, 69, HALF, 10, g("plants"), g("tip.plants"));
        TermKit.field(gr, font, x + RIGHT_X, y + 70, HALF, g("harvested"), Component.literal(String.valueOf(menu.data32(13))), TermKit.MID);

        TermKit.text(gr, font, g("seeds"), x + GreenhouseMenu.SEED_X - 1, y + GreenhouseMenu.SLOT_Y - 11, TermKit.MID);
        TermKit.right(gr, font, g("fert_slot"), x + GreenhouseMenu.FERT_X + 17, y + GreenhouseMenu.SLOT_Y - 11, TermKit.MID);
        TermKit.text(gr, font, g("output"), x + GreenhouseMenu.OUT_X - 1, y + GreenhouseMenu.SLOT_Y - 11, TermKit.MID);
        for (Slot s : menu.slots) {
            boolean own = s.index < GreenhouseMenu.OWN;
            TermKit.frame(gr, font, x + s.x - 1, y + s.y - 1, 18, 18, null, own ? TermKit.MID : TermKit.FAINT);
        }
        tip(GreenhouseMenu.SEED_X - 1, GreenhouseMenu.SLOT_Y - 12, 54, 10, g("seeds"), g("tip.seeds"));
        int fw = TermKit.width(font, g("fert_slot"));
        tip(GreenhouseMenu.FERT_X + 17 - fw, GreenhouseMenu.SLOT_Y - 12, fw, 10, g("fert_slot"), g("tip.fert_slot"));

        boolean on = menu.data(15) == 1;
        int hv = in(mx, my, ON_X, SEG_Y, ON_W, SEG_H) ? Mth.clamp((mx - x - ON_X) * 2 / ON_W, 0, 1) : -1;
        TermKit.segments(gr, font, x + ON_X, y + SEG_Y, ON_W, SEG_H, new Component[] {c("off"), c("on")}, on ? 1 : 0, on ? TermKit.GREEN : TermKit.AMBER, hv);
        tip(ON_X, SEG_Y, ON_W / 2, SEG_H, c("off"), c("tip.off"));
        tip(ON_X + ON_W / 2, SEG_Y, ON_W / 2, SEG_H, c("on"), c("tip.on"));

        boolean auto = menu.data(1) == 1, can = menu.data(2) == 1;
        int ah = in(mx, my, AUTO_X, SEG_Y, AUTO_W, SEG_H) ? Mth.clamp((mx - x - AUTO_X) * 2 / AUTO_W, 0, 1) : -1;
        if (ah == 1 && !can && !auto) ah = -1;
        TermKit.segments(gr, font, x + AUTO_X, y + SEG_Y, AUTO_W, SEG_H, new Component[] {g("auto_off"), g("auto_on")}, auto ? 1 : 0,
                auto ? TermKit.GREEN : TermKit.AMBER, ah);
        tip(AUTO_X, SEG_Y, AUTO_W / 2, SEG_H, g("auto_off"), g("tip.auto_off"));
        tip(AUTO_X + AUTO_W / 2, SEG_Y, AUTO_W / 2, SEG_H, g("auto_on"), can || auto ? g("tip.auto_on") : g("tip.auto_locked"));
        TermKit.button(gr, font, x + RIGHTS_X, y + SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), TermKit.CYAN, true,
                in(mx, my, RIGHTS_X, SEG_Y + 1, 44, 12), false);
        tip(RIGHTS_X, SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), Component.translatable("gui.nuclearsq.access.button.tip"));
        TermKit.rule(gr, x + 8, y + GreenhouseMenu.INV_Y - 8, W - 16, TermKit.FAINT);
        TermKit.scanlines(gr, x - 4, y - 4, W + 8, h + 8);
    }

    @Override
    protected void renderLabels(GuiGraphics gr, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics gr, int mx, int my, float pt) {
        super.render(gr, mx, my, pt);
        if ((hoveredSlot != null && hoveredSlot.hasItem()) || !TermKit.renderTip(gr, font, mx, my)) renderTooltip(gr, mx, my);
    }
}
