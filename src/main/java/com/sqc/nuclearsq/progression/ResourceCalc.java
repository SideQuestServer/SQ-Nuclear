package com.sqc.nuclearsq.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.progression.RecipeSources.Need;
import com.sqc.nuclearsq.progression.RecipeSources.Source;
import com.sqc.nuclearsq.progression.RecipeSources.Where;
import com.sqc.nuclearsq.registry.BigMachineRegistry;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public final class ResourceCalc {
    public static final int MAX_DEPTH = 24;

    public record Res(@Nullable Item item, @Nullable Fluid fluid) {
        public static Res of(Item item) { return new Res(item, null); }
        public static Res of(Fluid fluid) { return new Res(null, fluid); }
        public boolean isFluid() { return fluid != null; }
        public ItemStack icon() {
            if (item != null) return new ItemStack(item);
            Item b = fluid.getBucket();
            return new ItemStack(b == Items.AIR ? Items.BUCKET : b);
        }
        public Component name() {
            return item != null ? new ItemStack(item).getHoverName() : fluid.getFluidType().getDescription();
        }
        public String key() {
            return item != null ? "i:" + BuiltInRegistries.ITEM.getKey(item) : "f:" + BuiltInRegistries.FLUID.getKey(fluid);
        }
        @Nullable
        public static Res parse(String key) {
            if (key.length() < 3) return null;
            ResourceLocation id = ResourceLocation.tryParse(key.substring(2));
            if (id == null) return null;
            if (key.startsWith("i:")) {
                Item it = BuiltInRegistries.ITEM.get(id);
                return it == Items.AIR ? null : of(it);
            }
            if (key.startsWith("f:")) {
                Fluid f = BuiltInRegistries.FLUID.get(id);
                return f == Fluids.EMPTY ? null : of(f);
            }
            return null;
        }
    }

    public record FluidNeed(Fluid fluid, int amount) {}

    public record Src(Res out, int perRun, float chance, List<Need> needs, List<FluidNeed> fluids, @Nullable Where where,
                      ResourceLocation type, ItemStack machine, @Nullable RecipeSources.Grid grid) {}

    public record Line(Item item, long count) {}

    public record Result(List<Res> order, Map<Res, Long> demand, Map<Res, Long> runs, Map<Res, Long> left, Set<Res> raw,
                         Map<Res, Src> chosen, Map<Res, Integer> options, Map<Res, Item> pickOf, Map<Item, Long> machines,
                         Set<Res> targets, Set<Item> timed) {
        public List<Res> rawItems() { return raw.stream().filter(r -> !r.isFluid()).sorted(byDemand()).toList(); }
        public List<Res> rawFluids() { return raw.stream().filter(Res::isFluid).sorted(byDemand()).toList(); }
        public Map<Res, Long> direct(Map<Item, Integer> picks) {
            Map<Res, Long> out = new LinkedHashMap<>();
            for (Res t : targets) {
                Src s = chosen.get(t);
                if (s == null) {
                    out.merge(t, demand.getOrDefault(t, 0L), ResourceCalc::sum);
                    continue;
                }
                long n = runs.getOrDefault(t, 0L);
                for (Need nd : s.needs()) {
                    if (nd.ingredient().isEmpty()) continue;
                    out.merge(Res.of(pick(nd.ingredient(), picks)), mul(n, nd.count()), ResourceCalc::sum);
                }
                for (FluidNeed f : s.fluids()) out.merge(Res.of(f.fluid()), mul(n, f.amount()), ResourceCalc::sum);
            }
            return out;
        }
        private Comparator<Res> byDemand() {
            return Comparator.comparingLong((Res r) -> -demand.getOrDefault(r, 0L)).thenComparing(Res::key);
        }
    }

    private final Map<Res, List<Src>> sources = new HashMap<>();

    private ResourceCalc() {}

    public static ResourceCalc of(RecipeManager recipes, HolderLookup.Provider regs) {
        ResourceCalc c = new ResourceCalc();
        for (var holder : recipes.getRecipes()) {
            try {
                c.add(holder.value(), regs);
            } catch (RuntimeException e) {
            }
        }
        c.addMachines();
        for (List<Src> l : c.sources.values())
            l.sort(Comparator.comparingInt((Src s) -> s.where() == null ? Integer.MAX_VALUE : s.where().ordinal()).thenComparing(s -> -s.chance()).thenComparingInt(s -> has(s, "raw_") ? 1 : 0));
        return c;
    }

    private void put(Src s) {
        sources.computeIfAbsent(s.out(), k -> new ArrayList<>()).add(s);
    }

    private static ItemStack machineOf(Where where, ResourceLocation type) {
        return where == Where.OTHER ? RecipeSources.otherMachine(type) : where.iconStack();
    }

    private void add(Recipe<?> r, HolderLookup.Provider regs) {
        Where where = RecipeSources.where(r);
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(r.getType());
        if (type == null) type = ResourceLocation.withDefaultNamespace("unknown");
        ItemStack machine = machineOf(where, type);
        if (r instanceof ReprocessingRecipe rr) {
            List<Need> in = new ArrayList<>();
            in.add(new Need(rr.ingredient(), rr.count()));
            if (rr.hasAux()) in.add(new Need(rr.aux(), rr.auxCount()));
            if (rr.hasExtra()) in.add(new Need(rr.extra(), rr.extraCount()));
            List<FluidNeed> fl = new ArrayList<>();
            for (var f : rr.fluids()) {
                Fluid fluid = fluid(f.port());
                if (fluid != null) fl.add(new FluidNeed(fluid, f.amount()));
            }
            for (var res : rr.results())
                if (!res.stack().isEmpty()) put(new Src(Res.of(res.stack().getItem()), res.stack().getCount(), res.chance(), List.copyOf(in), List.copyOf(fl), where, type, machine, null));
            for (var fo : rr.fluidResults()) {
                Fluid f = BuiltInRegistries.FLUID.get(fo.fluid());
                if (f != Fluids.EMPTY && fo.amount() > 0) put(new Src(Res.of(f), fo.amount(), 1f, List.copyOf(in), List.copyOf(fl), where, type, machine, null));
            }
            return;
        }
        ItemStack out = r.getResultItem(regs);
        if (out.isEmpty()) return;
        Source s = RecipeSources.of(r, regs, out.getItem());
        if (s == null) return;
        put(new Src(Res.of(out.getItem()), Math.max(1, out.getCount()), 1f, s.needs(), List.of(), where, type, machine, s.grid()));
    }

    private void addMachines() {
        ResourceLocation type = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "machine");
        BigMachine col = BigMachine.DISTILLATION_COLUMN;
        int crude = col.extra("crude_mb_t");
        ItemStack colItem = controller(col);
        Fluid crudeOil = ModFluids.CRUDE_OIL.source.get();
        for (var e : List.of(Map.entry(ModFluids.NAPHTHA, "naphtha_pm"), Map.entry(ModFluids.DIESEL, "diesel_pm"), Map.entry(ModFluids.TAR, "tar_pm"), Map.entry(ModFluids.NATURAL_GAS, "gas_pm"))) {
            int per = crude * col.extra(e.getValue()) / 1000;
            if (crude > 0 && per > 0)
                put(new Src(Res.of(e.getKey().source.get()), per, 1f, List.of(), List.of(new FluidNeed(crudeOil, crude)), null, type, colItem, null));
        }
        BigMachine cr = BigMachine.CRACKER;
        int naphtha = cr.extra("naphtha_mb_t"), eth = naphtha * cr.extra("ethylene_pm") / 1000;
        if (naphtha > 0 && eth > 0)
            put(new Src(Res.of(ModFluids.ETHYLENE.source.get()), eth, 1f, List.of(), List.of(new FluidNeed(ModFluids.NAPHTHA.source.get(), naphtha)), null, type, controller(cr), null));
        BigMachine ht = BigMachine.HYDROTREATER;
        int htIn = ht.extra("diesel_mb_t"), htH2 = ht.extra("h2_mb_t"), htOut = ht.extra("refined_mb_t");
        if (htIn > 0 && htOut > 0)
            put(new Src(Res.of(ModFluids.REFINED_DIESEL.source.get()), htOut, 1f, List.of(), List.of(new FluidNeed(ModFluids.DIESEL.source.get(), htIn), new FluidNeed(ModFluids.HYDROGEN.source.get(), htH2)), null, type, controller(ht), null));
        BigMachine sr = BigMachine.STEAM_REFORMER;
        int srGas = sr.extra("gas_mb_t"), srSteam = sr.extra("steam_mb_t"), srH2 = sr.extra("h2_mb_t");
        if (srGas > 0 && srH2 > 0)
            put(new Src(Res.of(ModFluids.HYDROGEN.source.get()), srH2, 1f, List.of(), List.of(new FluidNeed(ModFluids.NATURAL_GAS.source.get(), srGas), new FluidNeed(ModFluids.STEAM.source.get(), srSteam)), null, type, controller(sr), null));
        BigMachine wt = BigMachine.WATER_TREATMENT;
        var win = wt.port("water_in");
        var pout = wt.port("primary_out");
        if (win != null && pout != null && win.rate() > 0 && pout.rate() > 0)
            put(new Src(Res.of(ModFluids.PRIMARY_WATER.source.get()), pout.rate(), 1f, List.of(), List.of(new FluidNeed(Fluids.WATER, win.rate())), null, type, controller(wt), null));
    }

    private static ItemStack controller(BigMachine m) {
        var h = BigMachineRegistry.CONTROLLER_ITEMS.get(m);
        return h == null ? ItemStack.EMPTY : new ItemStack(h.get());
    }

    @Nullable
    public static Fluid fluid(String port) {
        String p = port.replace("_in", "").replace("_out", "");
        if (p.contains("primary")) return ModFluids.PRIMARY_WATER.source.get();
        if (p.contains("heavy")) return ModFluids.HEAVY_WATER.source.get();
        if (p.contains("chilled")) return ModFluids.CHILLED_WATER.source.get();
        if (p.contains("wastewater")) return ModFluids.WASTEWATER.source.get();
        if (p.contains("boric")) return ModFluids.BORIC_ACID.source.get();
        if (p.contains("uf6")) return ModFluids.UF6.source.get();
        if (p.contains("water")) return Fluids.WATER;
        if (p.contains("crude")) return ModFluids.CRUDE_OIL.source.get();
        if (p.contains("naphtha")) return ModFluids.NAPHTHA.source.get();
        if (p.contains("refined_diesel")) return ModFluids.REFINED_DIESEL.source.get();
        if (p.contains("diesel")) return ModFluids.DIESEL.source.get();
        if (p.startsWith("tar")) return ModFluids.TAR.source.get();
        if (p.contains("lye")) return ModFluids.LYE.source.get();
        if (p.contains("nitric")) return ModFluids.NITRIC_ACID.source.get();
        if (p.contains("hlw")) return ModFluids.HLW.source.get();
        if (p.contains("hf")) return ModFluids.HYDROFLUORIC_ACID.source.get();
        if (p.contains("ethylene")) return ModFluids.ETHYLENE.source.get();
        if (p.contains("hcl")) return ModFluids.HYDROCHLORIC_ACID.source.get();
        if (p.contains("acid")) return ModFluids.SULFURIC_ACID.source.get();
        return null;
    }

    public List<Src> candidates(Res r, boolean top) {
        List<Src> all = sources.getOrDefault(r, List.of());
        if (r.isFluid()) return all;
        String ns = BuiltInRegistries.ITEM.getKey(r.item()).getNamespace();
        boolean mod = ns.equals(NuclearSQ.MODID), vanilla = ns.equals("minecraft");
        List<Src> out = new ArrayList<>(), oven = new ArrayList<>();
        for (Src s : all) {
            boolean mc = s.type().getNamespace().equals("minecraft"), vt = vanilla && mc;
            if (!vt && !s.type().getNamespace().equals(NuclearSQ.MODID) && !(mod && mc)) continue;
            if (lowGrade(s) || mc && reverts(s, r.item()) || s.where() == Where.ORE_SYNTHESIS) continue;
            if (!top && (s.where() == Where.FURNACE || s.where() == Where.BLAST_FURNACE || s.where() == Where.ORE_MILLING || !mod && s.where() == Where.DUST_MILLING)) {
                if (s.where() == Where.FURNACE && !has(s, "_ore") && !has(s, "raw_")) oven.add(s);
                continue;
            }
            out.add(s);
        }
        return out.isEmpty() ? oven : out;
    }

    private boolean reverts(Src s, Item item) {
        return reverts(s.needs(), s.perRun(), item);
    }

    public boolean reverts(List<Need> needs, int perRun, Item item) {
        int in = 0;
        for (Need n : needs) in += n.count();
        if (perRun <= in) return false;
        Set<Item> seen = new HashSet<>();
        for (Need n : needs)
            for (ItemStack st : n.ingredient().getItems())
                if (leadsTo(st.getItem(), item, 3, seen)) return true;
        return false;
    }

    private boolean leadsTo(Item from, Item item, int depth, Set<Item> seen) {
        if (depth <= 0 || !seen.add(from)) return false;
        for (Src o : sources.getOrDefault(Res.of(from), List.of())) {
            if (lowGrade(o) || depth < 3 && !o.type().getNamespace().equals("minecraft")) continue;
            for (Need m : o.needs()) {
                if (m.ingredient().test(new ItemStack(item))) return true;
                for (ItemStack st : m.ingredient().getItems())
                    if (leadsTo(st.getItem(), item, depth - 1, seen)) return true;
            }
        }
        return false;
    }

    private static boolean lowGrade(Src s) {
        if (s.out().isFluid()) return false;
        return has(s, "poor_") || has(s, "nugget") && BuiltInRegistries.ITEM.getKey(s.out().item()).getPath().contains("ingot");
    }

    private static boolean has(Src s, String part) {
        for (Need n : s.needs())
            for (ItemStack st : n.ingredient().getItems())
                if (BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().contains(part)) return true;
        return false;
    }

    public static Item pick(Ingredient in, Map<Item, Integer> picks) {
        ItemStack[] all = in.getItems();
        if (all.length == 0) return Items.BARRIER;
        ItemStack[] items = own(in);
        Item first = all[0].getItem();
        int k = Math.floorMod(picks.getOrDefault(first, 0), items.length);
        return items[k].getItem();
    }

    public static int optionCount(Ingredient in) {
        return own(in).length;
    }

    public static ItemStack[] own(Ingredient in) {
        ItemStack[] all = in.getItems();
        ItemStack[] mine = java.util.Arrays.stream(all).filter(st -> ownItem(st.getItem())).toArray(ItemStack[]::new);
        return mine.length == 0 ? all : mine;
    }

    public static boolean ownItem(Item item) {
        String ns = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return ns.equals(NuclearSQ.MODID) || ns.equals("minecraft");
    }

    private List<Res> inputs(Src s, Map<Item, Integer> picks) {
        List<Res> out = new ArrayList<>();
        for (Need n : s.needs()) out.add(Res.of(pick(n.ingredient(), picks)));
        for (FluidNeed f : s.fluids()) out.add(Res.of(f.fluid()));
        return out;
    }

    public Result compute(List<Line> lines, Map<Res, Integer> choice, Map<Item, Integer> picks) {
        Map<Res, Long> targets = new LinkedHashMap<>();
        for (Line l : lines) if (l.count() > 0 && l.item() != Items.AIR) targets.merge(Res.of(l.item()), l.count(), ResourceCalc::sum);
        Map<Res, Src> chosen = new HashMap<>();
        Map<Res, Integer> options = new HashMap<>();
        Map<Res, Item> pickOf = new HashMap<>();
        Set<Res> raw = new HashSet<>();
        for (Res t : targets.keySet()) walk(t, true, new HashSet<>(), 0, chosen, options, raw, pickOf, choice, picks);
        List<Res> order = new ArrayList<>();
        Set<Res> done = new HashSet<>(), visiting = new HashSet<>();
        for (Res t : targets.keySet()) topo(t, chosen, picks, done, visiting, order);
        java.util.Collections.reverse(order);
        Map<Res, Integer> pos = new HashMap<>();
        for (int i = 0; i < order.size(); i++) pos.put(order.get(i), i);
        Map<Res, Long> demand = new HashMap<>(targets), runs = new HashMap<>(), left = new HashMap<>();
        Map<Item, Long> machines = new LinkedHashMap<>();
        Set<Item> timed = new HashSet<>();
        for (int i = 0; i < order.size(); i++) {
            Res r = order.get(i);
            Src s = chosen.get(r);
            long d = demand.getOrDefault(r, 0L);
            if (s == null || d <= 0) continue;
            double per = s.perRun() * (double) Math.max(0.0001f, Math.min(1f, s.chance()));
            long n = (long) Math.ceil(d / per - 1e-9);
            runs.put(r, n);
            if (s.chance() >= 1f) left.put(r, n * s.perRun() - d);
            if (!s.machine().isEmpty()) {
                machines.merge(s.machine().getItem(), n, ResourceCalc::sum);
                if (s.type().getPath().equals("machine")) timed.add(s.machine().getItem());
            }
            List<Res> in = inputs(s, picks);
            for (int k = 0; k < in.size(); k++) {
                Integer p = pos.get(in.get(k));
                if (p == null || p <= i) continue;
                long amount = k < s.needs().size() ? s.needs().get(k).count() : s.fluids().get(k - s.needs().size()).amount();
                demand.merge(in.get(k), mul(n, amount), ResourceCalc::sum);
            }
        }
        Map<Item, Long> sorted = new LinkedHashMap<>();
        machines.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return new Result(List.copyOf(order), demand, runs, left, raw, chosen, options, pickOf, sorted, targets.keySet(), timed);
    }

    private void walk(Res r, boolean top, Set<Res> path, int depth, Map<Res, Src> chosen, Map<Res, Integer> options, Set<Res> raw,
                      Map<Res, Item> pickOf, Map<Res, Integer> choice, Map<Item, Integer> picks) {
        if (chosen.containsKey(r) || raw.contains(r)) return;
        List<Src> c = depth >= MAX_DEPTH ? List.of() : candidates(r, top);
        options.put(r, c.size());
        if (c.isEmpty()) {
            raw.add(r);
            return;
        }
        Src s = c.get(Math.floorMod(choice.getOrDefault(r, 0), c.size()));
        chosen.put(r, s);
        path.add(r);
        for (Need n : s.needs()) {
            Res k = Res.of(pick(n.ingredient(), picks));
            if (optionCount(n.ingredient()) > 1) pickOf.putIfAbsent(k, n.ingredient().getItems()[0].getItem());
            if (!path.contains(k)) walk(k, false, path, depth + 1, chosen, options, raw, pickOf, choice, picks);
        }
        for (FluidNeed f : s.fluids()) {
            Res k = Res.of(f.fluid());
            if (!path.contains(k)) walk(k, false, path, depth + 1, chosen, options, raw, pickOf, choice, picks);
        }
        path.remove(r);
    }

    private void topo(Res r, Map<Res, Src> chosen, Map<Item, Integer> picks, Set<Res> done, Set<Res> visiting, List<Res> out) {
        if (done.contains(r) || visiting.contains(r)) return;
        visiting.add(r);
        Src s = chosen.get(r);
        if (s != null) for (Res k : inputs(s, picks)) topo(k, chosen, picks, done, visiting, out);
        visiting.remove(r);
        done.add(r);
        out.add(r);
    }

    private static long sum(long a, long b) {
        long s = a + b;
        return s < 0 ? Long.MAX_VALUE : s;
    }

    private static long mul(long a, long b) {
        if (a == 0 || b == 0) return 0;
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }
}
