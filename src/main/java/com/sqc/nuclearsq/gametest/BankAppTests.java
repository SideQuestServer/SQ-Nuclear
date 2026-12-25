package com.sqc.nuclearsq.gametest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.apps.AppMonitor;
import com.sqc.nuclearsq.apps.AppMonitorBlock;
import com.sqc.nuclearsq.apps.AppRegistry;
import com.sqc.nuclearsq.apps.AppSessions;
import com.sqc.nuclearsq.apps.BankApp;
import com.sqc.nuclearsq.apps.BankPayloads;
import com.sqc.nuclearsq.apps.ChatApp;
import com.sqc.nuclearsq.apps.ChatPayloads;
import com.sqc.nuclearsq.apps.AppTerminal;
import com.sqc.nuclearsq.apps.PageApp;
import com.sqc.nuclearsq.apps.PagePayloads;
import com.sqc.nuclearsq.economy.Auctions;
import com.sqc.nuclearsq.economy.BankBuyback;
import com.sqc.nuclearsq.economy.BankException;
import com.sqc.nuclearsq.economy.ChatData;
import com.sqc.nuclearsq.economy.EconomyData;
import com.sqc.nuclearsq.economy.EconomyRegistry;
import com.sqc.nuclearsq.economy.Exchange;
import com.sqc.nuclearsq.economy.Jobs;
import com.sqc.nuclearsq.games.Games;
import com.sqc.nuclearsq.games.GamesArena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class BankAppTests {
    private BankAppTests() {}

    private static final String FLOOR = "floor";
    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-0000000b0a01");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-0000000b0a02");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-0000000b0a03");
    private static final GlobalPos P1 = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 1));
    private static final GlobalPos P2 = GlobalPos.of(Level.OVERWORLD, new BlockPos(9, 64, 9));

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    private static String fails(String what, Runnable r) {
        try {
            r.run();
        } catch (BankException e) {
            return e.getMessage();
        }
        throw new GameTestAssertException(what + ": haette abgelehnt werden muessen");
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 20)
    public static void buybackPaysWithDailyLimit(GameTestHelper h) {
        BankBuyback.Config old = BankBuyback.config();
        try {
            BankBuyback.setConfig(new BankBuyback.Config(50, 10, 0.25, Map.of("minecraft:iron_ingot", 4L)));
            EconomyData d = new EconomyData();
            d.touch(A, "Anna");
            long first = d.buyback().price("minecraft:iron_ingot", 0);
            BankBuyback.Sale s = d.buyback().sell(A, new ItemStack(Items.IRON_INGOT, 64), 0);
            check(s.paid() <= 50 && s.paid() > 0 && s.units() < 64, "Tageslimit nicht eingehalten: " + s);
            check(d.account(A).balance == s.paid() && d.inflow() == s.paid() && d.invariantHolds(), "Ankauf nicht als neues Geld gebucht");
            check(d.buyback().price("minecraft:iron_ingot", 0) < first, "Preis sinkt bei vielen Verkaeufen nicht");
            check(d.buyback().left(A, 0) == 50 - s.paid(), "Rest des Tageslimits falsch");
            check(d.account(A).ledger.peekFirst().kind().equals("buyback"), "Ankauf fehlt im Kontoauszug");
            if (d.buyback().left(A, 0) == 0) check("limit".equals(fails("ueber Limit", () -> d.buyback().sell(A, new ItemStack(Items.IRON_INGOT), 0))),
                    "falscher Fehler ueber Limit");
            check(d.buyback().left(A, EconomyData.DAY) == 50, "Limit gilt am naechsten Tag nicht neu");
            check(d.buyback().price("minecraft:iron_ingot", 20 * EconomyData.DAY) == first, "Preis erholt sich nicht");
            check("not_bought".equals(fails("fremdes Item", () -> d.buyback().sell(A, new ItemStack(Items.DIRT), EconomyData.DAY))), "Erde angekauft");
            ItemStack named = new ItemStack(Items.IRON_INGOT);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
            check("data".equals(fails("Item mit Daten", () -> d.buyback().sell(A, named, EconomyData.DAY))), "Item mit Daten angekauft");
            EconomyData back = EconomyData.load(d.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
            check(back.buyback().left(A, 0) == d.buyback().left(A, 0), "Tageslimit uebersteht Speichern nicht");
        } finally {
            BankBuyback.setConfig(old);
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 20)
    public static void buybackFileIsValid(GameTestHelper h) {
        BankBuyback.Config c = BankBuyback.config();
        check(c.prices().size() >= 20, "Ankaufsliste zu kurz: " + c.prices().size());
        check(c.dailyLimit() > 0, "Tageslimit fehlt");
        for (String id : c.prices().keySet()) check(Exchange.tradable(new ItemStack(Exchange.itemOf(id))), "gesperrtes Item im Ankauf: " + id);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 20)
    public static void blockedItemsCannotBeSold(GameTestHelper h) {
        EconomyData d = new EconomyData();
        d.touch(A, "Anna");
        ItemStack creative = new ItemStack(Exchange.itemOf("nuclearsq:creative_energy_source_sqc"));
        check(!creative.isEmpty() && !Exchange.tradable(creative), "Kreativ-Energiequelle handelbar");
        check(!Exchange.tradable(new ItemStack(EconomyRegistry.COIN.get())), "Coins handelbar");
        fails("Festpreis Kreativquelle", () -> d.listOffer(A, creative.copy(), 10, 0));
        check("blocked".equals(fails("Auktion Kreativquelle", () -> d.auctions().create(A, "Anna", creative.copy(), 10, 0, 1, P1, 0))),
                "falscher Fehler bei gesperrtem Item");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 20)
    public static void lateBidExtendsAuction(GameTestHelper h) {
        EconomyData d = new EconomyData();
        d.touch(A, "Anna");
        d.touch(B, "Ben");
        d.deposit(B, 1000, 0);
        Auctions au = d.auctions();
        Auctions.Auction a = au.create(A, "Anna", new ItemStack(Items.DIAMOND), 10, 0, 1, P1, 0);
        long late = Auctions.HOUR - 100;
        au.bid(B, "Ben", a.id, 10, P2, late);
        check(a.extended && a.end == late + Auctions.SNIPE, "spaetes Gebot verlaengert nicht: " + a.end);
        check(au.tick(Auctions.HOUR).isEmpty(), "Auktion endet trotz Verlaengerung");
        check(au.tick(late + Auctions.SNIPE).size() == 1, "verlaengerte Auktion endet nicht");
        check(au.pickupsAt(B, P1).size() == 1 && au.take(B, P1, 36).size() == 1, "Abholen an fremdem Monitor geht nicht");
        check(d.account(A).ledger.peekFirst().kind().equals("auction_sold"), "Auktion fehlt im Kontoauszug");
        Auctions.Auction b = au.create(A, "Anna", new ItemStack(Items.EMERALD), 10, 0, 1, P1, 10);
        au.bid(B, "Ben", b.id, 10, P2, 20);
        check(!b.extended && b.end == 10 + Auctions.HOUR, "fruehes Gebot verlaengert");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 20)
    public static void fixedOffersExpire(GameTestHelper h) {
        EconomyData d = new EconomyData();
        d.touch(A, "Anna");
        EconomyData.Offer o = d.listOffer(A, new ItemStack(Items.DIAMOND, 2), 50, 0);
        d.prune(EconomyData.OFFER_LIFE);
        check(o.status == EconomyData.Status.OPEN, "Angebot verfaellt zu frueh");
        d.prune(EconomyData.OFFER_LIFE + 1);
        check(o.status == EconomyData.Status.CANCELLED, "Angebot verfaellt nicht");
        check(d.pickup(A).size() == 1 && d.pickup(A).get(0).getCount() == 2, "abgelaufenes Angebot nicht zum Abholen");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 20)
    public static void overdueLoansAreCollected(GameTestHelper h) {
        EconomyData d = new EconomyData();
        d.touch(A, "Anna");
        d.touch(B, "Ben");
        d.touch(C, "Cem");
        d.deposit(A, 1000, 0);
        EconomyData.Loan l = d.offerLoan(A, "Ben", 100, 10, 1, 0);
        d.answerLoan(B, l.id, true, 1);
        d.transfer(B, "Cem", 50, 2);
        d.prune(l.due);
        check(l.paid == 0, "Kredit vor Faelligkeit eingezogen");
        d.prune(l.due + 1);
        check(l.paid == 50 && d.account(B).balance == 0 && d.account(A).balance == 950 && l.owed() == 60, "Teil-Einzug falsch: " + l.paid);
        check(l.status == EconomyData.Status.ACTIVE && d.invariantHolds(), "Kredit nach Teil-Einzug falsch");
        d.deposit(B, 100, l.due + 2);
        d.prune(l.due + 3);
        check(l.status == EconomyData.Status.DONE && d.account(A).balance == 1010 && d.account(B).balance == 40 && d.invariantHolds(),
                "Kredit nicht ganz eingezogen");
        EconomyData.Loan k = d.offerLoan(A, "Ben", 100, 0, 1, 10);
        d.answerLoan(B, k.id, true, 11);
        d.transfer(B, "Cem", 140, 12);
        d.prune(k.due + 1);
        d.deposit(B, 100, k.due + 2);
        d.repayLoan(B, k.id, k.due + 3);
        check(k.status == EconomyData.Status.DONE && d.account(B).balance == 0 && d.invariantHolds(), "Restschuld falsch: " + d.account(B).balance);
        EconomyData back = EconomyData.load(d.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        check(back.account(B).ledger.size() == d.account(B).ledger.size() && back.invariantHolds(), "Kontoauszug uebersteht Speichern nicht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 40)
    public static void bankAppNeedsLoginAndMovesCoins(GameTestHelper h) {
        BlockPos mon = new BlockPos(2, 2, 2), server = new BlockPos(3, 2, 2);
        h.setBlock(mon, AppRegistry.LOGIN_MONITOR.get().defaultBlockState().setValue(AppMonitorBlock.FACING, Direction.NORTH));
        h.setBlock(server, EconomyRegistry.SERVER.get().defaultBlockState());
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(A, "BankTester"));
        BlockPos abs = h.absolutePos(mon);
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        AppSessions.logout(p);
        EconomyData d = EconomyData.get(h.getLevel().getServer());
        p.getInventory().clearContent();
        try {
            p.getInventory().add(new ItemStack(EconomyRegistry.COIN.get(), 30));
            String m = BankApp.apply(p, new BankPayloads.Action(abs, BankPayloads.DEPOSIT, "", 0, 0, 0));
            check("not_in".equals(m) && p.getInventory().countItem(EconomyRegistry.COIN.get()) == 30, "Einzahlen ohne Anmeldung: " + m);
            AppSessions.login(p);
            long before = d.touch(A, "BankTester").balance;
            m = BankApp.apply(p, new BankPayloads.Action(abs, BankPayloads.DEPOSIT, "", 0, 0, 0));
            check("deposited".equals(m) && d.account(A).balance == before + 30 && p.getInventory().countItem(EconomyRegistry.COIN.get()) == 0,
                    "Einzahlen: " + m);
            m = BankApp.apply(p, new BankPayloads.Action(abs, BankPayloads.WITHDRAW, "", 12, 0, 0));
            check("no_withdraw".equals(m) && d.account(A).balance == before + 30 && p.getInventory().countItem(EconomyRegistry.COIN.get()) == 0,
                    "Abheben gesperrt: " + m);
            m = BankApp.apply(p, new BankPayloads.Action(abs, BankPayloads.TRANSFER, "BankTester", 1, 0, 0));
            check("self".equals(m), "Ueberweisung an sich selbst: " + m);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 5));
            m = BankApp.apply(p, new BankPayloads.Action(abs, BankPayloads.SELL, "", 0, 0, 0));
            check("not_bought".equals(m) && p.getMainHandItem().getCount() == 5, "Erde angekauft: " + m);
            p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 20);
            m = BankApp.apply(p, new BankPayloads.Action(abs, BankPayloads.WITHDRAW, "", 1, 0, 0));
            check("far".equals(m), "Abheben aus 20 Bloecken: " + m);
        } finally {
            AppSessions.logout(p);
            p.getInventory().clearContent();
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 100)
    public static void chatAppSendsPublicAndPrivate(GameTestHelper h) {
        UUID me = UUID.fromString("00000000-0000-0000-0000-0000000c0a01"), you = UUID.fromString("00000000-0000-0000-0000-0000000c0a02");
        UUID other = UUID.fromString("00000000-0000-0000-0000-0000000c0a03");
        BlockPos mon = new BlockPos(2, 2, 2), server = new BlockPos(3, 2, 2);
        h.setBlock(mon, AppRegistry.LOGIN_MONITOR.get().defaultBlockState().setValue(AppMonitorBlock.FACING, Direction.NORTH));
        h.setBlock(server, EconomyRegistry.SERVER.get().defaultBlockState());
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(me, "ChatTester"));
        BlockPos abs = h.absolutePos(mon);
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        AppSessions.logout(p);
        EconomyData d = EconomyData.get(h.getLevel().getServer());
        d.touch(me, "ChatTester");
        d.touch(you, "ChatPartner");
        ChatData chat = ChatData.get(h.getLevel().getServer());
        String m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "", "hallo"));
        check("not_in".equals(m), "Chat ohne Anmeldung: " + m);
        AppSessions.login(p);
        m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "", "   "));
        check("empty".equals(m), "leere Nachricht: " + m);
        m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "", "x".repeat(ChatData.MAX_TEXT + 1)));
        check("long".equals(m), "zu lange Nachricht: " + m);
        m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "NiemandHier", "hallo"));
        check("who".equals(m), "unbekannter Empfaenger: " + m);
        m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "chattester", "hallo"));
        check("self".equals(m), "an sich selbst: " + m);
        m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "", "Hallo \u00a7calle"));
        check("sent".equals(m), "oeffentlich senden: " + m);
        m = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "ChatPartner", "geheim"));
        check("slow".equals(m), "zweite Nachricht sofort: " + m);
        h.runAfterDelay(25, () -> {
            try {
                String r = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "ChatPartner", "geheim"));
                check("sent".equals(r), "privat senden: " + r);
                ChatData.Msg pub = null, priv = null;
                for (ChatData.Msg x : chat.since(you, 0)) {
                    if (!x.from().equals(me)) continue;
                    if (x.to() == null && x.text().equals("Hallo calle")) pub = x;
                    if (you.equals(x.to()) && x.text().equals("geheim")) priv = x;
                }
                check(pub != null, "oeffentliche Nachricht fehlt oder nicht bereinigt");
                check(priv != null, "private Nachricht fehlt beim Empfaenger");
                boolean leak = false;
                for (ChatData.Msg x : chat.since(other, 0)) if (x.from().equals(me) && x.to() != null) leak = true;
                check(!leak, "private Nachricht fuer Dritte sichtbar");
                p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 20);
                r = ChatApp.apply(p, new ChatPayloads.Action(abs, ChatPayloads.SEND, "", "weit"));
                check("far".equals(r), "Chat aus 20 Bloecken: " + r);
            } finally {
                AppSessions.logout(p);
            }
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 40)
    public static void pageAppsWorkFromTheMonitor(GameTestHelper h) {
        UUID me = UUID.fromString("00000000-0000-0000-0000-0000000c0b01"), you = UUID.fromString("00000000-0000-0000-0000-0000000c0b02");
        BlockPos mon = new BlockPos(2, 2, 2), server = new BlockPos(3, 2, 2);
        h.setBlock(mon, AppRegistry.LOGIN_MONITOR.get().defaultBlockState().setValue(AppMonitorBlock.FACING, Direction.NORTH));
        h.setBlock(server, EconomyRegistry.SERVER.get().defaultBlockState());
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(me, "PageTester"));
        BlockPos abs = h.absolutePos(mon);
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        AppTerminal.registerTestPlayer(p);
        EconomyData d = EconomyData.get(h.getLevel().getServer());
        d.touch(me, "PageTester");
        d.touch(you, "PagePartner");
        if (d.account(me).balance < 1000) d.deposit(me, 1000, 0);
        AppSessions.logout(p);
        String m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.POST, 0, "send", "", List.of("PagePartner", "")));
        check("not_in".equals(m), "Post ohne Anmeldung: " + m);
        AppSessions.login(p);
        p.getInventory().clearContent();
        p.getInventory().setItem(p.getInventory().selected, new ItemStack(Items.DIAMOND, 6));
        int before = d.pickup(you).size();
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.POST, 0, "send", "", List.of("PagePartner", "2")));
        check("sent".equals(m), "Paket senden: " + m);
        check(p.getMainHandItem().getCount() == 4 && d.pickup(you).size() == before + 1, "Paket nicht unterwegs");
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.POST, 0, "send", "", List.of("PagePartner", "9")));
        check("qty".equals(m), "mehr senden als in der Hand: " + m);
        p.getInventory().setItem(p.getInventory().selected, new ItemStack(Items.IRON_INGOT, 30));
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.EXCHANGE, 1, "deposit", "", List.of("", "", "")));
        check("stored".equals(m), "Boerse einlagern: " + m);
        check(d.exchange().stock(me, "minecraft:iron_ingot") >= 30 && p.getMainHandItem().isEmpty(), "Ware nicht im Lager");
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.EXCHANGE, 1, "withdraw", "minecraft:iron_ingot", List.of("10")));
        check("taken".equals(m), "Boerse auslagern: " + m);
        for (Jobs.Job j : d.jobs().list()) if (j.owner.equals(me)) d.jobs().cancel(me, j.id, 0);
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.JOBS, 2, "create", "", List.of("minecraft:iron_ingot", "5", "50")));
        check("posted".equals(m), "Auftrag einstellen: " + m);
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.JOBS, 2, "create", "", List.of("minecraft:iron_ingot", "abc", "50")));
        check("amount".equals(m), "Unsinn als Menge: " + m);
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.RANKING, 0, "open", "", List.of()));
        check(m.isEmpty(), "Bestenliste oeffnen: " + m);
        check(PageApp.ranking(p, 0).rows().size() >= 1, "Bestenliste leer");
        check(ChatApp.mentions("hallo pagetester!", "PageTester") && !ChatApp.mentions("pagetesterx", "PageTester"), "Erwaehnung falsch erkannt");
        check(d.invariantHolds(), "Summe aller Konten stimmt nicht");
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 20);
        m = PageApp.apply(p, new PagePayloads.Action(abs, AppMonitor.POST, 0, "send", "", List.of("PagePartner", "1")));
        check("far".equals(m), "Post aus 20 Bloecken: " + m);
        AppTerminal.clearTestPlayers();
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "app_bank", timeoutTicks = 40)
    public static void swordDuelReturnsPlayersWithTheirItems(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerPlayer a = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000d0e01"), "DuelA"));
        ServerPlayer b = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000d0e02"), "DuelB"));
        BlockPos home = h.absolutePos(new BlockPos(1, 2, 1));
        a.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        b.setPos(home.getX() + 2.5, home.getY(), home.getZ() + 0.5);
        a.getInventory().clearContent();
        b.getInventory().clearContent();
        a.getInventory().setItem(3, new ItemStack(Items.DIRT, 5));
        b.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 2));
        Games g = Games.get(server);
        g.endAll(server);
        var real = g.arena(server, GamesArena.SWORD);
        var arena = real != null ? real : h.getLevel();
        int wins = g.wins(a.getUUID()), losses = g.losses(b.getUUID());
        try {
            g.start(server, arena, a, b, GamesArena.SWORD);
            check(g.inDuel(a.getUUID()) && g.inDuel(b.getUUID()), "Kampf nicht gestartet");
            check(a.level() == arena && b.level() == arena, "nicht in der Arena");
            check(a.getInventory().getItem(0).is(Items.DIAMOND_SWORD) && a.getInventory().getItem(3).isEmpty(), "Kampf-Set falsch");
            if (real != null) check(real.getBlockState(BlockPos.containing(g.spot(0, 0).x(), GamesArena.FLOOR, g.spot(0, 0).z())).isSolidRender(real, BlockPos.ZERO), "Arena fehlt");
            LivingDeathEvent death = new LivingDeathEvent(b, h.getLevel().damageSources().generic());
            NeoForge.EVENT_BUS.post(death);
            check(death.isCanceled(), "Tod nicht abgefangen");
            check(!g.inDuel(a.getUUID()) && g.duel(GamesArena.SWORD) == null, "Kampf nicht beendet");
            check(g.pending(a.getUUID()) && g.restore(a) && g.restore(b), "Rückweg fehlt");
            check(a.level() == h.getLevel() && b.level() == h.getLevel(), "nicht zurück");
            check(a.getInventory().getItem(3).is(Items.DIRT) && a.getInventory().getItem(3).getCount() == 5 && a.getInventory().getItem(0).isEmpty(), "Inventar A nicht zurück");
            check(b.getInventory().getItem(5).is(Items.DIAMOND), "Inventar B nicht zurück");
            check(g.wins(a.getUUID()) == wins + 1 && g.losses(b.getUUID()) == losses + 1, "Sieg nicht gezählt");
            check(!g.pending(a.getUUID()) && !g.pending(b.getUUID()), "Rückweg offen");
            check("queued".equals(g.join(a, GamesArena.BOW)) && "queued".equals(g.join(b, GamesArena.BOW)), "Anstellen");
            check(g.place(a.getUUID(), GamesArena.BOW) == 1 && g.place(b.getUUID(), GamesArena.BOW) == 1 && g.waiting(GamesArena.BOW) == 2 && g.waiting(GamesArena.SWORD) == 0, "Platz in der Schlange");
            check("unqueued".equals(g.unqueue(a)) && !g.queued(a.getUUID()) && g.queued(b.getUUID()), "Austreten");
            g.unqueue(b);
            g.start(server, arena, a, b, GamesArena.SPLEEF);
            check(a.getInventory().getItem(0).is(Items.DIAMOND_SHOVEL) && a.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(), "Spleef-Set falsch");
            g.endAll(server);
            check(g.restore(a) && g.restore(b) && a.getInventory().getItem(3).is(Items.DIRT), "Spleef zurück");
            g.start(server, arena, a, b, GamesArena.BOW);
            check(a.getInventory().getItem(0).is(Items.BOW) && a.getInventory().getItem(1).is(Items.ARROW), "Bogen-Set falsch");
            g.endAll(server);
            check(g.restore(a) && g.restore(b), "Bogen zurück");
            var built = PageApp.ranking(a, 3);
            check(built.rows().stream().anyMatch(r -> r.cols().size() > 1 && r.cols().get(1).getString().equals("DuelA")), "Rangliste PvP fehlt");
        } finally {
            g.endAll(server);
            g.restore(a);
            g.restore(b);
        }
        h.succeed();
    }
}
