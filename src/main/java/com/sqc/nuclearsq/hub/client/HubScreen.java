package com.sqc.nuclearsq.hub.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToLongFunction;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.ftbteams.FtbTeamsCompat;
import com.sqc.nuclearsq.data.PowerStats;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.TicketData;
import com.sqc.nuclearsq.progression.client.ProgressionScreen;
import com.sqc.nuclearsq.radiation.DosimeterItem;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class HubScreen extends SkinScreen {
    public static final int PLAYERS = 0, TEAMS = 1, RANKS = 2, SERVER = 3, RULES = 4, SUPPORT = 5, ADMIN = 6, NEWS = 7, SETTINGS = 8;
    private static final int W = 430, H = 284, TALL = 22, RULE_COUNT = 8;
    private static final String[] TABS = {"players", "teams", "ranks", "server", "rules", "support", "admin"}, BOARDS = {"power", "done", "play", "money"};
    private static final ResourceLocation LOGO = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/gui/compendium/logo_small.png");

    private static int tab, board;

    private final TextArea search = new TextArea(16, 1), subject = new TextArea(TicketData.MAX_SUBJECT, 1), text = new TextArea(TicketData.MAX_TEXT, 4), input = new TextArea(TicketData.MAX_TEXT, 4);
    private final Chat chat = new Chat(false);
    private final AdminPage admin = new AdminPage();
    private final InfoPage info = new InfoPage();
    private MapPage map;
    private final Ui.Scroll players = new Ui.Scroll(), teams = new Ui.Scroll(), tickets = new Ui.Scroll();
    private UUID player, team;
    private boolean mateOnly, creating, position = true, sent;
    private int rule, ticket, wait, category;

    public HubScreen() {
        super(Ui.t("title"), W, H + TALL);
    }

    public HubScreen(int page, int ticket) {
        this();
        tab = page;
        this.ticket = ticket;
    }

    @Override
    protected void init() {
        super.init();
        HubClient.send(Op.HUB);
        lists();
        if (ticket > 0) open(ticket);
    }

    private void lists() {
        if (tab == ADMIN) AdminPage.refresh();
        else HubClient.send(Op.LIST);
    }

    private void open(int id) {
        ticket = id;
        creating = false;
        HubClient.send(Op.OPEN, id, "", "");
    }

    void opened(int id) {
        ticket = id;
        if (sent) {
            creating = sent = false;
            subject.set("");
            text.set("");
            HubClient.send(Op.LIST);
        }
    }

    void changed(int id) {
        lists();
        if (tab == SUPPORT && !creating && id == ticket && id > 0) open(id);
    }

    @Override
    protected List<TextArea> areas() {
        return List.of(search, subject, text, input, admin.search, admin.reason);
    }

    @Override
    public void tick() {
        if (++wait % 40 == 0) HubClient.send(Op.HUB);
        if (wait % 100 == 0 && tab == ADMIN) AdminPage.refresh();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyPlayerList.matches(key, scan) && areas().stream().noneMatch(a -> a.focused)) {
            if (!HubClient.held) onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private void show(int i) {
        boolean other = tab == ADMIN != (i == ADMIN);
        tab = i;
        leaveMap();
        if (other) lists();
    }

    private void leaveMap() {
        if (map != null) map.close();
        map = null;
    }

    @Override
    public void removed() {
        leaveMap();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return super.mouseClicked(mx, my, button) || map != null && map.press(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return map != null && map.drag(dx, dy) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (map != null) map.release();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        return map != null && map.zoom(mx, my, dy) || super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    protected void draw() {
        var p = ui.p;
        CompoundTag hub = HubClient.hub;
        if (tab == ADMIN && !HubClient.staff()) {
            tab = PLAYERS;
            lists();
        }
        ui.box(x, y, W, H + TALL, p.edge(), p.bg());
        com.sqc.nuclearsq.client.Skins.back(ui.g, x, y, W, H + TALL);
        ui.fill(x + 1, y + 1, x + W - 1, y + 49, p.head());
        ui.fill(x + 1, y + 49, x + W - 1, y + 50, p.gold());
        ui.g.blit(LOGO, x + 3, y + 3, 80, 45, 0, 0, 1, 1, 1, 1);
        Object name = hub.contains("server") ? hub.getString("server") : title;
        long day = minecraft.level.getDayTime();
        long min = (day % 24000 * 60 / 1000 + 360) % 1440;
        String clock = String.format("%d:%02d %s", (min / 60 + 11) % 12 + 1, min % 60, min < 720 ? "AM" : "PM");
        Component date = Ui.t("day", day / 24000);
        int cx = W - 84 - (com.sqc.nuclearsq.NuclearClientConfig.skins() ? ui.width(Ui.t("skin")) + 26 : 0);
        ui.right(clock, x + cx, y + 11, p.muted());
        cx -= ui.width(clock) + 8;
        ui.right(date, x + cx, y + 11, p.text());
        ui.fit(name, x + 91, y + 11, cx - ui.width(date) - 99, p.white());
        ui.skinBar(x + W - 10, y + 8, percent(), this::step);
        int bx = W - 24;
        ui.button(x + bx, y + 28, 14, 14, "", p.gold(), tab == SETTINGS, true, () -> show(tab == SETTINGS ? SERVER : SETTINGS));
        ui.gear(x + bx + 2, y + 30, tab == SETTINGS ? p.white() : p.text());
        if (ui.over(x + bx, y + 28, 14, 14)) ui.tip(Ui.t("settings"));
        bx = link(bx, Ui.t("link.map"), map != null, () -> {
            boolean closed = map == null;
            show(SERVER);
            if (closed) map = new MapPage();
        });
        int right = bx;
        bx = link(bx, Ui.t("info"), tab == NEWS || info.unread(), () -> show(tab == NEWS ? SERVER : NEWS));
        if (info.unread()) ui.badge(x + right - 9, y + 23, 1);
        ui.fit(hub.getInt("max") > 0 ? Ui.t("online.count", hub.getInt("on"), hub.getInt("max")) : Ui.t("online.n", hub.getInt("on")), x + 91, y + 31, bx - 97, p.muted());
        y += TALL;
        Component[] labels = new Component[HubClient.staff() ? TABS.length : ADMIN];
        for (int i = 0; i < labels.length; i++) labels[i] = Ui.t("tab." + TABS[i]);
        ui.tabs(x + 8, y + 34, W - 16, 17, labels, tab, this::show);
        if (HubClient.unread() > 0) ui.badge(x + W - 20, y + 30, HubClient.unread());
        switch (tab) {
            case PLAYERS -> players();
            case TEAMS -> teams();
            case RANKS -> ranks();
            case SERVER -> {
                if (map == null) server();
                else map.draw(ui, x + 10, y + 57, this::leaveMap);
            }
            case RULES -> rules();
            case ADMIN -> admin.draw(this, x, y, W);
            case NEWS -> info.draw(ui, x, y, W);
            case SETTINGS -> SettingsPage.draw(ui, x, y, W);
            default -> support();
        }
        ui.rule(x + 8, y + H - 18, W - 16);
        ui.text(map != null ? Ui.t("map.hint") : Ui.t("foot.close", minecraft.options.keyPlayerList.getTranslatedKeyMessage()), x + 10, y + H - 13, p.soft());
        y -= TALL;
    }

    private int link(int right, Component label, boolean on, Runnable run) {
        int w = ui.width(label) + 12;
        ui.button(x + right - 4 - w, y + 28, w, 14, label, ui.p.gold(), on, true, run);
        return right - 4 - w;
    }

    private static List<CompoundTag> all(String key) {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag t : HubClient.hub.getList(key, Tag.TAG_COMPOUND)) out.add((CompoundTag) t);
        return out;
    }

    private static CompoundTag find(List<CompoundTag> l, UUID id) {
        for (CompoundTag t : l) if (t.getUUID("id").equals(id)) return t;
        return null;
    }

    private static Component rank(CompoundTag t) {
        return t.getString("title").isEmpty() ? Component.empty() : Component.translatable("title.nuclearsq." + t.getString("title"));
    }

    static String time(long ms) {
        long m = ms / 60000;
        return m >= 600 ? m / 60 + " h" : String.format("%d:%02d h", m / 60, m % 60);
    }

    private static String num(long v) {
        return String.format("%,d", v);
    }

    private static String power(long v) {
        return PowerStats.compact(v) + " FE/t";
    }

    private int color(CompoundTag t) {
        if (!t.hasUUID("team")) return ui.p.muted();
        List<CompoundTag> ts = all("teams");
        int[] c = {ui.p.blue(), ui.p.violet(), ui.p.green(), ui.p.gold(), ui.p.red()};
        for (int i = 0; i < ts.size(); i++) if (ts.get(i).getUUID("id").equals(t.getUUID("team"))) return c[i % c.length];
        return ui.p.muted();
    }

    private Component teamName(CompoundTag t) {
        CompoundTag f = t.hasUUID("team") ? find(all("teams"), t.getUUID("team")) : null;
        return f == null ? Ui.t("noteam") : Component.literal(f.getString("name"));
    }

    private UUID me() {
        return minecraft.player.getUUID();
    }

    private boolean isOnline(CompoundTag t) {
        return t.contains("session");
    }

    private void players() {
        var p = ui.p;
        search.draw(ui, x + 10, y + 57, 152, 14, Ui.t("search"), focus());
        CompoundTag self = find(all("players"), me());
        boolean hasTeam = self != null && self.hasUUID("team");
        ui.button(x + 166, y + 57, 74, 14, Ui.t("mates"), p.gold(), mateOnly && hasTeam, hasTeam, () -> mateOnly = !mateOnly);
        List<CompoundTag> show = new ArrayList<>();
        String q = search.value().toLowerCase();
        for (CompoundTag t : all("players")) {
            if (!isOnline(t) || !t.getString("name").toLowerCase().contains(q)) continue;
            if (mateOnly && hasTeam && !(t.hasUUID("team") && t.getUUID("team").equals(self.getUUID("team")))) continue;
            show.add(t);
        }
        int top = y + 78, h = 180, total = show.size() * 25, w = total > h ? 222 : 230;
        players.area(x + 10, top, 230, h, total);
        ui.g.enableScissor(x + 10, top, x + 240, top + h);
        for (int i = 0; i < show.size(); i++) {
            CompoundTag t = show.get(i);
            int yy = top + i * 25 - players.at;
            if (yy < top - 25 || yy > top + h) continue;
            UUID id = t.getUUID("id");
            boolean on = id.equals(player) || ui.over(x + 10, yy, w, 22);
            ui.fill(x + 10, yy, x + 10 + w, yy + 22, on ? p.active() : p.card());
            ui.fill(x + 10, yy, x + 12, yy + 22, color(t));
            ui.face(id, t.getString("name"), x + 17, yy + 4, 14);
            ui.text(t.getString("name"), x + 37, yy + 3, p.white());
            ui.text(rank(t), x + 37, yy + 13, p.gold());
            ui.right(time(t.getLong("session")), x + w - 12, yy + 8, p.muted());
            PlayerInfo info = minecraft.getConnection().getPlayerInfo(id);
            int ms = info == null ? 999 : info.getLatency(), bars = ms < 80 ? 5 : ms < 150 ? 4 : ms < 300 ? 3 : ms < 600 ? 2 : 1;
            for (int k = 0; k < 5; k++) ui.fill(x + w - 6 + k * 2, yy + 14 - k, x + w - 5 + k * 2, yy + 16, k >= bars ? p.edge() : bars > 3 ? p.green() : p.gold());
            row(x + 10, yy, w, 22, top, h, () -> player = id);
        }
        ui.g.disableScissor();
        ui.scroll(players, x + 10, top, 230, h, total);
        CompoundTag t = player == null ? self : find(all("players"), player);
        if (t == null) return;
        List<Object[]> f = new ArrayList<>();
        f.add(new Object[] {"f.team", teamName(t), color(t)});
        f.add(new Object[] {"f.power", power(t.getLong("power")), p.text()});
        f.add(new Object[] {"f.money", num(t.getLong("money")), p.text()});
        f.add(new Object[] {"f.play", time(t.getLong("play") * 50), p.text()});
        if (t.contains("dose")) f.add(new Object[] {"f.dose", DosimeterItem.fmtDose(t.getDouble("dose")), t.getDouble("dose") < 0.1 ? p.green() : p.red()});
        f.add(new Object[] {"f.done", Ui.t("of", t.getInt("done"), HubClient.hub.getInt("nodes")), p.text()});
        card(t, y + 57, f, true);
    }

    void row(int rx, int ry, int rw, int rh, int top, int h, Runnable run) {
        int a = Math.max(ry, top), b = Math.min(ry + rh, top + h);
        if (b > a) ui.hit(rx, a, rw, b - a, () -> {
            Ui.click();
            run.run();
        });
    }

    private void card(CompoundTag t, int yy, List<Object[]> fields, boolean bar) {
        var p = ui.p;
        int dx = x + 250, dw = W - 260;
        String name = t.getString("name");
        ui.box(dx, yy, dw, y + H - 26 - yy, p.edge(), p.card());
        ui.face(t.getUUID("id"), name, dx + 8, yy + 8, 24);
        ui.fit(name, dx + 38, yy + 10, dw - 44, p.white());
        ui.fit(rank(t), dx + 38, yy + 22, dw - 44, p.gold());
        for (int i = 0; i < fields.size(); i++) ui.field(dx + 8, yy + 40 + i * 13, dw - 16, Ui.t((String) fields.get(i)[0]), fields.get(i)[1], (int) fields.get(i)[2]);
        if (bar) ui.bar(dx + 8, yy + 42 + fields.size() * 13, dw - 16, 5, t.getInt("done") / (double) Math.max(1, HubClient.hub.getInt("nodes")), p.gold());
        boolean on = isOnline(t) && !t.getUUID("id").equals(me());
        CompoundTag self = find(all("players"), me());
        boolean invite = on && self != null && self.hasUUID("team") && !t.hasUUID("team");
        ui.button(dx + 8, y + H - 46, 74, 14, Ui.t("message"), p.blue(), false, on, () -> HubClient.chat("/msg " + name + " "));
        ui.button(dx + 88, y + H - 46, 74, 14, Ui.t("invite"), p.green(), false, invite, () -> HubClient.command("ftbteams party invite " + name));
        if (!invite && ui.over(dx + 88, y + H - 46, 74, 14)) ui.tip(Ui.t("invite.tip"));
    }

    private void ranks() {
        var p = ui.p;
        for (int i = 0; i < 4; i++) {
            int k = i;
            ui.button(x + 8 + i * 104, y + 57, 100, 14, Ui.t("board." + BOARDS[i]), p.gold(), board == i, true, () -> board = k);
        }
        int nodes = HubClient.hub.getInt("nodes");
        List<ToLongFunction<CompoundTag>> value = List.of(t -> t.getLong("power"), t -> t.getInt("done"), t -> t.getLong("play"), t -> t.getLong("money"));
        List<Function<CompoundTag, Object>> shown = List.of(t -> power(t.getLong("power")), t -> Ui.t("of", t.getInt("done"), nodes), t -> time(t.getLong("play") * 50), t -> num(t.getLong("money")));
        List<CompoundTag> l = all("players");
        l.sort(Comparator.comparingLong(value.get(board)).reversed().thenComparing(t -> t.getString("name")));
        List<CompoundTag> top = l.subList(0, Math.min(10, l.size()));
        if (top.isEmpty()) return;
        int base = y + 158, light = p.light() ? 1 : 0;
        int[] place = {1, 0, 2}, high = {34, 46, 32}, metal = {new int[] {0xFFC8CCD4, 0xFF8E9BA6}[light], new int[] {p.gold(), 0xFFB87A00}[light], new int[] {0xFFC07A45, 0xFFA8632F}[light]};
        CompoundTag sel = player == null ? null : find(top, player);
        if (sel == null) sel = find(top, me());
        if (sel == null) sel = top.get(0);
        for (int k = 0; k < 3; k++) {
            if (place[k] >= top.size()) continue;
            CompoundTag t = top.get(place[k]);
            int px = x + 10 + k * 78, h = high[k];
            boolean on = t == sel || ui.over(px, base - h - 32, 74, h + 32);
            ui.fill(px, base - h, px + 74, base, on ? p.active() : p.card());
            ui.fill(px, base - h, px + 74, base - h + 2, metal[k]);
            ui.center(place[k] + 1, px + 37, base - h + 7, metal[k]);
            ui.face(t.getUUID("id"), t.getString("name"), px + 27, base - h - 32, 20);
            ui.center(shown.get(board).apply(t), px + 37, base - 11, p.text());
            String n = t.getString("name");
            int nw = Math.min(74, font.width(n));
            ui.fit(n, px + 37 - nw / 2, base - h - 9, nw, p.white());
            ui.hit(px, base - h - 32, 74, h + 32, () -> player = t.getUUID("id"));
        }
        for (int i = 3; i < top.size(); i++) {
            CompoundTag t = top.get(i);
            int yy = base + 7 + (i - 3) * 14;
            boolean on = t == sel || ui.over(x + 10, yy, 230, 13);
            ui.fill(x + 10, yy, x + 240, yy + 13, on ? p.active() : p.card());
            if (t == sel) ui.fill(x + 10, yy, x + 12, yy + 13, p.gold());
            ui.right(i + 1, x + 28, yy + 3, p.muted());
            ui.face(t.getUUID("id"), t.getString("name"), x + 33, yy + 2, 9);
            ui.text(t.getString("name"), x + 47, yy + 3, isOnline(t) ? p.white() : p.muted());
            if (!isOnline(t)) ui.text(Ui.t("offline"), x + 53 + font.width(t.getString("name")), yy + 3, p.soft());
            ui.right(shown.get(board).apply(t), x + 234, yy + 3, p.text());
            ui.hit(x + 10, yy, 230, 13, () -> player = t.getUUID("id"));
        }
        List<Object[]> f = new ArrayList<>();
        Object place2 = Ui.t("of", top.indexOf(sel) + 1, top.size());
        switch (board) {
            case 0 -> {
                f.add(new Object[] {"f.team", teamName(sel), color(sel)});
                f.add(new Object[] {"f.power", power(sel.getLong("power")), p.text()});
                f.add(new Object[] {"f.play", time(sel.getLong("play") * 50), p.text()});
            }
            case 1 -> {
                f.add(new Object[] {"f.team", teamName(sel), color(sel)});
                if (!sel.getString("next").isEmpty())
                    f.add(new Object[] {"f.next", BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, sel.getString("next"))).getDescription(), p.gold()});
            }
            case 2 -> {
                f.add(new Object[] {"f.total", time(sel.getLong("play") * 50), p.text()});
                f.add(new Object[] {"f.week", time(sel.getInt("week") * 50L), p.text()});
                f.add(new Object[] {"f.today", time(sel.getInt("today") * 50L), p.text()});
                f.add(new Object[] {"f.since", Ui.t("day", sel.getLong("first")), p.text()});
            }
            default -> {
                long d = sel.getLong("moneyDay");
                f.add(new Object[] {"f.money", num(sel.getLong("money")), p.gold()});
                f.add(new Object[] {"f.today", (d > 0 ? "+" : "") + num(d), d > 0 ? p.green() : d < 0 ? p.red() : p.text()});
                f.add(new Object[] {"f.auctions", Ui.t("f.auctions.open", sel.getInt("auctions")), p.text()});
            }
        }
        f.add(new Object[] {"f.place", place2, p.text()});
        if (board < 2) f.add(new Object[] {"f.done", Ui.t("of", sel.getInt("done"), nodes), p.text()});
        card(sel, y + 78, f, board < 2);
    }

    private void teams() {
        var p = ui.p;
        List<CompoundTag> ts = all("teams"), free = all("players");
        free.removeIf(t -> t.hasUUID("team") || !isOnline(t));
        boolean ftb = HubClient.hub.getBoolean("ftb");
        CompoundTag self = find(all("players"), me());
        UUID mine = self != null && self.hasUUID("team") ? self.getUUID("team") : null;
        ts.sort(Comparator.comparing(t -> !t.getUUID("id").equals(mine)));
        long best = 1;
        for (CompoundTag t : ts) best = Math.max(best, t.getLong("power"));
        CompoundTag sel = team == null ? null : find(ts, team);
        if (sel == null && !ts.isEmpty()) sel = ts.get(0);
        int top = y + 58, h = 172, total = ts.size() * 47 + (free.isEmpty() ? 0 : 16 + free.size() * 18), w = total > h ? 222 : 230;
        teams.area(x + 10, top, 230, h, total);
        ui.g.enableScissor(x + 10, top, x + 240, top + h);
        int yy = top - teams.at;
        for (CompoundTag t : ts) {
            UUID id = t.getUUID("id");
            boolean on = t == sel;
            CompoundTag probe = new CompoundTag();
            probe.putUUID("team", id);
            int c = color(probe);
            ui.box(x + 10, yy, w, 42, on ? p.gold() : p.edge(), on ? p.active() : p.card());
            ui.fill(x + 11, yy + 1, x + 14, yy + 41, c);
            ui.fit(Ui.t("team", t.getString("name")), x + 20, yy + 6, 130, p.white());
            ui.right(power(t.getLong("power")), x + 4 + w, yy + 6, p.text());
            ListTag ms = t.getList("members", Tag.TAG_COMPOUND);
            int online = 0;
            for (int i = 0; i < ms.size(); i++) {
                CompoundTag m = ms.getCompound(i);
                if (m.getBoolean("on")) online++;
                if (i < 8) ui.face(m.getUUID("id"), m.getString("name"), x + 20 + i * 15, yy + 18, 12);
            }
            ui.right(Ui.t("online.n", online), x + 4 + w, yy + 20, p.muted());
            ui.bar(x + 20, yy + 34, w - 16, 3, t.getLong("power") / (double) best, c);
            row(x + 10, yy, w, 42, top, h, () -> team = id);
            yy += 47;
        }
        if (!free.isEmpty()) {
            ui.text(Ui.t("noteam"), x + 12, yy + 4, p.soft());
            yy += 16;
            for (CompoundTag t : free) {
                String name = t.getString("name");
                ui.fill(x + 10, yy, x + 10 + w, yy + 14, p.card());
                ui.face(t.getUUID("id"), name, x + 17, yy + 2, 10);
                ui.text(name, x + 32, yy + 3, p.white());
                if (mine != null && yy >= top && yy + 14 <= top + h) ui.button(x + w - 52, yy, 62, 14, Ui.t("invite"), p.green(), () -> HubClient.command("ftbteams party invite " + name));
                yy += 18;
            }
        }
        ui.g.disableScissor();
        ui.scroll(teams, x + 10, top, 230, h, total);
        ui.button(x + 10, y + 236, 230, 17, Ui.t(mine == null ? "team.new" : "team.manage"), p.gold(), false, ftb, FtbTeamsCompat::openScreen);
        int dx = x + 250, dw = W - 260;
        ui.box(dx, top, dw, H - 84, p.edge(), p.card());
        if (sel == null) {
            ui.wrap(Ui.t(ftb ? "team.none" : "team.missing"), dx + 8, top + 10, dw - 16, 6, p.soft());
            return;
        }
        CompoundTag probe = new CompoundTag();
        probe.putUUID("team", sel.getUUID("id"));
        ui.fill(dx + 1, top + 1, dx + dw - 1, top + 4, color(probe));
        boolean own = sel.getUUID("id").equals(mine);
        ui.fit(Ui.t("team", sel.getString("name")), dx + 8, top + 11, dw - (own ? 20 + font.width(Ui.t("team.yours")) : 16), p.white());
        if (own) ui.right(Ui.t("team.yours"), dx + dw - 8, top + 11, p.gold());
        int nodes = Math.max(1, HubClient.hub.getInt("nodes"));
        ui.field(dx + 8, top + 27, dw - 16, Ui.t("f.power"), power(sel.getLong("power")), p.text());
        ui.field(dx + 8, top + 39, dw - 16, Ui.t("f.machines"), sel.getInt("machines"), p.text());
        ui.field(dx + 8, top + 51, dw - 16, Ui.t("f.done"), Ui.t("of", sel.getInt("done"), nodes), p.text());
        ui.bar(dx + 8, top + 64, dw - 16, 5, sel.getInt("done") / (double) nodes, p.gold());
        ui.text(Ui.t("team.members"), dx + 8, top + 76, p.soft());
        ListTag ms = sel.getList("members", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(6, ms.size()); i++) {
            CompoundTag m = ms.getCompound(i);
            boolean owner = m.getUUID("id").equals(sel.getUUID("owner"));
            ui.face(m.getUUID("id"), m.getString("name"), dx + 8, top + 88 + i * 14, 10);
            ui.fit(m.getString("name"), dx + 22, top + 89 + i * 14, 90, m.getBoolean("on") ? p.white() : p.muted());
            ui.right(Ui.t(owner ? "team.owner" : "team.member"), dx + dw - 8, top + 89 + i * 14, owner ? p.gold() : p.muted());
        }
        if (!own) return;
        ui.button(dx + 8, top + H - 104, 74, 14, Ui.t("team.chat"), p.blue(), () -> HubClient.chat("/ftbteams msg "));
        ui.button(dx + 88, top + H - 104, 74, 14, Ui.t("team.manage"), p.green(), FtbTeamsCompat::openScreen);
    }

    private void server() {
        var p = ui.p;
        CompoundTag hub = HubClient.hub;
        Object[][] tiles = {{"tile.players", hub.getInt("on") + (hub.getInt("max") > 0 ? " / " + hub.getInt("max") : ""), p.white()}, {"tile.power", power(hub.getLong("power")), p.gold()},
                {"tile.machines", num(hub.getInt("machines")), p.white()}, {"tile.discord", Ui.t(hub.getBoolean("chat") ? "tile.discord.on" : "tile.discord.off"), hub.getBoolean("chat") ? p.green() : p.muted()}};
        for (int i = 0; i < 4; i++) {
            int tx = x + 10 + i * 103;
            ui.box(tx, y + 58, 99, 36, p.edge(), p.card());
            ui.text(Ui.t((String) tiles[i][0]), tx + 5, y + 63, p.muted());
            ui.fit(tiles[i][1], tx + 5, y + 74, 90, (int) tiles[i][2]);
        }
        if (hub.getInt("max") > 0) ui.bar(x + 15, y + 86, 89, 4, hub.getInt("on") / (double) Math.max(1, hub.getInt("max")), p.white());
        ui.text(Ui.t("news"), x + 10, y + 103, p.gold());
        List<CompoundTag> news = all("news");
        if (news.isEmpty()) ui.text(Ui.t("news.none"), x + 10, y + 117, p.soft());
        for (int i = 0; i < Math.min(5, news.size()); i++) {
            CompoundTag n = news.get(i);
            int yy = y + 115 + i * 28;
            String name = n.getString("name"), at = Chat.clock(n.getLong("time"));
            ui.fill(x + 10, yy, x + 240, yy + 24, p.card());
            ui.face(n.getUUID("who"), name, x + 16, yy + 5, 13);
            ui.text(name, x + 34, yy + 3, p.white());
            ui.fit(n.getString("title").isEmpty() ? Ui.t("news.join") : Ui.t("news.title", Component.translatable("title.nuclearsq." + n.getString("title"))), x + 34, yy + 13, 200, p.muted());
            ui.right(at, x + 234, yy + 3, p.soft());
        }
        int dx = x + 250, dw = W - 260;
        ui.text(Ui.t("world"), dx, y + 103, p.gold());
        ui.box(dx, y + 115, dw, 62, p.edge(), p.card());
        ui.field(dx + 8, y + 123, dw - 16, Ui.t("world.diff"), Component.translatable("options.difficulty." + hub.getString("diff")), p.text());
        ui.field(dx + 8, y + 140, dw - 16, Ui.t("world.pvp"), Ui.t(hub.getBoolean("pvp") ? "on" : "off"), p.text());
        long border = hub.getLong("border");
        ui.field(dx + 8, y + 157, dw - 16, Ui.t("world.border"), border > 50_000_000 ? Ui.t("world.border.none") : num(border), p.text());
        ui.button(dx, y + 188, 81, 17, Ui.t("link.discord"), p.blue(), false, !hub.getString("discord").isEmpty(), () -> HubClient.link(hub.getString("discord")));
        ui.button(dx + 85, y + 188, 81, 17, Ui.t("link.web"), p.blue(), false, !hub.getString("web").isEmpty(), () -> HubClient.link(hub.getString("web")));
        ui.button(dx, y + 212, 166, 17, Ui.t("link.compendium"), p.gold(), () -> minecraft.setScreen(new ProgressionScreen()));
    }

    private void rules() {
        var p = ui.p;
        for (int i = 0; i < RULE_COUNT; i++) {
            int yy = y + 57 + i * 23, k = i;
            boolean on = rule == i || ui.over(x + 10, yy, 230, 21);
            ui.box(x + 10, yy, 230, 21, rule == i ? p.gold() : p.edge(), on ? p.active() : p.card());
            ui.center(i + 1, x + 20, yy + 7, p.gold());
            ui.text(Ui.t("rule." + i), x + 32, yy + 2, p.white());
            ui.fit(Ui.t("rule." + i + ".short"), x + 32, yy + 11, 204, p.muted());
            ui.hit(x + 10, yy, 230, 21, () -> {
                Ui.click();
                rule = k;
            });
        }
        int dx = x + 250, dw = W - 260, yy = y + 57;
        ui.box(dx, yy, dw, 182, p.edge(), p.card());
        ui.text(Ui.t("rule.n", rule + 1), dx + 8, yy + 8, p.gold());
        ui.text(Ui.t("rule." + rule), dx + 8, yy + 20, p.white());
        ui.rule(dx + 8, yy + 33, dw - 16);
        ui.wrap(Ui.t("rule." + rule + ".long"), dx + 8, yy + 41, dw - 16, 9, p.text());
        String issue = HubClient.hub.getString("issue");
        ui.button(dx + 8, yy + 142, dw - 16, 15, Ui.t("issue.open"), p.gold(), false, !issue.isEmpty(), () -> HubClient.link(issue));
        ui.button(dx + 8, yy + 161, dw - 16, 15, Ui.t("report"), p.blue(), () -> {
            tab = SUPPORT;
            creating = true;
            category = TicketData.CATEGORIES.indexOf("player");
        });
        boolean read = HubClient.hub.getBoolean("rules");
        ui.check(x + 10, y + 246, read, Ui.t("rules.read"), () -> HubClient.send(Op.RULES, read ? 0 : 1, "", ""));
    }

    private void support() {
        var p = ui.p;
        String issue = HubClient.list.getString("issue");
        if (creating) {
            create(issue);
            return;
        }
        int lw = 134;
        ui.button(x + 10, y + 57, lw, 16, Ui.t("ticket.new"), p.gold(), () -> creating = true);
        ListTag l = HubClient.list.getBoolean("staff") ? new ListTag() : HubClient.list.getList("tickets", Tag.TAG_COMPOUND);
        if (ticket == 0 && !l.isEmpty()) open(l.getCompound(0).getInt("id"));
        int top = y + 78, h = 99, total = l.size() * 33;
        tickets.area(x + 10, top, lw, h, total);
        ui.g.enableScissor(x + 10, top, x + 10 + lw, top + h);
        int w = total > h ? lw - 9 : lw;
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            int yy = top + i * 33 - tickets.at, n = t.getInt("id");
            boolean sel = n == ticket, done = t.getBoolean("done");
            ui.box(x + 10, yy, w, 29, sel ? p.gold() : p.edge(), sel ? p.active() : p.card());
            ui.text(HubClient.number(n), x + 16, yy + 5, p.gold());
            ui.right(Ui.t(done ? "ticket.done" : "ticket.open"), x + 4 + w, yy + 5, done ? p.muted() : p.green());
            ui.fit(t.getString("subject"), x + 16, yy + 17, w - 26, p.text());
            if (t.getInt("unread") > 0) ui.badge(x + w - 4, yy + 15, t.getInt("unread"));
            row(x + 10, yy, w, 29, top, h, () -> open(n));
        }
        ui.g.disableScissor();
        ui.scroll(tickets, x + 10, top, lw, h, total);
        ui.box(x + 10, y + 182, lw, 76, p.edge(), p.card());
        ui.text(Ui.t("bug.title"), x + 17, y + 189, p.gold());
        ui.wrap(Ui.t("bug.text"), x + 17, y + 201, lw - 14, 3, p.text());
        ui.button(x + 17, y + 237, lw - 14, 16, Ui.t("bug.button"), p.blue(), false, !issue.isEmpty(), () -> HubClient.link(issue));
        int cx = x + 150, cw = W - 160;
        ui.box(cx, y + 57, cw, 201, p.edge(), p.card());
        CompoundTag t = HubClient.ticket;
        if (l.isEmpty() || t.getInt("id") != ticket) {
            ui.center(Ui.t(l.isEmpty() ? "support.empty" : "ticket.loading"), cx + cw / 2, y + 140, p.soft());
            return;
        }
        boolean done = t.getBoolean("done");
        ui.text(HubClient.number(ticket), cx + 8, y + 64, p.gold());
        ui.fit(t.getString("subject"), cx + 42, y + 64, cw - 110, p.white());
        ui.right(Ui.t(done ? "ticket.done" : "ticket.open"), cx + cw - 8, y + 64, done ? p.muted() : p.green());
        ui.rule(cx + 1, y + 77, cw - 2);
        chat.draw(ui, t, cx + 8, y + 82, cw - 16, 112);
        input.draw(ui, cx + 8, y + 203, cw - 72, 47, Ui.t(done ? "ticket.write.again" : "ticket.write"), focus());
        ui.center(input.value().length() + " / " + TicketData.MAX_TEXT, cx + cw - 34, y + 208, p.soft());
        ui.primary(cx + cw - 60, y + 232, 52, 18, Ui.t("ticket.send"), !input.value().isBlank(), () -> {
            HubClient.send(Op.REPLY, ticket, "", input.value());
            input.set("");
            chat.scroll.at = chat.scroll.max;
        });
    }

    private void create(String issue) {
        var p = ui.p;
        ui.text(Ui.t("new.what"), x + 10, y + 59, p.gold());
        for (int i = 0; i < TicketData.CATEGORIES.size(); i++) {
            int k = i;
            ui.button(x + 10 + i % 3 * 78, y + 71 + i / 3 * 19, 74, 15, Ui.t("cat." + TicketData.CATEGORIES.get(i)), p.gold(), category == i, true, () -> category = k);
        }
        ui.text(Ui.t("new.subject"), x + 10, y + 113, p.gold());
        subject.draw(ui, x + 10, y + 124, 230, 15, Ui.t("new.subject.hint"), focus());
        ui.text(Ui.t("new.text"), x + 10, y + 146, p.gold());
        text.draw(ui, x + 10, y + 157, 230, 47, Ui.t("ticket.write"), focus());
        ui.right(text.value().length() + " / " + TicketData.MAX_TEXT, x + 240, y + 146, p.soft());
        ui.check(x + 10, y + 214, position, Ui.t("new.pos"), () -> position = !position);
        ui.button(x + 10, y + 234, 62, 18, Ui.t("cancel"), p.edge(), () -> creating = false);
        ui.primary(x + 76, y + 234, 164, 18, Ui.t("new.send"), !subject.value().isBlank() && !text.value().isBlank(), () -> {
            sent = true;
            HubClient.send(Op.NEW, position ? 1 : 0, TicketData.CATEGORIES.get(category) + "|" + subject.value(), text.value());
        });
        int dx = x + 250, dw = W - 260, yy = y + 58;
        ListTag on = HubClient.list.getList("online", Tag.TAG_COMPOUND);
        ui.box(dx, yy, dw, 66, p.edge(), p.card());
        ui.text(Ui.t("new.to"), dx + 8, yy + 7, p.gold());
        for (int i = 0; i < Math.min(2, on.size()); i++) {
            CompoundTag s = on.getCompound(i);
            ui.face(s.getUUID("id"), s.getString("name"), dx + 8, yy + 20 + i * 22, 18);
            ui.text(s.getString("name"), dx + 32, yy + 21 + i * 22, p.white());
            ui.text(Ui.t("online"), dx + 32, yy + 31 + i * 22, p.green());
        }
        if (on.isEmpty()) ui.wrap(Ui.t("new.nobody"), dx + 8, yy + 21, dw - 16, 4, p.muted());
        ui.box(dx, yy + 72, dw, 54, p.edge(), p.card());
        ui.text(Ui.t("new.offline"), dx + 8, yy + 79, p.gold());
        ui.wrap(Ui.t("new.offline.text"), dx + 8, yy + 91, dw - 16, 3, p.text());
        ui.box(dx, yy + 132, dw, 62, p.edge(), p.card());
        ui.text(Ui.t("bug.title"), dx + 8, yy + 139, p.gold());
        ui.fit(Ui.t("bug.short"), dx + 8, yy + 152, dw - 16, p.text());
        ui.button(dx + 8, yy + 170, dw - 16, 16, Ui.t("bug.button"), p.blue(), false, !issue.isEmpty(), () -> HubClient.link(issue));
    }
}
