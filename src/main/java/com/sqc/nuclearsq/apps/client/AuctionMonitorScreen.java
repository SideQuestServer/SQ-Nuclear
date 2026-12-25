package com.sqc.nuclearsq.apps.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.sqc.nuclearsq.apps.AuctionPayloads;
import com.sqc.nuclearsq.economy.Auctions;
import com.sqc.nuclearsq.economy.BankNet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class AuctionMonitorScreen extends AppScreen {
    private static final int W = 300, H = 212, ROW_H = 20, ROWS = 4, MARKET = 0, SELL = 1, PICKUP = 2;
    private static final int ALL = 0, MINE = 1, BIDS = 2;

    private AuctionPayloads.State state;
    private int tab, scroll, selected = -1, hours = 2, filter;
    private EditBox search, bidBox, startBox, buyBox;
    private ItemStack tip = ItemStack.EMPTY;

    public AuctionMonitorScreen(AuctionPayloads.State state) {
        super(Component.translatable("gui.nuclearsq.app_auction.title"));
        this.state = state;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_auction." + key, args);
    }

    private static Component u(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_auction.ui." + key, args);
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
        search = addRenderableWidget(AppUi.box(font, 0, 0, 10, 32, null));
        search.setHint(u("search"));
        search.setResponder(s -> scroll = 0);
        bidBox = addRenderableWidget(AppUi.box(font, 0, 0, 10, 10, "\\d{0,10}"));
        startBox = addRenderableWidget(AppUi.box(font, 0, 0, 10, 10, "\\d{0,10}"));
        buyBox = addRenderableWidget(AppUi.box(font, 0, 0, 10, 10, "\\d{0,10}"));
        layout();
    }

    private void layout() {
        if (search == null) return;
        int x = left(), y = top();
        boolean r = ready();
        AuctionPayloads.Entry e = entry();
        AppUi.place(search, x + 6, y + 44, 140, r && tab == MARKET);
        AppUi.place(bidBox, x + 40, y + 176, 70, r && tab == MARKET && e != null && !e.mine());
        AppUi.place(startBox, x + 12, y + 96, 130, r && tab == SELL);
        AppUi.place(buyBox, x + 158, y + 96, 130, r && tab == SELL);
        if (getFocused() instanceof EditBox f && !f.visible) setFocused(null);
    }

    private AuctionPayloads.Entry entry() {
        for (AuctionPayloads.Entry e : state.entries()) if (e.id() == selected) return e;
        return null;
    }

    private List<AuctionPayloads.Entry> shown() {
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        List<AuctionPayloads.Entry> out = new ArrayList<>();
        for (AuctionPayloads.Entry e : state.entries()) {
            if (filter == MINE && !e.mine()) continue;
            if (filter == BIDS && !e.leading()) continue;
            if (!q.isEmpty() && !e.stack().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)
                    && !e.seller().toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(e);
        }
        return out;
    }

    public void update(AuctionPayloads.State s) {
        state = s;
        scroll = AppUi.clampScroll(scroll, shown().size(), ROWS);
        AuctionPayloads.Entry e = entry();
        if (e == null) selected = -1;
        if (s.ok()) {
            if (e != null) bidBox.setValue(String.valueOf(e.minBid()));
            startBox.setValue("");
            buyBox.setValue("");
        }
        layout();
    }

    private void send(int op, int id, long a, long b, int c) {
        PacketDistributor.sendToServer(new AuctionPayloads.Action(state.pos(), op, id, a, b, c));
    }

    private record Btn(int x, int y, int w, int h, Component label, AppUi.Kind kind, boolean enabled, Runnable run) {}

    private ItemStack hand() {
        return Minecraft.getInstance().player == null ? ItemStack.EMPTY : Minecraft.getInstance().player.getMainHandItem();
    }

    private List<Btn> buttons() {
        List<Btn> out = new ArrayList<>();
        int x = left(), y = top();
        if (!ready()) return out;
        AuctionPayloads.Entry e = entry();
        switch (tab) {
            case MARKET -> {
                if (e == null) break;
                if (e.mine()) {
                    out.add(new Btn(x + W - 96, y + 176, 84, 16, t("cancel"), AppUi.Kind.DANGER, e.bids() == 0,
                            () -> send(AuctionPayloads.CANCEL, e.id(), 0, 0, 0)));
                } else {
                    out.add(new Btn(x + 114, y + 176, 56, 16, t("bid"), AppUi.Kind.PRIMARY, AppUi.parse(bidBox) >= e.minBid(),
                            () -> send(AuctionPayloads.BID, e.id(), AppUi.parse(bidBox), 0, 0)));
                    if (e.buyout() > 0) out.add(new Btn(x + 174, y + 176, W - 186, 16, u("buy_now"), AppUi.Kind.NORMAL, state.balance() >= e.buyout(),
                            () -> send(AuctionPayloads.BUYOUT, e.id(), 0, 0, 0)));
                }
            }
            case SELL -> out.add(new Btn(x + 12, y + 162, W - 24, 18, u("sell_button"), AppUi.Kind.PRIMARY, !hand().isEmpty() && AppUi.parse(startBox) > 0,
                    () -> send(AuctionPayloads.CREATE, 0, AppUi.parse(startBox), AppUi.parse(buyBox), Auctions.HOURS[hours])));
            default -> out.add(new Btn(x + 12, y + 172, W - 24, 18, t("take"), AppUi.Kind.PRIMARY, !state.pickups().isEmpty(),
                    () -> send(AuctionPayloads.TAKE, 0, 0, 0, 0)));
        }
        return out;
    }

    private Component[] tabs() {
        return new Component[]{t("tab.market", state.entries().size()), t("tab.sell"), t("tab.pickup", state.pickups().size())};
    }

    private Component[] filters() {
        return new Component[]{u("all"), u("mine"), u("bids")};
    }

    private int filterX(int i) {
        int cx = left() + 152;
        for (int k = 0; k < i; k++) cx += AppUi.chipWidth(font, filters()[k]) + 4;
        return cx;
    }

    private int hourX(int i) {
        return left() + 12 + i * ((W - 24) / Auctions.HOURS.length);
    }

    private int logoutX() {
        String name = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        return left() + 24 + font.width(name) + 8;
    }

    @Override
    protected boolean clicked(double mx, double my, int button) {
        if (button == 0 && AppUi.toolsClick(mx, my)) return true;
        if (button == 0 && AppUi.barClick(mx, my, left(), top() + H, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, 1, state.pos())) return true;
        if (button != 0) return super.clicked(mx, my, button);
        int x = left(), y = top();
        for (Btn b : buttons()) {
            if (b.enabled && AppUi.over(mx, my, b.x, b.y, b.w, b.h)) {
                b.run.run();
                return true;
            }
        }
        if (!ready()) return super.clicked(mx, my, button);
        if (AppUi.over(mx, my, logoutX(), y + 7, font.width(Component.translatable("gui.nuclearsq.app_login.logout")), 10)) {
            send(AuctionPayloads.LOGOUT, 0, 0, 0, 0);
            return true;
        }
        int k = AppUi.tabAt(font, tabs(), x + 6, y + 26, mx, my);
        if (k >= 0) {
            tab = k;
            scroll = 0;
            layout();
            return true;
        }
        if (tab == MARKET) {
            for (int i = 0; i < 3; i++) {
                if (AppUi.over(mx, my, filterX(i), y + 46, AppUi.chipWidth(font, filters()[i]), 12)) {
                    filter = i;
                    scroll = 0;
                    return true;
                }
            }
            List<AuctionPayloads.Entry> list = shown();
            for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
                if (AppUi.over(mx, my, x + 6, y + 64 + i * ROW_H, W - 12, ROW_H - 1)) {
                    AuctionPayloads.Entry e = list.get(scroll + i);
                    selected = e.id();
                    bidBox.setValue(String.valueOf(e.minBid()));
                    layout();
                    return true;
                }
            }
        }
        if (tab == SELL) {
            for (int i = 0; i < Auctions.HOURS.length; i++) {
                if (AppUi.over(mx, my, hourX(i), y + 132, (W - 24) / Auctions.HOURS.length - 4, 14)) {
                    hours = i;
                    return true;
                }
            }
        }
        return super.clicked(mx, my, button);
    }

    @Override
    protected boolean scrolled(double mx, double my, double sx, double sy) {
        if (tab == MARKET) {
            scroll = AppUi.clampScroll(scroll - (int) Math.signum(sy), shown().size(), ROWS);
            return true;
        }
        return super.scrolled(mx, my, sx, sy);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float pt) {
        int x = left(), y = top();
        tip = ItemStack.EMPTY;
        AppUi.window(g, x, y, W, H + AppUi.BAR);
        AppUi.bar(g, font, x, y + H, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, 1, mx, my);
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
            AppUi.tabs(g, font, tabs(), tab, x + 6, y + 26, mx, my);
            if (tab == MARKET) renderMarket(g, mx, my, x, y);
            else if (tab == SELL) renderSell(g, mx, my, x, y);
            else renderPickup(g, mx, my, x, y);
        }
        for (Btn b : buttons()) AppUi.button(g, font, b.x, b.y, b.w, b.h, b.label, b.kind, b.enabled, b.enabled && AppUi.over(mx, my, b.x, b.y, b.w, b.h));
        if (!state.message().isEmpty()) AppUi.fit(g, font, t("msg." + state.message()), x + 8, y + H - 11, W - 16, state.ok() ? AppUi.GREEN : AppUi.AMBER);
        super.draw(g, mx, my, pt);
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mx, my);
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
            AppUi.pill(g, font, AppUi.coins(state.balance()), tr, y + 5, AppUi.AMBER);
        }
    }

    private Component when(AuctionPayloads.Entry e) {
        return e.extended() ? u("extended") : u("left", AppUi.time(e.left()));
    }

    private void renderMarket(GuiGraphics g, int mx, int my, int x, int y) {
        AppUi.field(g, x + 6, y + 44, 140, 16, getFocused() == search, false);
        Component[] f = filters();
        for (int i = 0; i < 3; i++) AppUi.chip(g, font, f[i], filterX(i), y + 46, filter == i, AppUi.over(mx, my, filterX(i), y + 46, AppUi.chipWidth(font, f[i]), 12));
        List<AuctionPayloads.Entry> list = shown();
        if (list.isEmpty()) AppUi.text(g, font, state.entries().isEmpty() ? t("empty") : u("no_match"), x + 12, y + 70, AppUi.MUTED);
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            AuctionPayloads.Entry e = list.get(scroll + i);
            int ry = y + 64 + i * ROW_H;
            boolean hv = AppUi.over(mx, my, x + 6, ry, W - 12, ROW_H - 1);
            g.fill(x + 6, ry, x + W - 6, ry + ROW_H - 1, e.id() == selected ? AppUi.HI : hv ? AppUi.ROW_HI : AppUi.CARD);
            if (e.id() == selected) g.fill(x + 6, ry, x + 8, ry + ROW_H - 1, AppUi.BLUE);
            g.renderItem(e.stack(), x + 10, ry + 2);
            if (AppUi.over(mx, my, x + 10, ry + 2, 16, 16)) tip = e.stack();
            AppUi.fit(g, font, e.stack().getHoverName(), x + 30, ry + 2, 150, e.mine() ? AppUi.BLUE_HI : AppUi.WHITE);
            AppUi.fit(g, font, u(e.leading() ? "row_leading" : "row", e.stack().getCount(), e.seller(), e.bids()), x + 30, ry + 11, 150,
                    e.leading() ? AppUi.GREEN : AppUi.SOFT);
            AppUi.right(g, font, AppUi.coins(e.price()), x + W - 12, ry + 2, AppUi.AMBER);
            AppUi.right(g, font, when(e), x + W - 12, ry + 11, e.extended() ? AppUi.AMBER : AppUi.SOFT);
        }
        AppUi.scrollbar(g, x + W - 4, y + 64, ROWS * ROW_H, scroll, ROWS, list.size());
        AuctionPayloads.Entry e = entry();
        AppUi.card(g, x + 6, y + 148, W - 12, 48);
        if (e == null) {
            AppUi.text(g, font, list.isEmpty() ? u("hint_sell") : t("pick"), x + 12, y + 156, AppUi.SOFT);
            return;
        }
        g.renderItem(e.stack(), x + 12, y + 154);
        g.renderItemDecorations(font, e.stack(), x + 12, y + 154);
        if (AppUi.over(mx, my, x + 12, y + 154, 16, 16)) tip = e.stack();
        AppUi.fit(g, font, e.stack().getHoverName(), x + 34, y + 153, 140, AppUi.WHITE);
        Component info = e.buyout() > 0 ? u("min_buy", AppUi.num(e.minBid()), AppUi.num(e.buyout())) : u("min_only", AppUi.num(e.minBid()));
        AppUi.fit(g, font, info, x + 34, y + 163, W - 46, AppUi.MUTED);
        if (e.mine()) {
            AppUi.fit(g, font, e.bids() == 0 ? t("mine") : t("mine_bids", e.bids()), x + 12, y + 180, W - 112, AppUi.SOFT);
        } else {
            AppUi.text(g, font, u("bid_label"), x + 12, y + 180, AppUi.MUTED);
            AppUi.field(g, x + 40, y + 176, 70, 16, getFocused() == bidBox, AppUi.parse(bidBox) > 0 && AppUi.parse(bidBox) < e.minBid());
        }
    }

    private void renderSell(GuiGraphics g, int mx, int my, int x, int y) {
        ItemStack hand = hand();
        AppUi.card(g, x + 6, y + 44, W - 12, 34);
        if (hand.isEmpty()) {
            AppUi.text(g, font, t("hand_empty"), x + 12, y + 56, AppUi.AMBER);
        } else {
            g.renderItem(hand, x + 12, y + 53);
            g.renderItemDecorations(font, hand, x + 12, y + 53);
            if (AppUi.over(mx, my, x + 12, y + 53, 16, 16)) tip = hand;
            AppUi.fit(g, font, hand.getHoverName(), x + 34, y + 52, W - 46, AppUi.WHITE);
            AppUi.fit(g, font, u("stack", hand.getCount()), x + 34, y + 62, W - 46, AppUi.SOFT);
        }
        AppUi.text(g, font, t("field.start"), x + 12, y + 86, AppUi.MUTED);
        AppUi.field(g, x + 12, y + 96, 130, 16, getFocused() == startBox, false);
        AppUi.fit(g, font, t("field.buyout"), x + 158, y + 86, 130, AppUi.MUTED);
        AppUi.field(g, x + 158, y + 96, 130, 16, getFocused() == buyBox, false);
        AppUi.text(g, font, u("duration"), x + 12, y + 120, AppUi.MUTED);
        int sw = (W - 24) / Auctions.HOURS.length - 4;
        for (int i = 0; i < Auctions.HOURS.length; i++) {
            boolean hv = AppUi.over(mx, my, hourX(i), y + 132, sw, 14);
            g.fill(hourX(i), y + 132, hourX(i) + sw, y + 146, hours == i ? AppUi.BLUE : hv ? AppUi.BTN_HI : AppUi.BTN);
            AppUi.center(g, font, t("hours", Auctions.HOURS[i]), hourX(i) + sw / 2, y + 135, hours == i ? AppUi.ON : AppUi.WHITE);
        }
        AppUi.fit(g, font, t("fee"), x + 12, y + 150, W - 24, AppUi.SOFT);
        AppUi.fit(g, font, t("sell_hint", Auctions.MAX_PER_PLAYER), x + 12, y + 184, W - 24, AppUi.SOFT);
    }

    private void renderPickup(GuiGraphics g, int mx, int my, int x, int y) {
        List<ItemStack> list = state.pickups();
        AppUi.card(g, x + 6, y + 44, W - 12, 122);
        if (list.isEmpty()) AppUi.text(g, font, t("pickup_empty"), x + 12, y + 52, AppUi.MUTED);
        for (int i = 0; i < list.size() && i < 75; i++) {
            int ix = x + 12 + (i % 15) * 18, iy = y + 50 + (i / 15) * 18;
            g.renderItem(list.get(i), ix, iy);
            g.renderItemDecorations(font, list.get(i), ix, iy);
            if (AppUi.over(mx, my, ix, iy, 16, 16)) tip = list.get(i);
        }
        AppUi.fit(g, font, u("pickup_any"), x + 12, y + 152, W - 24, AppUi.SOFT);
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
        }
    }

    public static void receive(AuctionPayloads.State s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AuctionMonitorScreen as && as.pos().equals(s.pos())) as.update(s);
        else if (s.message().isEmpty()) mc.setScreen(new AuctionMonitorScreen(s));
    }
}
