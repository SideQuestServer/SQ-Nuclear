package com.sqc.nuclearsq.gametest;

import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.hub.Hub;
import com.sqc.nuclearsq.hub.HubStats;
import com.sqc.nuclearsq.hub.InvOps;
import com.sqc.nuclearsq.hub.ItemGroups;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.Moderation;
import com.sqc.nuclearsq.hub.TicketData;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.storage.ItemKey;
import com.sqc.nuclearsq.storage.StorageAccess;
import com.sqc.nuclearsq.storage.StorageNet;
import com.sqc.nuclearsq.storage.StorageRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class HubTests {
    private HubTests() {}

    private static final String FLOOR = "floor";
    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    private static final UUID S = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    private static Inventory inventory(GameTestHelper h, String name) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(("nsq_hub_" + name).getBytes()), "[nsq_" + name + "]"));
        p.getInventory().clearContent();
        return p.getInventory();
    }

    private static int total(Inventory inv, ItemStack like) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (ItemStack.isSameItemSameComponents(inv.getItem(i), like)) n += inv.getItem(i).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void ticketCountsUnreadPerSide(GameTestHelper h) {
        TicketData d = new TicketData();
        TicketData.Ticket t = d.create(A, "Alice", "help", "Turbine", "Kein Strom", null, 1);
        check(t != null && d.unread(null) == 1 && d.unread(A) == 0, "neues Ticket falsch gezaehlt");
        d.say(t, S, "Admin", true, false, "Kabel?", 2);
        check(d.unread(null) == 0 && d.unread(A) == 1 && d.unread(B) == 0, "Antwort falsch gezaehlt");
        check(S.equals(t.staff), "Bearbeiter nicht gemerkt");
        d.read(t, false);
        check(d.unread(A) == 0, "gelesen nicht gemerkt");
        d.done(t, true, 3);
        d.say(t, A, "Alice", false, false, "Doch nicht", 4);
        check(!t.done && d.unread(null) == 1, "Antwort oeffnet das Ticket nicht wieder");
        check(d.list(B).isEmpty() && d.list(A).size() == 1, "fremde Tickets sichtbar");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void menuNameComesFromMotd(GameTestHelper h) {
        check(Hub.name("  \u00a76 \u00a7lSQ \u00a7rBeta  \n\u00a77Willkommen").equals("\u00a76\u00a7lSQ \u00a7rBeta"), "Name aus dem MOTD falsch");
        check(Hub.name("\n \u00a7a\nZeile").equals("Zeile"), "leere Zeile als Name");
        check(!Hub.name("").isBlank(), "ohne MOTD kein Name");
        check(Hub.name("A Minecraft Server").equals(Hub.name("")), "Standard-MOTD nicht wie leer");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void ticketLimitsHold(GameTestHelper h) {
        TicketData d = new TicketData();
        check(d.create(A, "Alice", "admin", "x", "y", null, 1) == null, "unbekannte Kategorie angenommen");
        check(d.create(A, "Alice", "help", " \n ", "y", null, 1) == null, "leerer Betreff angenommen");
        check(d.create(A, "Alice", "help", "x", "\u202e  ", null, 1) == null, "leerer Text angenommen");
        TicketData.Ticket t = null;
        for (int i = 0; i < TicketData.MAX_OPEN; i++) t = d.create(A, "Alice", "bug", "x".repeat(99), "y\u00a7c\n".repeat(400), null, i);
        check(t != null && t.subject.length() == TicketData.MAX_SUBJECT, "Betreff nicht gekuerzt");
        check(t.last().text().length() <= TicketData.MAX_TEXT && !t.last().text().contains("\u00a7") && t.last().text().contains("\n"), "Text nicht bereinigt");
        check(d.create(A, "Alice", "bug", "x", "y", null, 9) == null, "zu viele offene Tickets");
        d.done(t, true, 10);
        check(d.create(A, "Alice", "bug", "x", "y", null, 11) != null, "erledigtes Ticket zaehlt noch als offen");
        for (int i = 0; i < TicketData.MAX_MSGS + 20; i++) d.say(t, A, "Alice", false, false, "n" + i, 20 + i);
        check(t.msgs.size() == TicketData.MAX_MSGS && t.msgs.get(0).text().startsWith("y"), "Verlauf nicht begrenzt oder erste Nachricht weg");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void ticketsSurviveSaving(GameTestHelper h) {
        TicketData d = new TicketData();
        GlobalPos pos = GlobalPos.of(h.getLevel().dimension(), new BlockPos(4, 70, -9));
        TicketData.Ticket t = d.create(A, "Alice", "loss", "Kiste", "Weg", pos, 5);
        d.say(t, S, "Admin", true, true, "", 6);
        check(d.note(t, List.of(t.msgs.get(0).id())) && d.note("Claim\nSued"), "Notiz nicht angelegt");
        check(!d.note(t, List.of(9999)) && !d.note("  "), "leere Notiz angelegt");
        TicketData r = TicketData.load(d.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        TicketData.Ticket u = r.ticket(t.id);
        check(u != null && pos.equals(u.pos) && u.msgs.equals(t.msgs) && S.equals(u.staff) && r.unread(A) == 1 && r.unread(null) == 0, "Ticket veraendert");
        check(r.notes().equals(d.notes()) && r.notes().get(0).title().equals("Claim"), "Notizen veraendert");
        check(r.create(B, "Bob", "help", "x", "y", null, 7).id == t.id + 1, "Ticketnummer doppelt");
        r.deleteNote(r.notes().get(0).id());
        check(r.notes().size() == 1, "Notiz nicht geloescht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void hubStatsSurviveSaving(GameTestHelper h) {
        HubStats s = new HubStats();
        HubStats.Entry e = s.entry(A);
        e.name = "Alice";
        e.power = 900;
        e.play = 72000;
        e.done = 7;
        e.rules = true;
        e.days.put(20000L, 1200);
        for (int i = 0; i < 20; i++) s.news(A, "Alice", "t" + i);
        HubStats r = HubStats.load(s.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        HubStats.Entry f = r.entry(A);
        check(f.name.equals("Alice") && f.power == 900 && f.play == 72000 && f.done == 7 && f.rules && f.days.equals(e.days), "Werte veraendert");
        check(r.news.size() == 12 && r.news.getFirst().title().equals("t19"), "Neuigkeiten falsch: " + r.news.size());
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void sortKeepsEveryItem(GameTestHelper h) {
        Inventory inv = inventory(h, "sort");
        ItemStack named = new ItemStack(Items.IRON_INGOT, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
        inv.setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        inv.setItem(9, new ItemStack(Items.IRON_INGOT, 40));
        inv.setItem(12, new ItemStack(Items.BREAD, 7));
        inv.setItem(20, named.copy());
        inv.setItem(30, new ItemStack(Items.IRON_INGOT, 50));
        inv.setItem(35, new ItemStack(Items.DIAMOND_PICKAXE));
        inv.setItem(34, new ItemStack(Items.DIAMOND_PICKAXE));
        InvOps.sort(inv);
        check(inv.getItem(0).getCount() == 3 && total(inv, new ItemStack(Items.IRON_INGOT)) == 93, "Eisen verloren oder Schnellleiste veraendert");
        check(total(inv, named) == 5 && total(inv, new ItemStack(Items.BREAD)) == 7 && total(inv, new ItemStack(Items.DIAMOND_PICKAXE)) == 2, "Items verloren");
        int used = 0, last = -1;
        for (int i = 9; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            check(i == 9 + used++ && s.getCount() <= s.getMaxStackSize(), "Luecke oder zu grosser Stapel in " + i);
            check(ItemGroups.of(s).ordinal() >= last, "Gruppen nicht sortiert");
            last = ItemGroups.of(s).ordinal();
        }
        check(used == 6, "falsche Anzahl Stapel: " + used);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 60)
    public static void storeAndRefillKeepEveryItem(GameTestHelper h) {
        BlockPos ctrl = h.absolutePos(new BlockPos(3, 2, 3));
        for (MultiblockStructure.Cell c : BigMachine.SERVER_RACK_SMALL.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be) || be.rack() == null) throw new GameTestAssertException("kein Rack");
        be.rack().drives().setStackInSlot(0, new ItemStack(StorageRegistry.HARD_DRIVE_1.get()));
        be.energy().add(be.energy().getMaxEnergyStored());
        BlockPos port = BigMachine.SERVER_RACK_SMALL.structure.world(ctrl, 0, 0, 0, 1);
        h.runAfterDelay(10, () -> {
            StorageAccess a = StorageNet.access(h.getLevel(), port.offset(port.subtract(ctrl)));
            Inventory inv = inventory(h, "store");
            ItemStack iron = new ItemStack(Items.IRON_INGOT);
            inv.setItem(0, iron.copyWithCount(10));
            inv.setItem(9, iron.copyWithCount(64));
            inv.setItem(17, iron.copyWithCount(20));
            inv.setItem(18, new ItemStack(StorageRegistry.WIFI_TERMINAL.get()));
            InvOps.store(inv, a, 9, 36);
            check(a.count(ItemKey.of(iron)) == 84 && total(inv, iron) == 10, "Einlagern falsch: " + a.count(ItemKey.of(iron)) + " im Lager, " + total(inv, iron) + " beim Spieler");
            check(!inv.getItem(18).isEmpty(), "Terminal eingelagert");
            InvOps.refill(inv, a);
            check(inv.getItem(0).getCount() == 64 && a.count(ItemKey.of(iron)) == 30, "Auffuellen falsch: " + inv.getItem(0).getCount());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void muteEndsAndSurvivesSaving(GameTestHelper h) {
        HubStats s = new HubStats();
        s.mute(A, new HubStats.Mute(0, "Spam", "Admin"));
        s.mute(B, new HubStats.Mute(1000, "", "Admin"));
        HubStats r = HubStats.load(s.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        check(new HubStats.Mute(0, "Spam", "Admin").equals(r.muted(A, Long.MAX_VALUE)), "dauerhaft stumm verloren");
        check(r.muted(B, 999) != null && r.muted(B, 1000) == null && r.muted(B, 1) == null, "Stummschaltung endet falsch");
        r.mute(A, null);
        check(r.muted(A, 1) == null && r.muted(S, 1) == null, "Stummschaltung bleibt");
        for (String c : List.of("msg Bob hi", "/tell Bob hi", "minecraft:w Bob hi", "me winkt", "ftbteams msg hi")) check(Moderation.talks(c), "erlaubt: " + c);
        for (String c : List.of("home", "ftbteams party create", "trigger me", "")) check(!Moderation.talks(c), "gesperrt: " + c);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "hub", timeoutTicks = 20)
    public static void onlyHigherRanksPunish(GameTestHelper h) {
        ServerPlayer admin = FakePlayerFactory.get(h.getLevel(), new GameProfile(S, "[nsq_admin]")), alice = FakePlayerFactory.get(h.getLevel(), new GameProfile(A, "[nsq_alice]"));
        var list = admin.server.getPlayerList();
        HubStats stats = HubStats.get(admin.server);
        stats.entry(A).name = "[nsq_alice]";
        stats.entry(S).name = "[nsq_admin]";
        GameProfile a = alice.getGameProfile();
        try {
            for (Op op : List.of(Op.MUTE, Op.TIMEOUT, Op.KICK, Op.BAN)) check(!Moderation.run(alice, op, S.toString(), 10, ""), "Spieler darf " + op);
            list.getOps().add(new ServerOpListEntry(admin.getGameProfile(), 2, false));
            check(Moderation.run(admin, Op.MUTE, A.toString(), 10, "Spam") && Moderation.silent(alice), "Mod darf nicht stummschalten");
            check(!Moderation.run(admin, Op.BAN, A.toString(), 0, "") && !Moderation.run(admin, Op.TIMEOUT, A.toString(), 10, "") && !list.getBans().isBanned(a), "Stufe 2 darf bannen");
            list.getOps().add(new ServerOpListEntry(admin.getGameProfile(), 3, false));
            check(!Moderation.run(admin, Op.BAN, S.toString(), 0, "") && !Moderation.run(admin, Op.BAN, "x", 0, ""), "Bann gegen sich selbst oder ohne Ziel");
            check(!Moderation.run(admin, Op.TIMEOUT, A.toString(), 0, "") && !list.getBans().isBanned(a), "Timeout ohne Dauer");
            check(Moderation.run(admin, Op.TIMEOUT, A.toString(), 10, "") && list.getBans().isBanned(a) && list.getBans().get(a).getExpires() != null, "Timeout ohne Ende");
            check(Moderation.run(admin, Op.UNBAN, A.toString(), 0, "") && !list.getBans().isBanned(a), "Entbannen wirkt nicht");
            check(Moderation.run(admin, Op.BAN, A.toString(), 10, "Grief\nx") && list.getBans().get(a).getExpires() == null && list.getBans().get(a).getReason().equals("Grief x"), "Bann nicht dauerhaft");
            list.getOps().add(new ServerOpListEntry(a, 3, false));
            check(!Moderation.run(admin, Op.UNMUTE, A.toString(), 0, "") && Moderation.silent(alice), "gleicher Rang angreifbar");
            list.getOps().remove(a);
            check(Moderation.run(admin, Op.UNMUTE, A.toString(), 0, "") && !Moderation.silent(alice), "Stummschaltung bleibt");
        } finally {
            list.getOps().remove(a);
            list.getOps().remove(admin.getGameProfile());
            list.getBans().remove(a);
            stats.mute(A, null);
            stats.players.remove(A);
            stats.players.remove(S);
        }
        h.succeed();
    }
}
