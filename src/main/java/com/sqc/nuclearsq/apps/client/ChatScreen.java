package com.sqc.nuclearsq.apps.client;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.apps.AppMonitor;
import com.sqc.nuclearsq.apps.ChatPayloads;
import com.sqc.nuclearsq.economy.BankNet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

public class ChatScreen extends AppScreen {
    private static final int W = 300, H = 212, LIST_Y = 42, LIST_H = 132, LINE = 10;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    private ChatPayloads.State state;
    private EditBox input;
    private String target = "";
    private int scroll, refresh;

    public ChatScreen(ChatPayloads.State state) {
        super(Component.translatable("gui.nuclearsq.app_chat.title"));
        this.state = state;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_chat." + key, args);
    }

    public BlockPos pos() {
        return state.pos();
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H - AppUi.BAR) / 2;
    }

    private boolean online() {
        return state.link() == BankNet.Link.ONLINE.ordinal();
    }

    private boolean ready() {
        return state.loggedIn() && online();
    }

    @Override
    protected void init() {
        scale = AppScale.of(W, H + AppUi.BAR);
        width = AppScale.width(scale);
        height = AppScale.height(scale);
        input = addRenderableWidget(AppUi.box(font, 0, 0, 10, com.sqc.nuclearsq.economy.ChatData.MAX_TEXT, null));
        layout();
    }

    private void layout() {
        if (input == null) return;
        AppUi.place(input, left() + 6, top() + 180, W - 80, ready());
        input.setHint(target.isEmpty() ? t("hint_all") : t("hint_to", target));
        if (ready() && getFocused() == null) setFocused(input);
        if (getFocused() instanceof EditBox f && !f.visible) setFocused(null);
    }

    public void update(ChatPayloads.State s) {
        state = s;
        if (s.ok()) {
            input.setValue("");
            scroll = 0;
        }
        layout();
    }

    private void send(int op, String to, String text) {
        PacketDistributor.sendToServer(new ChatPayloads.Action(state.pos(), op, to, text));
    }

    private void submit() {
        if (!ready() || input.getValue().isBlank()) return;
        send(ChatPayloads.SEND, target, input.getValue());
    }

    private List<String> partners() {
        Set<String> out = new LinkedHashSet<>(state.online());
        for (int i = state.lines().size() - 1; i >= 0; i--) {
            ChatPayloads.Line l = state.lines().get(i);
            if (l.to().isEmpty()) continue;
            out.add(l.mine() ? l.to() : l.from());
        }
        if (!target.isEmpty()) out.add(target);
        return new ArrayList<>(out);
    }

    private List<Component> chips() {
        List<Component> out = new ArrayList<>();
        out.add(t("all"));
        for (String p : partners()) out.add(Component.literal(p));
        return out;
    }

    private int chipCount() {
        List<Component> c = chips();
        int cx = 0, n = 0;
        for (Component k : c) {
            int w = AppUi.chipWidth(font, k) + 4;
            if (cx + w > W - 12) break;
            cx += w;
            n++;
        }
        return n;
    }

    private int chipX(int i) {
        List<Component> c = chips();
        int cx = left() + 6;
        for (int k = 0; k < i; k++) cx += AppUi.chipWidth(font, c.get(k)) + 4;
        return cx;
    }

    private boolean shows(ChatPayloads.Line l) {
        if (target.isEmpty()) return true;
        if (l.to().isEmpty()) return false;
        return l.mine() ? l.to().equalsIgnoreCase(target) : l.from().equalsIgnoreCase(target);
    }

    private List<FormattedCharSequence> rows() {
        List<FormattedCharSequence> out = new ArrayList<>();
        for (ChatPayloads.Line l : state.lines()) {
            if (!shows(l)) continue;
            MutableComponent c = Component.literal(CLOCK.format(Instant.ofEpochMilli(System.currentTimeMillis() - l.ago() * 50)) + " ").withStyle(Style.EMPTY.withColor(AppUi.SOFT));
            c.append(Component.literal(l.from()).withStyle(Style.EMPTY.withColor(l.mine() ? AppUi.GREEN : AppUi.BLUE_HI)));
            if (!l.to().isEmpty()) {
                c.append(Component.literal(" \u2192 ").withStyle(Style.EMPTY.withColor(AppUi.MUTED)));
                c.append(Component.literal(l.to()).withStyle(Style.EMPTY.withColor(AppUi.AMBER)));
            }
            c.append(Component.literal(": ").withStyle(Style.EMPTY.withColor(AppUi.MUTED)));
            c.append(Component.literal(l.text()).withStyle(Style.EMPTY.withColor(l.to().isEmpty() ? AppUi.TEXT : AppUi.NOTE)));
            out.addAll(font.split(c, W - 26));
        }
        return out;
    }

    private int logoutX() {
        String name = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        return left() + 24 + font.width(name) + 8;
    }

    private int sendX() {
        return left() + W - 70;
    }

    @Override
    protected boolean clicked(double mx, double my, int button) {
        if (button == 0 && AppUi.toolsClick(mx, my)) return true;
        if (button == 0 && AppUi.barClick(mx, my, left(), top() + H, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, AppMonitor.CHAT, state.pos())) return true;
        if (button != 0 || !ready()) return super.clicked(mx, my, button);
        int y = top();
        if (AppUi.over(mx, my, logoutX(), y + 7, font.width(Component.translatable("gui.nuclearsq.app_login.logout")), 10)) {
            send(ChatPayloads.LOGOUT, "", "");
            return true;
        }
        if (AppUi.over(mx, my, sendX(), y + 180, 64, 16)) {
            submit();
            return true;
        }
        List<Component> c = chips();
        int n = chipCount();
        for (int i = 0; i < n; i++) {
            if (AppUi.over(mx, my, chipX(i), y + 27, AppUi.chipWidth(font, c.get(i)), 12)) {
                target = i == 0 ? "" : c.get(i).getString();
                scroll = 0;
                layout();
                return true;
            }
        }
        return super.clicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && getFocused() == input) {
            submit();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    protected boolean scrolled(double mx, double my, double sx, double sy) {
        int visible = LIST_H / LINE;
        scroll = Math.max(0, Math.min(Math.max(0, rows().size() - visible), scroll + (int) Math.signum(sy)));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float pt) {
        int x = left(), y = top();
        AppUi.window(g, x, y, W, H + AppUi.BAR);
        AppUi.bar(g, font, x, y + H, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, com.sqc.nuclearsq.apps.AppMonitor.CHAT, mx, my);
        header(g, mx, my, x, y);
        if (!online()) {
            AppUi.card(g, x + 6, y + 30, W - 12, 60);
            AppUi.text(g, font, Component.translatable("gui.nuclearsq.app_login.head.offline"), x + 12, y + 36, AppUi.RED);
            AppUi.wrap(g, font, Component.translatable("gui.nuclearsq.app_login.link." + BankNet.Link.values()[state.link()].id()), x + 12, y + 50,
                    W - 24, 4, AppUi.MUTED);
        } else if (!state.loggedIn()) {
            AppUi.card(g, x + 6, y + 30, W - 12, 50);
            AppUi.wrap(g, font, t("login_first"), x + 12, y + 38, W - 24, 4, AppUi.TEXT);
        } else {
            List<Component> c = chips();
            int n = chipCount();
            for (int i = 0; i < n; i++) {
                boolean active = i == 0 ? target.isEmpty() : c.get(i).getString().equalsIgnoreCase(target);
                AppUi.chip(g, font, c.get(i), chipX(i), y + 27, active, AppUi.over(mx, my, chipX(i), y + 27, AppUi.chipWidth(font, c.get(i)), 12));
            }
            AppUi.card(g, x + 6, y + LIST_Y, W - 12, LIST_H);
            List<FormattedCharSequence> rows = rows();
            int visible = LIST_H / LINE;
            scroll = Math.max(0, Math.min(Math.max(0, rows.size() - visible), scroll));
            if (rows.isEmpty()) AppUi.wrap(g, font, target.isEmpty() ? t("empty") : t("empty_to", target), x + 12, y + LIST_Y + 6, W - 24, 3, AppUi.MUTED);
            int end = rows.size() - scroll, start = Math.max(0, end - visible);
            for (int i = start; i < end; i++) g.drawString(font, rows.get(i), x + 12, y + LIST_Y + 3 + (i - start) * LINE, AppUi.TEXT, false);
            AppUi.scrollbar(g, x + W - 9, y + LIST_Y + 2, LIST_H - 4, Math.max(0, rows.size() - visible - scroll), visible, rows.size());
            AppUi.field(g, x + 6, y + 180, W - 80, 16, getFocused() == input, false);
            boolean can = !input.getValue().isBlank();
            AppUi.button(g, font, sendX(), y + 180, 64, 16, t("send"), AppUi.Kind.PRIMARY, can, can && AppUi.over(mx, my, sendX(), y + 180, 64, 16));
        }
        if (!state.message().isEmpty() && !state.ok()) AppUi.fit(g, font, t("msg." + state.message(), com.sqc.nuclearsq.economy.ChatData.MAX_TEXT), x + 8, y + H - 11, W - 16, AppUi.AMBER);
        super.draw(g, mx, my, pt);
    }

    private void header(GuiGraphics g, int mx, int my, int x, int y) {
        AppUi.head(g, x, y, W);
        int tr = AppUi.tools(g, font, x + W - 6, y + 5, mx, my, scale) - 4;
        AppUi.face(g, x + 6, y + 5, 12);
        String name = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        AppUi.text(g, font, Component.literal(name), x + 24, y + 7, AppUi.WHITE);
        if (ready()) {
            Component lo = Component.translatable("gui.nuclearsq.app_login.logout");
            AppUi.link(g, font, lo, logoutX(), y + 7, AppUi.over(mx, my, logoutX(), y + 7, font.width(lo), 10));
            AppUi.pill(g, font, t("online", state.online().size() + (state.loggedIn() ? 1 : 0)), tr, y + 5, AppUi.GREEN);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.distanceToSqr(state.pos().getX() + 0.5, state.pos().getY() + 0.5, state.pos().getZ() + 0.5) > 8.5 * 8.5) {
            onClose();
            return;
        }
        if (++refresh >= 100) {
            refresh = 0;
            send(ChatPayloads.OPEN, "", "");
        }
    }

    public static void receive(ChatPayloads.State s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ChatScreen cs && cs.pos().equals(s.pos())) cs.update(s);
        else if (s.message().isEmpty()) mc.setScreen(new ChatScreen(s));
    }
}
