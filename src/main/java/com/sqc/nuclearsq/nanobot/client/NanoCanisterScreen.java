package com.sqc.nuclearsq.nanobot.client;

import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.nanobot.GadgetData;
import com.sqc.nuclearsq.nanobot.NanoCanisterItem;
import com.sqc.nuclearsq.nanobot.NanoCanisterMenu;
import com.sqc.nuclearsq.nanobot.NanoControlPayload;
import com.sqc.nuclearsq.nanobot.NanoGadget;
import com.sqc.nuclearsq.nanobot.NanoPort;
import com.sqc.nuclearsq.nanobot.NanoSettings;
import com.sqc.nuclearsq.nanobot.NanoTask;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class NanoCanisterScreen extends AbstractContainerScreen<NanoCanisterMenu> {
    private static final int W = 324;
    private static final int TAB_X = 6, TAB_Y = 24, TAB_W = 148, TAB_H = 12;
    private static final int L_X = 10, L_W = 140;
    private static final int TASK_Y = 50, TASK_W = 69, TASK_H = 12, TASK_STEP = 13, TASK_COL = 71;
    private static final int RANGE_Y = 114, MINUS_X = 10, PLUS_X = 134, PM_W = 16;
    private static final int START_Y = 139, START_H = 14;
    private static final int G_Y = 50, R1 = 89, R2 = 103, R3 = 117, GO_Y = 142, PORT_Y = 156, H2 = 69;
    private static final int[] PHASE_COLORS = {TermKit.MID, TermKit.CYAN, TermKit.CYAN, TermKit.GREEN, TermKit.AMBER, TermKit.AMBER};
    private static final Component UNDO = Component.literal("↶"), REDO = Component.literal("↷");
    private boolean gadgetTab;

    public NanoCanisterScreen(NanoCanisterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = 250;
        this.titleLabelY = 10000;
        this.inventoryLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        gadgetTab = NanoTask.byOrdinal(menu.data(NanoCanisterMenu.D_TASK)).gadget() || NanoCanisterItem.task(menu.canister()).gadget();
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    private static Component k(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.nanobots." + key, args);
    }

    private void tip(int rx, int ry, int rw, int rh, Component head, String key, Object... args) {
        TermKit.tip(leftPos + rx, topPos + ry, rw, rh, head, k("tip." + key, args));
    }

    private int seg(double mx, double my, int rx, int ry, int rw, int rh, int n) {
        return in(mx, my, rx, ry, rw, rh) ? Mth.clamp((int) (mx - leftPos - rx) * n / rw, 0, n - 1) : -1;
    }

    private static int taskX(int i) {
        return L_X + (i % 2) * TASK_COL;
    }

    private static int taskY(int i) {
        return TASK_Y + (i / 2) * TASK_STEP;
    }

    private int hoveredTask(double mx, double my) {
        if (!gadgetTab) {
            for (int i = 0; i < NanoTask.autoCount(); i++) if (in(mx, my, taskX(i), taskY(i), TASK_W, TASK_H)) return i;
            return -1;
        }
        int a = seg(mx, my, L_X, G_Y, L_W, 12, 3), b = seg(mx, my, L_X, G_Y + 14, L_W, 12, 2);
        return a >= 0 ? NanoTask.autoCount() + a : b >= 0 ? NanoTask.autoCount() + 3 + b : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        if ((hoveredSlot != null && hoveredSlot.hasItem()) || !TermKit.renderTip(g, font, mx, my)) renderTooltip(g, mx, my);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        NanoTask[] tasks = NanoTask.values();
        int current = menu.data(NanoCanisterMenu.D_TASK) % tasks.length;
        NanoTask cur = tasks[current];
        boolean running = menu.data(NanoCanisterMenu.D_RUNNING) == 1;
        int phase = menu.data(NanoCanisterMenu.D_PHASE);
        int progress = menu.data(NanoCanisterMenu.D_PROGRESS) - 1;
        ItemStack can = menu.canister();
        GadgetData gd = NanoGadget.data(can);

        TermKit.monitor(g, x - 4, y - 4, W + 8, imageHeight + 8);
        TermKit.headBadge(g, font, Component.translatable("gui.nuclearsq.nanobots.title"), k("phase." + Mth.clamp(phase, 0, 5)),
                x + 8, y + 8, W - 16, PHASE_COLORS[Mth.clamp(phase, 0, 5)]);
        tip(W - 110, 4, 102, 14, k("status.phase"), "phase");
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);

        TermKit.segments(g, font, x + TAB_X, y + TAB_Y, TAB_W, TAB_H, new Component[] {k("tab.near"), k("tab.area")}, gadgetTab ? 1 : 0, gadgetTab ? TermKit.AMBER : TermKit.GREEN,
                seg(mx, my, TAB_X, TAB_Y, TAB_W, TAB_H, 2));
        tip(TAB_X, TAB_Y, TAB_W / 2, TAB_H, k("tab.near"), "tab.tasks");
        tip(TAB_X + TAB_W / 2, TAB_Y, TAB_W / 2, TAB_H, k("tab.area"), "tab.gadget");
        TermKit.frame(g, font, x + 6, y + 37, 148, 128, null, gadgetTab ? TermKit.AMBER : TermKit.MID);

        if (!gadgetTab) nearPanel(g, mx, my, x, y, current, running);
        else gadgetPanel(g, mx, my, x, y, current, cur, gd, can);

        TermKit.field(g, font, x + 160, y + 26, 158, k("status.task"), cur.label(), running ? TermKit.GREEN : TermKit.MID);
        int tw = 50;
        TermKit.tile(g, font, x + 160, y + 38, tw, 32, k("status.phase"), k("phase." + Mth.clamp(phase, 0, 5)), running ? TermKit.CYAN : TermKit.MID, -1);
        TermKit.tile(g, font, x + 214, y + 38, tw, 32, k("status.bots"),
                Component.literal(menu.data(NanoCanisterMenu.D_BOTS) + " x" + String.format("%.1f", menu.data(NanoCanisterMenu.D_SPEED) / 10.0)), TermKit.GREEN, -1);
        int cargo = menu.data(NanoCanisterMenu.D_CARGO);
        TermKit.tile(g, font, x + 268, y + 38, tw, 32, k("status.cargo"), Component.literal(String.valueOf(cargo)), cargo > 0 ? TermKit.AMBER : TermKit.MID, -1);
        tip(160, 38, tw, 32, k("status.phase"), "phase");
        tip(214, 38, tw, 32, k("status.bots"), "bots");
        tip(268, 38, tw, 32, k("status.cargo"), "cargo");
        TermKit.bar(g, x + 160, y + 73, 158, 5, progress < 0 ? 0f : progress / 100f, progress > 0 ? TermKit.AMBER : TermKit.DIM);
        tip(160, 72, 158, 7, k("progress"), "progress");

        int ht = hoveredTask(mx, my);
        NanoTask shown = ht >= 0 ? tasks[ht] : cur;
        TermKit.frame(g, font, x + 160, y + 82, 158, 34, k("desc.title"), TermKit.CYAN);
        TermKit.wrap(g, font, NanoWheelScreen.desc(shown), x + 166, y + 89, 146, 3, TermKit.GREEN);

        TermKit.frame(g, font, x + 160, y + 120, 158, 44, k("upgrades"), TermKit.VIOLET);
        for (Slot s : menu.slots) {
            boolean own = s.index < NanoCanisterMenu.UP_SLOTS;
            TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, own ? TermKit.VIOLET : TermKit.FAINT);
        }
        TermKit.text(g, font, k("effects", String.format("%.1f", menu.data(NanoCanisterMenu.D_SPEED) / 10.0), menu.data(NanoCanisterMenu.D_BOTS), menu.data(NanoCanisterMenu.D_MAXRADIUS)),
                x + 166, y + 153, TermKit.VIOLET);
        tip(160, 120, 158, 44, k("upgrades"), "upgrades");
        TermKit.scanlines(g, x - 4, y - 4, W + 8, imageHeight + 8);
    }

    private void nearPanel(GuiGraphics g, int mx, int my, int x, int y, int current, boolean running) {
        NanoTask[] tasks = NanoTask.values();
        TermKit.text(g, font, k("step.task"), x + L_X, y + 40, TermKit.GREEN);
        for (int i = 0; i < NanoTask.autoCount(); i++) {
            Component sh = k("short." + tasks[i].id);
            TermKit.button(g, font, x + taskX(i), y + taskY(i), TASK_W, TASK_H, sh, TermKit.GREEN, true, in(mx, my, taskX(i), taskY(i), TASK_W, TASK_H), i == current);
            TermKit.tip(leftPos + taskX(i), topPos + taskY(i), TASK_W, TASK_H, tasks[i].label(), k("tip.task"), k("hint.sneak"));
        }
        TermKit.text(g, font, k("step.range"), x + L_X, y + 104, TermKit.GREEN);
        int radius = menu.data(NanoCanisterMenu.D_RADIUS), max = menu.data(NanoCanisterMenu.D_MAXRADIUS);
        TermKit.button(g, font, x + MINUS_X, y + RANGE_Y, PM_W, 12, Component.literal("-"), TermKit.GREEN, radius > NanoSettings.MIN_RADIUS,
                in(mx, my, MINUS_X, RANGE_Y, PM_W, 12), false);
        TermKit.frame(g, font, x + 30, y + RANGE_Y, 100, 12, null, TermKit.DIM);
        TermKit.center(g, font, k("range.value", radius, max), x + 80, y + RANGE_Y + 2, TermKit.GREEN);
        TermKit.button(g, font, x + PLUS_X, y + RANGE_Y, PM_W, 12, Component.literal("+"), TermKit.GREEN, radius < max,
                in(mx, my, PLUS_X, RANGE_Y, PM_W, 12), false);
        tip(MINUS_X, RANGE_Y, PLUS_X + PM_W - MINUS_X, 12, k("radius"), "radius");
        TermKit.text(g, font, k("step.go"), x + L_X, y + 129, TermKit.GREEN);
        TermKit.button(g, font, x + L_X, y + START_Y, L_W, START_H, k(running ? "recall" : "start"), running ? TermKit.AMBER : TermKit.GREEN, true,
                in(mx, my, L_X, START_Y, L_W, START_H), false);
        tip(L_X, START_Y, L_W, START_H, k(running ? "recall" : "start"), running ? "recall" : "start");
    }

    private void gadgetPanel(GuiGraphics g, int mx, int my, int x, int y, int current, NanoTask cur, GadgetData gd, ItemStack can) {
        boolean pasteMode = cur == NanoTask.GADGET_PASTE;
        int base = NanoTask.autoCount();
        TermKit.text(g, font, k("step.what"), x + L_X, y + 40, TermKit.AMBER);
        TermKit.segments(g, font, x + L_X, y + G_Y, L_W, 12, new Component[] {k("fn.0"), k("fn.1"), k("fn.2")}, current - base >= 0 && current - base < 3 ? current - base : -1, TermKit.AMBER,
                seg(mx, my, L_X, G_Y, L_W, 12, 3));
        TermKit.segments(g, font, x + L_X, y + G_Y + 14, L_W, 12, new Component[] {k("fn.3"), k("fn.4")}, current - base >= 3 ? current - base - 3 : -1, TermKit.CYAN,
                seg(mx, my, L_X, G_Y + 14, L_W, 12, 2));
        for (int i = 0; i < 3; i++) tip(L_X + i * L_W / 3, G_Y, L_W / 3, 12, k("fn." + i), "fn." + i);
        for (int i = 0; i < 2; i++) tip(L_X + i * L_W / 2, G_Y + 14, L_W / 2, 12, k("fn." + (3 + i)), "fn." + (3 + i));
        boolean isGadget = cur.gadget();
        if (isGadget) {
            TermKit.text(g, font, k("step.form"), x + L_X, y + 79, TermKit.AMBER);
            if (pasteMode) pasteOptions(g, mx, my, x, y, gd);
            else shapeOptions(g, mx, my, x, y, gd);
        }
        int tn = menu.data(NanoCanisterMenu.D_TEMPLATE);
        boolean ready = isGadget && gd.ready(cur) && (!pasteMode || tn > 0);
        Component step;
        if (!isGadget) step = k("step.what.pick");
        else if (pasteMode && tn <= 0) step = k("step.copyfirst");
        else if (!gd.ready(cur)) step = k("step.points", Math.min(gd.points() + 1, gd.needed(cur)), gd.needed(cur));
        else step = k("step.ready", pasteMode ? tn : NanoGadget.cells(gd, NanoGadget.PREVIEW_MAX).size());
        TermKit.fit(g, font, step, x + L_X, y + 132, L_W, ready ? TermKit.GREEN : TermKit.AMBER);
        TermKit.button(g, font, x + L_X, y + GO_Y, 46, 12, k("gadget.confirm"), TermKit.GREEN, ready, in(mx, my, L_X, GO_Y, 46, 12), false);
        TermKit.button(g, font, x + 58, y + GO_Y, 60, 12, k("gadget.abort"), TermKit.AMBER, gd.points() > 0, in(mx, my, 58, GO_Y, 60, 12), false);
        TermKit.button(g, font, x + 120, y + GO_Y, 14, 12, UNDO, TermKit.VIOLET, menu.data(NanoCanisterMenu.D_UNDO) == 1, in(mx, my, 120, GO_Y, 14, 12), false);
        TermKit.button(g, font, x + 136, y + GO_Y, 14, 12, REDO, TermKit.VIOLET, menu.data(NanoCanisterMenu.D_REDO) == 1, in(mx, my, 136, GO_Y, 14, 12), false);
        tip(L_X, GO_Y, 46, 12, k("gadget.confirm"), "confirm");
        tip(58, GO_Y, 60, 12, k("gadget.abort"), "cancel");
        tip(120, GO_Y, 14, 12, k("gadget.undo.long"), "undo");
        tip(136, GO_Y, 14, 12, k("gadget.redo.long"), "redo");
        boolean port = NanoPort.coupled(can) != null;
        TermKit.fit(g, font, k(port ? "port.yes" : "port.no"), x + L_X, y + PORT_Y, L_W, port ? TermKit.GREEN : TermKit.DIM);
        tip(L_X, PORT_Y - 1, L_W, 10, k(port ? "port.yes" : "port.no"), "port");
    }

    private void pasteOptions(GuiGraphics g, int mx, int my, int x, int y, GadgetData gd) {
        GadgetData.Paste ps = gd.paste();
        TermKit.button(g, font, x + L_X, y + R1, H2, 12, k("rot", ps.rot() * 90), TermKit.CYAN, true, in(mx, my, L_X, R1, H2, 12), false);
        TermKit.button(g, font, x + L_X + H2 + 2, y + R1, H2, 12, k("mirror." + (ps.mirror() ? 1 : 0)), TermKit.CYAN, true, in(mx, my, L_X + H2 + 2, R1, H2, 12), ps.mirror());
        TermKit.button(g, font, x + L_X, y + R2, H2, 12, k("paste.mode." + (ps.replace() ? 1 : 0)), TermKit.AMBER, true, in(mx, my, L_X, R2, H2, 12), ps.replace());
        TermKit.button(g, font, x + L_X + H2 + 2, y + R2, H2, 12, k("source." + gd.source()), TermKit.GREEN, true, in(mx, my, L_X + H2 + 2, R2, H2, 12), gd.source() == 1);
        for (int i = 0; i < 3; i++) {
            int bx = L_X + i * 47, off = ps.offset(i);
            TermKit.button(g, font, x + bx, y + R3, 45, 12, Component.literal("XYZ".charAt(i) + " " + (off > 0 ? "+" : "") + off), TermKit.CYAN, true, in(mx, my, bx, R3, 45, 12), off != 0);
            tip(bx, R3, 45, 12, Component.literal("XYZ".charAt(i) + " " + off), "offset");
        }
        tip(L_X, R1, H2, 12, k("rot", ps.rot() * 90), "rot");
        tip(L_X + H2 + 2, R1, H2, 12, k("mirror." + (ps.mirror() ? 1 : 0)), "mirror");
        tip(L_X, R2, H2, 12, k("paste.mode." + (ps.replace() ? 1 : 0)), "pmode");
        tip(L_X + H2 + 2, R2, H2, 12, k("source." + gd.source()), "source");
    }

    private static boolean hasAxis(GadgetData gd) {
        return gd.shape() == GadgetData.CIRCLE || gd.shape() == GadgetData.CYLINDER;
    }

    private void shapeOptions(GuiGraphics g, int mx, int my, int x, int y, GadgetData gd) {
        TermKit.button(g, font, x + L_X, y + R1, 92, 12, k("form", k("shape." + gd.shape())), TermKit.CYAN, true, in(mx, my, L_X, R1, 92, 12), false);
        tip(L_X, R1, 92, 12, k("form", k("shape." + gd.shape())), "form");
        TermKit.button(g, font, x + 104, y + R1, 46, 12, k("hollow." + (gd.hollow() ? 1 : 0)), TermKit.CYAN, true, in(mx, my, 104, R1, 46, 12), gd.hollow());
        tip(104, R1, 46, 12, k("hollow." + (gd.hollow() ? 1 : 0)), "hollow");
        TermKit.button(g, font, x + L_X, y + R2, 70, 12, k("source." + gd.source()), TermKit.GREEN, true, in(mx, my, L_X, R2, 70, 12), gd.source() == 1);
        tip(L_X, R2, 70, 12, k("source." + gd.source()), "source");
        if (hasAxis(gd)) {
            TermKit.button(g, font, x + 82, y + R2, 68, 12, k("axis." + gd.axis()), TermKit.CYAN, true, in(mx, my, 82, R2, 68, 12), false);
            tip(82, R2, 68, 12, k("axis." + gd.axis()), "axis");
        }
        if (GadgetData.isRound(gd.shape())) {
            TermKit.button(g, font, x + L_X, y + R3, 12, 12, Component.literal("-"), TermKit.CYAN, true, in(mx, my, L_X, R3, 12, 12), false);
            TermKit.center(g, font, k("size.short", gd.radius()), x + 44, y + R3 + 2, TermKit.CYAN);
            TermKit.button(g, font, x + 66, y + R3, 12, 12, Component.literal("+"), TermKit.CYAN, true, in(mx, my, 66, R3, 12, 12), false);
            tip(L_X, R3, 68, 12, k("size.short", gd.radius()), "gradius");
        }
        if (gd.shape() == GadgetData.CYLINDER) {
            TermKit.button(g, font, x + 82, y + R3, 12, 12, Component.literal("-"), TermKit.CYAN, true, in(mx, my, 82, R3, 12, 12), false);
            TermKit.center(g, font, k("height.tiny", gd.height()), x + 116, y + R3 + 2, TermKit.CYAN);
            TermKit.button(g, font, x + 138, y + R3, 12, 12, Component.literal("+"), TermKit.CYAN, true, in(mx, my, 138, R3, 12, 12), false);
            tip(82, R3, 68, 12, k("height.short", gd.height()), "gheight");
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button == 0) {
            if (in(mx, my, TAB_X, TAB_Y, TAB_W, TAB_H)) {
                gadgetTab = mx - leftPos - TAB_X >= TAB_W / 2;
                return true;
            }
            int ht = hoveredTask(mx, my);
            if (ht >= 0) return send(NanoCanisterMenu.ACT_TASK, ht);
            if (!gadgetTab) {
                if (in(mx, my, L_X, START_Y, L_W, START_H)) return send(NanoCanisterMenu.ACT_TOGGLE, 0);
                int radius = menu.data(NanoCanisterMenu.D_RADIUS), max = menu.data(NanoCanisterMenu.D_MAXRADIUS);
                int step = hasShiftDown() ? 8 : 2;
                if (in(mx, my, MINUS_X, RANGE_Y, PM_W, 12) && radius > NanoSettings.MIN_RADIUS) return send(NanoCanisterMenu.ACT_RADIUS, Math.max(NanoSettings.MIN_RADIUS, radius - step));
                if (in(mx, my, PLUS_X, RANGE_Y, PM_W, 12) && radius < max) return send(NanoCanisterMenu.ACT_RADIUS, Math.min(max, radius + step));
            } else {
                GadgetData gd = NanoGadget.data(menu.canister());
                NanoTask task = NanoCanisterItem.task(menu.canister());
                if (task == NanoTask.GADGET_PASTE) {
                    GadgetData.Paste ps = gd.paste();
                    if (in(mx, my, L_X, R1, H2, 12)) return send(NanoCanisterMenu.ACT_ROT, ps.rot() + 1);
                    if (in(mx, my, L_X + H2 + 2, R1, H2, 12)) return send(NanoCanisterMenu.ACT_MIRROR, ps.mirror() ? 0 : 1);
                    if (in(mx, my, L_X, R2, H2, 12)) return send(NanoCanisterMenu.ACT_PMODE, ps.replace() ? 0 : 1);
                    if (in(mx, my, L_X + H2 + 2, R2, H2, 12)) return send(NanoCanisterMenu.ACT_SOURCE, 1 - gd.source());
                    for (int i = 0; i < 3; i++) {
                        if (in(mx, my, L_X + i * 47, R3, 45, 12)) return send(NanoCanisterMenu.ACT_OFFX + i, ps.offset(i) + (hasShiftDown() ? 4 : 1));
                    }
                } else if (task.gadget()) {
                    if (in(mx, my, L_X, R1, 92, 12)) return send(NanoCanisterMenu.ACT_SHAPE, gd.shape() + 1);
                    if (in(mx, my, 104, R1, 46, 12)) return send(NanoCanisterMenu.ACT_HOLLOW, gd.hollow() ? 0 : 1);
                    if (in(mx, my, L_X, R2, 70, 12)) return send(NanoCanisterMenu.ACT_SOURCE, 1 - gd.source());
                    if (hasAxis(gd) && in(mx, my, 82, R2, 68, 12)) return send(NanoCanisterMenu.ACT_AXIS, gd.axis() + 1);
                    int step = hasShiftDown() ? 5 : 1;
                    if (GadgetData.isRound(gd.shape())) {
                        if (in(mx, my, L_X, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GRADIUS, gd.radius() - step);
                        if (in(mx, my, 66, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GRADIUS, gd.radius() + step);
                    }
                    if (gd.shape() == GadgetData.CYLINDER) {
                        if (in(mx, my, 82, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GHEIGHT, gd.height() - step);
                        if (in(mx, my, 138, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GHEIGHT, gd.height() + step);
                    }
                }
                if (in(mx, my, L_X, PORT_Y - 1, L_W, 10) && NanoPort.coupled(menu.canister()) != null) return send(NanoCanisterMenu.ACT_UNPORT, 0);
                if (in(mx, my, L_X, GO_Y, 46, 12)) return send(NanoCanisterMenu.ACT_CONFIRM, 0);
                if (in(mx, my, 58, GO_Y, 60, 12)) return send(NanoCanisterMenu.ACT_CANCEL, 0);
                if (in(mx, my, 120, GO_Y, 14, 12)) return send(NanoCanisterMenu.ACT_UNDO, 0);
                if (in(mx, my, 136, GO_Y, 14, 12)) return send(NanoCanisterMenu.ACT_REDO, 0);
            }
        }
        if (gadgetTab && (button == 1 || button == 2)) {
            GadgetData gd = NanoGadget.data(menu.canister());
            NanoTask task = NanoCanisterItem.task(menu.canister());
            if (task == NanoTask.GADGET_PASTE) {
                GadgetData.Paste ps = gd.paste();
                if (button == 1 && in(mx, my, L_X, R1, H2, 12)) return send(NanoCanisterMenu.ACT_ROT, ps.rot() - 1);
                for (int i = 0; i < 3; i++) {
                    if (in(mx, my, L_X + i * 47, R3, 45, 12)) return send(NanoCanisterMenu.ACT_OFFX + i, button == 2 ? 0 : ps.offset(i) - (hasShiftDown() ? 4 : 1));
                }
            } else if (task.gadget() && button == 1 && in(mx, my, L_X, R1, 92, 12)) {
                return send(NanoCanisterMenu.ACT_SHAPE, gd.shape() - 1);
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private static boolean send(int action, int value) {
        PacketDistributor.sendToServer(new NanoControlPayload(action, value));
        return true;
    }
}
