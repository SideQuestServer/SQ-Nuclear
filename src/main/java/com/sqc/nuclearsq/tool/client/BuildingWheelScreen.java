package com.sqc.nuclearsq.tool.client;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.tool.BuildingInfo;
import com.sqc.nuclearsq.tool.BuildingToolItem;
import com.sqc.nuclearsq.tool.BuildingToolMenu;
import com.sqc.nuclearsq.tool.BuildingToolPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class BuildingWheelScreen extends Screen {
    private static final String G = "gui.nuclearsq.building_tool.";
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/gui/building_tool_icons.png");
    private static final int B = 24, GAP = 2, X = 6, ICON = 20, SRC = 40, SHEET_COLS = 8, SHEET_W = 320, SHEET_H = 240;
    private static final int K = BuildingToolItem.KINDS, COPY = K, PASTE = K + 1, BLOCK = K + 2, LOCK = K + 3, MINUS = K + 6, PLUS = K + 7,
            ROTATE = K + 8, MIRROR = K + 9, CLEAR_SELECTION = K + 10, CLEAR_ANCHOR = K + 11, CLEAR_TEMPLATE = K + 12, UNDO = K + 13, ERASE = K + 14, ANIM = K + 15,
            REPLACE = K + 18, REDO = K + 19, SOLID = K + 20, SLOT = K + 22, GROW = K + 27;

    public BuildingWheelScreen() {
        super(Component.translatable("item.nuclearsq.building_tool_sqc"));
    }

    private ItemStack tool() {
        return BuildingToolMenu.tool(minecraft.player);
    }

    private List<Integer> items(BuildingToolItem.Settings s) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i <= PASTE; i++) if (i != BuildingToolItem.FREE) out.add(i);
        out.add(ERASE);
        out.add(REPLACE);
        switch (s.mode()) {
            case BuildingToolItem.BUILD, BuildingToolItem.ERASE, BuildingToolItem.REPLACE -> {
                if (s.mode() != BuildingToolItem.ERASE) out.add(BLOCK);
                if (BuildingToolItem.usesLock(s.kind())) for (int l = 0; l < 3; l++) out.add(LOCK + l);
                if (BuildingToolItem.usesSolid(s.kind())) out.add(SOLID);
                out.add(ROTATE);
                out.add(MINUS);
                out.add(PLUS);
            }
            case BuildingToolItem.COPY -> out.add(CLEAR_SELECTION);
            default -> {
                out.add(ROTATE);
                out.add(MIRROR);
                if (BuildingToolItem.anchor(tool()) != null) out.add(CLEAR_ANCHOR);
                out.add(CLEAR_TEMPLATE);
                for (int i = 0; i < BuildingToolItem.SLOTS; i++) out.add(SLOT + i);
            }
        }
        if (s.mode() != BuildingToolItem.COPY) out.add(ANIM);
        out.add(UNDO);
        out.add(REDO);
        return out;
    }

    private int cols(int n) {
        int c = 2;
        while (c < 6 && (n + c - 1) / c * (B + GAP) + 8 > height) c++;
        return c;
    }

    private int top(int n) {
        int c = cols(n);
        return Math.max(4, (height - (n + c - 1) / c * (B + GAP)) / 2);
    }

    private int bx(int i, int n) {
        return X + i % cols(n) * (B + GAP);
    }

    private int by(int i, int n) {
        return top(n) + i / cols(n) * (B + GAP);
    }

    private int hovered(List<Integer> items, double mx, double my) {
        int n = items.size();
        for (int i = 0; i < n; i++) if (mx >= bx(i, n) && mx < bx(i, n) + B && my >= by(i, n) && my < by(i, n) + B) return items.get(i);
        return -1;
    }

    private static String size(BuildingToolItem.Settings s) {
        return s.kind() == BuildingToolItem.SURFACE ? s.w() + " x " + s.h() : Integer.toString(s.range());
    }

    private Component label(int id, BuildingToolItem.Settings s) {
        if (id < K) return Component.translatable(G + "kind." + id);
        if (id == REPLACE) return Component.translatable(G + "mode." + BuildingToolItem.REPLACE);
        if (id == REDO) return Component.translatable(G + "redo");
        if (id == SOLID) return Component.translatable(G + "solid." + (s.solid() ? 1 : 0));
        if (id >= SLOT) {
            BuildingInfo i = BuildingToolItem.slots(tool()).get(Integer.toString(id - SLOT));
            return Component.translatable(G + "slot", id - SLOT + 1,
                    i == null ? Component.translatable(G + "slot_empty") : Component.translatable(G + "slot_size", i.sx(), i.sy(), i.sz()));
        }
        if (id <= PASTE) return Component.translatable(G + "mode." + (id - K + 1));
        if (id == ERASE) return Component.translatable(G + "mode." + BuildingToolItem.ERASE);
        if (id == ANIM) return Component.translatable(G + "anim", Component.translatable(G + "anim." + s.anim()));
        if (id == BLOCK) return Component.translatable(G + "block", s.block().map(b -> (Component) b.getBlock().getName()).orElse(Component.translatable(G + "block_clicked")));
        if (id < MINUS) return Component.translatable(G + "lock_short." + (id - LOCK));
        if (id <= PLUS) return Component.translatable(G + "label_range").append((id == MINUS ? " - (" : " + (") + size(s) + ")");
        if (id == ROTATE) return Component.translatable(G + "rotate", s.rot() * 90);
        if (id == MIRROR) return Component.translatable(G + "mirror").append(s.mirror() ? " [x]" : " [ ]");
        return Component.translatable(G + (id == CLEAR_SELECTION ? "clear_selection" : id == CLEAR_ANCHOR ? "anchor_clear" : id == CLEAR_TEMPLATE ? "clear_template" : "undo"));
    }

    private static boolean active(int id, BuildingToolItem.Settings s) {
        if (id < K) return s.mode() != BuildingToolItem.COPY && s.mode() != BuildingToolItem.PASTE && s.kind() == id;
        if (id == REPLACE) return s.mode() == BuildingToolItem.REPLACE;
        if (id == SOLID) return s.solid();
        if (id >= SLOT || id == REDO) return false;
        if (id == ERASE) return s.mode() == BuildingToolItem.ERASE;
        if (id <= PASTE) return s.mode() == id - K + 1;
        if (id >= LOCK && id < MINUS) return s.lock() == id - LOCK;
        return id == MIRROR && s.mirror();
    }

    private static int color(int id) {
        return id < K || id >= BLOCK && id <= PLUS ? TermKit.AMBER : id == UNDO || id == REDO ? TermKit.GREEN : id == REPLACE || id == SOLID ? TermKit.AMBER : id == ERASE ? TermKit.RED : id == ANIM ? TermKit.VIOLET : TermKit.CYAN;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        BuildingToolItem.Settings s = BuildingToolItem.fit(minecraft.player, BuildingToolItem.settings(tool()));
        List<Integer> items = items(s);
        int n = items.size(), c = cols(n), rows = (n + c - 1) / c, hov = hovered(items, mx, my);
        g.fill(X - 3, top(n) - 3, X + c * (B + GAP) + 1, top(n) + rows * (B + GAP) + 1, 0xC0000000);
        for (int i = 0; i < n; i++) {
            int id = items.get(i), x = bx(i, n), y = by(i, n), color = TermKit.col(color(id));
            g.fill(x, y, x + B, y + B, TermKit.SCREEN);
            g.renderOutline(x, y, B, B, color);
            if (active(id, s)) {
                g.fill(x + 1, y + 1, x + B - 1, y + B - 1, color & 0x00FFFFFF | 0x50000000);
                g.renderOutline(x + 1, y + 1, B - 2, B - 2, color);
            }
            int ic = id == ANIM ? (s.anim() == 3 ? GROW : id + s.anim()) : id == SOLID ? id + (s.solid() ? 1 : 0) : id;
            g.blit(ICONS, x + (B - ICON) / 2, y + (B - ICON) / 2, ICON, ICON, ic % SHEET_COLS * SRC, ic / SHEET_COLS * SRC, SRC, SRC, SHEET_W, SHEET_H);
            if (id == hov) g.renderOutline(x, y, B, B, 0xFFFFFFFF);
        }
        if (hov >= 0) g.renderTooltip(font, label(hov, s), mx, my);
    }

    private static void send(int action, BlockPos a) {
        PacketDistributor.sendToServer(new BuildingToolPayload(action, a, BlockPos.ZERO));
    }

    private static void menu(int id) {
        send(BuildingToolPayload.MENU, new BlockPos(id, 0, 0));
    }

    static void resize(BuildingToolItem.Settings s, int d) {
        if (s.kind() == BuildingToolItem.SURFACE) send(BuildingToolPayload.SIZE, new BlockPos(s.w() + 2 * d, s.h() + 2 * d, s.range()));
        else send(BuildingToolPayload.SIZE, new BlockPos(s.w(), s.h(), s.range() + d));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        BuildingToolItem.Settings s = BuildingToolItem.fit(minecraft.player, BuildingToolItem.settings(tool()));
        int v = hovered(items(s), mx, my);
        if (button != 0 || v < 0) {
            onClose();
            return true;
        }
        if (v < K) {
            menu(BuildingToolMenu.SET_KIND + v);
            onClose();
        } else if (v <= PASTE) menu(BuildingToolMenu.MODE + v - K + 1);
        else if (v == BLOCK) menu(BuildingToolMenu.NEXT_BLOCK);
        else if (v < MINUS) menu(BuildingToolMenu.LOCK + v - LOCK);
        else if (v <= PLUS) resize(s, v == MINUS ? -1 : 1);
        else if (v == ROTATE) menu(BuildingToolMenu.ROTATE);
        else if (v == MIRROR) menu(BuildingToolMenu.MIRROR);
        else if (v == CLEAR_SELECTION) menu(BuildingToolMenu.CLEAR_CORNER);
        else if (v == CLEAR_ANCHOR) menu(BuildingToolMenu.CLEAR_ANCHOR);
        else if (v == CLEAR_TEMPLATE) menu(BuildingToolMenu.CLEAR_TEMPLATE);
        else if (v == ERASE) menu(BuildingToolMenu.ERASE);
        else if (v == ANIM) menu(BuildingToolMenu.ANIM);
        else if (v == REPLACE) menu(BuildingToolMenu.REPLACE);
        else if (v == REDO) menu(BuildingToolMenu.REDO);
        else if (v == SOLID) menu(BuildingToolMenu.SOLID);
        else if (v >= SLOT) menu((hasShiftDown() ? BuildingToolMenu.SLOT_SAVE : BuildingToolMenu.SLOT_LOAD) + v - SLOT);
        else menu(BuildingToolMenu.UNDO);
        return true;
    }

    @Override
    public void tick() {
        if (tool().isEmpty()) onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (BuildingToolPreview.WHEEL.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
