package com.sqc.nuclearsq.apps.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.apps.AppAccounts;
import com.sqc.nuclearsq.apps.AppPayloads;
import com.sqc.nuclearsq.apps.BankPayloads;
import com.sqc.nuclearsq.economy.BankNet;
import com.sqc.nuclearsq.economy.EconomyData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class LoginMonitorScreen extends AppScreen {
    private static final int W = 300, H = 212, CW = 190;
    private static final int KONTO = 0, REQ = 1, LOANS = 2, LEDGER = 3, BUY = 4;

    private enum Mode { OFFLINE, CREATE, LOGIN, CHANGE, BANK }

    private AppPayloads.State state;
    private BankPayloads.State bank;
    private boolean changing, show, stay;
    private int tab, scroll, refresh;
    private Component msg = Component.empty();
    private boolean msgOk;
    private final EditBox[] pw = new EditBox[3];
    private EditBox sendName, sendAmount, loanName, loanAmount, loanRate, loanDays;
    private ItemStack tip = ItemStack.EMPTY;

    public LoginMonitorScreen(AppPayloads.State state) {
        super(Component.translatable("gui.nuclearsq.app_login.title"));
        this.state = state;
        this.stay = state.stay();
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_login." + key, args);
    }

    private static Component u(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_ui." + key, args);
    }

    private static Component b(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_bank." + key, args);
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

    private Mode mode() {
        if (!online()) return Mode.OFFLINE;
        if (changing) return Mode.CHANGE;
        if (state.loggedIn() && ClientAppSession.loggedIn()) return Mode.BANK;
        return state.account() ? Mode.LOGIN : Mode.CREATE;
    }

    public void update(AppPayloads.State s) {
        boolean was = state.loggedIn();
        state = s;
        if (!s.message().isEmpty()) {
            msg = t("msg." + s.message(), AppAccounts.MIN_LEN, AppAccounts.MAX_LEN, s.lockSeconds());
            if (!s.ok() && "wrong".equals(s.message())) msg = u("wrong_left", s.failsLeft());
            msgOk = s.ok();
            if (s.ok()) changing = false;
            for (EditBox f : pw) f.setValue("");
        }
        if (s.loggedIn() && (!was || bank == null)) openBank();
        if (!s.loggedIn()) bank = null;
        layout();
    }

    public void updateBank(BankPayloads.State s) {
        bank = s;
        if (!s.message().isEmpty()) {
            msg = b("msg." + s.message());
            msgOk = s.ok();
            if (s.ok()) {
                for (EditBox f : new EditBox[]{sendName, sendAmount, loanName, loanAmount}) f.setValue("");
            }
        }
        layout();
    }

    private void openBank() {
        PacketDistributor.sendToServer(new BankPayloads.Action(state.pos(), BankPayloads.OPEN, "", 0, 0, 0));
    }

    private void bankOp(int op, String name, long amount, int x, int y) {
        PacketDistributor.sendToServer(new BankPayloads.Action(state.pos(), op, name, amount, x, y));
    }

    private void loginOp(int op) {
        String c = op == AppPayloads.LOGIN ? (stay ? "1" : "") : pw[2].getValue();
        PacketDistributor.sendToServer(new AppPayloads.Action(state.pos(), op, pw[0].getValue(), pw[1].getValue(), c));
    }

    private int fieldCount() {
        return switch (mode()) {
            case CREATE -> 2;
            case LOGIN -> 1;
            case CHANGE -> 3;
            default -> 0;
        };
    }

    private String[] fieldLabels() {
        return switch (mode()) {
            case CREATE -> new String[]{"password", "repeat"};
            case LOGIN -> new String[]{"password"};
            case CHANGE -> new String[]{"old", "new", "repeat"};
            default -> new String[0];
        };
    }

    private int cardX() {
        return left() + (W - CW) / 2;
    }

    private int fieldY(int i) {
        return top() + 92 + i * 26;
    }

    private int afterFields() {
        return fieldY(fieldCount()) - 2;
    }

    @Override
    protected void init() {
        scale = AppScale.of(W, H + AppUi.BAR);
        width = AppScale.width(scale);
        height = AppScale.height(scale);
        for (int i = 0; i < pw.length; i++) {
            EditBox f = AppUi.box(font, 0, 0, 10, AppAccounts.MAX_LEN, null);
            f.setFormatter((s, p) -> show ? FormattedCharSequence.forward(s, Style.EMPTY) : FormattedCharSequence.forward("\u2022".repeat(s.length()), Style.EMPTY));
            pw[i] = addRenderableWidget(f);
        }
        sendName = addRenderableWidget(AppUi.box(font, 0, 0, 10, 16, "[A-Za-z0-9_]{0,16}"));
        sendAmount = addRenderableWidget(AppUi.box(font, 0, 0, 10, 12, "\\d{0,12}"));
        loanName = addRenderableWidget(AppUi.box(font, 0, 0, 10, 16, "[A-Za-z0-9_]{0,16}"));
        loanAmount = addRenderableWidget(AppUi.box(font, 0, 0, 10, 12, "\\d{0,12}"));
        loanRate = addRenderableWidget(AppUi.box(font, 0, 0, 10, 3, "\\d{0,3}"));
        loanDays = addRenderableWidget(AppUi.box(font, 0, 0, 10, 2, "\\d{0,2}"));
        if (loanRate.getValue().isEmpty()) loanRate.setValue("10");
        if (loanDays.getValue().isEmpty()) loanDays.setValue("7");
        layout();
        if (state.loggedIn()) openBank();
    }

    private void layout() {
        if (sendName == null) return;
        Mode m = mode();
        int n = fieldCount();
        for (int i = 0; i < pw.length; i++) AppUi.place(pw[i], cardX() + 8, fieldY(i) + 10, CW - 16 - (i == 0 ? 34 : 0), i < n);
        int x = left(), y = top();
        boolean konto = m == Mode.BANK && tab == KONTO, loans = m == Mode.BANK && tab == LOANS;
        AppUi.place(sendName, x + 158, y + 72, 130, konto);
        AppUi.place(sendAmount, x + 158, y + 102, 130, konto);
        AppUi.place(loanName, x + 12, y + 166, 66, loans);
        AppUi.place(loanAmount, x + 82, y + 166, 56, loans);
        AppUi.place(loanRate, x + 142, y + 166, 58, loans);
        AppUi.place(loanDays, x + 204, y + 166, 28, loans);
        if (getFocused() instanceof EditBox f && !f.visible) setFocused(null);
        if (n > 0 && !(getFocused() instanceof EditBox f && f.visible)) setFocused(pw[0]);
    }

    private record Btn(int x, int y, int w, int h, Component label, AppUi.Kind kind, boolean enabled, Runnable run) {}

    private List<Btn> buttons() {
        List<Btn> out = new ArrayList<>();
        int x = left(), y = top(), cx = cardX();
        Mode m = mode();
        switch (m) {
            case CREATE -> out.add(new Btn(cx + 8, afterFields() + 14, CW - 16, 16, t("create"), AppUi.Kind.PRIMARY, true, () -> loginOp(AppPayloads.CREATE)));
            case LOGIN -> out.add(new Btn(cx + 8, afterFields() + 30, CW - 16, 16, t("login"), AppUi.Kind.PRIMARY, state.lockSeconds() <= 0,
                    () -> loginOp(AppPayloads.LOGIN)));
            case CHANGE -> out.add(new Btn(cx + 8, afterFields() + 14, CW - 16, 16, u("save"), AppUi.Kind.PRIMARY, true, () -> loginOp(AppPayloads.CHANGE)));
            case BANK -> {
                if (bank == null) break;
                switch (tab) {
                    case KONTO -> {
                        out.add(new Btn(x + 12, y + 106, 63, 14, b("claim"), AppUi.Kind.PRIMARY, bank.proceeds() > 0 || bank.pickups() > 0,
                                () -> bankOp(BankPayloads.CLAIM, "", 0, 0, 0)));
                        out.add(new Btn(x + 79, y + 106, 63, 14, b("deposit"), AppUi.Kind.NORMAL, bank.coins() > 0,
                                () -> bankOp(BankPayloads.DEPOSIT, "", 0, 0, 0)));
                        boolean ready = !sendName.getValue().isEmpty() && AppUi.parse(sendAmount) > 0;
                        out.add(new Btn(x + 158, y + 122, 63, 14, b("send"), AppUi.Kind.PRIMARY, ready,
                                () -> bankOp(BankPayloads.TRANSFER, sendName.getValue(), AppUi.parse(sendAmount), 0, 0)));
                        out.add(new Btn(x + 225, y + 122, 63, 14, b("ask"), AppUi.Kind.NORMAL, ready,
                                () -> bankOp(BankPayloads.REQUEST, sendName.getValue(), AppUi.parse(sendAmount), 0, 0)));
                    }
                    case REQ -> {
                        List<BankPayloads.Req> list = bank.requests();
                        for (int i = 0; i < 6 && scroll + i < list.size(); i++) {
                            BankPayloads.Req r = list.get(scroll + i);
                            int ry = y + 46 + i * 25;
                            if (r.incoming()) {
                                out.add(new Btn(x + W - 104, ry + 5, 46, 14, b("pay"), AppUi.Kind.PRIMARY, true,
                                        () -> bankOp(BankPayloads.ANSWER_REQ, "", 0, r.id(), 1)));
                                out.add(new Btn(x + W - 54, ry + 5, 46, 14, b("no"), AppUi.Kind.NORMAL, true,
                                        () -> bankOp(BankPayloads.ANSWER_REQ, "", 0, r.id(), 0)));
                            } else {
                                out.add(new Btn(x + W - 84, ry + 5, 76, 14, b("withdraw_req"), AppUi.Kind.NORMAL, true,
                                        () -> bankOp(BankPayloads.CANCEL_REQ, "", 0, r.id(), 0)));
                            }
                        }
                    }
                    case LOANS -> {
                        List<BankPayloads.Loan> list = bank.loans();
                        for (int i = 0; i < 4 && scroll + i < list.size(); i++) {
                            BankPayloads.Loan l = list.get(scroll + i);
                            int ry = y + 46 + i * 25;
                            if (!l.active() && !l.lender()) {
                                out.add(new Btn(x + W - 114, ry + 5, 56, 14, b("accept"), AppUi.Kind.PRIMARY, true,
                                        () -> bankOp(BankPayloads.ANSWER_LOAN, "", 0, l.id(), 1)));
                                out.add(new Btn(x + W - 54, ry + 5, 46, 14, b("no"), AppUi.Kind.NORMAL, true,
                                        () -> bankOp(BankPayloads.ANSWER_LOAN, "", 0, l.id(), 0)));
                            } else if (!l.active()) {
                                out.add(new Btn(x + W - 84, ry + 5, 76, 14, b("withdraw_req"), AppUi.Kind.NORMAL, true,
                                        () -> bankOp(BankPayloads.CANCEL_LOAN, "", 0, l.id(), 0)));
                            } else if (!l.lender()) {
                                out.add(new Btn(x + W - 84, ry + 5, 76, 14, b("repay"), AppUi.Kind.PRIMARY, bank.balance() >= l.owed(),
                                        () -> bankOp(BankPayloads.REPAY, "", 0, l.id(), 0)));
                            }
                        }
                        boolean ready = !loanName.getValue().isEmpty() && AppUi.parse(loanAmount) > 0 && AppUi.parse(loanDays) > 0;
                        out.add(new Btn(x + 236, y + 166, 52, 16, b("lend"), AppUi.Kind.PRIMARY, ready,
                                () -> bankOp(BankPayloads.LOAN_OFFER, loanName.getValue(), AppUi.parse(loanAmount), (int) AppUi.parse(loanRate),
                                        (int) AppUi.parse(loanDays))));
                    }
                    case BUY -> out.add(new Btn(x + W - 76, y + 56, 64, 16, b("sell"), AppUi.Kind.PRIMARY, bank.handPrice() > 0 && bank.buybackLeft() > 0,
                            () -> bankOp(BankPayloads.SELL, "", 0, 0, 0)));
                    default -> { }
                }
            }
            default -> { }
        }
        return out;
    }

    private Component[] tabs() {
        int r = bank == null ? 0 : (int) bank.requests().stream().filter(BankPayloads.Req::incoming).count();
        int l = bank == null ? 0 : (int) bank.loans().stream().filter(x -> !x.active() && !x.lender()).count();
        return new Component[]{b("tab.account"), r > 0 ? b("tab.requests_n", r) : b("tab.requests"), l > 0 ? b("tab.loans_n", l) : b("tab.loans"),
                b("tab.ledger"), b("tab.buy")};
    }

    private int logoutX() {
        return left() + 24 + font.width(state.name()) + 8;
    }

    private int showX() {
        return cardX() + CW - 40;
    }

    private int stayY() {
        return afterFields() + 14;
    }

    private int linkY() {
        return mode() == Mode.LOGIN ? afterFields() + 52 : afterFields() + 36;
    }

    private Component linkLabel() {
        return mode() == Mode.LOGIN ? t("change") : u("back");
    }

    @Override
    protected boolean clicked(double mx, double my, int button) {
        if (button == 0 && AppUi.toolsClick(mx, my)) return true;
        if (button == 0 && AppUi.barClick(mx, my, left(), top() + H, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, 0, state.pos())) return true;
        if (button != 0) return super.clicked(mx, my, button);
        int x = left(), y = top();
        Mode m = mode();
        for (Btn bt : buttons()) {
            if (bt.enabled && AppUi.over(mx, my, bt.x, bt.y, bt.w, bt.h)) {
                bt.run.run();
                return true;
            }
        }
        if (m == Mode.BANK) {
            if (AppUi.over(mx, my, logoutX(), y + 7, font.width(t("logout")), 10)) {
                loginOp(AppPayloads.LOGOUT);
                return true;
            }
            int k = AppUi.tabAt(font, tabs(), x + 6, y + 26, mx, my);
            if (k >= 0) {
                tab = k;
                scroll = 0;
                layout();
                if (k == BUY) openBank();
                return true;
            }
            if (tab == KONTO && AppUi.over(mx, my, x + 12, y + 178, font.width(t("change")), 10)) {
                changing = true;
                layout();
                return true;
            }
        } else if (m == Mode.LOGIN || m == Mode.CHANGE || m == Mode.CREATE) {
            if (AppUi.over(mx, my, showX(), fieldY(0) + 10, 32, 16)) {
                show = !show;
                return true;
            }
            if (m == Mode.LOGIN && AppUi.over(mx, my, cardX() + 8, stayY(), CW - 16, 12)) {
                stay = !stay;
                return true;
            }
            if (m != Mode.CREATE && AppUi.over(mx, my, cardX() + 8, linkY(), font.width(linkLabel()), 10)) {
                changing = m == Mode.LOGIN;
                msg = Component.empty();
                layout();
                return true;
            }
        }
        return super.clicked(mx, my, button);
    }

    private int rows() {
        return switch (tab) {
            case REQ -> 6;
            case LOANS -> 4;
            case LEDGER -> 12;
            case BUY -> 21;
            default -> 0;
        };
    }

    private int total() {
        if (bank == null) return 0;
        return switch (tab) {
            case REQ -> bank.requests().size();
            case LOANS -> bank.loans().size();
            case LEDGER -> bank.ledger().size();
            case BUY -> bank.prices().size();
            default -> 0;
        };
    }

    @Override
    protected boolean scrolled(double mx, double my, double sx, double sy) {
        if (mode() == Mode.BANK && rows() > 0) {
            int step = tab == BUY ? 3 : 1;
            scroll = AppUi.clampScroll(scroll - (int) Math.signum(sy) * step, total(), rows());
            return true;
        }
        return super.scrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            Mode m = mode();
            int n = fieldCount();
            for (int i = 0; i < n - 1; i++) {
                if (getFocused() == pw[i]) {
                    setFocused(pw[i + 1]);
                    return true;
                }
            }
            if (n > 0) {
                loginOp(m == Mode.CREATE ? AppPayloads.CREATE : m == Mode.LOGIN ? AppPayloads.LOGIN : AppPayloads.CHANGE);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float pt) {
        int x = left(), y = top();
        tip = ItemStack.EMPTY;
        AppUi.window(g, x, y, W, H + AppUi.BAR);
        AppUi.bar(g, font, x, y + H, W, com.sqc.nuclearsq.apps.AppMonitor.ORDER, 0, mx, my);
        Mode m = mode();
        if (m == Mode.BANK) renderBank(g, mx, my, x, y);
        else renderLogin(g, mx, my, m);
        for (Btn bt : buttons()) AppUi.button(g, font, bt.x, bt.y, bt.w, bt.h, bt.label, bt.kind, bt.enabled, bt.enabled && AppUi.over(mx, my, bt.x, bt.y, bt.w, bt.h));
        super.draw(g, mx, my, pt);
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mx, my);
    }

    private void renderLogin(GuiGraphics g, int mx, int my, Mode m) {
        int cx = cardX(), y = top();
        AppUi.card(g, cx, y + 8, CW, H - 16);
        AppUi.face(g, cx + CW / 2 - 12, y + 16, 24);
        Component head = switch (m) {
            case OFFLINE -> t("head.offline");
            case CREATE -> t("create");
            case CHANGE -> t("head.change");
            default -> u("welcome");
        };
        AppUi.center(g, font, head, cx + CW / 2, y + 46, m == Mode.OFFLINE ? AppUi.RED : AppUi.WHITE);
        if (m == Mode.OFFLINE) {
            AppUi.wrap(g, font, Component.translatable("gui.nuclearsq.app_login.link." + BankNet.Link.values()[state.link()].id()), cx + 10, y + 64, CW - 20, 8,
                    AppUi.MUTED);
            return;
        }
        AppUi.text(g, font, u("user"), cx + 8, y + 58, AppUi.MUTED);
        AppUi.field(g, cx + 8, y + 68, CW - 16, 16, false, false);
        AppUi.face(g, cx + 12, y + 72, 8);
        AppUi.text(g, font, Component.literal(state.name()), cx + 24, y + 72, AppUi.TEXT);
        String[] labels = fieldLabels();
        boolean err = !msg.getString().isEmpty() && !msgOk;
        for (int i = 0; i < labels.length; i++) {
            int fy = fieldY(i);
            AppUi.text(g, font, t("field." + labels[i]), cx + 8, fy, AppUi.MUTED);
            AppUi.field(g, cx + 8, fy + 10, CW - 16, 16, getFocused() == pw[i], err && i == 0);
            if (i == 0) AppUi.link(g, font, u(show ? "hide" : "show"), showX(), fy + 14, AppUi.over(mx, my, showX(), fy + 10, 32, 16));
        }
        int ay = afterFields();
        if (state.lockSeconds() > 0) AppUi.fit(g, font, t("locked", state.lockSeconds()), cx + 8, ay + 2, CW - 16, AppUi.RED);
        else if (err) AppUi.fit(g, font, msg, cx + 8, ay + 2, CW - 16, AppUi.RED);
        else if (m == Mode.CREATE) AppUi.fit(g, font, t("hint.create", AppAccounts.MIN_LEN), cx + 8, ay + 2, CW - 16, AppUi.SOFT);
        if (m == Mode.LOGIN) {
            AppUi.toggle(g, cx + 8, stayY() + 1, stay);
            AppUi.fit(g, font, u("stay"), cx + 30, stayY() + 2, CW - 38, AppUi.TEXT);
        }
        if (m != Mode.CREATE) AppUi.link(g, font, linkLabel(), cx + 8, linkY(), AppUi.over(mx, my, cx + 8, linkY(), font.width(linkLabel()), 10));
        AppUi.center(g, font, u("one_login"), cx + CW / 2, y + H - 20, AppUi.SOFT);
    }

    private void header(GuiGraphics g, int mx, int my, int x, int y) {
        AppUi.head(g, x, y, W);
        int tr = AppUi.tools(g, font, x + W - 6, y + 5, mx, my, scale) - 4;
        AppUi.face(g, x + 6, y + 5, 12);
        AppUi.text(g, font, Component.literal(state.name()), x + 24, y + 7, AppUi.WHITE);
        AppUi.link(g, font, t("logout"), logoutX(), y + 7, AppUi.over(mx, my, logoutX(), y + 7, font.width(t("logout")), 10));
        if (bank != null) AppUi.pill(g, font, AppUi.coins(bank.balance()), tr, y + 5, AppUi.AMBER);
    }

    private void renderBank(GuiGraphics g, int mx, int my, int x, int y) {
        header(g, mx, my, x, y);
        AppUi.tabs(g, font, tabs(), tab, x + 6, y + 26, mx, my);
        if (bank == null) {
            AppUi.text(g, font, u("loading"), x + 12, y + 50, AppUi.MUTED);
        } else {
            switch (tab) {
                case KONTO -> renderKonto(g, mx, my, x, y);
                case REQ -> renderRequests(g, x, y);
                case LOANS -> renderLoans(g, x, y);
                case LEDGER -> renderLedger(g, x, y);
                default -> renderBuy(g, mx, my, x, y);
            }
        }
        if (!msg.getString().isEmpty()) AppUi.fit(g, font, msg, x + 8, y + H - 11, W - 16, msgOk ? AppUi.GREEN : AppUi.AMBER);
    }

    private void renderKonto(GuiGraphics g, int mx, int my, int x, int y) {
        AppUi.card(g, x + 6, y + 44, 142, 152);
        AppUi.text(g, font, b("balance"), x + 12, y + 50, AppUi.MUTED);
        Component n = Component.literal(AppUi.num(bank.balance()));
        AppUi.big(g, font, n, x + 12, y + 62, AppUi.WHITE);
        AppUi.text(g, font, u("coin_unit"), x + 14 + font.width(n) * 2, y + 70, AppUi.MUTED);
        AppUi.fit(g, font, b("proceeds", AppUi.num(bank.proceeds())), x + 12, y + 84, 130, bank.proceeds() > 0 ? AppUi.GREEN : AppUi.SOFT);
        if (bank.pickups() > 0) AppUi.fit(g, font, b("pickups", bank.pickups()), x + 12, y + 94, 130, AppUi.AMBER);
        AppUi.fit(g, font, b("in_inventory", AppUi.num(bank.coins())), x + 12, y + 124, 130, AppUi.SOFT);
        AppUi.link(g, font, t("change"), x + 12, y + 178, AppUi.over(mx, my, x + 12, y + 178, font.width(t("change")), 10));

        AppUi.card(g, x + 152, y + 44, 142, 152);
        AppUi.text(g, font, b("transfer"), x + 158, y + 50, AppUi.WHITE);
        AppUi.text(g, font, b("to"), x + 158, y + 62, AppUi.MUTED);
        AppUi.field(g, x + 158, y + 72, 130, 16, getFocused() == sendName, false);
        AppUi.text(g, font, b("amount"), x + 158, y + 92, AppUi.MUTED);
        AppUi.field(g, x + 158, y + 102, 130, 16, getFocused() == sendAmount, false);
        AppUi.text(g, font, b("recent"), x + 158, y + 144, AppUi.MUTED);
        List<BankPayloads.Line> lines = bank.ledger();
        if (lines.isEmpty()) AppUi.text(g, font, b("ledger_empty"), x + 158, y + 156, AppUi.SOFT);
        for (int i = 0; i < 3 && i < lines.size(); i++) {
            BankPayloads.Line l = lines.get(i);
            int ly = y + 156 + i * 12;
            AppUi.fit(g, font, kind(l), x + 158, ly, 80, AppUi.TEXT);
            AppUi.right(g, font, delta(l.delta()), x + 288, ly, l.delta() >= 0 ? AppUi.GREEN : AppUi.RED);
        }
    }

    private static Component delta(long v) {
        return Component.literal((v >= 0 ? "+" : "-") + AppUi.num(Math.abs(v)));
    }

    private static Component kind(BankPayloads.Line l) {
        return l.other().isEmpty() ? b("kind." + l.kind()) : b("kind_with", b("kind." + l.kind()), l.other());
    }

    private void renderRequests(GuiGraphics g, int x, int y) {
        List<BankPayloads.Req> list = bank.requests();
        if (list.isEmpty()) {
            AppUi.text(g, font, b("req.empty"), x + 12, y + 52, AppUi.MUTED);
            AppUi.wrap(g, font, b("req.hint"), x + 12, y + 66, W - 24, 3, AppUi.SOFT);
            return;
        }
        for (int i = 0; i < 6 && scroll + i < list.size(); i++) {
            BankPayloads.Req r = list.get(scroll + i);
            int ry = y + 46 + i * 25;
            AppUi.card(g, x + 6, ry, W - 12, 23);
            AppUi.fit(g, font, r.incoming() ? b("req.in", r.other(), AppUi.coins(r.amount())) : b("req.out", r.other(), AppUi.coins(r.amount())),
                    x + 12, ry + 4, W - 130, AppUi.TEXT);
            AppUi.fit(g, font, r.note().isEmpty() ? b(r.incoming() ? "req.in_hint" : "req.out_hint") : Component.literal(r.note()), x + 12, ry + 13,
                    W - 130, AppUi.SOFT);
        }
        AppUi.scrollbar(g, x + W - 4, y + 46, 150, scroll, 6, list.size());
    }

    private void renderLoans(GuiGraphics g, int x, int y) {
        List<BankPayloads.Loan> list = bank.loans();
        if (list.isEmpty()) AppUi.text(g, font, b("loan.empty"), x + 12, y + 52, AppUi.MUTED);
        for (int i = 0; i < 4 && scroll + i < list.size(); i++) {
            BankPayloads.Loan l = list.get(scroll + i);
            int ry = y + 46 + i * 25;
            AppUi.card(g, x + 6, ry, W - 12, 23);
            Component a, c;
            if (!l.active()) {
                a = l.lender() ? b("loan.offer_out", l.other(), AppUi.coins(l.amount())) : b("loan.offer_in", l.other(), AppUi.coins(l.amount()));
                c = b("loan.terms", AppUi.num(l.owed()), l.interest(), l.days());
            } else {
                a = l.lender() ? b("loan.owes_you", l.other(), AppUi.coins(l.owed())) : b("loan.you_owe", l.other(), AppUi.coins(l.owed()));
                c = l.left() > 0 ? b("loan.due", AppUi.time(l.left())) : b("loan.overdue");
            }
            AppUi.fit(g, font, a, x + 12, ry + 4, W - 130, AppUi.TEXT);
            AppUi.fit(g, font, c, x + 12, ry + 13, W - 130, l.active() && l.left() <= 0 ? AppUi.RED : AppUi.SOFT);
        }
        AppUi.scrollbar(g, x + W - 4, y + 46, 98, scroll, 4, list.size());
        AppUi.card(g, x + 6, y + 148, W - 12, 48);
        AppUi.text(g, font, b("loan.new"), x + 12, y + 152, AppUi.WHITE);
        String[] labels = {"to", "amount", "rate", "days"};
        int[] lx = {12, 82, 142, 204};
        EditBox[] boxes = {loanName, loanAmount, loanRate, loanDays};
        int[] lw = {66, 56, 58, 28};
        for (int i = 0; i < 4; i++) {
            AppUi.field(g, x + lx[i], y + 166, lw[i], 16, getFocused() == boxes[i], false);
            AppUi.fit(g, font, b("loan.f." + labels[i]), x + lx[i], y + 185, lw[i], AppUi.SOFT);
        }
        long amount = AppUi.parse(loanAmount);
        long rate = Math.min(EconomyData.MAX_INTEREST, AppUi.parse(loanRate));
        long back = amount + (amount * rate + 99) / 100;
        AppUi.fit(g, font, b("loan.form", AppUi.num(back), AppUi.parse(loanDays)), x + 110, y + 152, W - 122, AppUi.SOFT);
    }

    private void renderLedger(GuiGraphics g, int x, int y) {
        List<BankPayloads.Line> list = bank.ledger();
        if (list.isEmpty()) AppUi.text(g, font, b("ledger_empty"), x + 12, y + 52, AppUi.MUTED);
        AppUi.card(g, x + 6, y + 44, W - 12, 152);
        for (int i = 0; i < 12 && scroll + i < list.size(); i++) {
            BankPayloads.Line l = list.get(scroll + i);
            int ly = y + 49 + i * 12;
            if (i % 2 == 1) g.fill(x + 7, ly - 2, x + W - 7, ly + 10, AppUi.HI);
            AppUi.fit(g, font, AppUi.time(l.ago()), x + 12, ly, 56, AppUi.SOFT);
            AppUi.fit(g, font, kind(l), x + 70, ly, 160, AppUi.TEXT);
            AppUi.right(g, font, delta(l.delta()), x + W - 12, ly, l.delta() >= 0 ? AppUi.GREEN : AppUi.RED);
        }
        AppUi.scrollbar(g, x + W - 4, y + 46, 148, scroll, 12, list.size());
    }

    private void renderBuy(GuiGraphics g, int mx, int my, int x, int y) {
        AppUi.card(g, x + 6, y + 44, W - 12, 44);
        ItemStack hand = Minecraft.getInstance().player == null ? ItemStack.EMPTY : Minecraft.getInstance().player.getMainHandItem();
        if (hand.isEmpty()) {
            AppUi.text(g, font, b("buy.hand_empty"), x + 12, y + 52, AppUi.MUTED);
        } else {
            g.renderItem(hand, x + 12, y + 50);
            g.renderItemDecorations(font, hand, x + 12, y + 50);
            if (AppUi.over(mx, my, x + 12, y + 50, 16, 16)) tip = hand;
            AppUi.fit(g, font, hand.getHoverName(), x + 34, y + 50, W - 120, AppUi.WHITE);
            AppUi.fit(g, font, bank.handPrice() > 0 ? b("buy.each", AppUi.coins(bank.handPrice())) : b("buy.not"), x + 34, y + 60, W - 120,
                    bank.handPrice() > 0 ? AppUi.AMBER : AppUi.SOFT);
        }
        AppUi.fit(g, font, b("buy.left", AppUi.coins(bank.buybackLeft())), x + 12, y + 76, W - 24, bank.buybackLeft() > 0 ? AppUi.SOFT : AppUi.RED);
        List<BankPayloads.Price> list = bank.prices();
        for (int i = 0; i < 21 && scroll + i < list.size(); i++) {
            BankPayloads.Price p = list.get(scroll + i);
            int ix = x + 6 + (i % 3) * 96, iy = y + 92 + (i / 3) * 15;
            g.renderItem(p.item(), ix, iy - 1);
            if (AppUi.over(mx, my, ix, iy, 92, 15)) tip = p.item();
            AppUi.fit(g, font, AppUi.coins(p.price()), ix + 18, iy + 3, 74, AppUi.TEXT);
        }
        AppUi.scrollbar(g, x + W - 4, y + 92, 104, scroll / 3, 7, (list.size() + 2) / 3);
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
        if (mode() == Mode.BANK && ++refresh >= 100) {
            refresh = 0;
            openBank();
        }
    }

    public static void receive(AppPayloads.State s) {
        ClientAppSession.receive(s);
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LoginMonitorScreen ls && ls.pos().equals(s.pos())) ls.update(s);
        else if (s.message().isEmpty()) mc.setScreen(new LoginMonitorScreen(s));
    }

    public static void receiveBank(BankPayloads.State s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LoginMonitorScreen ls && ls.pos().equals(s.pos())) ls.updateBank(s);
    }
}
