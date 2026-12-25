package com.sqc.nuclearsq.nanobot.client;

import java.util.stream.Stream;

import com.sqc.nuclearsq.machine.client.TermScreen;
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
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

public class NanoCanisterScreen extends TermScreen<NanoCanisterMenu> {
    private static final int W = 324;
    private static final int L_X = 10, CELL_W = 69, CELL_H = 15, CELL_STEP = 16, CELL_COL = 71, NEAR_Y = 33, AREA_Y = 111;
    private static final int R_X = 164, R_W = 150, RANGE_Y = 90, R1 = 82, R2 = 95, R3 = 108, H2 = 74;
    private static final int GO_Y = 145, GO_H = 14, GO_W = 86, SIDE_X = R_X + GO_W + 2, SIDE_W = R_W - GO_W - 2, PORT_Y = 234;
    private static final int[] PHASE_COLORS = {TermKit.MID, TermKit.CYAN, TermKit.CYAN, TermKit.GREEN, TermKit.AMBER, TermKit.AMBER};
    private static final Component UNDO = Component.literal("↶"), REDO = Component.literal("↷");
    private static final ItemStack[] ICONS = Stream.of(Items.IRON_AXE, Items.HOPPER, Items.RAW_IRON, Items.OAK_SAPLING, Items.WHEAT, Items.IRON_HOE, Items.STONE, Items.SPONGE,
            Items.DIAMOND_PICKAXE, Items.BRICKS, Items.PISTON, Items.PAPER, Items.STRUCTURE_BLOCK).map(ItemStack::new).toArray(ItemStack[]::new);
    private boolean dragging;

    public NanoCanisterScreen(NanoCanisterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = 250;
        this.titleLabelY = 10000;
        this.inventoryLabelY = 10000;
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

    private static int taskX(int i) {
        return L_X + (i % 2) * CELL_COL;
    }

    private static int taskY(int i) {
        int n = NanoTask.autoCount();
        return i < n ? NEAR_Y + i / 2 * CELL_STEP : AREA_Y + (i - n) / 2 * CELL_STEP;
    }

    private static int column(int i) {
        return i < NanoTask.autoCount() ? i : i - NanoTask.autoCount();
    }

    private int hoveredTask(double mx, double my) {
        for (int i = 0; i < NanoTask.values().length; i++) if (in(mx, my, taskX(column(i)), taskY(i), CELL_W, CELL_H)) return i;
        return -1;
    }

    private static Component shortName(NanoTask t) {
        return t.gadget() ? k("fn." + column(t.ordinal())) : k("short." + t.id);
    }

    private void icon(GuiGraphics g, int task, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.renderItem(ICONS[task], 0, 0);
        g.pose().popPose();
    }

    private int templateSize() {
        return menu.data(NanoCanisterMenu.D_TEMPLATE);
    }

    private boolean ready(NanoTask task, GadgetData gd) {
        return gd.ready(task) && (task != NanoTask.GADGET_PASTE || templateSize() > 0);
    }

    private boolean picking(NanoTask task, GadgetData gd) {
        return !gd.ready(task) && (task != NanoTask.GADGET_PASTE || templateSize() > 0);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        NanoTask[] tasks = NanoTask.values();
        int current = menu.data(NanoCanisterMenu.D_TASK) % tasks.length;
        NanoTask cur = tasks[current];
        boolean running = menu.data(NanoCanisterMenu.D_RUNNING) == 1;
        int phase = Mth.clamp(menu.data(NanoCanisterMenu.D_PHASE), 0, 5);
        int progress = menu.data(NanoCanisterMenu.D_PROGRESS) - 1;
        ItemStack can = menu.canister();
        GadgetData gd = NanoGadget.data(can);

        TermKit.monitor(g, x - 4, y - 4, W + 8, imageHeight + 8);
        TermKit.headBadge(g, font, Component.translatable("gui.nuclearsq.nanobots.title"), k("phase." + phase), x + 8, y + 8, W - 16, PHASE_COLORS[phase]);
        tip(W - 110, 4, 102, 14, k("status.phase"), "phase");
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);

        TermKit.frame(g, font, x + 6, y + 26, 148, 74, k("tab.near"), TermKit.GREEN);
        TermKit.frame(g, font, x + 6, y + 104, 148, 58, k("tab.area"), TermKit.AMBER);
        int hover = hoveredTask(mx, my);
        for (int i = 0; i < tasks.length; i++) taskCell(g, tasks[i], x, y, i == hover, i == current);
        int ux = taskX(1), uy = taskY(tasks.length);
        TermKit.button(g, font, x + ux, y + uy, 34, CELL_H, UNDO, TermKit.VIOLET, menu.data(NanoCanisterMenu.D_UNDO) == 1, in(mx, my, ux, uy, 34, CELL_H), false);
        TermKit.button(g, font, x + ux + 35, y + uy, 34, CELL_H, REDO, TermKit.VIOLET, menu.data(NanoCanisterMenu.D_REDO) == 1, in(mx, my, ux + 35, uy, 34, CELL_H), false);
        tip(ux, uy, 34, CELL_H, k("gadget.undo.long"), "undo");
        tip(ux + 35, uy, 34, CELL_H, k("gadget.redo.long"), "redo");

        int color = cur.gadget() ? TermKit.AMBER : TermKit.GREEN;
        NanoTask shown = hover >= 0 ? tasks[hover] : cur;
        TermKit.frame(g, font, x + 160, y + 26, 158, 136, null, color);
        icon(g, shown.ordinal(), x + R_X, y + 31);
        TermKit.fit(g, font, shown.label(), x + R_X + 16, y + 33, R_W - 16, color);
        TermKit.wrap(g, font, k("desc." + shown.id), x + R_X, y + 47, R_W, 3, TermKit.MID);
        if (cur == NanoTask.GADGET_PASTE) pasteOptions(g, mx, my, x, y, gd);
        else if (cur.gadget()) shapeOptions(g, mx, my, x, y, gd);
        else rangeOptions(g, x, y, cur);

        if (progress >= 0) {
            TermKit.bar(g, x + R_X, y + 130, R_W, 6, progress / 100f, TermKit.AMBER);
            tip(R_X, 128, R_W, 10, k("progress"), "progress");
        } else if (cur.gadget()) {
            Component step = cur == NanoTask.GADGET_PASTE && templateSize() <= 0 ? k("step.copyfirst")
                    : !gd.ready(cur) ? k("step.points", Math.min(gd.points() + 1, gd.needed(cur)), gd.needed(cur))
                    : k("step.ready", cur == NanoTask.GADGET_PASTE ? templateSize() : NanoGadget.cells(gd, NanoGadget.PREVIEW_MAX).size());
            TermKit.fit(g, font, step, x + R_X, y + 128, R_W, ready(cur, gd) ? TermKit.GREEN : TermKit.AMBER);
        }
        goButtons(g, mx, my, x, y, cur, gd, running);

        TermKit.frame(g, font, x + 176, y + 172, 142, 72, k("upgrades"), TermKit.VIOLET);
        tip(176, 172, 142, 28, k("upgrades"), "upgrades");
        for (Slot s : menu.slots) TermKit.frame(g, font, x + s.x - 1, y + s.y - 1, 18, 18, null, s.index < NanoCanisterMenu.UP_SLOTS ? TermKit.VIOLET : TermKit.FAINT);
        int cargo = menu.data(NanoCanisterMenu.D_CARGO);
        boolean port = NanoPort.coupled(can) != null;
        TermKit.field(g, font, x + 182, y + 204, 130, k("status.bots"), Component.literal(String.valueOf(menu.data(NanoCanisterMenu.D_BOTS))), TermKit.GREEN);
        TermKit.field(g, font, x + 182, y + 214, 130, k("status.speed"), Component.literal("x" + String.format("%.1f", menu.data(NanoCanisterMenu.D_SPEED) / 10.0)), TermKit.GREEN);
        TermKit.field(g, font, x + 182, y + 224, 130, k("status.cargo"), Component.literal(String.valueOf(cargo)), cargo > 0 ? TermKit.AMBER : TermKit.MID);
        TermKit.field(g, font, x + 182, y + PORT_Y, 130, k("status.port"), k("port.short." + (port ? 1 : 0)), port ? TermKit.GREEN : TermKit.MID);
        tip(182, 204, 130, 20, k("status.bots"), "bots");
        tip(182, 224, 130, 10, k("status.cargo"), "cargo");
        tip(182, PORT_Y, 130, 10, k(port ? "port.yes" : "port.no"), "port");
        TermKit.scanlines(g, x - 4, y - 4, W + 8, imageHeight + 8);
    }

    private void taskCell(GuiGraphics g, NanoTask t, int x, int y, boolean hover, boolean active) {
        int i = t.ordinal(), cx = taskX(column(i)), cy = taskY(i);
        int color = t.gadget() ? TermKit.AMBER : TermKit.GREEN;
        boolean dark = active || hover && !TermKit.modern();
        if (TermKit.modern()) TermKit.button(g, font, x + cx, y + cy, CELL_W, CELL_H, Component.empty(), color, true, hover, active);
        else if (dark) TermKit.fill(g, x + cx, y + cy, x + cx + CELL_W, y + cy + CELL_H, color);
        else TermKit.frame(g, font, x + cx, y + cy, CELL_W, CELL_H, null, color);
        icon(g, i, x + cx + 2, y + cy + 1);
        TermKit.fit(g, font, shortName(t), x + cx + 16, y + cy + 4, CELL_W - 18, dark ? TermKit.SCREEN : color);
        TermKit.tip(leftPos + cx, topPos + cy, CELL_W, CELL_H, t.label(), k(t.gadget() ? "tip.fn." + column(i) : "tip.task"), k("hint.sneak"));
    }

    private void rangeOptions(GuiGraphics g, int x, int y, NanoTask cur) {
        int radius = menu.data(NanoCanisterMenu.D_RADIUS), max = menu.data(NanoCanisterMenu.D_MAXRADIUS);
        TermKit.slider(g, font, x + R_X, y + RANGE_Y, R_W, 14, 10, (radius - NanoSettings.MIN_RADIUS) / (float) Math.max(1, max - NanoSettings.MIN_RADIUS), k("range.value", radius, max));
        tip(R_X, RANGE_Y - 2, R_W, 18, k("radius"), "radius");
        if (cur.near()) TermKit.fit(g, font, k("step.near", menu.data(NanoCanisterMenu.D_NEAR)), x + R_X, y + RANGE_Y + 21, R_W, TermKit.MID);
    }

    private void goButtons(GuiGraphics g, int mx, int my, int x, int y, NanoTask cur, GadgetData gd, boolean running) {
        if (!cur.gadget()) {
            TermKit.button(g, font, x + R_X, y + GO_Y, R_W, GO_H, k(running ? "recall" : "start"), running ? TermKit.AMBER : TermKit.GREEN, true, in(mx, my, R_X, GO_Y, R_W, GO_H), false);
            tip(R_X, GO_Y, R_W, GO_H, k(running ? "recall" : "start"), running ? "recall" : "start");
            return;
        }
        boolean ready = ready(cur, gd), pick = picking(cur, gd);
        TermKit.button(g, font, x + R_X, y + GO_Y, GO_W, GO_H, k(pick ? "gadget.pick" : "gadget.confirm"), pick ? TermKit.CYAN : TermKit.GREEN, pick || ready, in(mx, my, R_X, GO_Y, GO_W, GO_H), false);
        tip(R_X, GO_Y, GO_W, GO_H, k(pick ? "gadget.pick" : "gadget.confirm"), pick ? "pick" : "confirm");
        TermKit.button(g, font, x + SIDE_X, y + GO_Y, SIDE_W, GO_H, k(running ? "recall" : "gadget.abort"), TermKit.AMBER, running || gd.points() > 0, in(mx, my, SIDE_X, GO_Y, SIDE_W, GO_H), false);
        tip(SIDE_X, GO_Y, SIDE_W, GO_H, k(running ? "recall" : "gadget.abort"), running ? "recall" : "cancel");
    }

    private void pasteOptions(GuiGraphics g, int mx, int my, int x, int y, GadgetData gd) {
        GadgetData.Paste ps = gd.paste();
        TermKit.button(g, font, x + R_X, y + R1, H2, 12, k("rot", ps.rot() * 90), TermKit.CYAN, true, in(mx, my, R_X, R1, H2, 12), false);
        TermKit.button(g, font, x + R_X + H2 + 2, y + R1, H2, 12, k("mirror." + (ps.mirror() ? 1 : 0)), TermKit.CYAN, true, in(mx, my, R_X + H2 + 2, R1, H2, 12), ps.mirror());
        TermKit.button(g, font, x + R_X, y + R2, H2, 12, k("paste.mode." + (ps.replace() ? 1 : 0)), TermKit.AMBER, true, in(mx, my, R_X, R2, H2, 12), ps.replace());
        TermKit.button(g, font, x + R_X + H2 + 2, y + R2, H2, 12, k("source." + gd.source()), TermKit.GREEN, true, in(mx, my, R_X + H2 + 2, R2, H2, 12), gd.source() == 1);
        for (int i = 0; i < 3; i++) {
            int bx = R_X + i * 51, off = ps.offset(i);
            TermKit.button(g, font, x + bx, y + R3, 48, 12, Component.literal("XYZ".charAt(i) + " " + (off > 0 ? "+" : "") + off), TermKit.CYAN, true, in(mx, my, bx, R3, 48, 12), off != 0);
            tip(bx, R3, 48, 12, Component.literal("XYZ".charAt(i) + " " + off), "offset");
        }
        tip(R_X, R1, H2, 12, k("rot", ps.rot() * 90), "rot");
        tip(R_X + H2 + 2, R1, H2, 12, k("mirror." + (ps.mirror() ? 1 : 0)), "mirror");
        tip(R_X, R2, H2, 12, k("paste.mode." + (ps.replace() ? 1 : 0)), "pmode");
        tip(R_X + H2 + 2, R2, H2, 12, k("source." + gd.source()), "source");
    }

    private static boolean hasAxis(GadgetData gd) {
        return gd.shape() == GadgetData.CIRCLE || gd.shape() == GadgetData.CYLINDER;
    }

    private void shapeOptions(GuiGraphics g, int mx, int my, int x, int y, GadgetData gd) {
        TermKit.button(g, font, x + R_X, y + R1, 98, 12, k("form", k("shape." + gd.shape())), TermKit.CYAN, true, in(mx, my, R_X, R1, 98, 12), false);
        tip(R_X, R1, 98, 12, k("form", k("shape." + gd.shape())), "form");
        TermKit.button(g, font, x + R_X + 100, y + R1, 50, 12, k("hollow." + (gd.hollow() ? 1 : 0)), TermKit.CYAN, true, in(mx, my, R_X + 100, R1, 50, 12), gd.hollow());
        tip(R_X + 100, R1, 50, 12, k("hollow." + (gd.hollow() ? 1 : 0)), "hollow");
        TermKit.button(g, font, x + R_X, y + R2, H2, 12, k("source." + gd.source()), TermKit.GREEN, true, in(mx, my, R_X, R2, H2, 12), gd.source() == 1);
        tip(R_X, R2, H2, 12, k("source." + gd.source()), "source");
        if (hasAxis(gd)) {
            TermKit.button(g, font, x + R_X + H2 + 2, y + R2, H2, 12, k("axis." + gd.axis()), TermKit.CYAN, true, in(mx, my, R_X + H2 + 2, R2, H2, 12), false);
            tip(R_X + H2 + 2, R2, H2, 12, k("axis." + gd.axis()), "axis");
        }
        if (GadgetData.isRound(gd.shape())) {
            TermKit.button(g, font, x + R_X, y + R3, 12, 12, Component.literal("-"), TermKit.CYAN, true, in(mx, my, R_X, R3, 12, 12), false);
            TermKit.center(g, font, k("size.short", gd.radius()), x + R_X + 36, y + R3 + 2, TermKit.CYAN);
            TermKit.button(g, font, x + R_X + 60, y + R3, 12, 12, Component.literal("+"), TermKit.CYAN, true, in(mx, my, R_X + 60, R3, 12, 12), false);
            tip(R_X, R3, 72, 12, k("size.short", gd.radius()), "gradius");
        }
        if (gd.shape() == GadgetData.CYLINDER) {
            TermKit.button(g, font, x + R_X + 78, y + R3, 12, 12, Component.literal("-"), TermKit.CYAN, true, in(mx, my, R_X + 78, R3, 12, 12), false);
            TermKit.center(g, font, k("height.tiny", gd.height()), x + R_X + 114, y + R3 + 2, TermKit.CYAN);
            TermKit.button(g, font, x + R_X + 138, y + R3, 12, 12, Component.literal("+"), TermKit.CYAN, true, in(mx, my, R_X + 138, R3, 12, 12), false);
            tip(R_X + 78, R3, 72, 12, k("height.short", gd.height()), "gheight");
        }
    }

    private boolean slide(double mx) {
        int max = menu.data(NanoCanisterMenu.D_MAXRADIUS);
        double f = Mth.clamp((mx - leftPos - R_X - 5) / (R_W - 10), 0, 1);
        int v = NanoSettings.MIN_RADIUS + (int) Math.round(f * (max - NanoSettings.MIN_RADIUS));
        return v == menu.data(NanoCanisterMenu.D_RADIUS) || send(NanoCanisterMenu.ACT_RADIUS, v);
    }

    private boolean go(int action) {
        send(action, 0);
        onClose();
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return dragging ? slide(mx) : super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        NanoTask task = NanoCanisterItem.task(menu.canister());
        GadgetData gd = NanoGadget.data(menu.canister());
        boolean running = menu.data(NanoCanisterMenu.D_RUNNING) == 1;
        int hover = hoveredTask(mx, my);
        if (hover >= 0 && button <= 1) {
            send(NanoCanisterMenu.ACT_TASK, hover);
            return button == 0 || running || NanoTask.byOrdinal(hover).gadget() || go(NanoCanisterMenu.ACT_TOGGLE);
        }
        if (button == 0) {
            int ux = taskX(1), uy = taskY(NanoTask.values().length);
            if (in(mx, my, ux, uy, 34, CELL_H)) return send(NanoCanisterMenu.ACT_UNDO, 0);
            if (in(mx, my, ux + 35, uy, 34, CELL_H)) return send(NanoCanisterMenu.ACT_REDO, 0);
            if (in(mx, my, 182, PORT_Y, 130, 10) && NanoPort.coupled(menu.canister()) != null) return send(NanoCanisterMenu.ACT_UNPORT, 0);
            if (!task.gadget()) {
                if (in(mx, my, R_X, GO_Y, R_W, GO_H)) return go(NanoCanisterMenu.ACT_TOGGLE);
                if (in(mx, my, R_X, RANGE_Y - 2, R_W, 18)) {
                    dragging = true;
                    return slide(mx);
                }
            } else {
                if (in(mx, my, R_X, GO_Y, GO_W, GO_H)) {
                    if (ready(task, gd)) return go(NanoCanisterMenu.ACT_CONFIRM);
                    if (picking(task, gd)) onClose();
                    return true;
                }
                if (in(mx, my, SIDE_X, GO_Y, SIDE_W, GO_H)) return running ? go(NanoCanisterMenu.ACT_TOGGLE) : send(NanoCanisterMenu.ACT_CANCEL, 0);
            }
        }
        if (task == NanoTask.GADGET_PASTE) {
            GadgetData.Paste ps = gd.paste();
            if (button <= 1 && in(mx, my, R_X, R1, H2, 12)) return send(NanoCanisterMenu.ACT_ROT, ps.rot() + (button == 0 ? 1 : -1));
            if (button == 0) {
                if (in(mx, my, R_X + H2 + 2, R1, H2, 12)) return send(NanoCanisterMenu.ACT_MIRROR, ps.mirror() ? 0 : 1);
                if (in(mx, my, R_X, R2, H2, 12)) return send(NanoCanisterMenu.ACT_PMODE, ps.replace() ? 0 : 1);
                if (in(mx, my, R_X + H2 + 2, R2, H2, 12)) return send(NanoCanisterMenu.ACT_SOURCE, 1 - gd.source());
            }
            int step = hasShiftDown() ? 4 : 1;
            for (int i = 0; i < 3 && button <= 2; i++) {
                if (in(mx, my, R_X + i * 51, R3, 48, 12)) return send(NanoCanisterMenu.ACT_OFFX + i, button == 2 ? 0 : ps.offset(i) + (button == 0 ? step : -step));
            }
        } else if (task.gadget()) {
            if (button <= 1 && in(mx, my, R_X, R1, 98, 12)) return send(NanoCanisterMenu.ACT_SHAPE, gd.shape() + (button == 0 ? 1 : -1));
            if (button == 0) {
                if (in(mx, my, R_X + 100, R1, 50, 12)) return send(NanoCanisterMenu.ACT_HOLLOW, gd.hollow() ? 0 : 1);
                if (in(mx, my, R_X, R2, H2, 12)) return send(NanoCanisterMenu.ACT_SOURCE, 1 - gd.source());
                if (hasAxis(gd) && in(mx, my, R_X + H2 + 2, R2, H2, 12)) return send(NanoCanisterMenu.ACT_AXIS, gd.axis() + 1);
                int step = hasShiftDown() ? 5 : 1;
                if (GadgetData.isRound(gd.shape())) {
                    if (in(mx, my, R_X, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GRADIUS, gd.radius() - step);
                    if (in(mx, my, R_X + 60, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GRADIUS, gd.radius() + step);
                }
                if (gd.shape() == GadgetData.CYLINDER) {
                    if (in(mx, my, R_X + 78, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GHEIGHT, gd.height() - step);
                    if (in(mx, my, R_X + 138, R3, 12, 12)) return send(NanoCanisterMenu.ACT_GHEIGHT, gd.height() + step);
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private static boolean send(int action, int value) {
        PacketDistributor.sendToServer(new NanoControlPayload(action, value));
        return true;
    }
}
