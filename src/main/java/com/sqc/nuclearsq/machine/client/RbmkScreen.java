package com.sqc.nuclearsq.machine.client;

import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkMenu;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class RbmkScreen extends TermScreen<DeviceMenu> {
    private static final int W = 336, H = 262;
    private static final int GREEN = TermKit.GREEN, MID = TermKit.MID, DIM = TermKit.DIM, FAINT = TermKit.FAINT;
    private static final int AMBER = TermKit.AMBER, RED = TermKit.RED, CYAN = TermKit.CYAN;
    private static final int CELL = 9, MAP_X = 8, MAP_Y = 28, ZOOM_MAX = 24;
    private static final int COL_X = 154, COL_W = 84, COL_DX = 90, ROW_Y = 28, ROW_DY = 22;
    private static final int CTRL_Y = 176;
    private static final int ST_X = 8, ST_W = 100, BTN_H = 18;
    private static final int AZ_X = 114, AZ_W = 62;
    private static final int AU_X = 182, AU_W = 146;
    private static final int RB_X = 8, RB_Y = 214, RB_W = 200;
    private static final int PT_X = 214, PT_W = 114;

    private int zoom;
    private double panX, panY;
    private double pressX, pressY;
    private boolean dragging, moved;

    public RbmkScreen(DeviceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = H;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.rbmk." + key, args);
    }

    private static void send(int action, int value) {
        PacketDistributor.sendToServer(new DeviceControlPayload(action, value));
    }

    private boolean in(double mx, double my, int rx, int ry, int rw, int rh) {
        return mx >= leftPos + rx && mx < leftPos + rx + rw && my >= topPos + ry && my < topPos + ry + rh;
    }

    private int seg(double mx, int rx, int rw, int n) {
        return Mth.clamp((int) (mx - leftPos - rx) * n / rw, 0, n - 1);
    }

    private void tip(int rx, int ry, int rw, int rh, Component... lines) {
        TermKit.tip(leftPos + rx, topPos + ry, rw, rh, lines);
    }

    private int v(int i) {
        return menu.u(i);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (TermKit.styleClick(mx, my)) return true;
        if (in(mx, my, ST_X, CTRL_Y, ST_W, BTN_H)) {
            send(seg(mx, ST_X, ST_W, 2) == 0 ? RbmkMenu.START : RbmkMenu.STOP, 0);
            return true;
        }
        if (in(mx, my, AZ_X, CTRL_Y, AZ_W, BTN_H)) {
            send(RbmkMenu.AZ5, 0);
            return true;
        }
        if (in(mx, my, AU_X, CTRL_Y, AU_W, BTN_H)) {
            send(RbmkMenu.AUTO, seg(mx, AU_X, AU_W, 2));
            return true;
        }
        if (in(mx, my, RB_X, RB_Y, RB_W, BTN_H)) {
            int cur = v(4);
            int nv = switch (seg(mx, RB_X, RB_W, 4)) {
                case 0 -> 0;
                case 1 -> cur - 5;
                case 2 -> cur + 5;
                default -> 100;
            };
            send(RbmkMenu.RODS, Mth.clamp(nv, 0, 100));
            return true;
        }
        if (in(mx, my, PT_X, RB_Y, PT_W, BTN_H)) {
            int s = seg(mx, PT_X, PT_W, 3);
            if (s != 1) send(RbmkMenu.TARGET, Mth.clamp(v(7) + (s == 0 ? -5 : 5), 0, 120));
            return true;
        }
        if (inMap(mx, my)) {
            dragging = true;
            moved = false;
            pressX = mx;
            pressY = my;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        moved |= Math.abs(mx - pressX) + Math.abs(my - pressY) > 3;
        if (moved) pan(panX + dx, panY + dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            int i = moved ? -1 : shaft(pressX, pressY);
            if (i >= 0) send(RbmkMenu.MARK, i * 2 + (hasShiftDown() ? 1 : 0));
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0 || !inMap(mx, my)) return super.mouseScrolled(mx, my, sx, sy);
        int old = cell();
        zoom = Mth.clamp(sy > 0 ? old + Math.max(1, old / 4) : old - Math.max(1, old / 5), base(), ZOOM_MAX);
        double px = mx - leftPos - MAP_X, py = my - topPos - MAP_Y, k = (double) zoom / old;
        pan(px - (px - panX) * k, py - (py - panY) * k);
        return true;
    }

    private int base() {
        return CELL * RbmkCore.SMALL.SIDE / lay().SIDE;
    }

    private int cell() {
        return Math.max(base(), zoom);
    }

    private boolean inMap(double mx, double my) {
        int size = lay().SIDE * base();
        return in(mx, my, MAP_X, MAP_Y, size, size);
    }

    private int shaft(double mx, double my) {
        RbmkCore.Layout L = lay();
        int col = Mth.floor((mx - leftPos - MAP_X - Mth.floor(panX)) / cell()), row = Mth.floor((my - topPos - MAP_Y - Mth.floor(panY)) / cell());
        return L.index(L.HALF - col, L.HALF - row);
    }

    private void pan(double x, double y) {
        int min = lay().SIDE * (base() - cell());
        panX = Mth.clamp(x, min, 0);
        panY = Mth.clamp(y, min, 0);
    }

    public static int heatColor(float c) {
        float f = Mth.clamp(c / RbmkCore.RUPTURE, 0f, 1f);
        int r, g, b;
        if (f < 0.35f) {
            float k = f / 0.35f;
            r = (int) (40 + 40 * k);
            g = (int) (200 + 55 * k);
            b = (int) (90 - 60 * k);
        } else if (f < 0.7f) {
            float k = (f - 0.35f) / 0.35f;
            r = (int) (80 + 175 * k);
            g = (int) (255 - 40 * k);
            b = 30;
        } else {
            float k = (f - 0.7f) / 0.3f;
            r = 255;
            g = (int) (215 - 170 * k);
            b = (int) (30 + 20 * k);
        }
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private RbmkCore.Layout lay() {
        return menu.kind == DeviceMenu.RBMK_LARGE ? RbmkCore.LARGE : menu.kind == DeviceMenu.RBMK_MEDIUM ? RbmkCore.MEDIUM : RbmkCore.SMALL;
    }

    private void map(GuiGraphics g, int mx, int my, long time) {
        RbmkCore.Layout L = lay();
        int CELL = cell();
        int x0 = leftPos + MAP_X, y0 = topPos + MAP_Y, size = L.SIDE * base();
        int ox = x0 + Mth.floor(panX), oy = y0 + Mth.floor(panY);
        boolean over = inMap(mx, my);
        TermKit.fill(g, x0 - 2, y0 - 2, x0 + size + 2, y0 + size + 2, FAINT);
        g.enableScissor(x0 - 1, y0 - 1, x0 + size + 1, y0 + size + 1);
        for (int i = 0; i < L.N; i++) {
            int p = v(RbmkMenu.MAP + i);
            int type = p & 7;
            boolean fuel = (p >> 3 & 1) == 1;
            float temp = (p >> 4 & 63) * 25f;
            int rod = (p >> 10 & 15) * 10;
            int col = L.HALF - L.DX[i], row = L.HALF - L.DZ[i];
            int cx = ox + col * CELL, cy = oy + row * CELL;
            if (cx + CELL <= x0 || cx >= x0 + size || cy + CELL <= y0 || cy >= y0 + size) continue;
            int c = switch (type) {
                case RbmkCore.GRAPHITE -> 0xFF3A3F44;
                case RbmkCore.FUEL -> fuel ? heatColor(temp) : 0xFFB8C0C4;
                case RbmkCore.CONTROL -> 0xFFF2D23C;
                case RbmkCore.SCRAM -> 0xFFE0443A;
                case RbmkCore.SENSOR -> 0xFF4A8CE8;
                case RbmkCore.BROKEN -> (time / 10) % 2 == 0 ? 0xFFFF40FF : 0xFF300030;
                default -> 0xFF101412;
            };
            g.fill(cx, cy, cx + CELL - (CELL >= 4 ? 1 : 0), cy + CELL - (CELL >= 4 ? 1 : 0), c);
            if (type == RbmkCore.EMPTY && CELL >= 4) g.fill(cx + 1, cy + 1, cx + CELL - 2, cy + CELL - 2, 0xFF050807);
            if ((type == RbmkCore.CONTROL || type == RbmkCore.SCRAM) && CELL >= 4) {
                int h = Math.round((CELL - 3) * rod / 100f), m = CELL / 3;
                g.fill(cx + m, cy + 1, cx + CELL - 1 - m, cy + 1 + h, 0xFFFFFFFF);
            }
            if (over && mx >= cx && mx < cx + CELL && my >= cy && my < cy + CELL) {
                g.fill(cx - 1, cy - 1, cx + CELL, cy, 0xFFFFFFFF);
                g.fill(cx - 1, cy + CELL - 1, cx + CELL, cy + CELL, 0xFFFFFFFF);
                Component kind = t("type." + type);
                Component line2 = type == RbmkCore.FUEL ? t(fuel ? "tip.fuel" : "tip.nofuel", Math.round(temp))
                        : type == RbmkCore.CONTROL || type == RbmkCore.SCRAM ? t("tip.rod", rod, Math.round(temp))
                        : type == RbmkCore.EMPTY ? t("tip.empty") : t("tip.temp", Math.round(temp));
                tip(cx - leftPos, cy - topPos, CELL, CELL, t("tip.shaft", L.DX[i], L.DZ[i], kind), line2, t("tip.mark"), t("tip.zoom"));
            }
        }
        for (int i = 0; i < L.N; i++) {
            if ((v(RbmkMenu.MAP + i) >> 14 & 1) == 0) continue;
            int s = CELL + (CELL >= 4 ? 1 : 2);
            g.renderOutline(ox + (L.HALF - L.DX[i]) * CELL - 1, oy + (L.HALF - L.DZ[i]) * CELL - 1, s, s, 0xFFFFE24A);
        }
        g.disableScissor();
        TermKit.center(g, font, t("map.back"), x0 + size / 2, y0 + size + 4, DIM);
    }

    private void stat(GuiGraphics g, int c, int r, Component label, String value, float frac, int color, Component... tip) {
        int x = COL_X + c * COL_DX, y = ROW_Y + r * ROW_DY;
        TermKit.field(g, font, leftPos + x, topPos + y, COL_W, label, Component.literal(value), color);
        TermKit.bar(g, leftPos + x, topPos + y + 11, COL_W, 6, frac, color);
        if (tip.length > 0) tip(x, y - 1, COL_W, 19, tip);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        long time = minecraft == null || minecraft.level == null ? 0 : minecraft.level.getGameTime();
        boolean linked = v(0) == 1;
        int state = v(1);
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        String sk = !linked ? "head.unlinked" : switch (state) {
            case RbmkCore.DESTROYED -> "head.destroyed";
            case RbmkCore.AZ5 -> "head.az5";
            case RbmkCore.RUNNING -> "head.running";
            case RbmkCore.INCOMPLETE -> "head.incomplete";
            case RbmkCore.NO_FUEL -> "head.nofuel";
            default -> "head.standby";
        };
        int sc = !linked || state == RbmkCore.DESTROYED || state == RbmkCore.AZ5 ? RED : state == RbmkCore.RUNNING ? GREEN : AMBER;
        TermKit.headBadge(g, font, title, t(sk, lay().N - v(15)), x + 8, y + 8, W - 16, sc);
        TermKit.rule(g, x + 8, y + 20, W - 16, DIM);
        map(g, mx, my, time);

        int level = v(2), maxT = v(9), avgT = v(8), steam = v(10), water = v(11), xe = v(12), voidP = v(13);
        int react = v(14) - 32768, fe = menu.i32(17), fuelCh = Math.max(1, v(21));
        stat(g, 0, 0, t("level"), level + "%", level / 120f, level > 110 ? RED : level > 0 ? GREEN : DIM, t("level"), t("tip.level"));
        stat(g, 1, 0, t("power"), fe >= 1000000 ? String.format("%.2fM", fe / 1e6f) : fe >= 1000 ? String.format("%.1fk", fe / 1e3f) : String.valueOf(fe),
                fe / (fuelCh * 10000f), fe > 0 ? GREEN : DIM, t("power"), t("tip.power"));
        stat(g, 0, 1, t("reactivity"), react + " pcm", Mth.clamp(0.5f + react / 2000f, 0f, 1f), react > 50 ? AMBER : react < -50 ? CYAN : GREEN,
                t("reactivity"), t("tip.reactivity"), t("tip.reactivity2"));
        stat(g, 1, 1, t("xenon"), xe + "%", xe / 120f, xe > 60 ? AMBER : MID, t("xenon"), t("tip.xenon"));
        stat(g, 0, 2, t("max_temp"), maxT + "°C", maxT / RbmkCore.RUPTURE, maxT >= 800 ? RED : maxT >= 500 ? AMBER : GREEN, t("max_temp"), t("tip.max_temp"));
        stat(g, 1, 2, t("avg_temp"), avgT + "°C", avgT / RbmkCore.LID, avgT >= 1000 ? RED : avgT >= 500 ? AMBER : GREEN, t("avg_temp"), t("tip.avg_temp"));
        stat(g, 0, 3, t("steam"), steam + " mB/t", Math.min(1f, steam / 5120f), steam > 0 ? CYAN : DIM, t("steam"), t("tip.steam"));
        stat(g, 1, 3, t("feedwater"), water + "%", water / 100f, water < 50 ? RED : water < 95 ? AMBER : CYAN, t("feedwater"), t("tip.feedwater"));
        stat(g, 0, 4, t("void"), voidP + "%", voidP / 100f, voidP > 20 ? RED : MID, t("void"), t("tip.void"));
        stat(g, 1, 4, t("shafts"), v(15) + "/" + lay().N, v(15) / (float) lay().N, v(15) < lay().N ? AMBER : GREEN, t("shafts"), t("tip.shafts", v(16)));
        stat(g, 0, 5, t("rods"), v(3) + "%", v(3) / 100f, AMBER, t("rods"), t("tip.rods"));
        stat(g, 1, 5, t("scram_rods"), v(5) + "%", v(5) / 100f, RED, t("scram_rods"), t("tip.scram_rods"));

        TermKit.rule(g, x + 8, y + CTRL_Y - 8, W - 16, DIM);
        boolean started = v(19) == 1;
        int hs = in(mx, my, ST_X, CTRL_Y, ST_W, BTN_H) ? seg(mx, ST_X, ST_W, 2) : -1;
        TermKit.segments(g, font, x + ST_X, y + CTRL_Y, ST_W, BTN_H, new Component[] {t("btn.start"), t("btn.stop")}, started ? 0 : 1, started ? GREEN : AMBER, hs);
        tip(ST_X, CTRL_Y, ST_W / 2, BTN_H, t("btn.start"), t("tip.start"), t("tip.start2"));
        tip(ST_X + ST_W / 2, CTRL_Y, ST_W / 2, BTN_H, t("btn.stop"), t("tip.stop"));
        TermKit.button(g, font, x + AZ_X, y + CTRL_Y, AZ_W, BTN_H, t("btn.az5"), RED, true, in(mx, my, AZ_X, CTRL_Y, AZ_W, BTN_H), state == RbmkCore.AZ5);
        tip(AZ_X, CTRL_Y, AZ_W, BTN_H, t("btn.az5"), t("tip.az5"), t("tip.az5_2"));
        boolean auto = v(6) == 1;
        int ha = in(mx, my, AU_X, CTRL_Y, AU_W, BTN_H) ? seg(mx, AU_X, AU_W, 2) : -1;
        TermKit.segments(g, font, x + AU_X, y + CTRL_Y, AU_W, BTN_H, new Component[] {t("btn.manual"), t("btn.auto")}, auto ? 1 : 0, auto ? GREEN : AMBER, ha);
        tip(AU_X, CTRL_Y, AU_W, BTN_H, t("btn.auto"), t("tip.auto"), t("tip.auto2"));

        TermKit.text(g, font, t("rod_target", v(4)), x + RB_X, y + RB_Y - 12, MID);
        int hr = in(mx, my, RB_X, RB_Y, RB_W, BTN_H) ? seg(mx, RB_X, RB_W, 4) : -1;
        TermKit.segments(g, font, x + RB_X, y + RB_Y, RB_W, BTN_H, new Component[] {t("btn.out"), Component.literal("-5"), Component.literal("+5"), t("btn.in")},
                -1, AMBER, hr);
        tip(RB_X, RB_Y, RB_W, BTN_H, t("rod_target", v(4)), t("tip.rod_target"), t("tip.rod_target2"));
        TermKit.text(g, font, t("power_target"), x + PT_X, y + RB_Y - 12, MID);
        int hp = in(mx, my, PT_X, RB_Y, PT_W, BTN_H) ? seg(mx, PT_X, PT_W, 3) : -1;
        TermKit.segments(g, font, x + PT_X, y + RB_Y, PT_W, BTN_H, new Component[] {Component.literal("-5"), Component.literal(v(7) + "%"), Component.literal("+5")},
                -1, GREEN, hp == 1 ? -1 : hp);
        tip(PT_X, RB_Y, PT_W, BTN_H, t("power_target"), t("tip.power_target"));

        TermKit.prompt(g, font, x + 8, y + H - 12, t("hint"), DIM);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
    }
}
