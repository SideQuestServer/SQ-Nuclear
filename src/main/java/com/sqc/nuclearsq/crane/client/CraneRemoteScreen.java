package com.sqc.nuclearsq.crane.client;

import java.util.UUID;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.crane.CraneControlPayload;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

public class CraneRemoteScreen extends Screen {
    private static final int W = 232, H = 196, BW = 100, BH = 20;
    private static final int[][] BUTTONS = {{CraneEndBlockEntity.BRIDGE, -1}, {CraneEndBlockEntity.BRIDGE, 1}, {CraneEndBlockEntity.TROLLEY, -1},
            {CraneEndBlockEntity.TROLLEY, 1}, {CraneEndBlockEntity.HOOK, -1}, {CraneEndBlockEntity.HOOK, 1}};
    private static final int[] KEYS = {GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_F};

    private final UUID id;
    private int heldAxis = -1, heldDir, ticks;
    private int left, top;

    public CraneRemoteScreen(UUID id) {
        super(Component.translatable("gui.nuclearsq.crane.title"));
        this.id = id;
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

    private CraneEndBlockEntity crane() {
        return minecraft == null || minecraft.level == null ? null : CraneEndBlockEntity.find(minecraft.level, id);
    }

    private static void send(UUID id, int axis, int dir) {
        PacketDistributor.sendToServer(new CraneControlPayload(id, axis, dir));
    }

    private void hold(int axis, int dir) {
        heldAxis = axis;
        heldDir = dir;
        ticks = 0;
        send(id, axis, dir);
    }

    private void release() {
        if (heldAxis >= 0) send(id, heldAxis, 0);
        heldAxis = -1;
    }

    @Override
    public void tick() {
        super.tick();
        if (heldAxis >= 0 && ++ticks % 5 == 0) send(id, heldAxis, heldDir);
    }

    @Override
    public void removed() {
        release();
        super.removed();
    }

    private int bx(int i) {
        return left + 12 + (i % 2) * (BW + 8);
    }

    private int by(int i) {
        return top + 92 + (i / 2) * (BH + 4);
    }

    private boolean grabHover(double mx, double my) {
        return mx >= left + 12 && mx < left + 12 + 2 * BW + 8 && my >= by(6) && my < by(6) + BH;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = 0; i < BUTTONS.length; i++)
                if (mx >= bx(i) && mx < bx(i) + BW && my >= by(i) && my < by(i) + BH) {
                    hold(BUTTONS[i][0], BUTTONS[i][1]);
                    return true;
                }
            if (grabHover(mx, my)) {
                send(id, CraneEndBlockEntity.GRAB, 1);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) release();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        for (int i = 0; i < KEYS.length; i++)
            if (key == KEYS[i]) {
                if (heldAxis != BUTTONS[i][0] || heldDir != BUTTONS[i][1]) hold(BUTTONS[i][0], BUTTONS[i][1]);
                return true;
            }
        if (key == GLFW.GLFW_KEY_G || key == GLFW.GLFW_KEY_SPACE) {
            send(id, CraneEndBlockEntity.GRAB, 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        for (int i = 0; i < KEYS.length; i++) if (key == KEYS[i] && heldAxis == BUTTONS[i][0] && heldDir == BUTTONS[i][1]) release();
        return super.keyReleased(key, scan, mods);
    }

    private static String dirKey(net.minecraft.core.Direction d) {
        return "gui.nuclearsq.crane.dir." + d.getName();
    }

    private Component label(int i, CraneEndBlockEntity c) {
        int axis = BUTTONS[i][0], dir = BUTTONS[i][1];
        String k = switch (axis) {
            case CraneEndBlockEntity.BRIDGE -> "gui.nuclearsq.crane.bridge";
            case CraneEndBlockEntity.TROLLEY -> "gui.nuclearsq.crane.trolley";
            default -> dir < 0 ? "gui.nuclearsq.crane.hook_up" : "gui.nuclearsq.crane.hook_down";
        };
        if (axis == CraneEndBlockEntity.HOOK || c == null) return Component.translatable(k, "");
        net.minecraft.core.Direction d = axis == CraneEndBlockEntity.BRIDGE ? c.railDir() : c.spanDir();
        return Component.translatable(k, Component.translatable(dirKey(dir > 0 ? d : d.getOpposite())));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.fill(left, top, left + W, top + H, 0xE0202428);
        g.fill(left, top, left + W, top + 16, 0xFFD99A00);
        g.drawCenteredString(font, title, left + W / 2, top + 4, 0xFF1A1A1A);
        CraneEndBlockEntity c = crane();
        int y = top + 22;
        if (c == null) {
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.not_found"), left + 10, y, 0xFFFF6060, false);
        } else {
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.span", c.span()), left + 10, y, 0xFFE0E0E0, false);
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.pos", c.trolley(), c.span() - 1, c.depth(), CraneEndBlockEntity.MAX_DEPTH), left + 10, y + 11,
                    0xFFE0E0E0, false);
            BlockState top = c.load().isEmpty() ? null : c.load().get(0);
            Component load = top == null ? Component.translatable("gui.nuclearsq.crane.load.none")
                    : Component.translatable("gui.nuclearsq.crane.load.some", c.load().size(), top.getBlock().getName());
            g.drawString(font, load, left + 10, y + 22, 0xFFE0E0E0, false);
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.energy", c.stored(), CraneEndBlockEntity.BUFFER), left + 10, y + 33, 0xFFE0E0E0, false);
            String p = c.problem();
            g.drawString(font, Component.translatable(p.isEmpty() ? "gui.nuclearsq.crane.problem.ok" : "gui.nuclearsq.crane.problem." + p), left + 10, y + 44,
                    p.isEmpty() ? 0xFF7CD67C : 0xFFFFA040, false);
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            boolean on = heldAxis == BUTTONS[i][0] && heldDir == BUTTONS[i][1];
            boolean hover = mx >= bx(i) && mx < bx(i) + BW && my >= by(i) && my < by(i) + BH;
            g.fill(bx(i), by(i), bx(i) + BW, by(i) + BH, on ? 0xFFD99A00 : hover ? 0xFF5A6068 : 0xFF3A3F45);
            g.drawCenteredString(font, label(i, c), bx(i) + BW / 2, by(i) + 6, on ? 0xFF1A1A1A : 0xFFFFFFFF);
        }
        boolean gh = grabHover(mx, my);
        g.fill(left + 12, by(6), left + 12 + 2 * BW + 8, by(6) + BH, gh ? 0xFF8A2A2A : 0xFF6A1E1E);
        Component grab = Component.translatable(c != null && !c.load().isEmpty() ? "gui.nuclearsq.crane.release" : "gui.nuclearsq.crane.grab");
        g.drawCenteredString(font, grab, left + W / 2, by(6) + 6, 0xFFFFFFFF);
        g.drawCenteredString(font, Component.translatable("gui.nuclearsq.crane.keys"), left + W / 2, top + H - 12, 0xFF9AA0A8);
    }
}
