package com.sqc.nuclearsq.machine.client;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkPlantMenu;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public class RbmkPlantScreen extends TermScreen<RbmkPlantMenu> {
    private static final int W = RbmkPlantMenu.W, SEG_X = 8, SEG_Y = 98, SEG_W = 76, SEG_H = 14, RIGHTS_X = W - 52;

    public RbmkPlantScreen(RbmkPlantMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = RbmkPlantMenu.INV_Y + 84;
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
            AccessScreen.request(menu.pos);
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
        int sc = state.equals("running") ? TermKit.GREEN : state.equals("no_power") ? TermKit.RED : TermKit.AMBER;
        Component sv = Component.translatable("gui.nuclearsq.device.big.state." + state);
        TermKit.field(g, font, x + 8, y + 26, W - 16, c("state"), sv, sc);
        tip(8, 25, W - 16, 10, sv, Component.translatable("gui.nuclearsq.device.big.tip.state." + state));
        int fe = menu.data(3);
        boolean powerOk = !state.equals("no_power");
        TermKit.field(g, font, x + 8, y + 38, 148, c("power"), Component.literal(fe + "%"), powerOk ? TermKit.AMBER : TermKit.RED);
        TermKit.bar(g, x + 8, y + 49, 148, 5, fe / 100f, powerOk ? TermKit.AMBER : TermKit.RED);
        TermKit.right(g, font, Component.translatable("gui.nuclearsq.device.big.rod_progress", menu.data(1)), x + W - 8, y + 40, TermKit.MID);
        TermKit.bar(g, x + 164, y + 49, W - 172, 5, menu.data(1) / 100f, TermKit.GREEN);

        String id = menu.assembly() ? "rbmk_assembly_plant" : "rbmk_disassembly_plant";
        Component left = Component.translatable("port.nuclearsq." + id + (menu.assembly() ? ".core_in" : ".scrap_out"));
        Component right = Component.translatable("port.nuclearsq." + id + (menu.assembly() ? ".parts_in" : ".fuel_out"));
        TermKit.text(g, font, left, x + RbmkPlantMenu.LEFT_X - 1, y + RbmkPlantMenu.SLOT_Y - 11, TermKit.MID);
        TermKit.text(g, font, right, x + RbmkPlantMenu.RIGHT_X - 1, y + RbmkPlantMenu.SLOT_Y - 11, TermKit.MID);
        for (Slot s : menu.slots) {
            boolean own = s.index < menu.own();
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, own ? TermKit.MID : TermKit.FAINT);
        }
        Component hint = Component.translatable("gui.nuclearsq.rbmk_plant.hint." + (menu.assembly() ? "assembly" : "disassembly"));
        tip(RbmkPlantMenu.LEFT_X - 1, RbmkPlantMenu.SLOT_Y - 12, RbmkPlantMenu.RIGHT_X + 72 - RbmkPlantMenu.LEFT_X, 30, title, hint);

        boolean on = menu.data(2) == 1;
        int hv = in(mx, my, SEG_X, SEG_Y, SEG_W, SEG_H) ? Mth.clamp((mx - x - SEG_X) * 2 / SEG_W, 0, 1) : -1;
        TermKit.segments(g, font, x + SEG_X, y + SEG_Y, SEG_W, SEG_H, new Component[] {c("off"), c("on")}, on ? 1 : 0, on ? TermKit.GREEN : TermKit.AMBER, hv);
        tip(SEG_X, SEG_Y, SEG_W / 2, SEG_H, c("off"), c("tip.off"));
        tip(SEG_X + SEG_W / 2, SEG_Y, SEG_W / 2, SEG_H, c("on"), c("tip.on"));
        TermKit.fit(g, font, hint, x + SEG_X + SEG_W + 8, y + SEG_Y + 3, RIGHTS_X - SEG_X - SEG_W - 12, TermKit.FAINT);
        TermKit.button(g, font, x + RIGHTS_X, y + SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), TermKit.CYAN, true,
                in(mx, my, RIGHTS_X, SEG_Y + 1, 44, 12), false);
        tip(RIGHTS_X, SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), Component.translatable("gui.nuclearsq.access.button.tip"));
        TermKit.rule(g, x + 8, y + RbmkPlantMenu.INV_Y - 8, W - 16, TermKit.FAINT);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, h + 8);
    }
}
