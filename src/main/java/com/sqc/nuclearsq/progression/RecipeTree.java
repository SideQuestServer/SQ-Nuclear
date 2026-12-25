package com.sqc.nuclearsq.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.progression.RecipeSources.Need;
import com.sqc.nuclearsq.progression.RecipeSources.Source;
import com.sqc.nuclearsq.progression.RecipeSources.Where;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeManager;

public final class RecipeTree {
    private RecipeTree() {}

    public static final int MAX_DEPTH = 24;

    public record Part(ItemStack stack, int count, @Nullable Source source, List<Source> alternatives,
                       List<Part> children, boolean raw, @Nullable Need need) {}

    public static Part build(RecipeManager recipes, HolderLookup.Provider regs, ItemStack target, int count) {
        return build(recipes, regs, target, count, Map.of());
    }

    public static Part build(RecipeManager recipes, HolderLookup.Provider regs, ItemStack target, int count, Map<Item, Integer> choice) {
        return node(recipes, regs, ResourceCalc.of(recipes, regs), target.copyWithCount(1), Math.max(1, count), null, choice, new HashMap<>(), new HashSet<>(), 0);
    }

    private static Part node(RecipeManager recipes, HolderLookup.Provider regs, ResourceCalc calc, ItemStack stack, int count, @Nullable Need need,
                             Map<Item, Integer> choice, Map<Item, List<Source>> cache, Set<Item> path, int depth) {
        Item item = stack.getItem();
        List<Source> all = path.contains(item) || depth >= MAX_DEPTH ? List.of()
                : depth == 0 ? sources(recipes, regs, calc, item, true)
                : cache.computeIfAbsent(item, i -> sources(recipes, regs, calc, i, false));
        if (all.isEmpty()) return new Part(stack, count, null, List.of(), List.of(), true, need);
        int pick = Math.floorMod(choice.getOrDefault(item, 0), all.size());
        Source src = all.get(pick);
        List<Source> alt = new ArrayList<>(all);
        alt.remove(pick);
        int per = Math.max(1, src.result().getCount());
        int runs = src.chance() < 1f ? 1 : (count + per - 1) / per;
        path.add(item);
        List<Part> kids = new ArrayList<>();
        for (Need n : src.needs()) {
            ItemStack[] items = ResourceCalc.own(n.ingredient());
            ItemStack show = items.length == 0 ? new ItemStack(Items.BARRIER) : items[0].copyWithCount(1);
            kids.add(node(recipes, regs, calc, show, sat((long) runs * n.count()), n, choice, cache, path, depth + 1));
        }
        path.remove(item);
        return new Part(stack, count, src, List.copyOf(alt), List.copyOf(kids), kids.isEmpty(), need);
    }

    private static List<Source> sources(RecipeManager recipes, HolderLookup.Provider regs, ResourceCalc calc, Item item, boolean top) {
        String ns = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        boolean mod = ns.equals(NuclearSQ.MODID), own = mod || ns.equals("minecraft");
        List<Source> out = new ArrayList<>(), oven = new ArrayList<>(), low = new ArrayList<>();
        for (Source s : RecipeSources.forItem(recipes, regs, item)) {
            boolean mc = s.type().getNamespace().equals("minecraft");
            if (!s.type().getNamespace().equals(NuclearSQ.MODID) && !(own && mc)) continue;
            if (top && lowGrade(s) && !mc) low.add(s);
            if (lowGrade(s) || mc && calc.reverts(s.needs(), Math.max(1, s.result().getCount()), item)) continue;
            if (!top && s.where() == Where.ORE_SYNTHESIS) continue;
            if (!top && (s.where() == Where.FURNACE || s.where() == Where.BLAST_FURNACE || s.where() == Where.ORE_MILLING || !mod && s.where() == Where.DUST_MILLING)) {
                if (s.where() == Where.FURNACE && !ore(s)) oven.add(s);
                continue;
            }
            out.add(s);
        }
        return !out.isEmpty() ? out : !oven.isEmpty() ? oven : low;
    }

    private static boolean ore(Source s) {
        for (Need n : s.needs())
            for (ItemStack st : n.ingredient().getItems()) {
                String path = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
                if (path.contains("_ore") || path.contains("raw_")) return true;
            }
        return false;
    }

    private static boolean lowGrade(Source s) {
        boolean ingot = BuiltInRegistries.ITEM.getKey(s.result().getItem()).getPath().contains("ingot");
        for (Need n : s.needs())
            for (ItemStack st : n.ingredient().getItems()) {
                String path = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
                if (path.contains("poor_") || ingot && path.contains("nugget")) return true;
            }
        return false;
    }

    public static Map<Item, Integer> rawTotals(Part root) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        addRaw(root, out);
        return out;
    }

    private static void addRaw(Part p, Map<Item, Integer> out) {
        if (p.raw()) out.merge(p.stack().getItem(), p.count(), (a, b) -> sat((long) a + b));
        for (Part c : p.children()) addRaw(c, out);
    }

    private static int sat(long v) {
        return (int) Math.min(Integer.MAX_VALUE, v);
    }
}
