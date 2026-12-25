package com.sqc.nuclearsq.apps.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.apps.AppMonitor;
import com.sqc.nuclearsq.apps.PageMenu;
import com.sqc.nuclearsq.apps.PagePayloads;
import com.sqc.nuclearsq.economy.BankNet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class PageScreen extends AbstractContainerScreen<PageMenu> {
    private static final int W = PageMenu.W, H = PageMenu.H, LIST_Y = 42, ROW = 14;
    private static PagePayloads.State pending;

    private PagePayloads.State state;
    private final List<EditBox> boxes = new ArrayList<>();
    private List<String> ids = List.of();
    private int scroll, refresh;
    private List<PagePayloads.Row> rows;

    public PageScreen(PageMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = (menu.hasSlots ? H + PageMenu.INV_H : H) + AppUi.BAR;
        ih = imageHeight;
        PagePayloads.State p = pending;
        state = p != null && p.pos().equals(menu.pos) && p.view() == menu.view ? p
                : new PagePayloads.State(menu.pos, menu.view, false, false, BankNet.Link.ONLINE.ordinal(), Component.empty(), List.of(), 0,
                        List.of(), List.of(), List.of(), List.of(), Component.empty(), false, Component.empty(), Component.empty(), "", 0, List.of());
        pending = null;
    }

    public BlockPos pos() {
        return state.pos();
    }

    private int left() {
        return leftPos;
    }

    private int top() {
        return topPos;
    }

    private boolean online() {
        return state.link() == BankNet.Link.ONLINE.ordinal();
    }

    private boolean ready() {
        return online() && (!state.login() || state.loggedIn());
    }

    private boolean hasForm() {
        return !state.fields().isEmpty() || !state.form().isEmpty();
    }

    private boolean chart() {
        return !state.chartTitle().getString().isEmpty();
    }

    private int listW() {
        return chart() ? 138 : W - 12;
    }

    private int chartX() {
        return left() + 6 + listW() + 4;
    }

    private int listH() {
        return hasForm() ? 114 : 150;
    }

    @Override
    protected void init() {
        scale = AppScale.of(W, ih);
        imageWidth = W;
        imageHeight = ih;
        width = AppScale.width(scale);
        height = AppScale.height(scale);
        super.init();
        sl = leftPos;
        st = topPos;
        rebuild();
        toReal();
    }

    private void rebuild() {
        List<String> want = new ArrayList<>();
        for (PagePayloads.Field f : state.fields()) want.add(f.id());
        if (!want.equals(ids) || boxes.size() != want.size()) {
            for (EditBox b : boxes) removeWidget(b);
            boxes.clear();
            for (PagePayloads.Field f : state.fields()) {
                EditBox b = AppUi.box(font, 0, 0, 10, Math.max(1, f.max()), f.num() ? "[0-9]*" : null);
                b.setHint(f.hint());
                boxes.add(addRenderableWidget(b));
            }
            ids = want;
        }
        layout();
    }

    private int fieldW() {
        int n = Math.max(1, boxes.size());
        return (W - 12 - (n - 1) * 4) / n;
    }

    private void layout() {
        int x = left() + 6, y = top() + 160, w = fieldW();
        for (int i = 0; i < boxes.size(); i++) {
            EditBox b = boxes.get(i);
            AppUi.place(b, x + i * (w + 4), y, w, ready());
            if (i >= state.fields().size()) continue;
            Component h = state.fields().get(i).hint();
            int max = w - 10;
            b.setHint(font.width(h) <= max ? h : Component.literal(font.plainSubstrByWidth(h.getString(), Math.max(0, max - font.width("..."))) + "..."));
            b.setTooltip(font.width(h) <= max ? null : Tooltip.create(h));
        }
        if (getFocused() instanceof EditBox f && !f.visible) setFocused(null);
    }

    public void update(PagePayloads.State s) {
        boolean tabChanged = s.tab() != state.tab();
        state = s;
        rows = null;
        if (tabChanged) scroll = 0;
        toScaled();
        try {
            rebuild();
        } finally {
            toReal();
        }
        if (s.ok()) for (EditBox b : boxes) b.setValue("");
    }

    private List<String> values() {
        List<String> out = new ArrayList<>();
        for (EditBox b : boxes) out.add(b.getValue());
        return out;
    }

    private void send(String op, String arg) {
        send(op, arg, state.tab());
    }

    private void send(String op, String arg, int tab) {
        PacketDistributor.sendToServer(new PagePayloads.Action(state.pos(), state.view(), tab, op, arg, values()));
    }

    private int logoutX() {
        String name = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        return left() + 24 + font.width(name) + 8;
    }

    private int chipX(int i) {
        int cx = left() + 6;
        for (int k = 0; k < i; k++) cx += AppUi.chipWidth(font, state.tabs().get(k)) + 4;
        return cx;
    }

    private static int btnW(net.minecraft.client.gui.Font font, PagePayloads.Btn b) {
        return Math.min(70, font.width(b.label()) + 10);
    }

    private int visible() {
        return (listH() - 4) / ROW;
    }

    private int formBtnX(int i) {
        int x = left() + W - 6;
        for (int k = state.form().size() - 1; k >= i; k--) x -= btnW(font, state.form().get(k)) + (k == i ? 0 : 4);
        return x;
    }

    private static AppUi.Kind kind(int k) {
        return k == PagePayloads.PRIMARY ? AppUi.Kind.PRIMARY : k == PagePayloads.DANGER ? AppUi.Kind.DANGER : AppUi.Kind.NORMAL;
    }

    private boolean clicked(double mx, double my, int button) {
        if (button == 0 && AppUi.toolsClick(mx, my)) return true;
        if (button == 0 && AppUi.barClick(mx, my, left(), top() + imageHeight - AppUi.BAR, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, state.view(), state.pos())) return true;
        if (button != 0 || !online()) return super.mouseClicked(mx, my, button);
        int x = left(), y = top();
        Component lo = Component.translatable("gui.nuclearsq.app_login.logout");
        if (state.login() && state.loggedIn() && AppUi.over(mx, my, logoutX(), y + 7, font.width(lo), 10)) {
            send("logout", "");
            return true;
        }
        for (int i = 0; i < state.tabs().size(); i++) {
            if (AppUi.over(mx, my, chipX(i), y + 27, AppUi.chipWidth(font, state.tabs().get(i)), 12)) {
                if (i != state.tab()) send("tab", "", i);
                return true;
            }
        }
        if (!ready()) return super.mouseClicked(mx, my, button);
        int first = scroll, vis = visible();
        for (int r = first; r < Math.min(rows().size(), first + vis); r++) {
            PagePayloads.Row row = rows().get(r);
            int ry = y + LIST_Y + 2 + (r - first) * ROW;
            int bx = x + listW();
            for (int k = row.btns().size() - 1; k >= 0; k--) {
                PagePayloads.Btn b = row.btns().get(k);
                int bw = btnW(font, b);
                bx -= bw;
                if (AppUi.over(mx, my, bx, ry + 1, bw, 12)) {
                    if (b.op().equals("fill")) fill(b.arg());
                    else send(b.op(), b.arg());
                    return true;
                }
                bx -= 3;
            }
        }
        if (chart()) {
            int cx = chartX() + chartW() - 6;
            for (int k = RANGES.length - 1; k >= 0; k--) {
                Component c = Component.translatable("gui.nuclearsq.app_page.range." + k);
                cx -= AppUi.chipWidth(font, c);
                if (AppUi.over(mx, my, cx, y + LIST_Y + listH() - 15, AppUi.chipWidth(font, c), 12)) {
                    if (k != state.range()) send("range", Integer.toString(k));
                    return true;
                }
                cx -= 3;
            }
        }
        for (int i = 0; i < state.form().size(); i++) {
            int bx = formBtnX(i);
            if (AppUi.over(mx, my, bx, y + 180, btnW(font, state.form().get(i)), 16)) {
                send(state.form().get(i).op(), "");
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private static final String[] RANGES = {"0", "1", "2"};

    private int chartW() {
        return left() + W - 6 - chartX();
    }

    private void fill(String arg) {
        int eq = arg.indexOf('=');
        if (eq < 0) {
            if (!boxes.isEmpty()) boxes.get(0).setValue(arg);
            return;
        }
        int i = ids.indexOf(arg.substring(0, eq));
        if (i >= 0 && i < boxes.size()) boxes.get(i).setValue(arg.substring(eq + 1));
    }

    private boolean keyed(int key, int scan, int mods) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && getFocused() instanceof EditBox && !state.form().isEmpty()) {
            send(state.form().get(0).op(), "");
            return true;
        }
        if (key != GLFW.GLFW_KEY_ESCAPE && getFocused() instanceof EditBox b && b.isFocused() && b.canConsumeInput()) {
            b.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private boolean scrolled(double mx, double my, double sx, double sy) {
        scroll = AppUi.clampScroll(scroll - (int) Math.signum(sy), rows().size(), visible());
        return true;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
    }

    private void draw(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    private void slotsBg(GuiGraphics g, int x, int y) {
        AppUi.card(g, x + 6, y + H - 2, W - 12, PageMenu.INV_H - 4);
        AppUi.fit(g, font, Component.translatable("gui.nuclearsq.app_page.slot"), x + 14, y + PageMenu.TRAY_Y - 14, 90, AppUi.MUTED);
        slot(g, x + PageMenu.TRAY_X, y + PageMenu.TRAY_Y, true);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) slot(g, x + PageMenu.INV_X + c * 18, y + PageMenu.INV_Y + r * 18, false);
        for (int c = 0; c < 9; c++) slot(g, x + PageMenu.INV_X + c * 18, y + PageMenu.INV_Y + 58, false);
    }

    private static void slot(GuiGraphics g, int sx, int sy, boolean main) {
        g.fill(sx - 1, sy - 1, sx + 17, sy + 17, main ? AppUi.BLUE_HI : AppUi.SLOT_EDGE);
        g.fill(sx, sy, sx + 16, sy + 16, AppUi.SLOT);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        int x = left(), y = top();
        AppUi.window(g, x, y, W, imageHeight);
        AppUi.bar(g, font, x, y + imageHeight - AppUi.BAR, W, AppMonitor.ORDER, state.view(), mx, my);
        if (menu.hasSlots) slotsBg(g, x, y);
        header(g, mx, my, x, y);
        if (!online()) {
            AppUi.card(g, x + 6, y + 30, W - 12, 60);
            AppUi.text(g, font, Component.translatable("gui.nuclearsq.app_login.head.offline"), x + 12, y + 36, AppUi.RED);
            AppUi.wrap(g, font, Component.translatable("gui.nuclearsq.app_login.link." + BankNet.Link.values()[state.link()].id()), x + 12, y + 50,
                    W - 24, 4, AppUi.MUTED);
        } else {
            for (int i = 0; i < state.tabs().size(); i++) {
                Component c = state.tabs().get(i);
                AppUi.chip(g, font, c, chipX(i), y + 27, i == state.tab(), AppUi.over(mx, my, chipX(i), y + 27, AppUi.chipWidth(font, c), 12));
            }
            if (!ready()) {
                AppUi.card(g, x + 6, y + LIST_Y, W - 12, 50);
                AppUi.wrap(g, font, Component.translatable("gui.nuclearsq.app_page.login_first"), x + 12, y + LIST_Y + 8, W - 24, 4, AppUi.TEXT);
            } else {
                list(g, mx, my, x, y);
                form(g, mx, my, x, y);
            }
        }
        if (!state.message().getString().isEmpty())
            AppUi.fit(g, font, state.message(), x + 8, y + H - 13, W - 16, state.ok() ? AppUi.GREEN : AppUi.AMBER);
    }

    private List<PagePayloads.Row> rows() {
        if (rows != null) return rows;
        rows = new ArrayList<>();
        int w = listW() - 16;
        for (PagePayloads.Row r : state.rows()) {
            if (r.cols().size() == 1 && r.btns().isEmpty() && font.width(r.cols().get(0)) > w) {
                for (FormattedText t : font.getSplitter().splitLines(r.cols().get(0), w, Style.EMPTY))
                    rows.add(new PagePayloads.Row(List.of(Component.literal(t.getString())), r.color(), List.of(), r.icon()));
            } else rows.add(r);
        }
        return rows;
    }

    private void list(GuiGraphics g, int mx, int my, int x, int y) {
        int h = listH();
        int lw = listW();
        AppUi.card(g, x + 6, y + LIST_Y, lw, h);
        if (chart()) chartCard(g, mx, my, y);
        int vis = visible();
        scroll = AppUi.clampScroll(scroll, rows().size(), vis);
        int total = 0;
        for (int wv : state.widths()) total += Math.max(1, wv);
        if (total == 0) total = 1;
        for (int r = scroll; r < Math.min(rows().size(), scroll + vis); r++) {
            PagePayloads.Row row = rows().get(r);
            int ry = y + LIST_Y + 2 + (r - scroll) * ROW;
            int bx = x + lw;
            if (AppUi.over(mx, my, x + 7, ry, lw - 2, ROW)) g.fill(x + 7, ry, x + 5 + lw, ry + ROW, AppUi.HI);
            else if ((r & 1) == 1) g.fill(x + 7, ry, x + 5 + lw, ry + ROW, AppUi.LINE & 0xFFFFFF | 0x10000000);
            for (int k = row.btns().size() - 1; k >= 0; k--) {
                PagePayloads.Btn b = row.btns().get(k);
                int bw = btnW(font, b);
                bx -= bw;
                AppUi.button(g, font, bx, ry + 1, bw, 12, b.label(), kind(b.kind()), true, AppUi.over(mx, my, bx, ry + 1, bw, 12));
                bx -= 3;
            }
            int cx = x + 12;
            if (!row.icon().isEmpty()) {
                icon(g, row.icon(), cx - 2, ry + 1);
                cx += 13;
            }
            int avail = bx - cx - 4;
            if (row.cols().size() == 1) {
                AppUi.fit(g, font, row.cols().get(0), cx, ry + 3, avail, row.color());
                continue;
            }
            for (int c = 0; c < row.cols().size(); c++) {
                int wv = c < state.widths().size() ? Math.max(1, state.widths().get(c)) : 1;
                int cw = avail * wv / total;
                AppUi.fit(g, font, row.cols().get(c), cx, ry + 3, cw - 4, c == 0 ? row.color() : AppUi.TEXT);
                cx += cw;
            }
        }
        AppUi.scrollbar(g, x + 3 + lw, y + LIST_Y + 2, h - 4, scroll, vis, rows().size());
    }

    private static final java.util.Map<String, ItemStack> ICONS = new java.util.HashMap<>();

    private static void icon(GuiGraphics g, String id, int x, int y) {
        ItemStack st = ICONS.computeIfAbsent(id, k -> {
            ResourceLocation rl = ResourceLocation.tryParse(k);
            return rl == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(rl));
        });
        if (st.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.renderItem(st, 0, 0);
        g.pose().popPose();
    }

    private void chartCard(GuiGraphics g, int mx, int my, int y) {
        int cx = chartX(), cw = chartW(), h = listH(), top = y + LIST_Y;
        AppUi.card(g, cx, top, cw, h);
        int tx = cx + 6;
        if (!state.chartIcon().isEmpty()) {
            icon(g, state.chartIcon(), cx + 5, top + 3);
            tx += 13;
        }
        int kx = cx + cw - 6;
        for (int k = RANGES.length - 1; k >= 0; k--) {
            Component c = Component.translatable("gui.nuclearsq.app_page.range." + k);
            int w = AppUi.chipWidth(font, c);
            kx -= w;
            AppUi.chip(g, font, c, kx, top + h - 15, k == state.range(), AppUi.over(mx, my, kx, top + h - 15, w, 12));
            kx -= 3;
        }
        List<Long> pts = state.chart();
        AppUi.fit(g, font, state.chartTitle(), tx, top + 5, cx + cw - 6 - tx, AppUi.WHITE);
        AppUi.fit(g, font, state.chartSub(), cx + 6, top + 17, cw - 12, AppUi.TEXT);
        int px = cx + 6, pw = cw - 12, py = top + 40, ph = h - 58;
        long lo = Long.MAX_VALUE, hi = 0;
        for (long v : pts) if (v > 0) {
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        for (int k = 0; k <= 3; k++) g.fill(px, py + ph * k / 3, px + pw, py + ph * k / 3 + 1, AppUi.LINE & 0xFFFFFF | 0x18000000);
        if (hi <= 0) {
            AppUi.center(g, font, Component.translatable("gui.nuclearsq.app_page.exchange.no_chart"), px + pw / 2, py + ph / 2 - 4, AppUi.MUTED);
            return;
        }
        if (hi == lo) {
            hi = hi + Math.max(1, hi / 20);
            lo = Math.max(0, lo - Math.max(1, lo / 20));
        }
        long first = 0, last = 0;
        for (long v : pts) if (v > 0) {
            if (first == 0) first = v;
            last = v;
        }
        int line = last >= first ? AppUi.GREEN : AppUi.RED;
        int area = (line & 0xFFFFFF) | 0x30000000;
        int n = pts.size(), prevY = -1;
        for (int i = 0; i < pw; i++) {
            long v = pts.get(Math.min(n - 1, (int) ((long) i * n / pw)));
            if (v <= 0) {
                prevY = -1;
                continue;
            }
            int vy = py + ph - (int) ((v - lo) * ph / (hi - lo));
            g.fill(px + i, vy, px + i + 1, py + ph, area);
            int a = prevY < 0 ? vy : Math.min(prevY, vy), b = prevY < 0 ? vy : Math.max(prevY, vy);
            g.fill(px + i, a, px + i + 1, b + 1, line);
            prevY = vy;
        }
        Component hiC = AppUi.coins(hi), loC = AppUi.coins(lo);
        AppUi.text(g, font, hiC, px, py - 10, AppUi.MUTED);
        AppUi.fit(g, font, loC, px, py + ph + 4, kx - px - 3, AppUi.MUTED);
    }

    private void form(GuiGraphics g, int mx, int my, int x, int y) {
        int w = fieldW();
        for (int i = 0; i < boxes.size(); i++) AppUi.field(g, x + 6 + i * (w + 4), y + 160, w, 16, getFocused() == boxes.get(i), false);
        for (int i = 0; i < state.form().size(); i++) {
            PagePayloads.Btn b = state.form().get(i);
            int bx = formBtnX(i), bw = btnW(font, b);
            AppUi.button(g, font, bx, y + 180, bw, 16, b.label(), kind(b.kind()), true, AppUi.over(mx, my, bx, y + 180, bw, 16));
        }
    }

    private void header(GuiGraphics g, int mx, int my, int x, int y) {
        AppUi.head(g, x, y, W);
        int tr = AppUi.tools(g, font, x + W - 6, y + 5, mx, my, scale) - 4;
        AppUi.face(g, x + 6, y + 5, 12);
        String name = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        AppUi.text(g, font, Component.literal(name), x + 24, y + 7, AppUi.WHITE);
        if (state.login() && state.loggedIn() && online()) {
            Component lo = Component.translatable("gui.nuclearsq.app_login.logout");
            AppUi.link(g, font, lo, logoutX(), y + 7, AppUi.over(mx, my, logoutX(), y + 7, font.width(lo), 10));
        }
        if (!state.info().getString().isEmpty()) AppUi.pill(g, font, state.info(), tr, y + 5, AppUi.GREEN);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void containerTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.distanceToSqr(state.pos().getX() + 0.5, state.pos().getY() + 0.5, state.pos().getZ() + 0.5) > 8.5 * 8.5) {
            onClose();
            return;
        }
        if (++refresh >= 100) {
            refresh = 0;
            send("open", "");
        }
    }

    public static void receive(PagePayloads.State s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PageScreen ps && ps.pos().equals(s.pos()) && ps.state.view() == s.view()) ps.update(s);
        else pending = s;
    }

    private float scale = 1f;
    private final int ih;
    private int sl, st;

    private double sc(double v) {
        return v / scale;
    }

    private void toScaled() {
        width = AppScale.width(scale);
        height = AppScale.height(scale);
        leftPos = sl;
        topPos = st;
        imageWidth = W;
        imageHeight = ih;
    }

    private void toReal() {
        width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        leftPos = Math.round(sl * scale);
        topPos = Math.round(st * scale);
        imageWidth = Math.round(W * scale);
        imageHeight = Math.round(ih * scale);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        toScaled();
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1f);
        try {
            draw(g, (int) sc(mx), (int) sc(my), pt);
        } finally {
            g.pose().popPose();
            toReal();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        toScaled();
        try {
            return clicked(sc(mx), sc(my), button);
        } finally {
            toReal();
        }
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        toScaled();
        try {
            return super.mouseReleased(sc(mx), sc(my), button);
        } finally {
            toReal();
        }
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        toScaled();
        try {
            return super.mouseDragged(sc(mx), sc(my), button, sc(dx), sc(dy));
        } finally {
            toReal();
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        toScaled();
        try {
            return scrolled(sc(mx), sc(my), sx, sy);
        } finally {
            toReal();
        }
    }

    @Override
    public void mouseMoved(double mx, double my) {
        toScaled();
        try {
            super.mouseMoved(sc(mx), sc(my));
        } finally {
            toReal();
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        toScaled();
        try {
            return keyed(key, scan, mods);
        } finally {
            toReal();
        }
    }
}
