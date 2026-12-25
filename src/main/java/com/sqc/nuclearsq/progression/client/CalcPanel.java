package com.sqc.nuclearsq.progression.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.progression.CompendiumSearch;
import com.sqc.nuclearsq.progression.GuideProgress;
import com.sqc.nuclearsq.progression.RecipeSources;
import com.sqc.nuclearsq.progression.ResourceCalc;
import com.sqc.nuclearsq.progression.ResourceCalc.Res;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class CalcPanel {
    private static final int EDGE = 0xFF38383C, ACCENT = 0xFFE8A33D, CYAN = 0xFFB4C2FF, TEXT = 0xFFDDDDE0, MUTED = 0xFF8E8E96;
    private static final int PANEL_BG = 0xFF161618, CARD = 0xFF2A2A2D, HOVER_BG = 0xFF28282B, ACTIVE_BG = 0xFF30323C;
    private static final int GREEN = 0xFF46C46A, RED = 0xFFFF6060, BOX_BG = 0xFF1A1B20;
    private static final int CELL = 22, FIELD_H = 13, BOX_H = 66, ROW = 18, ENTRY = 17;

    private enum Act { NONE, SELECT, FILTER, MINUS, PLUS, PLUS8, PLUS64, ADD, CLEAR, LINE_MINUS, LINE_PLUS, LINE_DEL, LINE_RECIPE, RECIPE, PICK, CHECK, SEARCH, AMOUNT, RECIPES_TOGGLE }

    private record Hit(int x0, int y0, int x1, int y1, Act act, int a, Object o) {}

    private final List<Map.Entry<RecipeSources.Where, List<ItemStack>>> groups;
    private final List<Hit> hits = new ArrayList<>();
    private ResourceCalc calc;
    private ResourceCalc.Result result;
    private boolean dirty = true;
    private String search = "", amount = "1";
    private boolean searchFocus, amountFocus;
    private int filter, scrollL, scrollR, totalL, totalR, viewL, viewR;
    private int gridX, gridY, gridW, gridH, rightX, rightY, rightW, rightH;
    private ItemStack selected = ItemStack.EMPTY;
    private List<Component> tip;
    private ResourceCalc.Src tipSrc;
    private boolean recipesOpen = true;

    CalcPanel(List<Map.Entry<RecipeSources.Where, List<ItemStack>>> groups) {
        this.groups = groups;
        CalcStore.load();
    }

    private static String tr(String key) { return Language.getInstance().getOrDefault(key); }

    private static void rrect(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0 + 1, y0, x1 - 1, y1, c);
        g.fill(x0, y0 + 1, x1, y1 - 1, c);
    }

    private static boolean in(int mx, int my, int x0, int y0, int x1, int y1) {
        return mx >= x0 && mx < x1 && my >= y0 && my < y1;
    }

    List<FormattedCharSequence> tooltip(Font font) {
        if (tip == null) return null;
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component c : tip) out.addAll(font.split(c, 220));
        return out;
    }

    private ResourceCalc.Result result() {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        if (calc == null) calc = ResourceCalc.of(level.getRecipeManager(), level.registryAccess());
        if (dirty || result == null) {
            result = calc.compute(CalcStore.LINES, CalcStore.CHOICE, CalcStore.PICKS);
            dirty = false;
        }
        return result;
    }

    private static int have(Item it) {
        var pl = Minecraft.getInstance().player;
        return pl == null ? 0 : pl.getInventory().countItem(it);
    }

    private static boolean machine(ItemStack st) {
        String p = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
        return p.endsWith("_controller_sqc") || p.endsWith("_kit_sqc");
    }

    private boolean shows(ItemStack st) {
        if (filter == 1 && !machine(st)) return false;
        if (filter == 2 && machine(st)) return false;
        if (search.isBlank()) return true;
        String q = CompendiumSearch.fold(search.trim());
        for (String t : q.split("\\s+")) {
            if (t.isEmpty()) continue;
            if (!CompendiumSearch.fold(st.getHoverName().getString()).contains(t)
                    && !CompendiumSearch.fold(BuiltInRegistries.ITEM.getKey(st.getItem()).getPath()).contains(t)) return false;
        }
        return true;
    }

    private long amount() {
        try {
            return Math.max(1, Math.min(CalcStore.MAX_COUNT, Long.parseLong(amount.isEmpty() ? "1" : amount)));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private Component whereName(ResourceCalc.Src s) {
        if (s.where() == null || s.where() == RecipeSources.Where.OTHER) return s.machine().isEmpty() ? Component.literal(s.type().toString()) : s.machine().getHoverName();
        return Component.translatable(s.where().langKey());
    }

    private static String num(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n).replace(',', '.');
    }

    private static String amountText(Res r, long n) {
        return r.isFluid() ? num(n) + " mB" : num(n) + "x";
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int h, int mx, int my) {
        hits.clear();
        tip = null;
        tipSrc = null;
        var res = result();
        g.drawString(font, font.plainSubstrByWidth(tr("compendium.calc.hint"), w), x, y, MUTED, false);
        y += 14;
        h -= 14;
        int lw = Math.min(206, Math.max(150, w * 2 / 5));
        drawLeft(g, font, x, y, lw, h, mx, my, res);
        int rx = x + lw + 12;
        g.fill(rx - 7, y, rx - 6, y + h, EDGE);
        drawRight(g, font, rx, y, x + w - rx, h, mx, my, res);
        if (tip != null && tipSrc != null) {
            drawRecipeTip(g, font, tipSrc, mx, my);
            tip = null;
        }
    }

    private static ItemStack shown(net.minecraft.world.item.crafting.Ingredient in, long ms) {
        ItemStack[] all = ResourceCalc.own(in);
        return all.length == 0 ? ItemStack.EMPTY : all[(int) ((ms / 1000) % all.length)];
    }

    private static final int RC = 18, CARD_W = 150, CARD_H = 14 + 3 * RC + 6;

    private static String compact(long n) {
        return n >= 10000 ? (n / 1000) + "k" : n >= 1000 ? String.format(java.util.Locale.ROOT, "%.1fk", n / 1000.0) : Long.toString(n);
    }

    private int recipeCards(GuiGraphics g, Font font, int x, int cy, int w, List<Res> list, ResourceCalc.Result res, int mx, int my, int top, int bottom) {
        long ms = System.currentTimeMillis();
        int cols = Math.max(1, (w + 6) / (CARD_W + 6)), cw = (w - (cols - 1) * 6) / cols;
        for (int i = 0; i < list.size(); i++) {
            Res r = list.get(i);
            ResourceCalc.Src s = res.chosen().get(r);
            int ex = x + (i % cols) * (cw + 6), ey = cy + (i / cols) * (CARD_H + 6);
            long n = res.demand().getOrDefault(r, 0L), runs = res.runs().getOrDefault(r, 0L), left = res.left().getOrDefault(r, 0L);
            int opts = res.options().getOrDefault(r, 0);
            boolean canRecipe = opts > 1;
            String rec = canRecipe ? (Math.floorMod(CalcStore.CHOICE.getOrDefault(r, 0), opts) + 1) + "/" + opts : "";
            boolean overHead = in(mx, my, ex, Math.max(ey, top), ex + cw, Math.min(ey + 13, bottom));
            if (ey + CARD_H > top && ey < bottom) {
                rrect(g, ex, ey, ex + cw, ey + CARD_H, overHead && canRecipe ? HOVER_BG : CARD);
                int rw = rec.isEmpty() ? 0 : font.width(rec) + 6;
                g.drawString(font, font.plainSubstrByWidth(amountText(r, n) + " " + r.name().getString(), cw - 8 - rw), ex + 4, ey + 3, r.isFluid() ? CYAN : TEXT, false);
                if (canRecipe) g.drawString(font, rec, ex + cw - 3 - font.width(rec), ey + 3, ACCENT, false);
                List<net.minecraft.world.item.crafting.Ingredient> cells = new ArrayList<>();
                List<String> counts = new ArrayList<>();
                List<Res> fluidAt = new ArrayList<>();
                int gw = 3, gh = 3;
                RecipeSources.Grid grid = s.grid();
                if (grid != null) {
                    gw = grid.width();
                    gh = grid.height();
                    for (int k = 0; k < gw * gh; k++) {
                        cells.add(grid.cells().get(k));
                        counts.add("");
                        fluidAt.add(null);
                    }
                } else {
                    for (var nd : s.needs()) {
                        cells.add(nd.ingredient());
                        counts.add(nd.count() > 1 ? compact(nd.count()) : "");
                        fluidAt.add(null);
                    }
                    for (var f : s.fluids()) {
                        cells.add(net.minecraft.world.item.crafting.Ingredient.EMPTY);
                        counts.add(compact(f.amount()));
                        fluidAt.add(Res.of(f.fluid()));
                    }
                    int k = cells.size();
                    gw = Math.min(3, Math.max(1, k));
                    gh = Math.max(1, Math.min(3, (k + 2) / 3));
                }
                int gx = ex + 4, gy = ey + 14;
                for (int k = 0; k < Math.min(cells.size(), gw * gh); k++) {
                    int cx = gx + (k % gw) * RC, cyy = gy + (k / gw) * RC;
                    g.fill(cx, cyy, cx + RC - 1, cyy + RC - 1, BOX_BG);
                    ItemStack st = fluidAt.get(k) != null ? fluidAt.get(k).icon() : shown(cells.get(k), ms);
                    if (!st.isEmpty()) {
                        MachineThumbs.drawPart(g, st, cx + 1, cyy + 1);
                        if (in(mx, my, cx, Math.max(cyy, top), cx + RC, Math.min(cyy + RC, bottom))) {
                            List<Component> t = new ArrayList<>();
                            t.add(fluidAt.get(k) != null ? fluidAt.get(k).name().copy().withStyle(ChatFormatting.AQUA) : st.getHoverName().copy().withStyle(ChatFormatting.YELLOW));
                            if (!counts.get(k).isEmpty()) t.add(Component.literal(counts.get(k) + (fluidAt.get(k) != null ? " mB" : "x")).withStyle(ChatFormatting.GRAY));
                            tip = t;
                        }
                    }
                    if (!counts.get(k).isEmpty()) {
                        g.pose().pushPose();
                        g.pose().translate(0, 0, 200);
                        g.drawString(font, counts.get(k), cx + RC - 1 - font.width(counts.get(k)), cyy + RC - 9, 0xFFFFFF, true);
                        g.pose().popPose();
                    }
                }
                int ax = gx + gw * RC + 6, ay = gy + (3 * RC) / 2 - 8;
                g.drawString(font, "→", ax, ay + 4, 0xFFFFC040, false);
                MachineThumbs.drawStack(g, s.out().icon(), ax + 12, ay);
                String per = s.out().isFluid() ? compact(s.perRun()) : s.perRun() > 1 ? Long.toString(s.perRun()) : "";
                if (!per.isEmpty()) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200);
                    g.drawString(font, per, ax + 29 - font.width(per), ay + 9, 0xFFFFFF, true);
                    g.pose().popPose();
                }
                int tx = ax + 32, tw = ex + cw - 3 - tx;
                if (tw > 10) {
                    g.drawString(font, font.plainSubstrByWidth(whereName(s).getString(), tw), tx, ay - 4, CYAN, false);
                    String rl = s.type().getPath().equals("machine") ? tr("compendium.calc.seconds").formatted(num((runs + 19) / 20))
                            : runs == 1 ? tr("compendium.calc.run") : tr("compendium.calc.runs").formatted(num(runs));
                    g.drawString(font, font.plainSubstrByWidth(rl, tw), tx, ay + 6, MUTED, false);
                    if (left > 0) g.drawString(font, font.plainSubstrByWidth("+" + amountText(r, left), tw), tx, ay + 16, MUTED, false);
                }
            }
            if (overHead) {
                List<Component> t = new ArrayList<>();
                t.add(r.name().copy().withStyle(ChatFormatting.YELLOW));
                t.add(Component.literal(amountText(r, n)).withStyle(ChatFormatting.GRAY));
                t.add(Component.translatable("compendium.made_in").append(" ").append(whereName(s)).withStyle(ChatFormatting.AQUA));
                if (left > 0) t.add(Component.literal(tr("compendium.calc.left").formatted(amountText(r, left))).withStyle(ChatFormatting.GRAY));
                if (canRecipe) {
                    t.add(Component.literal(tr("compendium.calc.tip.recipe").formatted(Math.floorMod(CalcStore.CHOICE.getOrDefault(r, 0), opts) + 1, opts)).withStyle(ChatFormatting.GOLD));
                    addClipped(ex, ey, ex + cw, ey + 13, top, bottom, Act.RECIPE, opts, r);
                }
                tip = t;
            }
        }
        return cy + ((list.size() + cols - 1) / cols) * (CARD_H + 6);
    }

    private void drawRecipeTip(GuiGraphics g, Font font, ResourceCalc.Src s, int mx, int my) {
        long ms = System.currentTimeMillis();
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component c : tip) lines.addAll(font.split(c, 220));
        RecipeSources.Grid grid = s.grid();
        int[] cnt = new int[9];
        if (grid == null && s.where() != null && s.where().assembler() && !s.needs().isEmpty() && s.needs().size() <= 9) {
            List<net.minecraft.world.item.crafting.Ingredient> cells = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                cells.add(i < s.needs().size() ? s.needs().get(i).ingredient() : net.minecraft.world.item.crafting.Ingredient.EMPTY);
                if (i < s.needs().size()) cnt[i] = s.needs().get(i).count();
            }
            grid = new RecipeSources.Grid(3, 3, cells);
        }
        String out = s.perRun() + (s.out().isFluid() ? " mB " : "x ") + s.out().name().getString() + (s.chance() < 1f ? " (" + Math.round(s.chance() * 100) + " %)" : "");
        int w = 56 + font.width(out);
        for (FormattedCharSequence l : lines) w = Math.max(w, font.width(l) + 12);
        int listN = s.needs().size() + s.fluids().size();
        if (grid != null) w = Math.max(w, grid.width() * CELL + 12);
        else for (var n : s.needs()) w = Math.max(w, 34 + font.width(n.count() + "x " + shown(n.ingredient(), ms).getHoverName().getString()));
        for (var f : s.fluids()) w = Math.max(w, 34 + font.width(f.amount() + " mB " + Res.of(f.fluid()).name().getString()));
        int needH = (grid != null ? grid.height() * CELL + 4 + s.fluids().size() * 18 : listN * 18);
        int h = 6 + lines.size() * 10 + 6 + needH + 18;
        var win = Minecraft.getInstance().getWindow();
        int sw = win.getGuiScaledWidth(), sh = win.getGuiScaledHeight();
        int x = Math.min(mx + 12, sw - w - 4), y = Math.max(4, Math.min(my - 8, sh - h - 4));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, ACCENT);
        g.fill(x, y, x + w, y + h, 0xF00D0F14);
        int ly = y + 5;
        for (FormattedCharSequence l : lines) { g.drawString(font, l, x + 6, ly, 0xFFFFFF, false); ly += 10; }
        g.fill(x + 6, ly + 1, x + w - 6, ly + 2, EDGE);
        int ry = ly + 8;
        if (grid != null) {
            for (int r = 0; r < grid.height(); r++)
                for (int c = 0; c < grid.width(); c++) {
                    int cx = x + 6 + c * CELL, cy = ry - 2 + r * CELL;
                    g.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, CARD);
                    ItemStack st = shown(grid.cell(r, c), ms);
                    if (!st.isEmpty()) MachineThumbs.drawPart(g, st, cx + 3, cy + 3);
                    int k = r * grid.width() + c, n = k < cnt.length ? cnt[k] : 0;
                    if (n > 1) {
                        g.pose().translate(0, 0, 200);
                        g.drawString(font, "" + n, cx + CELL - 1 - font.width("" + n), cy + CELL - 9, 0xFFFFFF, true);
                        g.pose().translate(0, 0, -200);
                    }
                }
            ry += grid.height() * CELL + 4;
        } else {
            for (var n : s.needs()) {
                ItemStack st = shown(n.ingredient(), ms);
                MachineThumbs.drawPart(g, st, x + 6, ry - 2);
                g.drawString(font, n.count() + "x " + st.getHoverName().getString(), x + 28, ry + 2, TEXT, false);
                ry += 18;
            }
        }
        for (var f : s.fluids()) {
            Res fr = Res.of(f.fluid());
            MachineThumbs.drawStack(g, fr.icon(), x + 6, ry - 2);
            g.drawString(font, f.amount() + " mB " + fr.name().getString(), x + 28, ry + 2, CYAN, false);
            ry += 18;
        }
        g.drawString(font, "↓", x + 12, ry - 2, 0xFFC040, false);
        MachineThumbs.drawStack(g, s.out().icon(), x + 28, ry - 4);
        g.drawString(font, out, x + 50, ry + 1, 0x7CFC7C, false);
        g.pose().popPose();
    }

    private int button(GuiGraphics g, Font font, int x, int y, int w, String label, boolean on, int mx, int my, Act act, int a, int col) {
        boolean over = in(mx, my, x, y, x + w, y + FIELD_H);
        rrect(g, x, y, x + w, y + FIELD_H, on ? ACCENT : over ? ACTIVE_BG : CARD);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + 3, on ? 0xFF000000 : col, false);
        hits.add(new Hit(x, y, x + w, y + FIELD_H, act, a, null));
        return x + w;
    }

    private void field(GuiGraphics g, Font font, int x, int y, int w, String value, String hint, boolean focus, boolean right, Act act) {
        g.fill(x, y, x + w, y + FIELD_H, focus ? 0xFFFFFFFF : 0xFFA0A0A0);
        g.fill(x + 1, y + 1, x + w - 1, y + FIELD_H - 1, 0xFF000000);
        String s = value.isEmpty() && !focus ? hint : value + (focus && (System.currentTimeMillis() / 400) % 2 == 0 ? "_" : "");
        int col = value.isEmpty() && !focus ? 0xFF707070 : 0xFFFFFFFF;
        String shown = font.plainSubstrByWidth(s, w - 8);
        g.drawString(font, shown, right ? x + w - 4 - font.width(shown) : x + 4, y + 3, col, false);
        hits.add(new Hit(x, y, x + w, y + FIELD_H, act, 0, null));
    }

    private void drawLeft(GuiGraphics g, Font font, int x, int y, int w, int h, int mx, int my, ResourceCalc.Result res) {
        field(g, font, x, y, w, search, tr("compendium.calc.search"), searchFocus, false, Act.SEARCH);
        int fy = y + FIELD_H + 4, fx = x;
        String[] names = {"compendium.calc.filter.all", "compendium.calc.filter.machines", "compendium.calc.filter.parts"};
        for (int i = 0; i < names.length; i++) {
            String s = tr(names[i]);
            fx = button(g, font, fx, fy, font.width(s) + 8, s, filter == i, mx, my, Act.FILTER, i, TEXT) + 3;
        }
        int top = fy + FIELD_H + 5;
        int gh = Math.max(CELL * 2 + 14, h - (top - y) - 6 - BOX_H - 6);
        gridX = x;
        gridY = top;
        gridW = w;
        gridH = gh;
        drawGrid(g, font, x, top, w, gh, mx, my);
        int by = top + gh + 6;
        drawBox(g, font, x, by, w, mx, my);
    }

    private void drawGrid(GuiGraphics g, Font font, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, PANEL_BG);
        int cols = Math.max(1, (w - 8) / CELL);
        viewL = h;
        scrollL = Math.max(0, Math.min(scrollL, Math.max(0, totalL - h)));
        g.enableScissor(x, y, x + w, y + h);
        int cy = y + 3 - scrollL;
        boolean any = false;
        for (var grp : groups) {
            List<ItemStack> list = grp.getValue().stream().filter(this::shows).toList();
            if (list.isEmpty()) continue;
            any = true;
            ItemStack icon = grp.getKey() == null ? new ItemStack(net.minecraft.world.item.Items.GRASS_BLOCK) : grp.getKey().iconStack();
            if (!icon.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x + 3, cy, 0);
                g.pose().scale(0.75f, 0.75f, 1f);
                MachineThumbs.drawStack(g, icon, 0, 0);
                g.pose().popPose();
            }
            g.drawString(font, font.plainSubstrByWidth(grp.getKey() == null ? "Minecraft" : tr(grp.getKey().langKey()), w - 24), x + 18, cy + 2, 0xFFFFFFFF, false);
            cy += 14;
            for (int k = 0; k < list.size(); k++) {
                int cx = x + 3 + (k % cols) * CELL, ry = cy + (k / cols) * CELL;
                ItemStack st = list.get(k);
                boolean sel = !selected.isEmpty() && st.getItem() == selected.getItem();
                boolean over = in(mx, my, cx, Math.max(ry, y), cx + CELL - 2, Math.min(ry + CELL - 2, y + h));
                if (ry + CELL > y && ry < y + h) {
                    rrect(g, cx, ry, cx + CELL - 2, ry + CELL - 2, sel ? ACCENT : over ? TEXT : EDGE);
                    rrect(g, cx + 1, ry + 1, cx + CELL - 3, ry + CELL - 3, sel ? ACTIVE_BG : over ? HOVER_BG : CARD);
                    MachineThumbs.drawStack(g, st, cx + 2, ry + 2);
                }
                if (over) {
                    hits.add(new Hit(cx, Math.max(ry, y), cx + CELL - 2, Math.min(ry + CELL - 2, y + h), Act.SELECT, 0, st));
                    tip = List.of(st.getHoverName().copy().withStyle(ChatFormatting.YELLOW), Component.literal(tr("compendium.calc.tip.add")).withStyle(ChatFormatting.GRAY));
                }
            }
            cy += ((list.size() + cols - 1) / cols) * CELL + 4;
        }
        if (!any) g.drawString(font, tr("compendium.search.none"), x + 4, cy + 2, MUTED, false);
        totalL = cy + scrollL - y;
        g.disableScissor();
        if (totalL > h) {
            int th = Math.max(14, h * h / totalL), ty = y + (h - th) * scrollL / Math.max(1, totalL - h);
            g.fill(x + w - 3, y, x + w, y + h, 0xFF1E222B);
            g.fill(x + w - 3, ty, x + w, ty + th, 0xFF5A6478);
        }
    }

    private void drawBox(GuiGraphics g, Font font, int x, int y, int w, int mx, int my) {
        rrect(g, x, y, x + w, y + BOX_H, selected.isEmpty() ? EDGE : ACCENT);
        rrect(g, x + 1, y + 1, x + w - 1, y + BOX_H - 1, BOX_BG);
        if (selected.isEmpty()) {
            List<FormattedCharSequence> l = font.split(Component.literal(tr("compendium.calc.pick")), w - 12);
            for (int i = 0; i < l.size() && i < 2; i++) g.drawString(font, l.get(i), x + 6, y + 8 + i * 10, MUTED, false);
        } else {
            MachineThumbs.drawStack(g, selected, x + 6, y + 6);
            g.drawString(font, font.plainSubstrByWidth(selected.getHoverName().getString(), w - 32), x + 26, y + 6, 0xFFFFFF55, false);
            var c = calc == null ? List.<ResourceCalc.Src>of() : calc.candidates(Res.of(selected.getItem()), true);
            if (!c.isEmpty()) g.drawString(font, font.plainSubstrByWidth(whereName(c.get(0)).getString(), w - 32), x + 26, y + 15, CYAN, false);
        }
        int ay = y + 28;
        String lab = tr("compendium.calc.amount");
        g.drawString(font, lab, x + 6, ay + 3, MUTED, false);
        int bx = x + 6 + font.width(lab) + 6;
        bx = button(g, font, bx, ay, 13, "-", false, mx, my, Act.MINUS, 0, TEXT) + 2;
        field(g, font, bx, ay, 40, amount, "1", amountFocus, true, Act.AMOUNT);
        bx += 42;
        bx = button(g, font, bx, ay, 13, "+", false, mx, my, Act.PLUS, 0, TEXT) + 4;
        bx = button(g, font, bx, ay, font.width("+8") + 8, "+8", false, mx, my, Act.PLUS8, 0, TEXT) + 3;
        if (bx + font.width("+64") + 8 <= x + w - 4) button(g, font, bx, ay, font.width("+64") + 8, "+64", false, mx, my, Act.PLUS64, 0, TEXT);
        int ab = y + 46;
        boolean ok = !selected.isEmpty() && CalcStore.LINES.size() < CalcStore.MAX_LINES;
        boolean over = ok && in(mx, my, x + 6, ab, x + w - 6, ab + 15);
        rrect(g, x + 6, ab, x + w - 6, ab + 15, ok ? (over ? 0xFFF5B85A : ACCENT) : CARD);
        String add = CalcStore.LINES.size() >= CalcStore.MAX_LINES ? tr("compendium.calc.full").formatted(CalcStore.MAX_LINES) : tr("compendium.calc.add");
        g.drawString(font, add, x + (w - font.width(add)) / 2, ab + 4, ok ? 0xFF000000 : MUTED, false);
        if (ok) hits.add(new Hit(x + 6, ab, x + w - 6, ab + 15, Act.ADD, 0, null));
    }

    private void drawRight(GuiGraphics g, Font font, int x, int y, int w, int h, int mx, int my, ResourceCalc.Result res) {
        rightX = x;
        rightY = y;
        rightW = w;
        rightH = h;
        viewR = h - 15;
        scrollR = Math.max(0, Math.min(scrollR, Math.max(0, totalR - viewR)));
        String head = tr("compendium.calc.list").formatted(CalcStore.LINES.size());
        g.drawString(font, head, x, y + 2, ACCENT, false);
        String clr = tr("compendium.calc.clear");
        if (!CalcStore.LINES.isEmpty()) button(g, font, x + w - font.width(clr) - 10, y - 1, font.width(clr) + 10, clr, false, mx, my, Act.CLEAR, 0, TEXT);
        int top = y + 15, bottom = y + h;
        g.enableScissor(x, top, x + w, bottom);
        int cy = top - scrollR;
        int sw = w - 4;
        if (CalcStore.LINES.isEmpty()) {
            for (FormattedCharSequence l : font.split(Component.literal(tr("compendium.calc.empty")), sw)) {
                g.drawString(font, l, x, cy + 2, MUTED, false);
                cy += 10;
            }
        }
        for (int i = 0; i < CalcStore.LINES.size(); i++) {
            var line = CalcStore.LINES.get(i);
            boolean vis = cy + ROW > top && cy < bottom;
            if (i % 2 == 0) g.fill(x, cy - 1, x + sw, cy + ROW - 1, 0x18FFFFFF);
            ItemStack st = new ItemStack(line.item());
            Res r = Res.of(line.item());
            int opts = res == null ? 0 : res.options().getOrDefault(r, 0);
            int bx = x + sw - 44;
            String rec = null;
            if (opts > 1) {
                rec = tr("compendium.calc.recipe").formatted(Math.floorMod(CalcStore.CHOICE.getOrDefault(r, 0), opts) + 1, opts);
                bx -= font.width(rec) + 6;
            }
            if (vis) {
                MachineThumbs.drawStack(g, st, x + 2, cy);
                if (res != null && in(mx, my, x, Math.max(cy - 1, top), bx - 4, Math.min(cy + ROW - 1, bottom))) {
                    tip = new ArrayList<>(List.of(st.getHoverName().copy().withStyle(ChatFormatting.YELLOW)));
                    tipSrc = res.chosen().get(r);
                }
                g.drawString(font, font.plainSubstrByWidth(num(line.count()) + "x " + st.getHoverName().getString(), bx - x - 26), x + 22, cy + 4, TEXT, false);
                int b = x + sw - 44;
                if (rec != null) {
                    int rw = font.width(rec) + 4;
                    rrect(g, b - rw - 2, cy + 2, b - 2, cy + 15, ACTIVE_BG);
                    g.drawString(font, rec, b - rw, cy + 5, ACCENT, false);
                    addClipped(b - rw - 2, cy + 2, b - 2, cy + 15, top, bottom, Act.LINE_RECIPE, i, r);
                }
                smallButton(g, font, b, cy + 2, "-", TEXT, mx, my, top, bottom, Act.LINE_MINUS, i);
                smallButton(g, font, b + 14, cy + 2, "+", TEXT, mx, my, top, bottom, Act.LINE_PLUS, i);
                smallButton(g, font, b + 30, cy + 2, "x", RED, mx, my, top, bottom, Act.LINE_DEL, i);
            }
            cy += ROW;
        }
        if (res != null && !CalcStore.LINES.isEmpty()) {
            cy += 4;
            g.fill(x, cy, x + sw, cy + 1, EDGE);
            cy += 6;
            Map<Res, Long> dir = res.direct(CalcStore.PICKS);
            Comparator<Res> byAmt = Comparator.comparingLong((Res q) -> -dir.getOrDefault(q, 0L)).thenComparing(Res::key);
            List<Res> raw = dir.keySet().stream().filter(q -> !q.isFluid()).sorted(byAmt).toList();
            g.drawString(font, tr("compendium.calc.direct"), x, cy, ACCENT, false);
            int miss = 0;
            for (Res r : raw) if (have(r.item()) < dir.getOrDefault(r, 0L)) miss++;
            if (miss > 0) {
                String m = tr("compendium.calc.missing").formatted(miss);
                g.drawString(font, m, x + sw - font.width(m), cy, RED, false);
            }
            cy += 13;
            cy = entries(g, font, x, cy, sw, raw, res, dir, mx, my, top, bottom, true);
            List<Res> fl = dir.keySet().stream().filter(Res::isFluid).sorted(byAmt).toList();
            if (!fl.isEmpty()) {
                cy += 3;
                g.drawString(font, tr("compendium.calc.fluids"), x, cy, ACCENT, false);
                cy += 13;
                cy = entries(g, font, x, cy, sw, fl, res, dir, mx, my, top, bottom, true);
            }
            List<Res> all = res.rawItems();
            if (!all.isEmpty()) {
                cy += 4;
                g.fill(x, cy, x + sw, cy + 1, EDGE);
                cy += 6;
                g.drawString(font, tr("compendium.calc.raw_total"), x, cy, ACCENT, false);
                int lack = 0;
                for (Res r : all) if (have(r.item()) < res.demand().getOrDefault(r, 0L)) lack++;
                if (lack > 0) {
                    String m = tr("compendium.calc.missing").formatted(lack);
                    g.drawString(font, m, x + sw - font.width(m), cy, RED, false);
                }
                cy += 13;
                cy = entries(g, font, x, cy, sw, all, res, res.demand(), mx, my, top, bottom, true);
            }
            List<Res> allFl = res.rawFluids();
            if (!allFl.isEmpty()) {
                cy += 3;
                g.drawString(font, tr("compendium.calc.fluids"), x, cy, ACCENT, false);
                cy += 13;
                cy = entries(g, font, x, cy, sw, allFl, res, res.demand(), mx, my, top, bottom, true);
            }
            if (!res.machines().isEmpty()) {
                cy += 4;
                g.fill(x, cy, x + sw, cy + 1, EDGE);
                cy += 6;
                cy = machineList(g, font, x, cy, sw, res, mx, my, top, bottom);
            }
            List<Res> mid = res.order().stream().filter(q -> res.chosen().containsKey(q)).toList();
            if (!mid.isEmpty()) {
                cy += 4;
                g.fill(x, cy, x + sw, cy + 1, EDGE);
                cy += 6;
                String recHead = (recipesOpen ? "▼ " : "▶ ") + tr("compendium.calc.recipes").formatted(mid.size());
                boolean recOver = in(mx, my, x, Math.max(cy - 2, top), x + sw, Math.min(cy + 11, bottom));
                g.drawString(font, recHead, x, cy, recOver ? TEXT : ACCENT, false);
                addClipped(x, cy - 2, x + sw, cy + 11, top, bottom, Act.RECIPES_TOGGLE, 0, null);
                cy += 13;
                if (recipesOpen) cy = recipeCards(g, font, x, cy, sw, mid, res, mx, my, top, bottom);
            }
        }
        totalR = cy + scrollR - top + 4;
        g.disableScissor();
        int vh = bottom - top;
        if (totalR > vh) {
            int th = Math.max(14, vh * vh / totalR), ty = top + (vh - th) * scrollR / Math.max(1, totalR - vh);
            g.fill(x + w - 2, top, x + w, bottom, 0xFF1E222B);
            g.fill(x + w - 2, ty, x + w, ty + th, 0xFF5A6478);
        }
    }

    private void smallButton(GuiGraphics g, Font font, int x, int y, String s, int col, int mx, int my, int top, int bottom, Act act, int a) {
        boolean over = in(mx, my, x, Math.max(y, top), x + 12, Math.min(y + 12, bottom));
        rrect(g, x, y, x + 12, y + 12, over ? ACTIVE_BG : CARD);
        g.drawString(font, s, x + (12 - font.width(s)) / 2 + 1, y + 2, col, false);
        addClipped(x, y, x + 12, y + 12, top, bottom, act, a, null);
    }

    private void addClipped(int x0, int y0, int x1, int y1, int top, int bottom, Act act, int a, Object o) {
        int a0 = Math.max(y0, top), a1 = Math.min(y1, bottom);
        if (a1 > a0) hits.add(new Hit(x0, a0, x1, a1, act, a, o));
    }

    private int entries(GuiGraphics g, Font font, int x, int cy, int w, List<Res> list, ResourceCalc.Result res, Map<Res, Long> amt, int mx, int my, int top, int bottom, boolean raw) {
        int colw = w / 2;
        for (int i = 0; i < list.size(); i++) {
            Res r = list.get(i);
            int ex = x + (i % 2) * colw, ey = cy + (i / 2) * ENTRY;
            long n = amt.getOrDefault(r, 0L);
            int opts = res.options().getOrDefault(r, 0);
            Item first = res.pickOf().get(r);
            int pickN = first == null ? 0 : pickOptions(res, r);
            boolean canRecipe = !raw && opts > 1;
            boolean canPick = pickN > 1;
            long left = raw ? 0L : res.left().getOrDefault(r, 0L);
            String extra = canRecipe ? (Math.floorMod(CalcStore.CHOICE.getOrDefault(r, 0), opts) + 1) + "/" + opts : canPick ? "⇄" : left > 0 ? "+" + num(left) : "";
            boolean over = in(mx, my, ex, Math.max(ey, top), ex + colw - 2, Math.min(ey + ENTRY - 1, bottom));
            int off = raw ? 12 : 0;
            boolean done = raw && CalcStore.DONE.contains(r.key());
            boolean overBox = raw && in(mx, my, ex, Math.max(ey + 3, top), ex + 10, Math.min(ey + 13, bottom));
            if (ey + ENTRY > top && ey < bottom) {
                if (over && (canRecipe || canPick)) g.fill(ex, ey - 1, ex + colw - 2, ey + ENTRY - 1, HOVER_BG);
                if (raw) {
                    rrect(g, ex, ey + 3, ex + 10, ey + 13, overBox ? TEXT : done ? GREEN : EDGE);
                    rrect(g, ex + 1, ey + 4, ex + 9, ey + 12, done ? GREEN : BOX_BG);
                }
                MachineThumbs.drawStack(g, r.icon(), ex + off, ey);
                int col = done ? MUTED : r.isFluid() ? CYAN : !raw ? TEXT : have(r.item()) >= n ? GREEN : RED;
                int ew = extra.isEmpty() ? 0 : font.width(extra) + 4;
                String label = font.plainSubstrByWidth(amountText(r, n) + " " + r.name().getString(), colw - 22 - ew - off);
                g.drawString(font, done ? Component.literal(label).withStyle(ChatFormatting.STRIKETHROUGH) : Component.literal(label), ex + 19 + off, ey + 4, col, false);
                if (!extra.isEmpty()) g.drawString(font, extra, ex + colw - 4 - font.width(extra), ey + 4, canRecipe || canPick ? ACCENT : MUTED, false);
            }
            if (over) {
                List<Component> t = new ArrayList<>();
                t.add(r.name().copy().withStyle(ChatFormatting.YELLOW));
                t.add(Component.literal(amountText(r, n)).withStyle(ChatFormatting.GRAY));
                var src = res.chosen().get(r);
                if (src != null) t.add(Component.translatable("compendium.made_in").append(" ").append(whereName(src)).withStyle(ChatFormatting.AQUA));
                if (left > 0) t.add(Component.literal(tr("compendium.calc.left").formatted(amountText(r, left))).withStyle(ChatFormatting.GRAY));
                if (canRecipe) t.add(Component.literal(tr("compendium.calc.tip.recipe").formatted(Math.floorMod(CalcStore.CHOICE.getOrDefault(r, 0), opts) + 1, opts)).withStyle(ChatFormatting.GOLD));
                if (canPick) t.add(Component.literal(tr("compendium.calc.tip.pick").formatted(Math.floorMod(CalcStore.PICKS.getOrDefault(first, 0), pickN) + 1, pickN)).withStyle(ChatFormatting.GOLD));
                if (raw) t.add(Component.literal(tr("compendium.calc.tip.check")).withStyle(ChatFormatting.GREEN));
                tip = t;
                tipSrc = src;
                if (raw) addClipped(ex, ey + 3, ex + 10, ey + 13, top, bottom, Act.CHECK, 0, r);
                if (canRecipe) addClipped(ex, ey - 1, ex + colw - 2, ey + ENTRY - 1, top, bottom, Act.RECIPE, opts, r);
                else if (canPick) addClipped(ex, ey - 1, ex + colw - 2, ey + ENTRY - 1, top, bottom, Act.PICK, pickN, first);
            }
        }
        return cy + ((list.size() + 1) / 2) * ENTRY;
    }

    private static boolean owned(Item it) {
        var id = BuiltInRegistries.ITEM.getKey(it);
        if (!id.getNamespace().equals(NuclearSQ.MODID)) return true;
        if (have(it) > 0) return true;
        String p = id.getPath();
        if (!p.endsWith("_controller_sqc")) return false;
        String m = p.substring(0, p.length() - 15);
        Item kit = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, m + "_kit_sqc"));
        return GuideProgress.known("formed:" + m) || kit != net.minecraft.world.item.Items.AIR && have(kit) > 0;
    }

    private int machineList(GuiGraphics g, Font font, int x, int cy, int w, ResourceCalc.Result res, int mx, int my, int top, int bottom) {
        List<Item> list = new ArrayList<>(res.machines().keySet());
        int miss = 0;
        for (Item it : list) if (!owned(it)) miss++;
        g.drawString(font, tr("compendium.calc.machines").formatted(list.size()), x, cy, ACCENT, false);
        if (miss > 0) {
            String m = tr("compendium.calc.machines.missing").formatted(miss);
            g.drawString(font, m, x + w - font.width(m), cy, RED, false);
        }
        cy += 13;
        int colw = w / 2;
        for (int i = 0; i < list.size(); i++) {
            Item it = list.get(i);
            ItemStack st = new ItemStack(it);
            boolean ok = owned(it);
            int ex = x + (i % 2) * colw, ey = cy + (i / 2) * ENTRY;
            if (ey + ENTRY > top && ey < bottom) {
                MachineThumbs.drawStack(g, st, ex, ey);
                String mark = ok ? "✔" : "✘";
                int mw = font.width(mark) + 4;
                g.drawString(font, font.plainSubstrByWidth(st.getHoverName().getString(), colw - 22 - mw), ex + 19, ey + 4, ok ? GREEN : RED, false);
                g.drawString(font, mark, ex + colw - 4 - font.width(mark), ey + 4, ok ? GREEN : RED, false);
            }
            if (in(mx, my, ex, Math.max(ey, top), ex + colw - 2, Math.min(ey + ENTRY - 1, bottom))) {
                tipSrc = null;
                tip = List.of(st.getHoverName().copy().withStyle(ChatFormatting.YELLOW),
                        Component.literal(tr(ok ? "compendium.calc.tip.machine.have" : "compendium.calc.tip.machine.missing")).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
        }
        return cy + ((list.size() + 1) / 2) * ENTRY;
    }

    private int pickOptions(ResourceCalc.Result res, Res r) {
        Item first = res.pickOf().get(r);
        if (first == null) return 0;
        for (var s : res.chosen().values())
            for (var n : s.needs()) {
                ItemStack[] items = n.ingredient().getItems();
                if (items.length > 1 && items[0].getItem() == first) return items.length;
            }
        return 0;
    }

    boolean mouseClicked(double mx, double my, int button) {
        boolean wasAmount = amountFocus;
        searchFocus = false;
        amountFocus = false;
        if (button != 0) return false;
        for (Hit h : hits) {
            if (!(mx >= h.x0() && mx < h.x1() && my >= h.y0() && my < h.y1())) continue;
            switch (h.act()) {
                case SEARCH -> searchFocus = true;
                case AMOUNT -> {
                    amountFocus = true;
                    if (!wasAmount) amount = "";
                }
                case SELECT -> {
                    selected = ((ItemStack) h.o()).copyWithCount(1);
                    if (Screen.hasShiftDown()) add();
                }
                case FILTER -> {
                    filter = h.a();
                    scrollL = 0;
                }
                case MINUS -> amount = String.valueOf(Math.max(1, amount() - 1));
                case PLUS -> amount = String.valueOf(Math.min(CalcStore.MAX_COUNT, amount() + 1));
                case PLUS8 -> amount = String.valueOf(Math.min(CalcStore.MAX_COUNT, (amount.isEmpty() ? 0 : amount()) + 8));
                case PLUS64 -> amount = String.valueOf(Math.min(CalcStore.MAX_COUNT, (amount.isEmpty() ? 0 : amount()) + 64));
                case ADD -> add();
                case CLEAR -> {
                    CalcStore.clear();
                    dirty = true;
                }
                case LINE_MINUS -> { CalcStore.change(h.a(), Screen.hasShiftDown() ? -10 : -1); dirty = true; }
                case LINE_PLUS -> { CalcStore.change(h.a(), Screen.hasShiftDown() ? 10 : 1); dirty = true; }
                case LINE_DEL -> { CalcStore.remove(h.a()); dirty = true; }
                case LINE_RECIPE, RECIPE -> {
                    CalcStore.CHOICE.merge((Res) h.o(), Screen.hasShiftDown() ? -1 : 1, Integer::sum);
                    CalcStore.save();
                    dirty = true;
                }
                case CHECK -> CalcStore.toggle(((Res) h.o()).key());
                case RECIPES_TOGGLE -> recipesOpen = !recipesOpen;
                case PICK -> {
                    CalcStore.PICKS.merge((Item) h.o(), Screen.hasShiftDown() ? -1 : 1, Integer::sum);
                    CalcStore.save();
                    dirty = true;
                }
                default -> {}
            }
            if (wasAmount && !amountFocus && amount.isEmpty()) amount = "1";
            return true;
        }
        if (wasAmount && amount.isEmpty()) amount = "1";
        return false;
    }

    private void add() {
        if (selected.isEmpty()) return;
        CalcStore.add(selected.getItem(), amount());
        dirty = true;
    }

    void refresh() { dirty = true; }

    boolean focused() { return searchFocus || amountFocus; }

    boolean mouseScrolled(double mx, double my, double sy) {
        if (in((int) mx, (int) my, gridX, gridY, gridX + gridW, gridY + gridH)) {
            scrollL = Math.max(0, Math.min(Math.max(0, totalL - viewL), scrollL - (int) (sy * 14)));
            return true;
        }
        if (in((int) mx, (int) my, rightX, rightY, rightX + rightW, rightY + rightH)) {
            scrollR = Math.max(0, Math.min(Math.max(0, totalR - viewR), scrollR - (int) (sy * 14)));
            return true;
        }
        return false;
    }

    boolean keyPressed(int key) {
        if (!focused()) return false;
        if (key == 256) {
            searchFocus = false;
            if (amountFocus && amount.isEmpty()) amount = "1";
            amountFocus = false;
            return true;
        }
        if (key == 259) {
            if (searchFocus && !search.isEmpty()) { search = search.substring(0, search.length() - 1); scrollL = 0; }
            if (amountFocus && !amount.isEmpty()) amount = amount.substring(0, amount.length() - 1);
            return true;
        }
        if (key == 257 || key == 335) {
            if (amountFocus) {
                if (amount.isEmpty()) amount = "1";
                add();
            }
            searchFocus = false;
            amountFocus = false;
            return true;
        }
        return true;
    }

    boolean charTyped(char c) {
        if (searchFocus) {
            if (c >= ' ' && search.length() < 40) {
                search += c;
                scrollL = 0;
            }
            return true;
        }
        if (amountFocus) {
            if (c >= '0' && c <= '9' && amount.length() < 6) amount = (amount.equals("0") ? "" : amount) + c;
            return true;
        }
        return false;
    }
}
