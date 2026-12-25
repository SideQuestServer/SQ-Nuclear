package com.sqc.nuclearsq.transport.client;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.network.DeviceControlPayload;
import com.sqc.nuclearsq.transport.FlowValveBlockEntity;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class FlowValveScreen extends TermScreen<DeviceMenu> {
    private static final int W = 346, H = 190;
    private static final int SW_Y = 28, SEG_H = 14, MODE_Y = 62, LIM_Y = 100, BTN_W = 32, VAL_W = 66, BTN_H = 14, FLOW_Y = 136;
    private static final int[] STEPS = {Integer.MIN_VALUE, -1000, -100, -10, 0, 10, 100, 1000, Integer.MAX_VALUE};
    private static final String[] STEP_LABELS = {"0", "-1k", "-100", "-10", "", "+10", "+100", "+1k", "max"};
    private static final String[] MODES = {"ignore", "opens", "closes", "analog"};

    private boolean editing;
    private String typed = "";

    public FlowValveScreen(DeviceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = H;
        this.titleLabelY = -100;
        this.inventoryLabelY = -100;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.flow_valve." + key, args);
    }

    private boolean in(double mx, double my, int rx, int ry, int rw, int rh) {
        return mx >= leftPos + rx && mx < leftPos + rx + rw && my >= topPos + ry && my < topPos + ry + rh;
    }

    private int limit() { return menu.i32(0); }

    private int btnX(int i) { return 8 + (i < 4 ? i * (BTN_W + 1) : i == 4 ? 4 * (BTN_W + 1) : 4 * (BTN_W + 1) + VAL_W + 1 + (i - 5) * (BTN_W + 1)); }

    private int btnW(int i) { return i == 4 ? VAL_W : BTN_W; }

    private static void send(int action, int value) {
        PacketDistributor.sendToServer(new DeviceControlPayload(action, value));
    }

    private void setLimit(long v) {
        send(DeviceControlPayload.VALVE_LIMIT, (int) Mth.clamp(v, 0, FlowValveBlockEntity.MAX_LIMIT));
    }

    private void commit() {
        if (editing && !typed.isEmpty()) setLimit(Long.parseLong(typed));
        editing = false;
        typed = "";
    }

    private int segment(double mx, int count) {
        return Mth.clamp((int) ((mx - leftPos - 8) * count / (W - 16)), 0, count - 1);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button != 0) return super.mouseClicked(mx, my, button);
        for (int i = 0; i < STEPS.length; i++) {
            if (!in(mx, my, btnX(i), LIM_Y, btnW(i), BTN_H)) continue;
            if (i == 4) {
                editing = true;
                typed = "";
            } else {
                editing = false;
                typed = "";
                int s = STEPS[i];
                setLimit(s == Integer.MIN_VALUE ? 0 : s == Integer.MAX_VALUE ? FlowValveBlockEntity.MAX_LIMIT : (long) limit() + s);
            }
            return true;
        }
        commit();
        if (in(mx, my, 8, SW_Y, W - 16, SEG_H)) {
            send(DeviceControlPayload.VALVE_OPEN, 1 - segment(mx, 2));
            return true;
        }
        if (in(mx, my, 8, MODE_Y, W - 16, SEG_H)) {
            send(DeviceControlPayload.VALVE_MODE, segment(mx, MODES.length));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy != 0 && in(mx, my, 8, LIM_Y, W - 16, BTN_H)) {
            setLimit((long) limit() + (sy > 0 ? 100 : -100) * (hasShiftDown() ? 10L : 1L));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (editing) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) commit();
            else if (key == GLFW.GLFW_KEY_ESCAPE) { editing = false; typed = ""; }
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (editing) {
            if (c >= '0' && c <= '9' && typed.length() < 6) typed = typed.equals("0") ? String.valueOf(c) : typed + c;
            return true;
        }
        return super.charTyped(c, mods);
    }

    private static String mb(int v) {
        return String.format(java.util.Locale.GERMANY, "%,d", v);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, bw = W - 16;
        int limit = limit(), allowed = menu.i32(2), flow = menu.i32(4), mode = Mth.clamp(menu.u(7), 0, MODES.length - 1), signal = menu.u(8);
        boolean on = menu.u(6) == 1, open = allowed > 0;
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.text(g, font, title, x + 8, y + 8, TermKit.GREEN);
        TermKit.right(g, font, t(open ? "state.open" : !on ? "state.closed" : limit == 0 ? "state.zero" : "state.held"), x + W - 8, y + 8, open ? TermKit.GREEN : TermKit.RED);
        TermKit.rule(g, x + 8, y + 20, bw, TermKit.DIM);

        TermKit.segments(g, font, x + 8, y + SW_Y, bw, SEG_H, new Component[] {t("open"), t("close")}, on ? 0 : 1, on ? TermKit.GREEN : TermKit.RED,
                in(mx, my, 8, SW_Y, bw, SEG_H) ? segment(mx, 2) : -1);
        TermKit.tip(x + 8, y + SW_Y, bw, SEG_H, t("switch"), t("switch.tip"));

        TermKit.text(g, font, t("redstone"), x + 8, y + MODE_Y - 11, TermKit.MID);
        TermKit.right(g, font, t("signal", signal), x + W - 8, y + MODE_Y - 11, signal > 0 ? TermKit.RED : TermKit.DIM);
        Component[] labels = new Component[MODES.length];
        for (int i = 0; i < MODES.length; i++) labels[i] = t("mode." + MODES[i]);
        TermKit.segments(g, font, x + 8, y + MODE_Y, bw, SEG_H, labels, mode, TermKit.CYAN, in(mx, my, 8, MODE_Y, bw, SEG_H) ? segment(mx, MODES.length) : -1);
        for (int i = 0; i < MODES.length; i++) TermKit.tip(x + 8 + i * bw / MODES.length, y + MODE_Y, bw / MODES.length, SEG_H, t("mode." + MODES[i]), t("mode." + MODES[i] + ".tip"));

        TermKit.text(g, font, t("limit"), x + 8, y + LIM_Y - 11, TermKit.MID);
        TermKit.right(g, font, t("limit.range", mb(FlowValveBlockEntity.MAX_LIMIT)), x + W - 8, y + LIM_Y - 11, TermKit.DIM);
        for (int i = 0; i < STEPS.length; i++) {
            int bx = x + btnX(i), w = btnW(i);
            if (i == 4) {
                String s = editing ? typed + ((System.currentTimeMillis() / 400) % 2 == 0 ? "_" : " ") : mb(limit);
                TermKit.frame(g, font, bx, y + LIM_Y, w, BTN_H, null, editing ? TermKit.AMBER : TermKit.GREEN);
                TermKit.right(g, font, Component.literal(s), bx + w - 3, y + LIM_Y + 3, editing ? TermKit.AMBER : TermKit.GREEN);
                TermKit.tip(bx, y + LIM_Y, w, BTN_H, t("limit"), t("limit.tip"));
            } else {
                TermKit.button(g, font, bx, y + LIM_Y, w, BTN_H, Component.literal(STEP_LABELS[i]), TermKit.VIOLET, true, in(mx, my, btnX(i), LIM_Y, w, BTN_H), false);
            }
        }

        TermKit.rule(g, x + 8, y + FLOW_Y - 10, bw, TermKit.DIM);
        TermKit.text(g, font, t("flow", mb(flow), mb(allowed)), x + 8, y + FLOW_Y, flow > 0 ? TermKit.CYAN : TermKit.DIM);
        Fluid f = BuiltInRegistries.FLUID.byId(menu.u(9));
        TermKit.right(g, font, f == Fluids.EMPTY ? t("empty") : new FluidStack(f, 1).getHoverName(), x + W - 8, y + FLOW_Y, f == Fluids.EMPTY ? TermKit.DIM : TermKit.GREEN);
        TermKit.bar(g, x + 8, y + FLOW_Y + 12, bw, 7, allowed > 0 ? Mth.clamp(flow / (float) allowed, 0f, 1f) : 0f, TermKit.GREEN);
        TermKit.tip(x + 8, y + FLOW_Y, bw, 20, t("flow.title"), t("flow.tip"));
        TermKit.prompt(g, font, x + 8, y + H - 24, t("hint.hand"), TermKit.DIM);
        TermKit.prompt(g, font, x + 8, y + H - 12, t("hint.wrench"), TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
    }
}
