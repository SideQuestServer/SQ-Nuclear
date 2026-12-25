package com.sqc.nuclearsq.lift.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.lift.LiftDriveBlockEntity;
import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class LiftScreen extends TermScreen<DeviceMenu> {
    private static final int W = 276, H = 214, ROW = 18, ROWS = 6, LIST_X = 58, LIST_Y = 28, SHAFT_Y = 30, SHAFT_H = 120, BAR_Y = 164, BTN_W = 42, SB = 12;
    private int scroll;
    private float knob = -1;
    private boolean drag;
    private double grab;

    public LiftScreen(DeviceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = H;
        this.titleLabelY = -100;
        this.inventoryLabelY = -100;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.lift." + key, args);
    }

    private int s(int i) {
        return (short) menu.u(i);
    }

    private int count() {
        return menu.u(2);
    }

    private int floorAtRow(int row) {
        int f = count() - scroll - row;
        return row < ROWS && f >= 1 ? f : -1;
    }

    private int rowAt(double mx, double my) {
        int lx = leftPos + LIST_X, rw = W - LIST_X - 8;
        if (mx < lx || mx >= lx + rw || my < topPos + LIST_Y) return -1;
        int row = (int) ((my - topPos - LIST_Y) / ROW);
        return floorAtRow(row);
    }

    private int speedButton(double mx, double my) {
        int by = topPos + BAR_Y;
        if (my < by || my >= by + SB) return 0;
        int minus = leftPos + 50, plus = minus + 16 + 120 + 2;
        if (mx >= minus && mx < minus + SB) return -1;
        if (mx >= plus && mx < plus + SB) return 1;
        return 0;
    }

    private int speedCell(double mx, double my) {
        int bx = leftPos + 66, by = topPos + BAR_Y;
        if (my < by || my >= by + SB || mx < bx || mx >= bx + 120) return 0;
        return (int) ((mx - bx) / 6) + 1;
    }

    private void sendSpeed(int v) {
        int c = Math.max(LiftDriveBlockEntity.MIN_SPEED, Math.min(LiftDriveBlockEntity.MAX_SPEED, v));
        PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.LIFT_GO, LiftDriveBlockEntity.SPEED_CODE + c));
    }

    private int floorY(int f, int n) {
        int step = n > 1 ? (SHAFT_H - 24) / (n - 1) : 0;
        return topPos + SHAFT_Y + SHAFT_H - 12 - (f - 1) * step;
    }

    private float homeY(int n, int at) {
        return at > 0 ? floorY(at, n) : floorY(1, n);
    }

    private int floorUnderKnob(int n) {
        int best = -1;
        float near = Math.min(4f, n > 1 ? (floorY(1, n) - floorY(2, n)) / 2f : 4f) + 0.01f;
        for (int f = 1; f <= n; f++) {
            float d = Math.abs(knob - floorY(f, n));
            if (d < near) {
                near = d;
                best = f;
            }
        }
        return best;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag) {
            int n = count();
            knob = (float) Math.max(floorY(n, n), Math.min(floorY(1, n), my - grab));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag && button == 0) {
            drag = false;
            int f = floorUnderKnob(count());
            if (f > 0 && f != menu.u(5) && menu.u(6) == 0) {
                PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.LIFT_GO, f - 1));
                knob = floorY(f, count());
            }
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int max = Math.max(0, count() - ROWS);
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(dy)));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button == 0 && count() > 0 && menu.u(6) == 0) {
            int kx = leftPos + 10 + 21;
            if (knob >= 0 && mx >= kx && mx < kx + 12 && my >= knob - 5 && my <= knob + 5) {
                drag = true;
                grab = my - knob;
                return true;
            }
        }
        if (button == 0) {
            int sp = speedButton(mx, my);
            if (sp != 0) {
                sendSpeed(menu.u(3) + sp * (hasShiftDown() ? 5 : 1));
                return true;
            }
            int cell = speedCell(mx, my);
            if (cell > 0) {
                sendSpeed(cell);
                return true;
            }
            int f = rowAt(mx, my);
            if (f > 0 && menu.u(5) != f && menu.u(6) == 0) {
                PacketDistributor.sendToServer(new DeviceControlPayload(DeviceControlPayload.LIFT_GO, f - 1));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, energy = menu.i32(0), n = count(), at = menu.u(5), problem = menu.u(4), speed = menu.u(3);
        boolean moving = menu.u(6) != 0;
        scroll = Math.max(0, Math.min(Math.max(0, n - ROWS), scroll));
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.text(g, font, title, x + 8, y + 7, TermKit.GREEN);
        Component state = moving ? t("state.moving_to", at) : switch (problem) {
            case 1 -> t("state.power");
            case 2 -> t("state.blocked");
            default -> at > 0 ? t("state.at", at) : t("state.idle");
        };
        int sc = moving ? TermKit.AMBER : problem == 0 ? TermKit.CYAN : problem == 1 ? TermKit.RED : TermKit.AMBER;
        int cw = TermKit.width(font, state) + 10;
        TermKit.fill(g, x + W - 8 - cw, y + 4, x + W - 8, y + 16, TermKit.FAINT);
        TermKit.frame(g, font, x + W - 8 - cw, y + 4, cw, 12, null, sc);
        TermKit.text(g, font, state, x + W - 8 - cw + 5, y + 6, sc);
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);
        shaft(g, x + 10, y + SHAFT_Y, n, at, moving);
        if (n == 0) TermKit.wrap(g, font, t("none"), x + LIST_X + 2, y + LIST_Y + 2, W - LIST_X - 12, 5, TermKit.DIM);
        int hover = rowAt(mx, my), rw = W - LIST_X - 8;
        for (int row = 0; row < ROWS; row++) {
            int f = floorAtRow(row);
            if (f < 0) break;
            int i = f - 1, rx = x + LIST_X, ry = y + LIST_Y + row * ROW;
            boolean here = f == at && !moving, target = f == at && moving;
            int c = here ? TermKit.CYAN : target ? TermKit.AMBER : TermKit.GREEN;
            TermKit.fill(g, rx, ry, rx + rw, ry + ROW - 2, here || target || hover == f ? TermKit.FAINT : TermKit.SCREEN);
            TermKit.frame(g, font, rx, ry, rw, ROW - 2, null, here || target ? c : TermKit.DIM);
            TermKit.fill(g, rx + 2, ry + 2, rx + 16, ry + ROW - 4, here || target ? c : TermKit.DIM);
            TermKit.center(g, font, Component.literal(String.valueOf(f)), rx + 9, ry + 4, TermKit.SCREEN);
            TermKit.text(g, font, t("stop", f), rx + 21, ry + 4, here ? TermKit.CYAN : TermKit.GREEN);
            TermKit.text(g, font, t("offset", sign(s(7 + i * 3)), sign(s(8 + i * 3)), sign(s(9 + i * 3))), rx + 70, ry + 4, TermKit.DIM);
            TermKit.button(g, font, rx + rw - BTN_W - 2, ry + 2, BTN_W, ROW - 6, here ? t("here") : target ? t("target") : t("go"), c, !here && !moving, hover == f, here || target);
        }
        if (n > ROWS) {
            int track = ROWS * ROW - 2, knob = Math.max(8, track * ROWS / n), top = (track - knob) * scroll / Math.max(1, n - ROWS);
            TermKit.fill(g, x + W - 6, y + LIST_Y, x + W - 5, y + LIST_Y + track, TermKit.DIM);
            TermKit.fill(g, x + W - 7, y + LIST_Y + top, x + W - 4, y + LIST_Y + top + knob, TermKit.MID);
        }
        int sp = speedButton(mx, my), cell = speedCell(mx, my);
        TermKit.text(g, font, t("tempo"), x + 10, y + BAR_Y + 2, TermKit.MID);
        TermKit.button(g, font, x + 50, y + BAR_Y, SB, SB, Component.literal("-"), TermKit.GREEN, speed > LiftDriveBlockEntity.MIN_SPEED, sp == -1, false);
        for (int k = 0; k < LiftDriveBlockEntity.MAX_SPEED; k++) {
            int cx = x + 66 + k * 6;
            TermKit.fill(g, cx, y + BAR_Y + 2, cx + 5, y + BAR_Y + 10, k < speed ? TermKit.GREEN : cell == k + 1 ? TermKit.DIM : TermKit.FAINT);
        }
        TermKit.button(g, font, x + 50 + 16 + 120 + 2, y + BAR_Y, SB, SB, Component.literal("+"), TermKit.GREEN, speed < LiftDriveBlockEntity.MAX_SPEED, sp == 1, false);
        TermKit.text(g, font, t("speed", speed), x + 50 + 16 + 120 + 18, y + BAR_Y + 2, TermKit.GREEN);
        TermKit.text(g, font, t("power"), x + 10, y + BAR_Y + 19, TermKit.MID);
        TermKit.bar(g, x + 50, y + BAR_Y + 20, 150, 6, energy / (float) LiftDriveBlockEntity.BUFFER, TermKit.CYAN);
        TermKit.text(g, font, t("energy_short", short_(energy), short_(LiftDriveBlockEntity.BUFFER)), x + 206, y + BAR_Y + 19, TermKit.MID);
        TermKit.prompt(g, font, x + 8, y + H - 13, t("hint"), TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
    }

    private void shaft(GuiGraphics g, int sx, int sy, int n, int at, boolean moving) {
        TermKit.frame(g, font, sx, sy, 40, SHAFT_H, null, TermKit.DIM);
        if (n == 0) return;
        TermKit.fill(g, sx + 26, sy + 6, sx + 27, sy + SHAFT_H - 6, TermKit.MID);
        TermKit.fill(g, sx + 27, sy + 6, sx + 28, sy + SHAFT_H - 6, TermKit.DIM);
        float home = homeY(n, at);
        if (knob < 0) knob = home;
        if (!drag) knob += (home - knob) * 0.06f;
        if (!drag && Math.abs(home - knob) < 0.3f) knob = home;
        int over = drag ? floorUnderKnob(n) : -1;
        for (int f = 1; f <= n; f++) {
            int fy = floorY(f, n) - topPos;
            int c = f == over ? TermKit.GREEN : f == at ? (moving ? TermKit.AMBER : TermKit.CYAN) : TermKit.MID;
            TermKit.fill(g, sx + 22, sy - SHAFT_Y + fy - 2, sx + 32, sy - SHAFT_Y + fy + 3, c);
            TermKit.fill(g, sx + 23, sy - SHAFT_Y + fy - 1, sx + 31, sy - SHAFT_Y + fy + 2, f == over ? TermKit.FAINT : TermKit.SCREEN);
            if (n <= 8 || f % 2 == 1 || f == at || f == over)
                TermKit.text(g, font, Component.literal(String.valueOf(f)), sx + 5, sy - SHAFT_Y + fy - 3, c);
        }
        int ky = Math.round(knob) - topPos - SHAFT_Y + sy;
        boolean blink = !moving || (System.currentTimeMillis() / 300) % 2 == 0;
        if (blink) {
            int kc = drag ? TermKit.GREEN : moving ? TermKit.AMBER : TermKit.GREEN;
            TermKit.fill(g, sx + 20, ky - 5, sx + 34, ky + 6, kc);
            TermKit.fill(g, sx + 22, ky - 3, sx + 32, ky + 4, TermKit.SCREEN);
            TermKit.fill(g, sx + 24, ky, sx + 30, ky + 1, kc);
        }
    }

    private static String short_(int v) {
        if (v >= 1_000_000) return (v % 1_000_000 == 0 ? String.valueOf(v / 1_000_000) : String.format("%.1f", v / 1_000_000f)) + "M";
        if (v >= 1000) return v / 1000 + "k";
        return String.valueOf(v);
    }

    private static String sign(int v) {
        return v > 0 ? "+" + v : String.valueOf(v);
    }
}
