package com.sqc.nuclearsq.games;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class Games extends SavedData {
    private static final String KEY = "nuclearsq_games";
    private static final SavedData.Factory<Games> FACTORY = new SavedData.Factory<>(Games::new, Games::load, null);

    public static final long CHALLENGE_LIFE = 20L * 60, COUNTDOWN = 60, MAX_TIME = 20L * 60 * 5;

    public record Spot(double x, double y, double z, float yRot, float xRot) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", x);
            t.putDouble("y", y);
            t.putDouble("z", z);
            t.putFloat("yr", yRot);
            t.putFloat("xr", xRot);
            return t;
        }

        static Spot load(CompoundTag t) {
            return new Spot(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yr"), t.getFloat("xr"));
        }
    }

    record Back(ResourceKey<Level> dim, Spot at, ListTag inv, ListTag effects, int mode, float health, int food, float sat) {
        CompoundTag save() {
            CompoundTag t = at.save();
            t.putString("dim", dim.location().toString());
            t.put("inv", inv);
            t.put("fx", effects);
            t.putInt("mode", mode);
            t.putFloat("hp", health);
            t.putInt("food", food);
            t.putFloat("sat", sat);
            return t;
        }

        static Back load(CompoundTag t) {
            ResourceLocation id = ResourceLocation.tryParse(t.getString("dim"));
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, id == null ? Level.OVERWORLD.location() : id);
            return new Back(dim, Spot.load(t), t.getList("inv", Tag.TAG_COMPOUND), t.getList("fx", Tag.TAG_COMPOUND), t.getInt("mode"),
                    t.getFloat("hp"), t.getInt("food"), t.getFloat("sat"));
        }
    }

    public record Challenge(UUID from, UUID to, int mode, long created) {}

    public record Pair(UUID a, UUID b, int mode) {
        boolean has(UUID id) {
            return a.equals(id) || b.equals(id);
        }
    }

    public static final class Duel {
        public final UUID a, b;
        public final int mode;
        public final long start;

        Duel(UUID a, UUID b, int mode, long start) {
            this.a = a;
            this.b = b;
            this.mode = mode;
            this.start = start;
        }

        public boolean has(UUID id) {
            return a.equals(id) || b.equals(id);
        }

        public UUID other(UUID id) {
            return a.equals(id) ? b : a;
        }
    }

    private int built;
    private final Spot[][] spots = new Spot[GamesArena.MODES][2];
    private final Map<UUID, int[]> score = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, Back> back = new HashMap<>();
    private final List<Challenge> challenges = new ArrayList<>();
    private final List<List<UUID>> solo = new ArrayList<>();
    private final List<Pair> pairs = new ArrayList<>();
    private final Duel[] duels = new Duel[GamesArena.MODES];

    public Games() {
        for (int i = 0; i < GamesArena.MODES; i++) solo.add(new ArrayList<>());
    }

    public static Games get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    static int mode(int m) {
        return Math.max(0, Math.min(GamesArena.MODES - 1, m));
    }

    public static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("message.nuclearsq.games.prefix").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" ")).append(Component.translatable("message.nuclearsq.games." + key, args).withStyle(ChatFormatting.YELLOW)));
    }

    public static Component modeName(int mode) {
        return Component.translatable("gui.nuclearsq.app_page.games.tab." + GamesArena.TABS[mode(mode)]);
    }

    static void title(ServerPlayer p, Component c) {
        if (p.connection == null) return;
        p.connection.send(new ClientboundSetTitlesAnimationPacket(0, 20, 5));
        p.connection.send(new ClientboundSetTitleTextPacket(c));
    }

    public Spot spot(int mode, int side) {
        Spot s = spots[mode(mode)][side];
        return s != null ? s : GamesArena.spot(mode(mode), side);
    }

    public void setSpot(int mode, int side, Spot s) {
        spots[mode(mode)][side] = s;
        setDirty();
    }

    public void reset(ServerLevel l, int mode) {
        GamesArena.build(l, mode);
        built |= 1 << mode;
        spots[mode][0] = null;
        spots[mode][1] = null;
        setDirty();
    }

    @Nullable
    public ServerLevel arena(MinecraftServer server, int mode) {
        ServerLevel l = server.getLevel(GamesArena.DIM);
        if (l == null) return null;
        if ((built & (1 << mode)) == 0) reset(l, mode);
        return l;
    }

    @Nullable
    public Duel duel(int mode) {
        return duels[mode(mode)];
    }

    @Nullable
    public Duel duelOf(UUID id) {
        for (Duel d : duels) if (d != null && d.has(id)) return d;
        return null;
    }

    public boolean inDuel(UUID id) {
        return duelOf(id) != null;
    }

    public boolean counting(MinecraftServer server, Duel d) {
        return d != null && now(server) < d.start;
    }

    public boolean pending(UUID id) {
        return back.containsKey(id);
    }

    public int wins(UUID id) {
        int[] s = score.get(id);
        return s == null ? 0 : s[0];
    }

    public int losses(UUID id) {
        int[] s = score.get(id);
        return s == null ? 0 : s[1];
    }

    public String name(UUID id) {
        return names.getOrDefault(id, "?");
    }

    public List<UUID> players() {
        return new ArrayList<>(score.keySet());
    }

    public List<Challenge> challenges(MinecraftServer server) {
        long t = now(server);
        challenges.removeIf(c -> t - c.created() > CHALLENGE_LIFE);
        return List.copyOf(challenges);
    }

    @Nullable
    Challenge find(UUID from, UUID to) {
        for (Challenge c : challenges) if (c.from().equals(from) && c.to().equals(to)) return c;
        return null;
    }

    public String challenge(ServerPlayer me, UUID to, int mode) {
        MinecraftServer server = me.server;
        challenges(server);
        if (me.getUUID().equals(to)) return "self";
        ServerPlayer other = server.getPlayerList().getPlayer(to);
        if (other == null) return "who";
        if (inDuel(me.getUUID()) || inDuel(to)) return "in_duel";
        if (server.getLevel(GamesArena.DIM) == null) return "no_arena";
        challenges.removeIf(c -> c.from().equals(me.getUUID()));
        challenges.add(new Challenge(me.getUUID(), to, mode(mode), now(server)));
        say(other, "challenge", me.getGameProfile().getName(), modeName(mode));
        other.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
        return "challenged";
    }

    public boolean queued(UUID id) {
        for (List<UUID> q : solo) if (q.contains(id)) return true;
        for (Pair p : pairs) if (p.has(id)) return true;
        return false;
    }

    public int waiting(int mode) {
        int n = solo.get(mode(mode)).size();
        for (Pair p : pairs) if (p.mode() == mode(mode)) n += 2;
        return n;
    }

    public int place(UUID id, int mode) {
        int m = mode(mode), k = 0;
        for (Pair p : pairs) {
            if (p.mode() != m) continue;
            k++;
            if (p.has(id)) return k;
        }
        int i = solo.get(m).indexOf(id);
        return i < 0 ? 0 : k + i / 2 + 1;
    }

    public String join(ServerPlayer me, int mode) {
        UUID id = me.getUUID();
        if (inDuel(id) || pending(id)) return "in_duel";
        if (queued(id)) dequeue(me.server, id, true);
        solo.get(mode(mode)).add(id);
        return "queued";
    }

    public String unqueue(ServerPlayer me) {
        return dequeue(me.server, me.getUUID(), true) ? "unqueued" : "gone";
    }

    boolean dequeue(MinecraftServer server, UUID id, boolean tell) {
        boolean had = false;
        for (List<UUID> q : solo) had |= q.remove(id);
        for (var it = pairs.iterator(); it.hasNext();) {
            Pair p = it.next();
            if (!p.has(id)) continue;
            it.remove();
            had = true;
            ServerPlayer other = tell ? server.getPlayerList().getPlayer(p.a().equals(id) ? p.b() : p.a()) : null;
            if (other != null) say(other, "pair_left", name(id));
        }
        return had;
    }

    public String withdraw(ServerPlayer me, UUID to) {
        Challenge c = find(me.getUUID(), to);
        if (c == null) return "gone";
        challenges.remove(c);
        return "withdrawn";
    }

    public String decline(ServerPlayer me, UUID from) {
        Challenge c = find(from, me.getUUID());
        if (c == null) return "gone";
        challenges.remove(c);
        ServerPlayer other = me.server.getPlayerList().getPlayer(from);
        if (other != null) say(other, "declined", me.getGameProfile().getName());
        return "declined";
    }

    public String accept(ServerPlayer me, UUID from) {
        MinecraftServer server = me.server;
        challenges(server);
        Challenge c = find(from, me.getUUID());
        if (c == null) return "gone";
        ServerPlayer other = server.getPlayerList().getPlayer(from);
        if (other == null || other.isDeadOrDying() || me.isDeadOrDying()) return "who";
        if (inDuel(from) || inDuel(me.getUUID()) || pending(from) || pending(me.getUUID())) return "in_duel";
        ServerLevel l = arena(server, c.mode());
        if (l == null) return "no_arena";
        challenges.removeIf(x -> x.from().equals(from) || x.to().equals(from) || x.from().equals(me.getUUID()) || x.to().equals(me.getUUID()));
        dequeue(server, from, false);
        dequeue(server, me.getUUID(), false);
        boolean waitFor = duels[c.mode()] != null;
        for (Pair p : pairs) waitFor |= p.mode() == c.mode();
        if (waitFor) {
            pairs.add(new Pair(from, me.getUUID(), c.mode()));
            int at = place(from, c.mode());
            say(other, "queued_pair", at);
            say(me, "queued_pair", at);
            return "queued";
        }
        start(server, l, other, me, c.mode());
        return "accepted";
    }

    public void start(MinecraftServer server, ServerLevel l, ServerPlayer a, ServerPlayer b, int mode) {
        int m = mode(mode);
        dequeue(server, a.getUUID(), false);
        dequeue(server, b.getUUID(), false);
        GamesArena.clean(l, m);
        GamesArena.refill(l, m);
        duels[m] = new Duel(a.getUUID(), b.getUUID(), m, now(server) + COUNTDOWN);
        enter(l, a, spot(m, 0), m);
        enter(l, b, spot(m, 1), m);
        say(a, "start", b.getGameProfile().getName(), modeName(m));
        say(b, "start", a.getGameProfile().getName(), modeName(m));
        setDirty();
    }

    static void kit(ServerPlayer p, int mode) {
        if (mode == GamesArena.SPLEEF) {
            p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SHOVEL));
            return;
        }
        p.getInventory().setItem(0, new ItemStack(mode == GamesArena.BOW ? Items.BOW : Items.DIAMOND_SWORD));
        if (mode == GamesArena.BOW) p.getInventory().setItem(1, new ItemStack(Items.ARROW, 64));
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
    }

    void enter(ServerLevel l, ServerPlayer p, Spot s, int mode) {
        names.put(p.getUUID(), p.getGameProfile().getName());
        score.computeIfAbsent(p.getUUID(), k -> new int[2]);
        ListTag fx = new ListTag();
        for (MobEffectInstance e : p.getActiveEffects()) fx.add(e.save());
        back.put(p.getUUID(), new Back(p.level().dimension(), new Spot(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()),
                p.getInventory().save(new ListTag()), fx, p.gameMode.getGameModeForPlayer().getId(), p.getHealth(),
                p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel()));
        setDirty();
        p.stopRiding();
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.setGameMode(GameType.SURVIVAL);
        kit(p, mode);
        p.getInventory().selected = 0;
        fresh(p);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(5f);
        p.teleportTo(l, s.x(), s.y(), s.z(), s.yRot(), s.xRot());
    }

    static void fresh(ServerPlayer p) {
        p.clearFire();
        p.fallDistance = 0;
        p.setAirSupply(p.getMaxAirSupply());
        p.setDeltaMovement(0, 0, 0);
    }

    public boolean restore(ServerPlayer p) {
        Back b = back.remove(p.getUUID());
        if (b == null) return false;
        setDirty();
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.getInventory().load(b.inv());
        for (Tag t : b.effects()) {
            MobEffectInstance e = t instanceof CompoundTag c ? MobEffectInstance.load(c) : null;
            if (e != null) p.addEffect(e);
        }
        fresh(p);
        p.setGameMode(GameType.byId(b.mode()));
        p.setHealth(Math.max(1f, Math.min(p.getMaxHealth(), b.health())));
        p.getFoodData().setFoodLevel(b.food());
        p.getFoodData().setSaturation(b.sat());
        ServerLevel l = p.server.getLevel(b.dim());
        if (l == null) {
            l = p.server.overworld();
            var sp = l.getSharedSpawnPos();
            p.teleportTo(l, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, p.getYRot(), p.getXRot());
        } else {
            p.teleportTo(l, b.at().x(), b.at().y(), b.at().z(), b.at().yRot(), b.at().xRot());
        }
        p.inventoryMenu.broadcastChanges();
        return true;
    }

    public void end(MinecraftServer server, Duel d, @Nullable UUID winner, @Nullable UUID leaving) {
        if (d == null || duels[d.mode] != d) return;
        duels[d.mode] = null;
        UUID loser = winner == null ? null : d.other(winner);
        if (winner != null) {
            score.computeIfAbsent(winner, k -> new int[2])[0]++;
            score.computeIfAbsent(loser, k -> new int[2])[1]++;
        }
        setDirty();
        for (UUID id : new UUID[] {d.a, d.b}) {
            if (id.equals(leaving)) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            restore(p);
            String other = name(d.other(id));
            if (winner == null) say(p, "draw", other);
            else if (id.equals(winner)) {
                say(p, "won", other, wins(id));
                title(p, Component.translatable("message.nuclearsq.games.title_won").withStyle(ChatFormatting.GOLD));
            } else {
                say(p, "lost", other);
                title(p, Component.translatable("message.nuclearsq.games.title_lost").withStyle(ChatFormatting.RED));
            }
        }
        ServerLevel l = server.getLevel(GamesArena.DIM);
        if (l != null) {
            GamesArena.clean(l, d.mode);
            GamesArena.refill(l, d.mode);
        }
    }

    public void endAll(MinecraftServer server) {
        for (Duel d : duels.clone()) if (d != null) end(server, d, null, null);
    }

    public void leave(MinecraftServer server, UUID id) {
        challenges.removeIf(c -> c.from().equals(id) || c.to().equals(id));
        dequeue(server, id, true);
        Duel d = duelOf(id);
        if (d != null) end(server, d, d.other(id), id);
    }

    public void tick(MinecraftServer server) {
        if (!challenges.isEmpty()) challenges(server);
        long t = now(server);
        for (int m = 0; m < GamesArena.MODES; m++) {
            Duel d = duels[m];
            if (d == null) {
                next(server, m);
                continue;
            }
            ServerPlayer a = server.getPlayerList().getPlayer(d.a), b = server.getPlayerList().getPlayer(d.b);
            if (a == null || b == null) {
                end(server, d, a == null ? (b == null ? null : d.b) : d.a, a == null ? d.a : d.b);
                continue;
            }
            if (!a.level().dimension().equals(GamesArena.DIM) || !b.level().dimension().equals(GamesArena.DIM) || t - d.start > MAX_TIME) {
                end(server, d, null, null);
                continue;
            }
            if (t >= d.start && (a.getY() < GamesArena.FLOOR - 3 || b.getY() < GamesArena.FLOOR - 3)) {
                end(server, d, a.getY() < GamesArena.FLOOR - 3 ? d.b : d.a, null);
                continue;
            }
            long left = d.start - t;
            if (left >= 0 && left % 20 == 0) {
                Component c = left == 0 ? Component.translatable("message.nuclearsq.games.go").withStyle(ChatFormatting.GREEN)
                        : Component.literal(Long.toString(left / 20)).withStyle(ChatFormatting.YELLOW);
                for (ServerPlayer p : new ServerPlayer[] {a, b}) {
                    title(p, c);
                    p.playNotifySound(left == 0 ? SoundEvents.NOTE_BLOCK_PLING.value() : SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.7f, left == 0 ? 2f : 1f);
                }
            }
        }
    }

    @Nullable
    static ServerPlayer ready(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p == null || p.isDeadOrDying() || p.isSpectator() ? null : p;
    }

    void next(MinecraftServer server, int m) {
        List<UUID> q = solo.get(m);
        boolean any = q.size() >= 2;
        for (Pair p : pairs) any |= p.mode() == m;
        if (!any || server.getTickCount() % 20 != 0) return;
        ServerLevel l = arena(server, m);
        if (l == null) return;
        for (var it = pairs.iterator(); it.hasNext();) {
            Pair p = it.next();
            if (p.mode() != m) continue;
            it.remove();
            ServerPlayer a = ready(server, p.a()), b = ready(server, p.b());
            if (a == null || b == null) continue;
            start(server, l, a, b, m);
            return;
        }
        q.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        ServerPlayer a = null;
        for (UUID id : List.copyOf(q)) {
            ServerPlayer p = ready(server, id);
            if (p == null) continue;
            if (a == null) a = p;
            else {
                start(server, l, a, p, m);
                return;
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        tag.putInt("arenas", built);
        for (int m = 0; m < GamesArena.MODES; m++)
            for (int k = 0; k < 2; k++) if (spots[m][k] != null) tag.put("spot" + m + k, spots[m][k].save());
        ListTag s = new ListTag();
        for (var e : score.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", e.getKey());
            t.putString("name", names.getOrDefault(e.getKey(), "?"));
            t.putInt("w", e.getValue()[0]);
            t.putInt("l", e.getValue()[1]);
            s.add(t);
        }
        tag.put("score", s);
        ListTag bk = new ListTag();
        for (var e : back.entrySet()) {
            CompoundTag t = e.getValue().save();
            t.putUUID("id", e.getKey());
            bk.add(t);
        }
        tag.put("back", bk);
        return tag;
    }

    static Games load(CompoundTag tag, HolderLookup.Provider reg) {
        Games g = new Games();
        g.built = tag.getInt("arenas") | (tag.getBoolean("built") ? 1 : 0);
        if (tag.contains("a")) g.spots[0][0] = Spot.load(tag.getCompound("a"));
        if (tag.contains("b")) g.spots[0][1] = Spot.load(tag.getCompound("b"));
        for (int m = 0; m < GamesArena.MODES; m++)
            for (int k = 0; k < 2; k++) if (tag.contains("spot" + m + k)) g.spots[m][k] = Spot.load(tag.getCompound("spot" + m + k));
        for (Tag x : tag.getList("score", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            UUID id = t.getUUID("id");
            g.score.put(id, new int[] {t.getInt("w"), t.getInt("l")});
            g.names.put(id, t.getString("name"));
        }
        for (Tag x : tag.getList("back", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            g.back.put(t.getUUID("id"), Back.load(t));
        }
        return g;
    }
}
