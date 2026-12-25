package com.sqc.nuclearsq.economy;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class BankBuyback {
    public static final String FILE = "bank_buyback.json";

    public record Config(long dailyLimit, double halfUnits, double minFactor, Map<String, Long> prices) {}

    public record Sale(int units, long paid) {}

    private static volatile Config config = new Config(1000, 256, 0.25, Map.of());

    private final EconomyData d;
    private final Map<UUID, long[]> earned = new HashMap<>();
    private final Map<String, double[]> pressure = new HashMap<>();

    BankBuyback(EconomyData d) {
        this.d = d;
    }

    public static Config config() {
        return config;
    }

    public static void setConfig(Config c) {
        config = c;
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new SimplePreparableReloadListener<JsonObject>() {
            @Override
            protected JsonObject prepare(ResourceManager rm, ProfilerFiller profiler) {
                var res = rm.getResource(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, FILE));
                if (res.isEmpty()) return null;
                try (Reader r = res.get().openAsReader()) {
                    return JsonParser.parseReader(r).getAsJsonObject();
                } catch (Exception e) {
                    NuclearSQ.LOGGER.error("NuclearSQ Datenpaket: data/nuclearsq/{}: {}", FILE, e.getMessage());
                    return null;
                }
            }

            @Override
            protected void apply(JsonObject json, ResourceManager rm, ProfilerFiller profiler) {
                if (json != null) config = parse(json);
            }
        });
    }

    public static Config parse(JsonObject json) {
        Map<String, Long> prices = new LinkedHashMap<>();
        JsonObject p = json.has("prices") ? json.getAsJsonObject("prices") : new JsonObject();
        for (Map.Entry<String, JsonElement> e : p.entrySet()) {
            Item item = Exchange.itemOf(e.getKey());
            long v = e.getValue().getAsLong();
            if (item == Items.AIR || v < 1 || !Exchange.tradable(new ItemStack(item))) continue;
            prices.put(BuiltInRegistries.ITEM.getKey(item).toString(), Math.min(v, Auctions.MAX_PRICE));
        }
        long limit = json.has("daily_limit") ? Math.max(1, json.get("daily_limit").getAsLong()) : 1000;
        double half = json.has("half_units") ? Math.max(1, json.get("half_units").getAsDouble()) : 256;
        double min = json.has("min_factor") ? Math.max(0, Math.min(1, json.get("min_factor").getAsDouble())) : 0.25;
        return new Config(limit, half, min, Collections.unmodifiableMap(prices));
    }

    public static String id(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    private double load(String good, long now) {
        double[] p = pressure.get(good);
        if (p == null) return 0;
        double age = Math.max(0, now - p[1]);
        return p[0] * Math.pow(0.5, age / EconomyData.DAY);
    }

    private static double factor(Config c, double load) {
        return Math.max(c.minFactor(), c.halfUnits() / (c.halfUnits() + load));
    }

    public long price(String good, long now) {
        Long base = config.prices().get(good);
        if (base == null) return 0;
        return Math.max(1, Math.round(base * factor(config, load(good, now))));
    }

    public long left(UUID who, long now) {
        long[] e = earned.get(who);
        long day = now / EconomyData.DAY;
        long used = e != null && e[0] == day ? e[1] : 0;
        return Math.max(0, config.dailyLimit() - used);
    }

    public List<Map.Entry<String, Long>> list(long now) {
        List<Map.Entry<String, Long>> out = new ArrayList<>();
        for (String g : config.prices().keySet()) out.add(Map.entry(g, price(g, now)));
        return out;
    }

    public Sale sell(UUID who, ItemStack stack, long now) {
        if (stack.isEmpty()) throw new BankException("empty");
        if (!stack.getComponentsPatch().isEmpty()) throw new BankException("data");
        String good = id(stack);
        Config c = config;
        Long base = c.prices().get(good);
        if (base == null) throw new BankException("not_bought");
        d.account(who);
        long room = left(who, now);
        if (room <= 0) throw new BankException("limit");
        double load = load(good, now);
        long total = 0;
        int units = 0;
        while (units < stack.getCount()) {
            long unit = Math.max(1, Math.round(base * factor(c, load)));
            if (total + unit > room) break;
            total += unit;
            load += 1;
            units++;
        }
        if (units == 0) throw new BankException("limit");
        pressure.put(good, new double[]{load, now});
        long day = now / EconomyData.DAY;
        long[] e = earned.computeIfAbsent(who, k -> new long[]{day, 0});
        if (e[0] != day) {
            e[0] = day;
            e[1] = 0;
        }
        e[1] += total;
        d.mint(who, total, now, "buyback");
        d.log(now, "buyback " + d.name(who) + " " + units + "x " + good + " for " + total);
        return new Sale(units, total);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        CompoundTag e = new CompoundTag();
        for (Map.Entry<UUID, long[]> x : earned.entrySet()) e.putLongArray(x.getKey().toString(), x.getValue());
        t.put("earned", e);
        CompoundTag p = new CompoundTag();
        for (Map.Entry<String, double[]> x : pressure.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putDouble("l", x.getValue()[0]);
            c.putDouble("t", x.getValue()[1]);
            p.put(x.getKey(), c);
        }
        t.put("pressure", p);
        return t;
    }

    void load(CompoundTag t) {
        CompoundTag e = t.getCompound("earned");
        for (String k : e.getAllKeys()) {
            long[] v = e.getLongArray(k);
            if (v.length != 2) continue;
            try {
                earned.put(UUID.fromString(k), v);
            } catch (IllegalArgumentException ignored) {
            }
        }
        CompoundTag p = t.getCompound("pressure");
        for (String k : p.getAllKeys()) {
            CompoundTag c = p.getCompound(k);
            pressure.put(k, new double[]{c.getDouble("l"), c.getDouble("t")});
        }
    }
}
