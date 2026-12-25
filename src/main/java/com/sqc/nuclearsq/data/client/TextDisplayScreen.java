package com.sqc.nuclearsq.data.client;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.data.DataPayloads;
import com.sqc.nuclearsq.data.TextDisplayBlockEntity;
import com.sqc.nuclearsq.data.TextDisplayMenu;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;

public class TextDisplayScreen extends TermScreen<TextDisplayMenu> {
    private static final int TOP = 24, ROW_H = 16, BW = 16, BH = 12, EDIT = TOP + TextDisplayMenu.ROWS * ROW_H + 6;
    private EditBox edit;
    private String sent;

    public TextDisplayScreen(TextDisplayMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 250;
        this.imageHeight = EDIT + 44;
    }

    private TextDisplayBlockEntity be() {
        return minecraft.level.getBlockEntity(menu.pos) instanceof TextDisplayBlockEntity b ? b : null;
    }

    @Override
    protected void init() {
        super.init();
        edit = new EditBox(font, leftPos + 12, topPos + EDIT + 4, imageWidth - 24 - 60, 10, Component.translatable("gui.nuclearsq.text_display.text"));
        edit.setBordered(false);
        edit.setMaxLength(TextDisplayBlockEntity.MAX_TEXT);
        edit.setTextColor(TermKit.tcol(TermKit.GREEN));
        TextDisplayBlockEntity be = be();
        sent = be == null ? "" : be.text();
        edit.setValue(sent);
        addRenderableWidget(edit);
    }

    private void save() {
        sent = edit.getValue();
        PacketDistributor.sendToServer(new DataPayloads.TextSet(menu.pos, sent));
    }

    private boolean onSave(double mx, double my) {
        int x = leftPos + imageWidth - 8 - 56, y = topPos + EDIT;
        return mx >= x && mx < x + 56 && my >= y && my < y + 16;
    }

    private int hit(double mx, double my, boolean wheel, int dir) {
        int r = (int) Math.floor((my - topPos - TOP) / ROW_H);
        if (r < 0 || r >= TextDisplayMenu.ROWS || my - topPos - TOP - r * ROW_H >= BH + 2) return -1;
        if (wheel) return mx >= leftPos + 8 && mx < leftPos + imageWidth - 8 ? r * 2 + (dir > 0 ? 1 : 0) : -1;
        if (my - topPos - TOP - r * ROW_H >= BH) return -1;
        if (mx >= leftPos + 8 && mx < leftPos + 8 + BW) return r * 2;
        if (mx >= leftPos + imageWidth - 8 - BW && mx < leftPos + imageWidth - 8) return r * 2 + 1;
        return -1;
    }

    private boolean press(int id) {
        if (id < 0) return false;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && onSave(mx, my)) {
            save();
            return true;
        }
        if (button == 0 && (TermKit.styleClick(mx, my) || press(hit(mx, my, false, 0)))) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return sy != 0 && press(hit(mx, my, true, sy < 0 ? 1 : -1));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (edit.isFocused()) {
            if (key == 257 || key == 335) {
                save();
                return true;
            }
            if (key != 256) return edit.keyPressed(key, scan, mods) || true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private Component value(TextDisplayBlockEntity be, int r) {
        if (be == null) return Component.literal("-");
        return switch (r) {
            case 0 -> Component.translatable("gui.nuclearsq.text_display.mode." + be.mode());
            case 1 -> Component.translatable("gui.nuclearsq.text_display.source." + be.source());
            case 2 -> Component.translatable("color.minecraft." + DyeColor.byId(be.fg()).getName());
            case 3 -> be.bg() >= 16 ? Component.translatable("gui.nuclearsq.text_display.bg_screen")
                    : Component.translatable("color.minecraft." + DyeColor.byId(be.bg()).getName());
            case 4 -> Component.translatable("gui.nuclearsq.text_display.font." + be.font());
            default -> Component.literal((be.size() + 1) + " / " + TextDisplayBlockEntity.SIZES);
        };
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        TermKit.monitor(g, x - 4, y - 4, w + 8, h + 8);
        TextDisplayBlockEntity be = be();
        TermKit.title(g, font, title, x + 8, y + 7, w - 16);
        TermKit.rule(g, x + 8, y + 18, w - 16, TermKit.DIM);
        int hover = hit(mx, my, false, 0), fx = x + 8 + BW + 6, fw = w - 2 * (8 + BW + 6);
        for (int r = 0; r < TextDisplayMenu.ROWS; r++) {
            int ry = y + TOP + r * ROW_H;
            TermKit.button(g, font, x + 8, ry, BW, BH, Component.literal("<"), TermKit.GREEN, be != null, hover == r * 2, false);
            TermKit.button(g, font, x + w - 8 - BW, ry, BW, BH, Component.literal(">"), TermKit.GREEN, be != null, hover == r * 2 + 1, false);
            int color = TermKit.GREEN;
            if (be != null && r == 2) color = be.fgColor();
            if (be != null && r == 3) color = be.bg() >= 16 ? TermKit.GREEN : 0xFF000000 | DyeColor.byId(be.bg()).getTextColor();
            TermKit.field(g, font, fx, ry + 2, fw, Component.translatable("gui.nuclearsq.text_display.row." + r), value(be, r), color);
        }
        int ey = y + EDIT;
        TermKit.fill(g, x + 8, ey, x + w - 8 - 60, ey + 16, TermKit.FAINT);
        TermKit.fill(g, x + 9, ey + 1, x + w - 9 - 60, ey + 15, TermKit.SCREEN);
        TermKit.button(g, font, x + w - 8 - 56, ey, 56, 16, Component.translatable("gui.nuclearsq.text_display.save"), TermKit.GREEN,
                !edit.getValue().equals(sent), onSave(mx, my), false);
        TermKit.rule(g, x + 8, y + h - 15, w - 16, TermKit.FAINT);
        TermKit.fit(g, font, Component.translatable(be != null && be.source() == TextDisplayBlockEntity.SOURCE_NET
                ? "gui.nuclearsq.text_display.hint_net" : "gui.nuclearsq.text_display.hint"), x + 10, y + h - 12, w - 20, TermKit.DIM);
        TermKit.text(g, font, Component.translatable("gui.nuclearsq.text_display.lines"), x + 10, ey + 19, TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, w + 8, h + 8);
    }
}
