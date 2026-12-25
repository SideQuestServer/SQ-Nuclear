package com.sqc.nuclearsq.machine.client;

import com.sqc.nuclearsq.machine.CreativeSourceMenu;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.lwjgl.glfw.GLFW;

public class CreativeSourceScreen extends TermScreen<CreativeSourceMenu> {
    private static final int COLS = 2, ROW = 14, ROWS = 12, LIST_Y = 50, BAR = 5;

    private record Entry(Fluid fluid, Component name) {}

    private final List<Entry> all = CreativeSourceMenu.fluids().stream().map(f -> new Entry(f, name(f)))
            .sorted(Comparator.comparing(e -> e.name().getString(), String.CASE_INSENSITIVE_ORDER)).toList();
    private List<Entry> shown = all;
    private EditBox search;
    private int scroll;

    public CreativeSourceScreen(CreativeSourceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 280;
        imageHeight = LIST_Y + ROWS * ROW + 8;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.creative_source." + key, args);
    }

    private static Component name(Fluid f) {
        return new FluidStack(f, 1).getHoverName();
    }

    @Override
    protected void init() {
        super.init();
        String q = search == null ? "" : search.getValue();
        search = new EditBox(font, leftPos + 11, topPos + 37, imageWidth - 22, 9, Component.empty());
        search.setBordered(false);
        search.setMaxLength(50);
        search.setTextColor(TermKit.tcol(TermKit.GREEN));
        search.setHint(t("search").copy().withStyle(ChatFormatting.DARK_GRAY));
        search.setResponder(this::filter);
        search.setValue(q);
        addRenderableWidget(search);
    }

    private void filter(String text) {
        String q = text.trim().toLowerCase(Locale.ROOT);
        shown = q.isEmpty() ? all : all.stream().filter(e -> e.name().getString().toLowerCase(Locale.ROOT).contains(q)).toList();
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private int maxScroll() {
        return Math.max(0, Mth.positiveCeilDiv(shown.size(), COLS) - ROWS);
    }

    private int cellWidth() {
        return (imageWidth - 16 - BAR - 3) / COLS;
    }

    private int at(double mx, double my) {
        double x = mx - leftPos - 8, y = my - topPos - LIST_Y;
        if (x < 0 || x >= cellWidth() * COLS || y < 0 || y >= ROWS * ROW) return -1;
        int i = (scroll + (int) y / ROW) * COLS + (int) x / cellWidth();
        return i < shown.size() ? i : -1;
    }

    private static void icon(GuiGraphics g, net.minecraft.client.Minecraft mc, Fluid f, int x, int y) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(f);
        TextureAtlasSprite s = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture());
        int c = ext.getTintColor();
        g.blit(x, y, 0, 10, 10, s, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1f);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, cw = cellWidth(), hover = at(mx, my);
        Fluid now = menu.fluid();
        TermKit.monitor(g, x - 4, y - 4, w + 8, imageHeight + 8, 20);
        TermKit.header(g, font, title, Component.empty(), x + 8, y + 7, w - 16, TermKit.MID);
        icon(g, minecraft, now, x + 8, y + 20);
        TermKit.fit(g, font, t("current", name(now)), x + 22, y + 21, w - 30, TermKit.GREEN);
        TermKit.frame(g, font, x + 8, y + 34, w - 16, 13, null, search.isFocused() ? TermKit.MID : TermKit.FAINT);
        if (shown.isEmpty()) TermKit.center(g, font, t("none"), x + w / 2, y + LIST_Y + ROWS * ROW / 2 - 4, TermKit.MID);
        for (int i = scroll * COLS; i < Math.min(shown.size(), (scroll + ROWS) * COLS); i++) {
            Entry e = shown.get(i);
            int ex = x + 8 + i % COLS * cw, ey = y + LIST_Y + (i / COLS - scroll) * ROW;
            boolean active = e.fluid() == now;
            if (active || i == hover) TermKit.fill(g, ex, ey, ex + cw - 2, ey + ROW - 1, TermKit.FAINT);
            if (active) TermKit.fill(g, ex, ey, ex + 1, ey + ROW - 1, TermKit.GREEN);
            icon(g, minecraft, e.fluid(), ex + 3, ey + 1);
            TermKit.fit(g, font, e.name(), ex + 17, ey + 3, cw - 21, active ? TermKit.GREEN : TermKit.MID);
            if (i == hover && TermKit.width(font, e.name()) > cw - 21) TermKit.tip(ex, ey, cw - 2, ROW - 1, e.name());
        }
        if (maxScroll() > 0) {
            int bx = x + w - 8 - BAR, by = y + LIST_Y, bh = ROWS * ROW, th = bh * ROWS / (ROWS + maxScroll());
            int ty = by + (bh - th) * scroll / maxScroll();
            TermKit.fill(g, bx, by, bx + BAR, by + bh, TermKit.FAINT);
            TermKit.fill(g, bx, ty, bx + BAR, ty + th, TermKit.MID);
        }
    }

    private boolean onBar(double mx, double my) {
        double x = mx - leftPos - imageWidth + 8 + BAR, y = my - topPos - LIST_Y;
        return maxScroll() > 0 && x >= 0 && x < BAR && y >= 0 && y < ROWS * ROW;
    }

    private void scrollTo(double my) {
        scroll = Mth.clamp((int) Math.round((my - topPos - LIST_Y) / (ROWS * ROW) * maxScroll()), 0, maxScroll());
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Mth.clamp(scroll - (int) Math.signum(sy), 0, maxScroll());
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        search.setFocused(search.isMouseOver(mx, my));
        if (button == 0 && onBar(mx, my)) {
            setDragging(true);
            scrollTo(my);
            return true;
        }
        int i = button == 0 ? at(mx, my) : -1;
        if (i >= 0) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BuiltInRegistries.FLUID.getId(shown.get(i).fluid()));
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && onBar(mx, my)) {
            scrollTo(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE) return search.keyPressed(key, scan, mods) || search.canConsumeInput();
        return super.keyPressed(key, scan, mods);
    }
}
