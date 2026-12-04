package com.sqc.nuclearsq.camera.client;

import java.util.List;
import java.util.Optional;

import com.sqc.nuclearsq.camera.CameraOpenPayload;
import com.sqc.nuclearsq.camera.MonitorSelectPayload;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

public class MonitorScreen extends Screen {
    private static final int W = 230, ROWS = 8, ROW_H = 14, H = 52 + ROWS * ROW_H;

    private final BlockPos pos;
    private final List<CameraOpenPayload.Entry> cameras;
    private int selected, scroll, left, top;

    public MonitorScreen(CameraOpenPayload msg) {
        super(Component.translatable("gui.nuclearsq.camera.monitor_title"));
        this.pos = msg.pos();
        this.cameras = msg.cameras();
        this.selected = msg.selected();
        if (selected >= ROWS) scroll = selected - ROWS + 1;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.camera." + key, args);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int rowY(int i) {
        return top + 28 + i * ROW_H;
    }

    private boolean overOff(double mx, double my) {
        return mx >= left + W - 70 && mx < left + W - 10 && my >= top + H - 20 && my < top + H - 6;
    }

    private void choose(int index) {
        selected = index;
        Optional<BlockPos> cam = index < 0 ? Optional.empty() : Optional.of(cameras.get(index).pos());
        PacketDistributor.sendToServer(new MonitorSelectPayload(pos, cam));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button == 0) {
            for (int i = 0; i < ROWS; i++) {
                int idx = scroll + i;
                if (idx < cameras.size() && mx >= left + 8 && mx < left + W - 8 && my >= rowY(i) && my < rowY(i) + ROW_H) {
                    choose(idx);
                    return true;
                }
            }
            if (overOff(mx, my)) {
                choose(-1);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Mth.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, cameras.size() - ROWS));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!cameras.isEmpty() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT || key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN)) {
            choose((selected + 1 + cameras.size()) % cameras.size());
            return true;
        }
        if (!cameras.isEmpty() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP)) {
            choose((Math.max(selected, 0) - 1 + cameras.size()) % cameras.size());
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        TermKit.monitor(g, left - 4, top - 4, W + 8, H + 8);
        TermKit.text(g, font, title, left + 8, top + 8, TermKit.GREEN);
        TermKit.right(g, font, t("count", cameras.size()), left + W - 8, top + 8, TermKit.MID);
        TermKit.rule(g, left + 8, top + 20, W - 16, TermKit.DIM);
        if (cameras.isEmpty()) TermKit.wrap(g, font, t("none_in_net"), left + 10, rowY(0) + 2, W - 20, 4, TermKit.AMBER);
        for (int i = 0; i < ROWS; i++) {
            int idx = scroll + i;
            if (idx >= cameras.size()) break;
            CameraOpenPayload.Entry e = cameras.get(idx);
            boolean hover = mx >= left + 8 && mx < left + W - 8 && my >= rowY(i) && my < rowY(i) + ROW_H;
            boolean on = idx == selected;
            if (on || hover) TermKit.fill(g, left + 8, rowY(i), left + W - 8, rowY(i) + ROW_H - 1, on ? TermKit.FAINT : 0x40FFFFFF & TermKit.FAINT);
            TermKit.fit(g, font, Component.literal((idx + 1) + "  " + e.name()), left + 12, rowY(i) + 3, W - 90, on ? TermKit.GREEN : TermKit.MID);
            BlockPos p = e.pos();
            TermKit.right(g, font, Component.literal(p.getX() + " " + p.getY() + " " + p.getZ()), left + W - 12, rowY(i) + 3, TermKit.DIM);
        }
        TermKit.prompt(g, font, left + 8, top + H - 17, t("monitor_hint"), TermKit.DIM);
        TermKit.button(g, font, left + W - 70, top + H - 20, 60, 14, t("off_button"), TermKit.AMBER, true, overOff(mx, my), selected < 0);
        TermKit.scanlines(g, left - 4, top - 4, W + 8, H + 8);
        super.render(g, mx, my, partial);
        TermKit.renderTip(g, font, mx, my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
    }
}
