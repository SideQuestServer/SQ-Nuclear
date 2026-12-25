package com.sqc.nuclearsq.hub;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.mixin.StoredUserEntryAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class Moderation {
    private Moderation() {}

    public static final int MAX_REASON = 100, MAX_MINUTES = 525_600, LIST = 500, CHAT_LEVEL = 2, BAN_LEVEL = 3;
    private static final Set<String> TALK = Set.of("msg", "tell", "w", "me", "say", "teammsg", "tm");

    public static int need(Op op) {
        return op == Op.MUTE || op == Op.UNMUTE ? CHAT_LEVEL : BAN_LEVEL;
    }

    private static int level(MinecraftServer server, GameProfile p) {
        return server.getProfilePermissions(p);
    }

    public static boolean above(ServerPlayer p, GameProfile target) {
        return !target.getId().equals(p.getUUID()) && level(p.server, p.getGameProfile()) > level(p.server, target);
    }

    @Nullable
    private static GameProfile profile(MinecraftServer server, UUID id) {
        ServerPlayer on = server.getPlayerList().getPlayer(id);
        if (on != null) return on.getGameProfile();
        HubStats.Entry e = HubStats.get(server).players.get(id);
        if (e != null && !e.name.isEmpty()) return new GameProfile(id, e.name);
        return banned(server).get(id);
    }

    private static Map<UUID, GameProfile> banned(MinecraftServer server) {
        Map<UUID, GameProfile> out = new HashMap<>();
        Date now = new Date();
        for (UserBanListEntry e : server.getPlayerList().getBans().getEntries())
            if (((StoredUserEntryAccessor) e).nuclearsq$user() instanceof GameProfile g && (e.getExpires() == null || e.getExpires().after(now))) out.put(g.getId(), g);
        return out;
    }

    public static boolean run(ServerPlayer p, Op op, String who, int minutes, String reason) {
        UUID id;
        try {
            id = UUID.fromString(who);
        } catch (IllegalArgumentException e) {
            return false;
        }
        MinecraftServer server = p.server;
        GameProfile t = profile(server, id);
        if (t == null || level(server, p.getGameProfile()) < need(op) || !above(p, t)) {
            p.displayClientMessage(Component.translatable("message.nuclearsq.mod.refused").withStyle(ChatFormatting.RED), false);
            return false;
        }
        minutes = Math.max(0, Math.min(MAX_MINUTES, minutes));
        if (op == Op.TIMEOUT && minutes == 0) return false;
        reason = TicketData.clean(reason, MAX_REASON).replace('\n', ' ');
        String by = p.getGameProfile().getName();
        HubStats stats = HubStats.get(server);
        UserBanList bans = server.getPlayerList().getBans();
        ServerPlayer on = server.getPlayerList().getPlayer(id);
        long now = System.currentTimeMillis(), until = minutes == 0 ? 0 : now + minutes * 60_000L;
        switch (op) {
            case MUTE -> {
                stats.mute(id, new HubStats.Mute(until, reason, by));
                if (on != null) on.sendSystemMessage(muted(on));
            }
            case UNMUTE -> {
                if (stats.muted(id, now) == null) return false;
                stats.mute(id, null);
                if (on != null) on.sendSystemMessage(Component.translatable("message.nuclearsq.mod.unmuted").withStyle(ChatFormatting.GREEN));
            }
            case KICK -> {
                if (on == null) return false;
                on.connection.disconnect(because(Component.translatable("message.nuclearsq.mod.kicked"), reason));
            }
            case BAN, TIMEOUT -> {
                bans.add(new UserBanListEntry(t, new Date(now), by, op == Op.BAN ? null : new Date(until), reason.isEmpty() ? null : reason));
                if (on != null) on.connection.disconnect(because(op == Op.BAN ? Component.translatable("message.nuclearsq.mod.banned")
                        : Component.translatable("message.nuclearsq.mod.timeout", time(minutes)), reason));
            }
            case UNBAN -> {
                if (!bans.isBanned(t)) return false;
                bans.remove(t);
            }
            default -> {
                return false;
            }
        }
        MutableComponent say = Component.translatable("message.nuclearsq.mod.log." + op.name().toLowerCase(java.util.Locale.ROOT), by, t.getName());
        if (op == Op.TIMEOUT || op == Op.MUTE && minutes > 0) say.append(" (").append(time(minutes)).append(")");
        because(say, reason).withStyle(ChatFormatting.GRAY);
        for (ServerPlayer s : server.getPlayerList().getPlayers()) if (Hub.staff(s) && s.connection != null) s.sendSystemMessage(say);
        NuclearSQ.LOGGER.info("NuclearSQ: {} {} {} ({} min) {}", by, op, t.getName(), minutes, reason);
        return true;
    }

    private static MutableComponent because(MutableComponent c, String reason) {
        return reason.isEmpty() ? c : c.append(" ").append(Component.translatable("message.nuclearsq.mod.reason", reason));
    }

    public static Component time(long minutes) {
        return minutes >= 2880 ? Component.translatable("gui.nuclearsq.hub.dur.d", minutes / 1440)
                : minutes >= 120 ? Component.translatable("gui.nuclearsq.hub.dur.h", minutes / 60) : Component.translatable("gui.nuclearsq.hub.dur.m", minutes);
    }

    private static long left(long until, long now) {
        return until == 0 ? -1 : Math.max(1, (until - now + 59_999) / 60_000);
    }

    public static boolean silent(ServerPlayer p) {
        return HubStats.get(p.server).muted(p.getUUID(), System.currentTimeMillis()) != null;
    }

    private static Component muted(ServerPlayer p) {
        long now = System.currentTimeMillis();
        HubStats.Mute m = HubStats.get(p.server).muted(p.getUUID(), now);
        if (m == null) return Component.empty();
        return because(m.until() == 0 ? Component.translatable("message.nuclearsq.mod.muted")
                : Component.translatable("message.nuclearsq.mod.muted.for", time(left(m.until(), now))), m.reason()).withStyle(ChatFormatting.RED);
    }

    public static boolean talks(String command) {
        String[] w = command.strip().split("\\s+", 3);
        String first = w[0].startsWith("/") ? w[0].substring(1) : w[0];
        return TALK.contains(first.substring(first.indexOf(':') + 1)) || first.equals("ftbteams") && w.length > 1 && w[1].equals("msg");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onChat(ServerChatEvent e) {
        if (!silent(e.getPlayer())) return;
        e.setCanceled(true);
        e.getPlayer().sendSystemMessage(muted(e.getPlayer()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCommand(CommandEvent e) {
        if (!(e.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer p) || !talks(e.getParseResults().getReader().getString()) || !silent(p)) return;
        e.setCanceled(true);
        p.sendSystemMessage(muted(p));
    }

    static CompoundTag list(ServerPlayer p) {
        MinecraftServer server = p.server;
        HubStats stats = HubStats.get(server);
        long now = System.currentTimeMillis();
        Map<UUID, GameProfile> bans = banned(server), all = new HashMap<>(bans);
        stats.players.forEach((id, e) -> {
            if (!e.name.isEmpty()) all.put(id, new GameProfile(id, e.name));
        });
        for (ServerPlayer s : server.getPlayerList().getPlayers()) all.put(s.getUUID(), s.getGameProfile());
        List<GameProfile> l = new ArrayList<>(all.values());
        l.sort(Comparator.comparing((GameProfile g) -> server.getPlayerList().getPlayer(g.getId()) == null)
                .thenComparing(g -> !bans.containsKey(g.getId()) && stats.muted(g.getId(), now) == null)
                .thenComparing(GameProfile::getName, String.CASE_INSENSITIVE_ORDER));
        ListTag players = new ListTag();
        for (GameProfile g : l.subList(0, Math.min(LIST, l.size()))) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", g.getId());
            c.putString("name", g.getName());
            c.putBoolean("on", server.getPlayerList().getPlayer(g.getId()) != null);
            c.putInt("level", level(server, g));
            c.putBoolean("can", above(p, g));
            HubStats.Entry s = stats.players.get(g.getId());
            if (s != null) c.putLong("play", s.play);
            HubStats.Mute m = stats.muted(g.getId(), now);
            if (m != null) {
                c.putLong("mute", left(m.until(), now));
                c.putString("why", m.reason());
                c.putString("by", m.by());
            }
            UserBanListEntry b = bans.containsKey(g.getId()) ? server.getPlayerList().getBans().get(g) : null;
            if (b != null) {
                c.putLong("ban", left(b.getExpires() == null ? 0 : b.getExpires().getTime(), now));
                c.putString("why", b.getReason() == null ? "" : b.getReason());
                c.putString("by", b.getSource());
            }
            players.add(c);
        }
        CompoundTag c = new CompoundTag();
        c.put("players", players);
        c.putInt("level", level(server, p.getGameProfile()));
        return c;
    }
}
