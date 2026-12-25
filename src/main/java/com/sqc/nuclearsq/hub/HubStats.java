package com.sqc.nuclearsq.hub;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.progression.AchievementTree;
import com.sqc.nuclearsq.progression.Discovered;
import com.sqc.nuclearsq.progression.Titles;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class HubStats extends SavedData {
    private static final String KEY = "nuclearsq_hub";
    private static final SavedData.Factory<HubStats> FACTORY = new SavedData.Factory<>(HubStats::new, HubStats::load, null);
    private static final int EVERY = 100, NEWS = 12;

    public static final class Entry {
        public String name = "", title = "", next = "";
        public long power, play, firstDay;
        public int done;
        public boolean rules;
        public final TreeMap<Long, Integer> days = new TreeMap<>();
        long lastFe = -1, login;
    }

    public record Mute(long until, String reason, String by) {}

    public record News(long time, UUID who, String name, String title) {}

    public final Map<UUID, Entry> players = new HashMap<>();
    private final Map<UUID, Mute> mutes = new HashMap<>();
    public final ArrayDeque<News> news = new ArrayDeque<>();

    public static HubStats get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    public Entry entry(UUID id) {
        return players.computeIfAbsent(id, k -> new Entry());
    }

    public void mute(UUID id, @Nullable Mute m) {
        if (m == null) mutes.remove(id);
        else mutes.put(id, m);
        setDirty();
    }

    @Nullable
    public Mute muted(UUID id, long now) {
        Mute m = mutes.get(id);
        if (m == null || m.until() == 0 || m.until() > now) return m;
        mute(id, null);
        return null;
    }

    public void news(UUID who, String name, String title) {
        news.addFirst(new News(System.currentTimeMillis(), who, name, title));
        while (news.size() > NEWS) news.removeLast();
        setDirty();
    }

    public static void title(ServerPlayer p, String id) {
        if (!id.equals("upcoming_engineer")) get(p.server).news(p.getUUID(), p.getGameProfile().getName(), id);
    }

    public void sample(ServerPlayer p, int ticks) {
        Entry e = entry(p.getUUID());
        e.name = p.getGameProfile().getName();
        e.title = p.getData(Titles.SELECTED.get());
        long fe = p.getData(Titles.POWER_FE.get());
        if (ticks > 0 && e.lastFe >= 0) e.power = Math.max(0, fe - e.lastFe) / ticks;
        e.lastFe = fe;
        e.play = p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        e.days.merge(LocalDate.now().toEpochDay(), ticks, Integer::sum);
        while (e.days.size() > 7) e.days.pollFirstEntry();
        e.done = 0;
        e.next = "";
        for (var n : AchievementTree.NODES) {
            boolean known = false;
            for (String item : AchievementTree.proofItems(n)) known |= Discovered.known(p, item);
            if (known) e.done++;
            else if (e.next.isEmpty()) e.next = n.item();
        }
        setDirty();
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post ev) {
        if (ev.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 57) get(p.server).sample(p, EVERY);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p)) return;
        HubStats d = get(p.server);
        boolean first = !d.players.containsKey(p.getUUID());
        Entry e = d.entry(p.getUUID());
        if (first) {
            e.firstDay = day(p.server);
            if (p.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0) d.news(p.getUUID(), p.getGameProfile().getName(), "");
        }
        e.login = System.currentTimeMillis();
        e.lastFe = -1;
        d.sample(p, 0);
        Hub.greet(p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent ev) {
        Hub.forget(ev.getEntity().getUUID());
        InvOps.forget(ev.getEntity().getUUID());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        players.forEach((id, e) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.putString("name", e.name);
            c.putString("title", e.title);
            c.putString("next", e.next);
            c.putLong("power", e.power);
            c.putLong("play", e.play);
            c.putLong("first", e.firstDay);
            c.putInt("done", e.done);
            c.putBoolean("rules", e.rules);
            c.putLongArray("days", e.days.keySet().stream().mapToLong(Long::longValue).toArray());
            c.putIntArray("ticks", e.days.values().stream().mapToInt(Integer::intValue).toArray());
            list.add(c);
        });
        tag.put("players", list);
        ListTag ms = new ListTag();
        mutes.forEach((id, m) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.putLong("until", m.until());
            c.putString("reason", m.reason());
            c.putString("by", m.by());
            ms.add(c);
        });
        tag.put("mutes", ms);
        ListTag ns = new ListTag();
        for (News n : news) {
            CompoundTag c = new CompoundTag();
            c.putLong("time", n.time());
            c.putUUID("who", n.who());
            c.putString("name", n.name());
            c.putString("title", n.title());
            ns.add(c);
        }
        tag.put("news", ns);
        return tag;
    }

    public static HubStats load(CompoundTag tag, HolderLookup.Provider registries) {
        HubStats d = new HubStats();
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Entry e = d.entry(c.getUUID("id"));
            e.name = c.getString("name");
            e.title = c.getString("title");
            e.next = c.getString("next");
            e.power = c.getLong("power");
            e.play = c.getLong("play");
            e.firstDay = c.getLong("first");
            e.done = c.getInt("done");
            e.rules = c.getBoolean("rules");
            long[] days = c.getLongArray("days");
            int[] ticks = c.getIntArray("ticks");
            for (int i = 0; i < Math.min(days.length, ticks.length); i++) e.days.put(days[i], ticks[i]);
        }
        for (Tag t : tag.getList("mutes", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.mutes.put(c.getUUID("id"), new Mute(c.getLong("until"), c.getString("reason"), c.getString("by")));
        }
        for (Tag t : tag.getList("news", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.news.addLast(new News(c.getLong("time"), c.getUUID("who"), c.getString("name"), c.getString("title")));
        }
        return d;
    }
}
