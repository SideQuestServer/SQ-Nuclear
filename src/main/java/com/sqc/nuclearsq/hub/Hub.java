package com.sqc.nuclearsq.hub;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.compat.ftbteams.FtbTeamsCompat;
import com.sqc.nuclearsq.economy.EconomyData;
import com.sqc.nuclearsq.hub.HubPayloads.Action;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.HubPayloads.State;
import com.sqc.nuclearsq.hub.TicketData.Msg;
import com.sqc.nuclearsq.hub.TicketData.Ticket;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.network.PacketLimit;
import com.sqc.nuclearsq.progression.AchievementTree;
import com.sqc.nuclearsq.radiation.ProtectionRegistry;
import com.sqc.nuclearsq.radiation.RadiationAttachments;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class Hub {
    private Hub() {}

    public static final int TOP = 10, LIST = 200, PLANTS = 128, NEAR = 64;

    private record Back(GlobalPos pos, float yRot, float xRot) {}

    private static final Map<UUID, Back> BACK = new HashMap<>();

    public static boolean staff(ServerPlayer p) {
        return p.hasPermissions(2);
    }

    public static void handle(Action a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && a.op() >= 0 && a.op() < Op.values().length && PacketLimit.allow(p, "hub", 30)) run(p, Op.values()[a.op()], a);
        });
    }

    private static void run(ServerPlayer p, Op op, Action a) {
        TicketData d = TicketData.get(p.server);
        boolean staff = staff(p), asStaff = staff && a.a().equals("s");
        Ticket t = d.ticket(a.id());
        if (t != null && !staff && !t.player.equals(p.getUUID())) t = null;
        long now = System.currentTimeMillis();
        switch (op) {
            case HUB -> send(p, "hub", hub(p));
            case RULES -> {
                HubStats s = HubStats.get(p.server);
                s.entry(p.getUUID()).rules = a.id() == 1;
                s.setDirty();
                send(p, "hub", hub(p));
            }
            case LIST -> send(p, "list", list(p, asStaff));
            case OPEN -> {
                if (t == null) return;
                if (d.unread(null) + d.unread(p.getUUID()) > 0) {
                    if (asStaff) d.read(t, true);
                    if (t.player.equals(p.getUUID())) d.read(t, false);
                    badge(p, null, 0);
                }
                send(p, "ticket", ticket(p.server, t));
            }
            case NEW -> {
                if (!PacketLimit.allow(p, "hubsay", 1)) return;
                int bar = a.a().indexOf('|');
                if (bar < 0) return;
                GlobalPos pos = a.id() == 1 ? GlobalPos.of(p.level().dimension(), p.blockPosition()) : null;
                Ticket n = d.create(p.getUUID(), p.getGameProfile().getName(), a.a().substring(0, bar), a.a().substring(bar + 1), a.b(), pos, now);
                if (n == null) {
                    p.displayClientMessage(Component.translatable("message.nuclearsq.ticket.refused", TicketData.MAX_OPEN).withStyle(ChatFormatting.RED), false);
                    return;
                }
                TicketWebhook.send(n, n.last(), true);
                changed(p.server, n);
                send(p, "ticket", ticket(p.server, n));
            }
            case REPLY -> {
                if (t == null || !asStaff && !t.player.equals(p.getUUID()) || !PacketLimit.allow(p, "hubsay", 1)) return;
                Msg m = d.say(t, p.getUUID(), p.getGameProfile().getName(), asStaff, false, a.b(), now);
                if (m == null) return;
                if (!asStaff) TicketWebhook.send(t, m, false);
                changed(p.server, t);
            }
            case DONE, REOPEN -> {
                if (t == null || !staff) return;
                d.done(t, op == Op.DONE, now);
                changed(p.server, t);
            }
            case LINK -> {
                if (t == null || !staff || HubConfig.link(HubConfig.ISSUE_TRACKER).isEmpty() || !PacketLimit.allow(p, "hubsay", 1)) return;
                d.say(t, p.getUUID(), p.getGameProfile().getName(), true, true, "", now);
                changed(p.server, t);
            }
            case GOTO -> {
                if (t != null && staff) go(p, t);
            }
            case BACK -> {
                Back b = staff ? BACK.remove(p.getUUID()) : null;
                if (b != null) teleport(p, b.pos(), b.yRot(), b.xRot());
                send(p, "list", list(p, true));
            }
            case NOTE -> {
                if (t == null || !staff) return;
                List<Integer> ids = new ArrayList<>();
                for (String s : a.b().split(",")) if (s.matches("\\d{1,9}")) ids.add(Integer.parseInt(s));
                d.note(t, ids);
                notes(p.server);
            }
            case NOTE_OWN -> {
                if (staff && d.note(a.b())) notes(p.server);
            }
            case NOTE_DELETE -> {
                if (!staff) return;
                d.deleteNote(a.id());
                notes(p.server);
            }
            case ADMIN -> {
                if (staff) send(p, "admin", Moderation.list(p));
            }
            case MUTE, UNMUTE, TIMEOUT, KICK, BAN, UNBAN -> {
                if (!staff) return;
                Moderation.run(p, op, a.a(), a.id(), a.b());
                send(p, "admin", Moderation.list(p));
            }
            default -> InvOps.run(p, op, a.id());
        }
    }

    private static void go(ServerPlayer p, Ticket t) {
        ServerPlayer target = p.server.getPlayerList().getPlayer(t.player);
        GlobalPos at = target != null ? GlobalPos.of(target.level().dimension(), target.blockPosition()) : t.pos;
        if (at == null || target == p) return;
        Back back = new Back(GlobalPos.of(p.level().dimension(), p.blockPosition()), p.getYRot(), p.getXRot());
        if (!teleport(p, at, p.getYRot(), p.getXRot())) return;
        BACK.putIfAbsent(p.getUUID(), back);
        send(p, "list", list(p, true));
    }

    private static boolean teleport(ServerPlayer p, GlobalPos to, float yRot, float xRot) {
        ServerLevel l = p.server.getLevel(to.dimension());
        if (l == null) return false;
        p.stopRiding();
        p.teleportTo(l, to.pos().getX() + 0.5, to.pos().getY(), to.pos().getZ() + 0.5, yRot, xRot);
        return true;
    }

    static void forget(UUID id) {
        BACK.remove(id);
    }

    private static void changed(MinecraftServer server, Ticket t) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (staff(p) || t.player.equals(p.getUUID())) badge(p, t, t.id);
    }

    private static void notes(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (staff(p)) send(p, "list", list(p, true));
    }

    static void greet(ServerPlayer p) {
        TicketData d = TicketData.get(p.server);
        boolean staff = staff(p);
        int n = staff ? d.unread(null) : d.unread(p.getUUID());
        badge(p, null, 0);
        if (n > 0 && p.connection != null)
            p.sendSystemMessage(Component.translatable(staff ? "message.nuclearsq.ticket.staff" : "message.nuclearsq.ticket.player", n).withStyle(ChatFormatting.GOLD));
    }

    private static void badge(ServerPlayer p, @Nullable Ticket changed, int id) {
        TicketData d = TicketData.get(p.server);
        CompoundTag c = new CompoundTag();
        boolean staff = staff(p);
        c.putBoolean("staff", staff);
        c.putInt("changed", id);
        c.putInt("n", staff ? d.unread(null) : 0);
        c.putInt("own", d.unread(p.getUUID()));
        Ticket show = null;
        for (Ticket t : d.list(null)) {
            boolean mine = t.player.equals(p.getUUID());
            if ((staff && t.unread(true) > 0 || mine && t.unread(false) > 0) && (show == null || t.changed > show.changed)) show = t;
        }
        if (show != null) {
            Msg m = show.last();
            c.putInt("id", show.id);
            c.putString("subject", show.subject);
            c.putUUID("from", m.from());
            c.putString("name", m.name());
            c.putString("text", m.text());
            c.putBoolean("fresh", changed == show && !m.from().equals(p.getUUID()));
        }
        send(p, "badge", c);
    }

    private static void send(ServerPlayer p, String kind, CompoundTag c) {
        if (p.connection != null && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)) PacketDistributor.sendToPlayer(p, new State(kind, c));
    }

    private static CompoundTag summary(MinecraftServer server, Ticket t, boolean staff) {
        CompoundTag c = new CompoundTag();
        c.putInt("id", t.id);
        c.putUUID("player", t.player);
        c.putString("name", t.name);
        c.putString("subject", t.subject);
        c.putString("cat", t.category);
        c.putBoolean("done", t.done);
        c.putInt("unread", t.unread(staff));
        if (staff) c.putString("last", t.last().text().substring(0, Math.min(160, t.last().text().length())));
        c.putBoolean("on", server.getPlayerList().getPlayer(t.player) != null);
        if (t.staff != null) c.putUUID("staff", t.staff);
        if (t.pos != null) c.putString("pos", t.pos.pos().toShortString() + " (" + t.pos.dimension().location().getPath() + ")");
        return c;
    }

    static CompoundTag list(ServerPlayer p, boolean asStaff) {
        TicketData d = TicketData.get(p.server);
        CompoundTag c = new CompoundTag();
        c.putBoolean("staff", asStaff);
        ListTag l = new ListTag();
        for (Ticket t : d.list(asStaff ? null : p.getUUID())) if (l.size() < LIST) l.add(summary(p.server, t, asStaff));
        c.put("tickets", l);
        c.putBoolean("back", BACK.containsKey(p.getUUID()));
        c.putString("issue", HubConfig.link(HubConfig.ISSUE_TRACKER));
        ListTag on = new ListTag();
        for (ServerPlayer s : p.server.getPlayerList().getPlayers()) if (staff(s) && on.size() < 3) {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", s.getUUID());
            e.putString("name", s.getGameProfile().getName());
            on.add(e);
        }
        c.put("online", on);
        if (!asStaff) return c;
        ListTag ns = new ListTag();
        for (TicketData.Note n : d.notes()) ns.add(TicketData.write(n));
        c.put("notes", ns);
        return c;
    }

    static CompoundTag ticket(MinecraftServer server, Ticket t) {
        CompoundTag c = summary(server, t, true);
        FtbTeamsCompat.Info team = FtbTeamsCompat.info(t.player);
        if (team != null) c.putString("team", team.name());
        ListTag l = new ListTag();
        for (Msg m : t.msgs) l.add(TicketData.write(m));
        c.put("msgs", l);
        return c;
    }

    public static String name(String motd) {
        return motd.lines().filter(l -> !l.replaceAll("\u00a7.", "").isBlank() && !l.replaceAll("\u00a7.", "").strip().equals("A Minecraft Server")).findFirst().map(l -> l.replaceAll("\\G((?:\u00a7.)*)\\s+", "$1").stripTrailing()).orElseGet(() -> HubConfig.get(HubConfig.SERVER_NAME));
    }

    private static CompoundTag hub(ServerPlayer me) {
        MinecraftServer server = me.server;
        HubStats stats = HubStats.get(server);
        EconomyData eco = EconomyData.get(server);
        Map<UUID, EconomyData.Account> accounts = new HashMap<>();
        for (EconomyData.Account a : eco.accountList()) accounts.put(a.id, a);
        long now = System.currentTimeMillis(), gameTime = server.overworld().getGameTime(), today = LocalDate.now().toEpochDay();
        Set<UUID> show = new LinkedHashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) show.add(p.getUUID());
        List<UUID> all = new ArrayList<>(stats.players.keySet());
        List<java.util.function.ToLongFunction<UUID>> boards = List.of(u -> stats.players.get(u).power, u -> stats.players.get(u).done, u -> stats.players.get(u).play,
                u -> accounts.containsKey(u) ? accounts.get(u).balance : 0);
        for (var b : boards) {
            all.sort(Comparator.comparingLong(b).reversed());
            show.addAll(all.subList(0, Math.min(TOP, all.size())));
        }
        Map<UUID, List<BigMachineBlockEntity>> machines = new HashMap<>();
        int count = 0;
        for (BigMachineBlockEntity be : BigMachineBlockEntity.machines()) {
            if (!be.isFormed()) continue;
            count++;
            if (be.owner() != null) machines.computeIfAbsent(be.owner(), k -> new ArrayList<>()).add(be);
        }
        Map<UUID, FtbTeamsCompat.Info> teams = new LinkedHashMap<>();
        FtbTeamsCompat.Info party = FtbTeamsCompat.info(me.getUUID());
        Set<UUID> mates = new LinkedHashSet<>(party == null ? List.of() : party.members());
        mates.add(me.getUUID());
        boolean dosimeter = me.getInventory().countItem(ProtectionRegistry.DOSIMETER.get()) > 0;
        CompoundTag c = new CompoundTag();
        ListTag players = new ListTag();
        long power = 0;
        for (UUID id : show) {
            HubStats.Entry e = stats.entry(id);
            ServerPlayer on = server.getPlayerList().getPlayer(id);
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("name", e.name);
            t.putString("title", e.title);
            t.putString("next", e.next);
            t.putLong("power", e.power);
            t.putInt("done", e.done);
            t.putLong("play", e.play);
            t.putLong("first", e.firstDay);
            t.putInt("today", e.days.getOrDefault(today, 0));
            t.putInt("week", e.days.tailMap(today - 6).values().stream().mapToInt(Integer::intValue).sum());
            if (on != null) {
                power += e.power;
                t.putLong("session", now - e.login);
                if (dosimeter) t.putDouble("dose", on.getData(RadiationAttachments.DOSE.get()));
            }
            EconomyData.Account a = accounts.get(id);
            if (a != null) {
                t.putLong("money", a.balance);
                t.putLong("moneyDay", a.ledger.stream().filter(l -> l.time() > gameTime - EconomyData.DAY).mapToLong(EconomyData.Ledger::delta).sum());
                t.putInt("auctions", (int) eco.auctions().list().stream().filter(x -> x.seller.equals(id)).count());
            }
            FtbTeamsCompat.Info team = FtbTeamsCompat.info(id);
            if (team != null) {
                teams.put(team.id(), team);
                t.putUUID("team", team.id());
            }
            if (on != null && mates.contains(id)) {
                t.putLong("at", on.blockPosition().asLong());
                t.putString("dim", on.level().dimension().location().toString());
            }
            players.add(t);
        }
        c.put("players", players);
        ListTag plants = new ListTag();
        List<BlockEntity> mine = new ArrayList<>();
        for (BigMachineBlockEntity be : BigMachineBlockEntity.machines()) if (be.isFormed() && (!server.isDedicatedServer() || mates.contains(be.owner()))) mine.add(be);
        for (TurbineControllerBlockEntity be : TurbineControllerBlockEntity.turbines()) if (be.isFormed() && mine.stream().anyMatch(m -> m.getLevel() == be.getLevel() && m.getBlockPos().closerThan(be.getBlockPos(), NEAR))) mine.add(be);
        for (BlockEntity be : mine.subList(0, Math.min(PLANTS, mine.size()))) {
            CompoundTag t = new CompoundTag();
            t.putLong("at", be.getBlockPos().asLong());
            t.putString("id", BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath().replace("_controller_sqc", ""));
            t.putString("dim", be.getLevel().dimension().location().toString());
            plants.add(t);
        }
        c.put("plants", plants);
        c.putBoolean("staff", staff(me));
        ListTag ts = new ListTag();
        for (FtbTeamsCompat.Info i : teams.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", i.id());
            t.putUUID("owner", i.owner());
            t.putString("name", i.name());
            long sum = 0;
            int done = 0, own = 0;
            ListTag ms = new ListTag();
            for (UUID m : i.members()) {
                HubStats.Entry e = stats.players.get(m);
                if (e == null) continue;
                boolean on = server.getPlayerList().getPlayer(m) != null;
                if (on) sum += e.power;
                done = Math.max(done, e.done);
                own += machines.getOrDefault(m, List.of()).size();
                CompoundTag k = new CompoundTag();
                k.putUUID("id", m);
                k.putString("name", e.name);
                k.putBoolean("on", on);
                ms.add(k);
            }
            t.putLong("power", sum);
            t.putInt("done", done);
            t.putInt("machines", own);
            t.put("members", ms);
            ts.add(t);
        }
        c.put("teams", ts);
        ListTag ns = new ListTag();
        for (HubStats.News n : stats.news) {
            CompoundTag t = new CompoundTag();
            t.putLong("time", n.time());
            t.putUUID("who", n.who());
            t.putString("name", n.name());
            t.putString("title", n.title());
            ns.add(t);
        }
        c.put("news", ns);
        c.putString("server", server.isDedicatedServer() ? name(server.getMotd()) : server.getWorldData().getLevelName());
        c.putInt("on", server.getPlayerCount());
        c.putInt("max", server.isDedicatedServer() ? server.getMaxPlayers() : 0);
        c.putInt("nodes", AchievementTree.NODES.size());
        c.putInt("machines", count);
        c.putLong("power", power);
        c.putString("diff", server.overworld().getDifficulty().getKey());
        c.putBoolean("pvp", server.isPvpAllowed());
        c.putLong("border", (long) server.overworld().getWorldBorder().getSize());
        c.putBoolean("chat", ModList.get().isLoaded("mc2discord"));
        c.putBoolean("ftb", ModList.get().isLoaded("ftbteams"));
        c.putBoolean("rules", stats.entry(me.getUUID()).rules);
        c.putString("discord", HubConfig.link(HubConfig.DISCORD));
        c.putString("web", HubConfig.link(HubConfig.WEBSITE));
        c.putString("issue", HubConfig.link(HubConfig.ISSUE_TRACKER));
        return c;
    }
}
