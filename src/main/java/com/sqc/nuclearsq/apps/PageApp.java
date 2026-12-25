package com.sqc.nuclearsq.apps;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToLongFunction;

import com.sqc.nuclearsq.economy.BankException;
import com.sqc.nuclearsq.economy.BankNet;
import com.sqc.nuclearsq.economy.EconomyData;
import com.sqc.nuclearsq.economy.Exchange;
import com.sqc.nuclearsq.economy.Jobs;
import com.sqc.nuclearsq.games.Games;
import com.sqc.nuclearsq.games.GamesArena;
import com.sqc.nuclearsq.network.PacketLimit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class PageApp {
    private PageApp() {}

    static final int GREEN = 0xFF46C46A, AMBER = 0xFFE8A33D, RED = 0xFFE05A5A, TEXT = 0xFFDDDDE0, MUTED = 0xFF8E8E96, BLUE = 0xFF6A93F5;

    private static final Set<String> OK = Set.of("placed", "stored", "taken", "cancelled", "sent", "claimed", "posted", "delivered", "challenged", "accepted", "declined", "withdrawn", "queued", "unqueued");
    private static final Set<String> OWN = Set.of("item", "qty", "items", "own", "gone", "not_own", "limit", "blocked", "hand", "price",
            "good", "empty", "space", "stock", "nothing");
    private static final String[][] ERRORS = {{"unknown good", "good"}, {"price must be", "price"}, {"quantity must be", "qty"},
            {"too many open orders", "limit"}, {"order book is full", "limit"}, {"no tradable goods", "hand"}, {"not enough in storage", "stock"},
            {"not enough free space", "space"}, {"no open order", "gone"}, {"this is not your order", "not_own"}};

    public record Built(Component info, List<Component> tabs, List<Integer> widths, List<PagePayloads.Row> rows, List<PagePayloads.Field> fields,
                 List<PagePayloads.Btn> form, Component chartTitle, Component chartSub, String chartIcon, int range, List<Long> chart) {
        public Built(Component info, List<Component> tabs, List<Integer> widths, List<PagePayloads.Row> rows, List<PagePayloads.Field> fields,
                     List<PagePayloads.Btn> form) {
            this(info, tabs, widths, rows, fields, form, Component.empty(), Component.empty(), "", 0, List.of());
        }
    }

    static final int[] RANGES = {24, 168, 720};

    static String icon(String good) {
        return good == null ? "" : good;
    }

    static String id(ItemStack s) {
        return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    static Component change(long permille) {
        int c = permille > 0 ? GREEN : permille < 0 ? RED : MUTED;
        return Component.literal((permille >= 0 ? "+" : "") + String.format(java.util.Locale.ROOT, "%.1f %%", permille / 10.0)).withColor(c & 0xFFFFFF);
    }

    static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.app_page." + key, args);
    }

    static Component num(long v) {
        return Component.literal(String.format(java.util.Locale.ROOT, "%,d", v).replace(',', '.'));
    }

    static Component coins(long v) {
        return t("coins", String.format(java.util.Locale.ROOT, "%,d", v).replace(',', '.'));
    }

    static PagePayloads.Btn btn(String op, String arg, String label, int kind) {
        return new PagePayloads.Btn(op, arg, t("btn." + label), kind);
    }

    static PagePayloads.Row row(int color, List<PagePayloads.Btn> btns, Component... cols) {
        return new PagePayloads.Row(List.of(cols), color, btns);
    }

    static PagePayloads.Field field(String id, int max, boolean num) {
        return new PagePayloads.Field(id, t("field." + id), max, num);
    }

    static Component itemName(String good) {
        return new ItemStack(Exchange.itemOf(good)).getHoverName();
    }

    static long parse(List<String> f, int i, long empty) {
        if (i >= f.size() || f.get(i).isBlank()) return empty;
        return Long.parseLong(f.get(i).replace(".", "").replace(",", "").trim());
    }

    static String text(List<String> f, int i) {
        return i < f.size() ? f.get(i).strip() : "";
    }

    static boolean login(int view) {
        return view == AppMonitor.EXCHANGE || view == AppMonitor.POST || view == AppMonitor.JOBS;
    }

    static boolean bank(int view) {
        return view != AppMonitor.GAMES;
    }

    static boolean known(int view) {
        return view >= AppMonitor.EXCHANGE && view < AppMonitor.VIEWS && view != AppMonitor.PLANT;
    }

    public static void handle(PagePayloads.Action a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && PacketLimit.allow(sp, "app_page", 6)) apply(sp, a);
        });
    }

    static long now(ServerPlayer sp) {
        return sp.server.overworld().getGameTime();
    }

    static String key(BankException e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (OWN.contains(m)) return m;
        for (String[] k : ERRORS) if (m.startsWith(k[0]) || m.contains(k[0])) return k[1];
        return BankApp.key(e);
    }

    public static String apply(ServerPlayer sp, PagePayloads.Action a) {
        BlockPos pos = a.pos();
        int view = a.view();
        if (!known(view) || !LoginMonitor.inReach(sp, pos) || !(sp.level().getBlockState(pos).getBlock() instanceof AppMonitorBlock)) return "far";
        AppTerminal.use(sp, sp.level(), pos);
        String msg = "";
        String op = a.op();
        if (op.equals("logout")) {
            AppSessions.logout(sp);
        } else if (view == AppMonitor.GAMES && !op.equals("open") && !op.equals("tab")) {
            msg = games(sp, a.tab(), op, a.arg());
        } else if (!op.equals("open") && !op.equals("tab")) {
            if (bank(view) && !BankNet.online(sp.level(), pos)) msg = "offline";
            else if (login(view) && !AppSessions.use(sp)) msg = "not_in";
            else {
                try {
                    msg = act(sp, pos, view, a.tab(), op, a.arg(), a.fields());
                } catch (BankException e) {
                    msg = key(e);
                } catch (NumberFormatException | ArithmeticException e) {
                    msg = "amount";
                }
            }
        }
        send(sp, pos, view, a.tab(), msg);
        return msg;
    }

    static String act(ServerPlayer sp, BlockPos pos, int view, int tab, String op, String arg, List<String> f) {
        UUID me = sp.getUUID();
        EconomyData d = EconomyData.get(sp.server);
        d.touch(me, sp.getGameProfile().getName());
        long now = now(sp);
        AppTerminal term = AppTerminal.at(sp.level(), pos);
        if (term == null) throw new BankException("error");
        switch (view) {
            case AppMonitor.EXCHANGE -> {
                switch (op) {
                    case "buy", "sell" -> {
                        PageMenu m = menu(sp, pos);
                        String good = m == null || m.good == null ? "" : m.good;
                        d.exchange().place(me, op.equals("buy") ? Exchange.Side.BUY : Exchange.Side.SELL, good, parse(f, 0, 0), parse(f, 1, 0), now);
                        return "placed";
                    }
                    case "pick", "back", "range" -> {
                        PageMenu m = menu(sp, pos);
                        if (m == null) throw new BankException("error");
                        if (op.equals("pick")) {
                            if (!Exchange.isGood(arg)) throw new BankException("good");
                            m.good = arg;
                        } else if (op.equals("back")) m.good = null;
                        else m.range = Math.max(0, Math.min(RANGES.length - 1, Integer.parseInt(arg)));
                        return "";
                    }
                    case "deposit" -> {
                        PageMenu m = menu(sp, pos);
                        ItemStack t = m == null ? ItemStack.EMPTY : m.tray();
                        if (t.isEmpty()) term.exchangeDeposit();
                        else {
                            String id = BuiltInRegistries.ITEM.getKey(t.getItem()).toString();
                            if (!Exchange.isGood(id) || !t.getComponentsPatch().isEmpty()) throw new BankException("good");
                            d.exchange().depositGoods(me, java.util.Map.of(id, (long) t.getCount()), now);
                            m.setTray(ItemStack.EMPTY);
                        }
                        return "stored";
                    }
                    case "withdraw" -> {
                        long have = d.exchange().stock(me, arg);
                        long q = parse(f, 0, Math.min(have, Exchange.MAX_WITHDRAW));
                        term.exchangeWithdraw(arg, q);
                        return "taken";
                    }
                    case "cancel" -> {
                        d.exchange().cancel(me, Integer.parseInt(arg), now);
                        return "cancelled";
                    }
                    default -> throw new BankException("error");
                }
            }
            case AppMonitor.POST -> {
                if (op.equals("claim")) {
                    AppTerminal.Claimed c = term.claim();
                    if (c.money() == 0 && c.moved() == 0) throw new BankException(c.waiting() > 0 ? "space" : "nothing");
                    return "claimed";
                }
                if (!op.equals("send")) throw new BankException("error");
                ItemStack hand = goods(sp, pos);
                if (hand.isEmpty()) throw new BankException("hand");
                long n = parse(f, 1, hand.getCount());
                if (n < 1 || n > hand.getCount()) throw new BankException("qty");
                String to = text(f, 0);
                if (to.isEmpty()) throw new BankException("no account named ''");
                d.post(me, to, hand.copyWithCount((int) n), now);
                hand.shrink((int) n);
                sp.getInventory().setChanged();
                sp.containerMenu.broadcastChanges();
                return "sent";
            }
            case AppMonitor.JOBS -> {
                switch (op) {
                    case "create" -> {
                        String good = text(f, 0);
                        if (good.isEmpty()) {
                            ItemStack hand = goods(sp, pos);
                            if (hand.isEmpty()) throw new BankException("item");
                            good = BuiltInRegistries.ITEM.getKey(hand.getItem()).toString();
                        }
                        d.jobs().create(me, good, parse(f, 1, 0), parse(f, 2, 0), now);
                        return "posted";
                    }
                    case "deliver" -> {
                        PageMenu m = menu(sp, pos);
                        if (m != null && !m.tray().isEmpty()) {
                            sp.getInventory().placeItemBackInInventory(m.tray().copy());
                            m.setTray(ItemStack.EMPTY);
                        }
                        d.jobs().deliver(me, sp.getInventory(), Integer.parseInt(arg), now);
                        return "delivered";
                    }
                    case "cancel" -> {
                        d.jobs().cancel(me, Integer.parseInt(arg), now);
                        return "cancelled";
                    }
                    default -> throw new BankException("error");
                }
            }
            default -> throw new BankException("error");
        }
    }

    @javax.annotation.Nullable
    static PageMenu menu(ServerPlayer sp, BlockPos pos) {
        return sp.containerMenu instanceof PageMenu m && m.pos.equals(pos) ? m : null;
    }

    static ItemStack goods(ServerPlayer sp, BlockPos pos) {
        PageMenu m = menu(sp, pos);
        return m != null && !m.tray().isEmpty() ? m.tray() : sp.getMainHandItem();
    }

    static Built build(ServerPlayer sp, BlockPos pos, int view, int tab, boolean in) {
        return switch (view) {
            case AppMonitor.EXCHANGE -> exchange(sp, pos, tab, in);
            case AppMonitor.POST -> post(sp, pos, tab, in);
            case AppMonitor.JOBS -> jobs(sp, pos, tab, in);
            case AppMonitor.GAMES -> games(sp, tab);
            default -> ranking(sp, tab);
        };
    }

    static List<Component> tabs(String app, String... ids) {
        List<Component> out = new ArrayList<>();
        for (String id : ids) out.add(t(app + ".tab." + id));
        return out;
    }

    static Built exchange(ServerPlayer sp, BlockPos pos, int tab, boolean in) {
        List<Component> tabs = tabs("exchange", "prices", "stock", "orders");
        List<PagePayloads.Row> rows = new ArrayList<>();
        Component info = Component.empty();
        List<PagePayloads.Btn> store = List.of(btn("deposit", "", "deposit", PagePayloads.NORMAL));
        if (!in) return new Built(info, tabs, List.of(1), rows, List.of(), List.of());
        EconomyData d = EconomyData.get(sp.server);
        Exchange x = d.exchange();
        UUID me = sp.getUUID();
        long now = now(sp);
        info = coins(d.account(me).balance);
        PageMenu m = menu(sp, pos);
        if (tab == 1) {
            for (String g : Exchange.goods()) {
                long n = x.stock(me, g);
                if (n > 0) rows.add(icon(row(TEXT, List.of(btn("pick", g, "trade", PagePayloads.NORMAL), btn("withdraw", g, "withdraw", PagePayloads.NORMAL)),
                        itemName(g), num(n)), g));
            }
            if (rows.isEmpty()) rows.add(row(MUTED, List.of(), t("exchange.no_stock")));
            return new Built(info, tabs, List.of(5, 2), rows, List.of(field("qty", 7, true)), store);
        }
        if (tab == 2) {
            for (Exchange.Order o : x.ordersOf(me)) {
                rows.add(icon(row(o.side == Exchange.Side.BUY ? GREEN : AMBER, List.of(btn("cancel", Integer.toString(o.id), "cancel", PagePayloads.DANGER)),
                        t("exchange.side." + o.side.id()), itemName(o.good), coins(o.price), num(o.qty)), o.good));
            }
            if (rows.isEmpty()) rows.add(row(MUTED, List.of(), t("exchange.no_orders")));
            return new Built(info, tabs, List.of(2, 5, 3, 2), rows, List.of(), List.of());
        }
        String good = m == null ? null : m.good;
        if (good == null || !Exchange.isGood(good)) {
            String tray = m == null ? "" : id(m.tray());
            if (Exchange.isGood(tray)) rows.add(icon(row(BLUE, List.of(btn("pick", tray, "trade", PagePayloads.PRIMARY)), t("exchange.in_slot", itemName(tray))), tray));
            for (Exchange.Ticker tk : x.ticker(now, 1)) {
                Exchange.Info i = tk.info();
                if (i.last() <= 0 && i.bid() <= 0 && i.ask() <= 0) continue;
                rows.add(icon(row(TEXT, List.of(btn("pick", tk.good(), "trade", PagePayloads.NORMAL)), itemName(tk.good()),
                        i.last() > 0 ? coins(i.last()) : t("none"), change(i.changePermille())), tk.good()));
            }
            if (rows.size() == (Exchange.isGood(tray) ? 1 : 0)) rows.add(row(MUTED, List.of(), t("exchange.no_prices")));
            return new Built(info, tabs, List.of(5, 3, 2), rows, List.of(), store);
        }
        Exchange.Info i = x.info(good, now);
        int range = m.range;
        Component title = itemName(good);
        Component sub = (i.last() > 0 ? coins(i.last()) : t("none")).copy().append(Component.literal("  ")).append(change(i.changePermille()));
        List<long[]> asks = x.levels(good, Exchange.Side.SELL, 3), bids = x.levels(good, Exchange.Side.BUY, 3);
        for (int k = asks.size() - 1; k >= 0; k--)
            rows.add(row(AMBER, List.of(btn("fill", "price=" + asks.get(k)[0], "take", PagePayloads.NORMAL)), num(asks.get(k)[0]), t("exchange.pieces", num(asks.get(k)[1]))));
        for (long[] b : bids)
            rows.add(row(GREEN, List.of(btn("fill", "price=" + b[0], "take", PagePayloads.NORMAL)), num(b[0]), t("exchange.pieces", num(b[1]))));
        if (asks.isEmpty() && bids.isEmpty()) rows.add(row(MUTED, List.of(), t("exchange.no_book")));
        long stock = x.stock(me, good);
        rows.add(row(MUTED, List.of(new PagePayloads.Btn("fill", "qty=1", Component.literal("1"), PagePayloads.NORMAL),
                new PagePayloads.Btn("fill", "qty=16", Component.literal("16"), PagePayloads.NORMAL),
                new PagePayloads.Btn("fill", "qty=64", Component.literal("64"), PagePayloads.NORMAL),
                new PagePayloads.Btn("fill", "qty=" + Math.max(1, stock), t("exchange.have", num(stock)), PagePayloads.NORMAL))));
        return new Built(info, tabs, List.of(2, 3), rows, List.of(field("price", 13, true), field("qty", 7, true)),
                List.of(btn("back", "", "back", PagePayloads.NORMAL), btn("buy", "", "buy", PagePayloads.PRIMARY), btn("sell", "", "sell", PagePayloads.NORMAL)),
                title, sub, good, range, x.chart(good, now, RANGES[range]));
    }

    static PagePayloads.Row icon(PagePayloads.Row r, String good) {
        return new PagePayloads.Row(r.cols(), r.color(), r.btns(), icon(good));
    }

    static Built post(ServerPlayer sp, BlockPos pos, int tab, boolean in) {
        List<Component> tabs = tabs("post", "send", "inbox");
        List<PagePayloads.Row> rows = new ArrayList<>();
        if (tab == 1) {
            if (in) {
                EconomyData d = EconomyData.get(sp.server);
                for (ItemStack s : d.pickup(sp.getUUID())) rows.add(icon(row(TEXT, List.of(), Component.literal(s.getCount() + " \u00d7 ").append(s.getHoverName())), id(s)));
                long money = d.account(sp.getUUID()).proceeds;
                if (money > 0) rows.add(row(GREEN, List.of(), t("post.money", coins(money))));
                if (rows.isEmpty()) rows.add(row(MUTED, List.of(), t("post.no_inbox")));
            }
            return new Built(Component.empty(), tabs, List.of(1), rows, List.of(), List.of(btn("claim", "", "claim", PagePayloads.PRIMARY)));
        }
        ItemStack hand = goods(sp, pos);
        rows.add(row(TEXT, List.of(), t("post.how", coins(EconomyData.POST_FEE))));
        rows.add(row(hand.isEmpty() ? MUTED : BLUE, List.of(), hand.isEmpty() ? t("post.hand_empty")
                : t("post.hand", Component.literal(hand.getCount() + " \u00d7 ").append(hand.getHoverName()))));
        Component info = in ? coins(EconomyData.get(sp.server).account(sp.getUUID()).balance) : Component.empty();
        return new Built(info, tabs, List.of(1), rows, List.of(field("to", 16, false), field("qty", 3, true)),
                List.of(btn("send", "", "send", PagePayloads.PRIMARY)));
    }

    static Built jobs(ServerPlayer sp, BlockPos pos, int tab, boolean in) {
        List<Component> tabs = tabs("jobs", "open", "mine", "new");
        List<PagePayloads.Row> rows = new ArrayList<>();
        Component info = Component.empty();
        if (!in) return new Built(info, tabs, List.of(1), rows, List.of(), List.of());
        EconomyData d = EconomyData.get(sp.server);
        UUID me = sp.getUUID();
        long now = now(sp);
        info = coins(d.account(me).balance);
        if (tab == 2) {
            ItemStack hand = goods(sp, pos);
            rows.add(row(TEXT, List.of(), t("jobs.how")));
            if (!hand.isEmpty()) rows.add(row(BLUE, List.of(), t("jobs.hand", hand.getHoverName())));
            return new Built(info, tabs, List.of(1), rows, List.of(field("good", 64, false), field("qty", 5, true), field("reward", 13, true)),
                    List.of(btn("create", "", "create", PagePayloads.PRIMARY)));
        }
        boolean mine = tab == 1;
        for (Jobs.Job j : d.jobs().list()) {
            if (j.owner.equals(me) != mine) continue;
            Component what = Component.literal(j.qty + " \u00d7 ").append(itemName(j.good));
            long days = Math.max(0, (Jobs.LIFE - (now - j.created)) / EconomyData.DAY);
            if (mine) {
                rows.add(icon(row(TEXT, List.of(btn("cancel", Integer.toString(j.id), "withdraw_job", PagePayloads.DANGER)), what, coins(j.reward),
                        t("jobs.days", days)), j.good));
            } else {
                long have = Jobs.count(sp.getInventory(), j.good);
                rows.add(icon(row(have >= j.qty ? GREEN : TEXT, List.of(btn("deliver", Integer.toString(j.id), "deliver", PagePayloads.PRIMARY)), what,
                        coins(j.reward), Component.literal(d.name(j.owner)), t("jobs.have", have)), j.good));
            }
        }
        if (rows.isEmpty()) rows.add(row(MUTED, List.of(), t(mine ? "jobs.none_mine" : "jobs.none")));
        return new Built(info, tabs, mine ? List.of(5, 3, 2) : List.of(5, 3, 3, 2), rows, List.of(), List.of());
    }

    public static Built ranking(ServerPlayer sp, int tab) {
        List<Component> tabs = tabs("ranking", "wealth", "trade", "auctions", "pvp");
        if (tab == 3) return pvpRanking(sp, tabs);
        EconomyData d = EconomyData.get(sp.server);
        ToLongFunction<EconomyData.Account> v = tab == 1 ? a -> d.traded(a.id) : tab == 2 ? a -> d.auctions().soldBy(a.id) : a -> a.balance + a.proceeds;
        List<EconomyData.Account> all = d.accountList();
        all.removeIf(a -> v.applyAsLong(a) <= 0);
        all.sort(Comparator.comparingLong(v).reversed().thenComparing(a -> a.name.toLowerCase(java.util.Locale.ROOT)));
        List<PagePayloads.Row> rows = new ArrayList<>();
        int mine = -1;
        for (int i = 0; i < all.size(); i++) {
            EconomyData.Account a = all.get(i);
            boolean me = a.id.equals(sp.getUUID());
            if (me) mine = i + 1;
            if (i >= 25) continue;
            long val = v.applyAsLong(a);
            rows.add(row(me ? BLUE : i < 3 ? AMBER : TEXT, List.of(), Component.literal((i + 1) + "."), Component.literal(a.name),
                    tab == 2 ? num(val) : coins(val)));
        }
        if (rows.isEmpty()) rows.add(row(MUTED, List.of(), t("ranking.empty")));
        Component info = mine > 0 ? t("ranking.place", mine) : Component.empty();
        return new Built(info, tabs, List.of(1, 6, 4), rows, List.of(), List.of());
    }

    static String games(ServerPlayer sp, int tab, String op, String arg) {
        Games g = Games.get(sp.server);
        int mode = Math.max(0, Math.min(GamesArena.MODES - 1, tab));
        if (op.equals("queue")) return g.join(sp, mode);
        if (op.equals("unqueue")) return g.unqueue(sp);
        UUID other;
        try {
            other = UUID.fromString(arg);
        } catch (IllegalArgumentException e) {
            return "error";
        }
        return switch (op) {
            case "challenge" -> g.challenge(sp, other, mode);
            case "withdraw" -> g.withdraw(sp, other);
            case "accept" -> g.accept(sp, other);
            case "decline" -> g.decline(sp, other);
            default -> "error";
        };
    }

    static Built games(ServerPlayer sp, int tab) {
        List<Component> tabs = new ArrayList<>();
        for (String id : GamesArena.TABS) tabs.add(t("games.tab." + id));
        int mode = Math.max(0, Math.min(GamesArena.MODES - 1, tab));
        Games g = Games.get(sp.server);
        UUID me = sp.getUUID();
        List<PagePayloads.Row> rows = new ArrayList<>();
        rows.add(row(MUTED, List.of(), t("games." + GamesArena.HOW[mode])));
        Games.Duel duel = g.duel(mode);
        if (duel != null) rows.add(row(AMBER, List.of(), t("games.running", g.name(duel.a), g.name(duel.b))));
        if (g.queued(me) && g.place(me, mode) > 0) rows.add(row(BLUE, List.of(btn("unqueue", "", "unqueue", PagePayloads.DANGER)), t("games.queued", g.place(me, mode), g.waiting(mode))));
        else if (!g.inDuel(me)) rows.add(row(GREEN, List.of(btn("queue", "", "queue", PagePayloads.PRIMARY)), t("games.queue", g.waiting(mode))));
        List<Games.Challenge> list = g.challenges(sp.server);
        for (Games.Challenge c : list) {
            if (!c.to().equals(me)) continue;
            Component what = t("games.incoming", playerName(sp, c.from()), Games.modeName(c.mode()));
            rows.add(row(GREEN, List.of(btn("accept", c.from().toString(), "accept", PagePayloads.PRIMARY), btn("decline", c.from().toString(), "decline", PagePayloads.DANGER)), what));
        }
        for (Games.Challenge c : list) {
            if (!c.from().equals(me)) continue;
            rows.add(row(BLUE, List.of(btn("withdraw", c.to().toString(), "withdraw_job", PagePayloads.NORMAL)), t("games.outgoing", playerName(sp, c.to()), Games.modeName(c.mode()))));
        }
        List<ServerPlayer> online = new ArrayList<>(sp.server.getPlayerList().getPlayers());
        online.sort(Comparator.comparing(p -> p.getGameProfile().getName().toLowerCase(java.util.Locale.ROOT)));
        int others = 0;
        for (ServerPlayer p : online) {
            if (p.getUUID().equals(me)) continue;
            others++;
            boolean busy = g.inDuel(p.getUUID());
            rows.add(row(busy ? MUTED : TEXT, busy ? List.of() : List.of(btn("challenge", p.getUUID().toString(), "challenge", PagePayloads.NORMAL)),
                    Component.literal(p.getGameProfile().getName()), busy ? t("games.fighting") : t("games.wins", g.wins(p.getUUID()))));
        }
        if (others == 0) rows.add(row(MUTED, List.of(), t("games.alone")));
        return new Built(t("games.info", g.wins(me), g.losses(me)), tabs, List.of(5, 3), rows, List.of(), List.of());
    }

    static Component playerName(ServerPlayer sp, UUID id) {
        ServerPlayer p = sp.server.getPlayerList().getPlayer(id);
        return Component.literal(p != null ? p.getGameProfile().getName() : Games.get(sp.server).name(id));
    }

    static Built pvpRanking(ServerPlayer sp, List<Component> tabs) {
        Games g = Games.get(sp.server);
        List<UUID> all = g.players();
        all.removeIf(id -> g.wins(id) <= 0);
        all.sort(Comparator.comparingInt((UUID id) -> g.wins(id)).reversed().thenComparingInt(g::losses).thenComparing(id -> g.name(id).toLowerCase(java.util.Locale.ROOT)));
        List<PagePayloads.Row> rows = new ArrayList<>();
        int mine = -1;
        for (int i = 0; i < all.size(); i++) {
            UUID id = all.get(i);
            boolean me = id.equals(sp.getUUID());
            if (me) mine = i + 1;
            if (i >= 25) continue;
            rows.add(row(me ? BLUE : i < 3 ? AMBER : TEXT, List.of(), Component.literal((i + 1) + "."), Component.literal(g.name(id)),
                    t("games.score", g.wins(id), g.losses(id))));
        }
        if (rows.isEmpty()) rows.add(row(MUTED, List.of(), t("ranking.empty")));
        Component info = mine > 0 ? t("ranking.place", mine) : Component.empty();
        return new Built(info, tabs, List.of(1, 6, 4), rows, List.of(), List.of());
    }

    public static void send(ServerPlayer sp, BlockPos pos, int view, int tab, String msg) {
        if (!known(view)) return;
        boolean in = AppSessions.loggedIn(sp);
        int link = bank(view) ? BankNet.link(sp.level(), pos).ordinal() : BankNet.Link.ONLINE.ordinal();
        Built b;
        try {
            b = build(sp, pos, view, Math.max(0, tab), in && link == BankNet.Link.ONLINE.ordinal());
        } catch (BankException e) {
            b = build(sp, pos, view, Math.max(0, tab), false);
        }
        int t = Math.max(0, Math.min(b.tabs().size() - 1, tab));
        Component message = msg.isEmpty() ? Component.empty() : t("msg." + msg);
        if (sp.connection == null) return;
        if (!(sp.containerMenu instanceof PageMenu m && m.pos.equals(pos) && m.view == view))
            sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new PageMenu(id, inv, pos, view),
                    Component.translatable("gui.nuclearsq.app_view." + view)), buf -> {
                        buf.writeBlockPos(pos);
                        buf.writeVarInt(view);
                    });
        if (sp.containerMenu instanceof PageMenu m) m.tab = t;
        PacketDistributor.sendToPlayer(sp, new PagePayloads.State(pos, view, login(view), in, link, b.info(), b.tabs(), t, b.widths(), b.rows(),
                    b.fields(), b.form(), message, OK.contains(msg), b.chartTitle(), b.chartSub(), b.chartIcon(), b.range(), b.chart()));
    }
}
