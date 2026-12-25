package com.sqc.nuclearsq.transport.client;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.network.DeviceControlPayload;
import com.sqc.nuclearsq.transport.PowerSplitterBlockEntity;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class PowerSplitterScreen extends TermScreen<DeviceMenu> {
    private static final int W = 346, H = 214;
    private static final Direction[] ROWS = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private static final String[] MODES = {"in", "out", "off"};
    private static final int ROW_Y = 30, ROW_H = 15, SEG_X = 62, SEG_W = 200, SEG_H = 13;
    private static final int LIM_Y = 136, BTN_W = 32, VAL_W = 66, BTN_H = 14;
    private static final int[] STEPS = {Integer.MIN_VALUE, -10000, -1000, -100, 0, 100, 1000, 10000, Integer.MAX_VALUE};
    private static final String[] STEP_LABELS = {"0", "-10k", "-1000", "-100", "", "+100", "+1000", "+10k", "max"};
    private static final int DIST_Y = 166;

    private boolean editing;
    private String typed = "";

    public PowerSplitterScreen(DeviceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = H;
        this.titleLabelY = -100;
        this.inventoryLabelY = -100;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.split." + key, args);
    }

    private boolean in(double mx, double my, int rx, int ry, int rw, int rh) {
        return mx >= leftPos + rx && mx < leftPos + rx + rw && my >= topPos + ry && my < topPos + ry + rh;
    }

    private int limit() { return menu.i32(0); }

    private int mode(Direction d) { return (menu.u(7) >> (2 * d.get3DDataValue())) & 3; }

    private int btnX(int i) { return 8 + (i < 4 ? i * (BTN_W + 1) : i == 4 ? 4 * (BTN_W + 1) : 4 * (BTN_W + 1) + VAL_W + 1 + (i - 5) * (BTN_W + 1)); }

    private int btnW(int i) { return i == 4 ? VAL_W : BTN_W; }

    private static void send(int action, int value) {
        PacketDistributor.sendToServer(new DeviceControlPayload(action, value));
    }

    private void setLimit(long v) {
        send(DeviceControlPayload.SPLIT_LIMIT, (int) Mth.clamp(v, 0, PowerSplitterBlockEntity.MAX_LIMIT));
    }

    private void commit() {
        if (editing && !typed.isEmpty()) setLimit(Long.parseLong(typed));
        editing = false;
        typed = "";
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button != 0) return super.mouseClicked(mx, my, button);
        for (int r = 0; r < ROWS.length; r++) {
            int y = ROW_Y + r * ROW_H;
            if (in(mx, my, SEG_X, y, SEG_W, SEG_H)) {
                int m = (int) ((mx - leftPos - SEG_X) * 3 / SEG_W);
                send(DeviceControlPayload.SPLIT_SIDE, ROWS[r].get3DDataValue() * 3 + Mth.clamp(m, 0, 2));
                return true;
            }
        }
        for (int i = 0; i < STEPS.length; i++) {
            if (!in(mx, my, btnX(i), LIM_Y, btnW(i), BTN_H)) continue;
            if (i == 4) {
                editing = true;
                typed = "";
            } else {
                commit();
                int s = STEPS[i];
                setLimit(s == Integer.MIN_VALUE ? 0 : s == Integer.MAX_VALUE ? PowerSplitterBlockEntity.MAX_LIMIT : (long) limit() + s);
            }
            return true;
        }
        if (editing) commit();
        if (in(mx, my, 8, DIST_Y, W - 16, SEG_H)) {
            send(DeviceControlPayload.SPLIT_ORDER, mx - leftPos - 8 >= (W - 16) / 2.0 ? 1 : 0);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy != 0 && in(mx, my, 8, LIM_Y, W - 16, BTN_H)) {
            setLimit((long) limit() + (sy > 0 ? 1000 : -1000) * (hasShiftDown() ? 10L : 1L));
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
            if (c >= '0' && c <= '9' && typed.length() < 7) typed = typed.equals("0") ? String.valueOf(c) : typed + c;
            return true;
        }
        return super.charTyped(c, mods);
    }

    private static String fe(int v) {
        return String.format(java.util.Locale.GERMANY, "%,d", v);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.text(g, font, title, x + 8, y + 8, TermKit.GREEN);
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);

        Component[] labels = {t("mode.in"), t("mode.out"), t("mode.off")};
        int[] colors = {TermKit.CYAN, TermKit.GREEN, TermKit.RED};
        for (int r = 0; r < ROWS.length; r++) {
            Direction d = ROWS[r];
            int ry = ROW_Y + r * ROW_H, m = mode(d), flow = menu.i32(10 + 2 * d.get3DDataValue());
            TermKit.text(g, font, t("side." + d.getSerializedName()), x + 8, y + ry + 3, TermKit.MID);
            int hv = in(mx, my, SEG_X, ry, SEG_W, SEG_H) ? Mth.clamp((int) ((mx - x - SEG_X) * 3 / SEG_W), 0, 2) : -1;
            TermKit.segments(g, font, x + SEG_X, y + ry, SEG_W, SEG_H, labels, m, colors[m], hv);
            TermKit.right(g, font, Component.literal(m == 1 ? fe(flow) + " FE/t" : "-"), x + W - 8, y + ry + 3, flow > 0 ? TermKit.GREEN : TermKit.DIM);
            TermKit.tip(x + SEG_X, y + ry, SEG_W, SEG_H, t("side." + d.getSerializedName()), t("mode." + MODES[m] + ".tip"));
        }

        TermKit.text(g, font, t("limit"), x + 8, y + LIM_Y - 10, TermKit.MID);
        for (int i = 0; i < STEPS.length; i++) {
            int bx = x + btnX(i), bw = btnW(i);
            boolean hv = in(mx, my, btnX(i), LIM_Y, bw, BTN_H);
            if (i == 4) {
                String s = editing ? typed + ((System.currentTimeMillis() / 400) % 2 == 0 ? "_" : " ") : fe(limit());
                TermKit.frame(g, font, bx, y + LIM_Y, bw, BTN_H, null, editing ? TermKit.AMBER : TermKit.GREEN);
                TermKit.right(g, font, Component.literal(s), bx + bw - 3, y + LIM_Y + 3, editing ? TermKit.AMBER : TermKit.GREEN);
                TermKit.tip(bx, y + LIM_Y, bw, BTN_H, t("limit"), t("limit.tip"));
            } else {
                TermKit.button(g, font, bx, y + LIM_Y, bw, BTN_H, Component.literal(STEP_LABELS[i]), TermKit.VIOLET, true, hv, false);
            }
        }
        TermKit.text(g, font, t("limit.range", fe(PowerSplitterBlockEntity.MAX_LIMIT)), x + 8, y + LIM_Y + 17, TermKit.DIM);

        boolean ordered = menu.u(6) == 1;
        int dh = in(mx, my, 8, DIST_Y, W - 16, SEG_H) ? (mx - x - 8 >= (W - 16) / 2.0 ? 1 : 0) : -1;
        TermKit.segments(g, font, x + 8, y + DIST_Y, W - 16, SEG_H, new Component[] {t("even"), t("ordered")}, ordered ? 1 : 0, TermKit.CYAN, dh);
        TermKit.tip(x + 8, y + DIST_Y, W - 16, SEG_H, t("dist"), t("even.tip"), t("ordered.tip"));

        int moved = menu.i32(4), lim = limit(), stored = menu.i32(2);
        TermKit.text(g, font, t("flow", fe(moved), fe(lim)), x + 8, y + DIST_Y + 18, moved > 0 ? TermKit.CYAN : TermKit.DIM);
        TermKit.bar(g, x + 8, y + DIST_Y + 29, W - 16, 5, lim > 0 ? Mth.clamp(moved / (float) lim, 0f, 1f) : 0f, TermKit.GREEN);
        TermKit.tip(x + 8, y + DIST_Y + 18, W - 16, 16, t("buffer"), Component.literal(fe(stored) + " FE"));
        TermKit.prompt(g, font, x + 8, y + H - 12, t("hint"), TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
    }
}
