package com.sqc.nuclearsq.animalpen.client;

import com.sqc.nuclearsq.animalpen.AnimalPenMenu;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public class AnimalPenScreen extends TermScreen<AnimalPenMenu> {
    private static final int W = AnimalPenMenu.W, SEG_Y = 136, SEG_H = 14, ON_X = 8, ON_W = 76, GATE_X = 92, GATE_W = 100, RIGHTS_X = W - 52;
    private static final int HALF = (W - 24) / 2, RIGHT_X = 16 + HALF;

    public AnimalPenScreen(AnimalPenMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = AnimalPenMenu.INV_Y + 84;
    }

    private static Component p(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.animal_pen." + key, args);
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
            PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.BIG_ENABLE, Mth.clamp((int) (mx - leftPos - ON_X) * 2 / ON_W, 0, 1)));
            return true;
        }
        if (button == 0 && in(mx, my, GATE_X, SEG_Y, GATE_W, SEG_H)) {
            PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.PEN_GATE, Mth.clamp((int) (mx - leftPos - GATE_X) * 2 / GATE_W, 0, 1)));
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
        int sc = state.equals("running") ? TermKit.GREEN : state.equals("no_power") ? TermKit.RED : TermKit.AMBER;
        Component sv = Component.translatable("gui.nuclearsq.device.big.state." + state);
        TermKit.field(gr, font, x + 8, y + 26, W - 16, c("state"), sv, sc);
        tip(8, 25, W - 16, 10, sv, state.equals("output_full") ? p("tip.output_full") : Component.translatable("gui.nuclearsq.device.big.tip.state." + state));

        int fe = menu.data32(5), cap = Math.max(1, menu.data32(7));
        float frac = Math.min(1f, fe / (float) cap);
        boolean powerOk = !state.equals("no_power");
        TermKit.field(gr, font, x + 8, y + 38, HALF, c("power"), Component.literal(Math.round(frac * 100) + "%"), powerOk ? TermKit.AMBER : TermKit.RED);
        TermKit.bar(gr, x + 8, y + 49, HALF, 4, frac, powerOk ? TermKit.AMBER : TermKit.RED);
        tip(8, 37, HALF, 17, c("power"), c("tip.power", fe, cap), p("tip.use", menu.data(9)));
        int adults = menu.data(2), max = Math.max(1, menu.data(10));
        TermKit.field(gr, font, x + RIGHT_X, y + 38, HALF, p("adults"), Component.literal(adults + "/" + max), adults > max ? TermKit.AMBER : TermKit.GREEN);
        TermKit.bar(gr, x + RIGHT_X, y + 49, HALF, 4, Math.min(1f, adults / (float) max), TermKit.GREEN);
        tip(RIGHT_X, 37, HALF, 17, p("adults"), p("tip.adults", max));

        var kind = menu.kind();
        TermKit.field(gr, font, x + 8, y + 58, HALF, p("kind"), kind == null ? Component.literal("-") : kind.type.getDescription(), kind == null ? TermKit.MID : TermKit.GREEN);
        tip(8, 57, HALF, 10, p("kind"), p("tip.kind"));
        TermKit.field(gr, font, x + RIGHT_X, y + 58, HALF, p("babies"), Component.literal(String.valueOf(menu.data(3))), TermKit.MID);
        tip(RIGHT_X, 57, HALF, 10, p("babies"), p("tip.babies"));
        int others = menu.data(4);
        TermKit.field(gr, font, x + 8, y + 70, HALF, p("others"), Component.literal(String.valueOf(others)), others > 0 ? TermKit.AMBER : TermKit.MID);
        tip(8, 69, HALF, 10, p("others"), p("tip.others"));
        TermKit.field(gr, font, x + RIGHT_X, y + 70, HALF, p("slaughtered"), Component.literal(String.valueOf(menu.data32(11))), TermKit.MID);
        tip(RIGHT_X, 69, HALF, 10, p("slaughtered"), p("tip.slaughtered", max));

        TermKit.text(gr, font, p("feed"), x + AnimalPenMenu.FEED_X - 1, y + AnimalPenMenu.SLOT_Y - 11, TermKit.MID);
        TermKit.text(gr, font, p("output"), x + AnimalPenMenu.OUT_X - 1, y + AnimalPenMenu.SLOT_Y - 11, TermKit.MID);
        for (Slot s : menu.slots) TermKit.frame(gr, font, x + s.x - 1, y + s.y - 1, 18, 18, null, s.index < AnimalPenMenu.OWN ? TermKit.MID : TermKit.FAINT);
        tip(AnimalPenMenu.FEED_X - 1, AnimalPenMenu.SLOT_Y - 12, 54, 10, p("feed"), p("tip.feed"));
        tip(AnimalPenMenu.OUT_X - 1, AnimalPenMenu.SLOT_Y - 12, 100, 10, p("output"), p("tip.output"));

        boolean on = menu.data(13) % 2 == 1, open = menu.data(13) >= 2;
        int hv = in(mx, my, ON_X, SEG_Y, ON_W, SEG_H) ? Mth.clamp((mx - x - ON_X) * 2 / ON_W, 0, 1) : -1;
        TermKit.segments(gr, font, x + ON_X, y + SEG_Y, ON_W, SEG_H, new Component[] {c("off"), c("on")}, on ? 1 : 0, on ? TermKit.GREEN : TermKit.AMBER, hv);
        tip(ON_X, SEG_Y, ON_W / 2, SEG_H, c("off"), c("tip.off"));
        tip(ON_X + ON_W / 2, SEG_Y, ON_W / 2, SEG_H, c("on"), c("tip.on"));
        int gh = in(mx, my, GATE_X, SEG_Y, GATE_W, SEG_H) ? Mth.clamp((mx - x - GATE_X) * 2 / GATE_W, 0, 1) : -1;
        TermKit.segments(gr, font, x + GATE_X, y + SEG_Y, GATE_W, SEG_H, new Component[] {p("gate_closed"), p("gate_open")}, open ? 1 : 0, open ? TermKit.AMBER : TermKit.GREEN, gh);
        tip(GATE_X, SEG_Y, GATE_W, SEG_H, p("gate"), p("tip.gate"));
        TermKit.button(gr, font, x + RIGHTS_X, y + SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), TermKit.CYAN, true,
                in(mx, my, RIGHTS_X, SEG_Y + 1, 44, 12), false);
        tip(RIGHTS_X, SEG_Y + 1, 44, 12, Component.translatable("gui.nuclearsq.access.button"), Component.translatable("gui.nuclearsq.access.button.tip"));
        TermKit.rule(gr, x + 8, y + AnimalPenMenu.INV_Y - 8, W - 16, TermKit.FAINT);
        TermKit.scanlines(gr, x - 4, y - 4, W + 8, h + 8);
    }
}
