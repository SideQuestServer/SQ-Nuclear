package com.sqc.nuclearsq.tool;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class BuildingJobs {
    private BuildingJobs() {}

    private static final Map<UUID, Job> JOBS = new HashMap<>();
    private static final Map<UUID, ArrayDeque<Job>> DONE = new HashMap<>();
    private static final Map<UUID, ArrayDeque<Job>> REDO = new HashMap<>();
    private static final Map<UUID, Long> CLICK = new HashMap<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private static final class Job {
        final ResourceKey<Level> dim;
        final long[] pos;
        final int[] idx;
        final BlockState[] states;
        final boolean creative, undo, erase;
        final BlockState swap;
        boolean redo;
        ServerPlayer fake;
        int next, placed, perTick = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_BLOCKS_PER_TICK);

        Job(ResourceKey<Level> dim, long[] pos, int[] idx, BlockState[] states, boolean creative, boolean undo, boolean erase, BlockState swap) {
            this.dim = dim;
            this.pos = pos;
            this.idx = idx;
            this.states = states;
            this.creative = creative;
            this.undo = undo;
            this.erase = erase;
            this.swap = swap;
        }
    }

    public static boolean busy(ServerPlayer sp) {
        return JOBS.containsKey(sp.getUUID());
    }

    static boolean held(ServerPlayer sp) {
        long t = sp.level().getGameTime();
        Long last = CLICK.put(sp.getUUID(), t);
        return last != null && t - last < 8;
    }

    public static boolean ready(UUID id, long now, int ticks) {
        Long last = LAST.get(id);
        if (last != null && now - last < ticks && now >= last) return false;
        LAST.put(id, now);
        return true;
    }

    private static boolean cooled(ServerPlayer sp) {
        if (sp instanceof FakePlayer || ready(sp.getUUID(), sp.level().getGameTime(), NuclearConfig.value(NuclearConfig.BUILDING_TOOL_COOLDOWN))) return true;
        BuildingToolItem.msg(sp, "cooldown");
        return false;
    }

    static void start(ServerPlayer sp, ServerLevel level, long[] pos, int[] idx, BlockState[] states, boolean creative) {
        if (!cooled(sp)) return;
        put(sp, new Job(level.dimension(), pos, idx, states, creative, false, false, null));
    }

    public static void erase(ServerPlayer sp, ServerLevel level, long[] pos, int[] idx, BlockState[] states, boolean creative) {
        if (!cooled(sp)) return;
        put(sp, new Job(level.dimension(), pos, idx, states, creative, false, true, null));
    }

    public static void replace(ServerPlayer sp, ServerLevel level, long[] pos, int[] idx, BlockState[] states, BlockState to, boolean creative) {
        if (!cooled(sp)) return;
        put(sp, new Job(level.dimension(), pos, idx, states, creative, false, false, to));
    }

    private static void put(ServerPlayer sp, Job j) {
        if (sp instanceof FakePlayer) j.fake = sp;
        int anim = j.undo || j.redo ? 0 : BuildingToolItem.settings(BuildingToolMenu.tool(sp)).anim();
        if (anim != 0 && j.pos.length > 1) {
            order(j, sp, anim);
            int ticks = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ANIMATION_TICKS);
            j.perTick = Math.min(j.perTick, (j.pos.length + ticks - 1) / ticks);
        }
        JOBS.put(sp.getUUID(), j);
    }

    private static void order(Job j, ServerPlayer sp, int anim) {
        List<Integer> o = new ArrayList<>(j.pos.length);
        for (int i = 0; i < j.pos.length; i++) o.add(i);
        if (anim == 1) {
            BlockPos c = sp.blockPosition();
            o.sort(Comparator.comparingDouble(i -> BlockPos.of(j.pos[i]).distSqr(c)));
        } else if (anim == 3) {
            double cx = 0, cz = 0;
            for (long p : j.pos) {
                cx += BlockPos.getX(p);
                cz += BlockPos.getZ(p);
            }
            double mx = cx / j.pos.length, mz = cz / j.pos.length;
            o.sort(Comparator.<Integer>comparingInt(i -> BlockPos.getY(j.pos[i]))
                    .thenComparingDouble(i -> Math.pow(BlockPos.getX(j.pos[i]) - mx, 2) + Math.pow(BlockPos.getZ(j.pos[i]) - mz, 2)));
        } else {
            Collections.shuffle(o, new Random(sp.getRandom().nextLong()));
        }
        long[] p = j.pos.clone();
        int[] x = j.idx.clone();
        for (int k = 0; k < o.size(); k++) {
            j.pos[k] = p[o.get(k)];
            j.idx[k] = x[o.get(k)];
        }
    }

    public static void undo(ServerPlayer sp) {
        if (busy(sp)) {
            BuildingToolItem.msg(sp, "busy");
            return;
        }
        if (!cooled(sp)) return;
        ArrayDeque<Job> done = DONE.get(sp.getUUID());
        if (done == null || done.isEmpty() || done.peekLast().dim != sp.level().dimension()) {
            BuildingToolItem.msg(sp, "no_undo");
            return;
        }
        Job j = done.pollLast();
        BlockState[] states = j.creative || !j.erase && j.swap == null ? j.states : Arrays.stream(j.states).map(BuildingToolItem::fresh).toArray(BlockState[]::new);
        put(sp, new Job(j.dim, j.pos, j.idx, states, j.creative, true, j.erase, j.swap));
    }

    public static void redo(ServerPlayer sp) {
        if (busy(sp)) {
            BuildingToolItem.msg(sp, "busy");
            return;
        }
        if (!cooled(sp)) return;
        ArrayDeque<Job> list = REDO.get(sp.getUUID());
        if (list == null || list.isEmpty() || list.peekLast().dim != sp.level().dimension()) {
            BuildingToolItem.msg(sp, "no_redo");
            return;
        }
        if (!BuildingToolItem.powered(sp, 1)) return;
        Job j = list.pollLast();
        Job again = new Job(j.dim, j.pos, j.idx, j.states, j.creative, false, j.erase, j.swap);
        again.redo = true;
        put(sp, again);
    }

    private static void remember(UUID player, Job j) {
        if (j.placed <= 0) return;
        Job copy = new Job(j.dim, Arrays.copyOf(j.pos, j.placed), Arrays.copyOf(j.idx, j.placed), j.states, j.creative, false, j.erase, j.swap);
        ArrayDeque<Job> list = (j.undo ? REDO : DONE).computeIfAbsent(player, k -> new ArrayDeque<>());
        list.addLast(copy);
        while (list.size() > NuclearConfig.value(NuclearConfig.BUILDING_TOOL_UNDO_STEPS)) list.pollFirst();
        if (!j.undo && !j.redo) REDO.remove(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        DONE.remove(event.getEntity().getUUID());
        REDO.remove(event.getEntity().getUUID());
        CLICK.remove(event.getEntity().getUUID());
        LAST.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Job>> it = JOBS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Job> e = it.next();
            Job j = e.getValue();
            ServerPlayer sp = j.fake != null ? j.fake : event.getServer().getPlayerList().getPlayer(e.getKey());
            ServerLevel level = event.getServer().getLevel(j.dim);
            if (sp == null || level == null || sp.level() != level) {
                it.remove();
                remember(e.getKey(), j);
                continue;
            }
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            int before = j.placed, power = j.undo ? Integer.MAX_VALUE : BuildingToolItem.affordable(sp);
            for (int n = 0; n < j.perTick && j.next < j.pos.length; n++, j.next++) {
                if (j.placed - before >= power) {
                    j.next = j.pos.length;
                    break;
                }
                BlockState st = j.states[j.idx[j.next]];
                p.set(j.pos[j.next]);
                boolean ok = (j.undo || BuildingToolItem.claimed(sp, level, p)) && (j.swap != null ? (j.undo ? BuildingToolItem.swap(sp, level, p.immutable(), j.swap, st, j.creative, true)
                        : BuildingToolItem.swap(sp, level, p.immutable(), st, j.swap, j.creative, false))
                        : j.erase != j.undo ? BuildingToolItem.unplace(sp, level, p.immutable(), st, j.creative, j.erase)
                        : BuildingToolItem.place(sp, level, p.immutable(), st, j.creative, j.erase));
                if (ok) {
                    j.pos[j.placed] = j.pos[j.next];
                    j.idx[j.placed++] = j.idx[j.next];
                }
            }
            if (!j.undo) BuildingToolItem.drain(sp, j.placed - before);
            if (j.next >= j.pos.length) {
                it.remove();
                remember(e.getKey(), j);
                BuildingToolItem.done(sp, level, sp.blockPosition(), j.states[j.idx[0]], j.placed, j.undo, j.erase);
            }
        }
    }
}
