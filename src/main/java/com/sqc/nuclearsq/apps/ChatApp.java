package com.sqc.nuclearsq.apps;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.economy.BankException;
import com.sqc.nuclearsq.economy.BankNet;
import com.sqc.nuclearsq.economy.ChatData;
import com.sqc.nuclearsq.economy.EconomyData;
import com.sqc.nuclearsq.network.PacketLimit;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class ChatApp {
    private ChatApp() {}

    static final long WATCH_TICKS = 20L * 30, GAP_TICKS = 20;

    private record Watch(BlockPos pos, long until) {}

    private static final Map<UUID, Watch> WATCH = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    public static void handle(ChatPayloads.Action a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && PacketLimit.allow(sp, "app_chat", 4)) apply(sp, a);
        });
    }

    private static long now(ServerPlayer sp) {
        return sp.server.overworld().getGameTime();
    }

    static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7' || Character.isISOControl(c)) continue;
            b.append(c);
        }
        return b.toString().strip();
    }

    public static String apply(ServerPlayer sp, ChatPayloads.Action a) {
        BlockPos pos = a.pos();
        if (!LoginMonitor.inReach(sp, pos)) return "far";
        String msg = "";
        boolean ok = false;
        if (a.op() == ChatPayloads.LOGOUT) {
            AppSessions.logout(sp);
            WATCH.remove(sp.getUUID());
        } else if (a.op() == ChatPayloads.SEND) {
            if (!BankNet.online(sp.level(), pos)) msg = "offline";
            else if (!AppSessions.use(sp)) msg = "not_in";
            else {
                msg = post(sp, a.to(), a.text());
                ok = msg.equals("sent");
            }
        }
        if (AppSessions.loggedIn(sp)) WATCH.put(sp.getUUID(), new Watch(pos, now(sp) + WATCH_TICKS));
        if (ok) sp.level().playSound(null, pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.4f, 1.6f);
        send(sp, pos, msg, ok);
        return msg;
    }

    static String post(ServerPlayer sp, String to, String raw) {
        if (com.sqc.nuclearsq.hub.Moderation.silent(sp)) return "muted";
        String text = clean(raw);
        if (text.isEmpty()) return "empty";
        if (text.length() > ChatData.MAX_TEXT) return "long";
        long now = now(sp);
        Long last = LAST.get(sp.getUUID());
        if (last != null && now - last < GAP_TICKS && now >= last) return "slow";
        EconomyData d = EconomyData.get(sp.server);
        UUID me = sp.getUUID();
        d.touch(me, sp.getGameProfile().getName());
        UUID target = null;
        String want = clean(to);
        if (!want.isEmpty()) {
            EconomyData.Account b;
            try {
                b = d.byName(want);
            } catch (BankException e) {
                return "who";
            }
            if (b == null) return "who";
            if (b.id.equals(me)) return "self";
            target = b.id;
        }
        try {
            ChatData.get(sp.server).send(me, target, text, now);
        } catch (BankException e) {
            return "empty";
        }
        LAST.put(me, now);
        push(sp, target, text);
        return "sent";
    }

    private static boolean sees(UUID me, UUID from, UUID to) {
        return to == null || me.equals(to) || me.equals(from);
    }

    public static boolean mentions(String text, String name) {
        String t = text.toLowerCase(java.util.Locale.ROOT), n = name.toLowerCase(java.util.Locale.ROOT);
        int i = t.indexOf(n);
        while (i >= 0) {
            boolean a = i == 0 || !Character.isLetterOrDigit(t.charAt(i - 1)) && t.charAt(i - 1) != '_';
            int e = i + n.length();
            boolean b = e >= t.length() || !Character.isLetterOrDigit(t.charAt(e)) && t.charAt(e) != '_';
            if (a && b) return true;
            i = t.indexOf(n, i + 1);
        }
        return false;
    }

    private static void push(ServerPlayer from, UUID to, String text) {
        long now = now(from);
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) {
            if (p == from || !sees(p.getUUID(), from.getUUID(), to)) continue;
            Watch w = WATCH.get(p.getUUID());
            boolean watching = w != null && w.until() >= now && AppSessions.loggedIn(p) && LoginMonitor.inReach(p, w.pos());
            if (watching) send(p, w.pos(), "", false);
            else if (to != null) AppNotes.note(p.getUUID(), Component.translatable("message.nuclearsq.app_chat.private", from.getGameProfile().getName()));
            else if (text != null && mentions(text, p.getGameProfile().getName()))
                AppNotes.note(p.getUUID(), Component.translatable("message.nuclearsq.app_note.mention", from.getGameProfile().getName(), text));
        }
    }

    public static void send(ServerPlayer sp, BlockPos pos, String msg, boolean ok) {
        boolean in = AppSessions.loggedIn(sp);
        List<ChatPayloads.Line> lines = new ArrayList<>();
        List<String> online = new ArrayList<>();
        if (in) {
            UUID me = sp.getUUID();
            EconomyData d = EconomyData.get(sp.server);
            long now = now(sp);
            List<ChatData.Msg> all = ChatData.get(sp.server).since(me, 0);
            for (int i = Math.max(0, all.size() - ChatPayloads.SHOW); i < all.size(); i++) {
                ChatData.Msg m = all.get(i);
                lines.add(new ChatPayloads.Line(Math.max(0, now - m.time()), d.name(m.from()), m.to() == null ? "" : d.name(m.to()), m.text(),
                        m.from().equals(me)));
            }
            for (ServerPlayer p : sp.server.getPlayerList().getPlayers()) {
                if (p == sp) continue;
                try {
                    d.account(p.getUUID());
                    online.add(p.getGameProfile().getName());
                } catch (BankException e) {
                    continue;
                }
            }
        }
        if (sp.connection != null)
            PacketDistributor.sendToPlayer(sp, new ChatPayloads.State(pos, in, BankNet.link(sp.level(), pos).ordinal(), lines, online, msg, ok));
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCH.remove(event.getEntity().getUUID());
        LAST.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        AppTerminal.clear();
        WATCH.clear();
        LAST.clear();
    }
}
