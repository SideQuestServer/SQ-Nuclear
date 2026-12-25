package com.sqc.nuclearsq.undead;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class UndeadSounds {
    private UndeadSounds() {}

    public record Voice(int index, String name, int ticks, DeferredHolder<SoundEvent, SoundEvent> event) {}

    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NuclearSQ.MODID);
    public static final List<Voice> ALL = new ArrayList<>();

    public static final List<Voice> CLICK = group("click", 24, "01:99 16:73 38:57 39:43 40:61 41a:83 41b:88 41c:81 41d:53 41e:77 41f:51 41g:74 41h:63 41i:91 41j:15 42:62 43a:100 43b:36");
    public static final List<Voice> WHIMPER = group("whimper", 24, "02:72 10:50 11:102");
    public static final List<Voice> CRAWL = group("crawl", 24, "03:82 04a:64 04b:45 12:56 15:90 18:56 20:64 21:24 32:71 37:67");
    public static final List<Voice> SCUTTLE = group("scuttle", 24, "05:69 07a:41 07b:47 07c:30 07d:51 07e:113 08a:111 08b:20 09:63 27:60 28:90 29:100 30:68 34:71 35a:51 35b:36 35c:32 35d:66 36a:88 36b:35 36c:49");
    public static final List<Voice> GROAN = group("groan", 24, "06a:46 06b:82 06c:45 17:52 19:62 31:48");
    public static final List<Voice> TEAR = group("tear", 24, "13:53 14:72 22:59");
    public static final List<Voice> ATTACK = group("attack", 24, "44a:46 44b:62 44c:74 45a:98 45b:98 45c:46 45d:98 45e:23 46a:86 46b:46 46c:98 46d:46 46e:98 46f:98 46g:95 46h:26");
    public static final List<Voice> WHISTLE = group("whistle", 48, "51:59 52:57 53:50 54:53 55:121 56:84 57:57 58:70");
    public static final List<Voice> LAUGH = group("laugh", 24, "59:45 60:62 61:50 62:15 63:50 64:86 65:82");

    private static List<Voice> group(String name, float range, String list) {
        List<Voice> out = new ArrayList<>();
        for (String s : list.split(" ")) {
            String[] p = s.split(":");
            String id = name + "_" + p[0];
            Voice v = new Voice(ALL.size(), id, Integer.parseInt(p[1]), SOUNDS.register("undead_" + id,
                    () -> SoundEvent.createFixedRangeEvent(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "undead_" + id), range)));
            ALL.add(v);
            out.add(v);
        }
        return List.copyOf(out);
    }

    private static final ArrayDeque<Voice> RECENT = new ArrayDeque<>();

    public static synchronized Voice pick(List<Voice> from, Map<List<Voice>, List<Voice>> unused, RandomSource random, int maxTicks) {
        List<Voice> bag = unused.computeIfAbsent(from, k -> new ArrayList<>());
        List<Voice> fits = bag.stream().filter(v -> v.ticks <= maxTicks).toList();
        if (fits.isEmpty()) {
            bag.clear();
            bag.addAll(from);
            fits = from.stream().filter(v -> v.ticks <= maxTicks).toList();
            if (fits.isEmpty()) fits = from;
        }
        List<Voice> fresh = fits.stream().filter(v -> !RECENT.contains(v)).toList();
        if (fresh.isEmpty()) {
            Voice last = RECENT.peekLast();
            fresh = fits.size() > 1 ? fits.stream().filter(v -> v != last).toList() : fits;
        }
        Voice v = fresh.get(random.nextInt(fresh.size()));
        bag.remove(v);
        RECENT.remove(v);
        RECENT.add(v);
        if (RECENT.size() > 5) RECENT.poll();
        return v;
    }
}
