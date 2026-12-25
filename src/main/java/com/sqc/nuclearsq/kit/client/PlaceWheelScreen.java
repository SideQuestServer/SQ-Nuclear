package com.sqc.nuclearsq.kit.client;

import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

public class PlaceWheelScreen extends Screen {
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/gui/place_wheel_icons.png");
    private static final String G = "gui.nuclearsq.place_wheel.";
    private static final int UP = 0, ROTATE = 1, RIGHT = 2, FORWARD = 3, DOWN = 4, BACK = 5, LEFT = 6, ANCHOR = 7, PLACE = 8, NONE = -1;
    private static final String[] KEYS = {"up", "rotate", "right", "forward", "down", "back", "left", "anchor", "place"};
    private static final int INNER = 30, RING = 34, OUTER = 100, ICON = 20, SRC = 40, TAP = 250, SHOW = 120, STEPS = 12;

    private final PlaceTool tool;
    private final long opened = Util.getMillis();
    private boolean used;
    private int idle;

    PlaceWheelScreen(PlaceTool tool) {
        super(Component.translatable("key.nuclearsq.kit_anchor"));
        this.tool = tool;
    }

    static boolean keyDown() {
        InputConstants.Key key = KitHologramClient.ANCHOR.getKey();
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        return key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= 0 && InputConstants.isKeyDown(window, key.getValue());
    }

    private int at(double mx, double my) {
        double x = mx - width / 2.0, y = my - height / 2.0, d = Math.sqrt(x * x + y * y);
        if (d <= INNER) return PLACE;
        if (d < RING) return NONE;
        return Math.floorMod((int) Math.floor(Math.toDegrees(Math.atan2(x, -y)) / 45 + 0.5), 8);
    }

    private void act(int id) {
        if (id == NONE || !tool.ready()) return;
        used = true;
        Direction look = minecraft.player.getDirection();
        switch (id) {
            case UP -> tool.move(Direction.UP);
            case DOWN -> tool.move(Direction.DOWN);
            case FORWARD -> tool.move(look);
            case BACK -> tool.move(look.getOpposite());
            case RIGHT -> tool.move(look.getClockWise());
            case LEFT -> tool.move(look.getCounterClockWise());
            case ROTATE -> tool.rotate(1);
            case ANCHOR -> tool.anchor(!tool.anchored());
            default -> tool.place();
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private void release(double mx, double my) {
        int id = at(mx, my);
        if (!used && id != PLACE) act(id);
        else if (!used && Util.getMillis() - opened < TAP) act(ANCHOR);
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (!keyDown()) {
            release(mx, my);
            return;
        }
        if (!used && Util.getMillis() - opened < SHOW) return;
        int hov = at(mx, my), cx = width / 2, cy = height / 2;
        for (int i = 0; i < 9; i++) {
            int color = TermKit.col(color(i));
            boolean on = i == hov, lit = i == ANCHOR && tool.anchored();
            double a = i == PLACE ? 0 : i * 45 - 21.5, b = i == PLACE ? 360 : i * 45 + 21.5;
            int r0 = i == PLACE ? 0 : RING, r1 = i == PLACE ? INNER : OUTER;
            slice(g, cx, cy, a, b, r0, r1, TermKit.SCREEN & 0x00FFFFFF | 0xA8000000);
            if (on || lit) slice(g, cx, cy, a, b, r0, r1, color & 0x00FFFFFF | (on ? 0x60000000 : 0x38000000));
            slice(g, cx, cy, a, b, r1 - (on ? 2 : 1), r1, on ? 0xFFFFFFFF : color);
            if (r0 > 0) slice(g, cx, cy, a, b, r0, r0 + 1, color);
        }
        for (int i = 0; i < 9; i++) {
            double t = Math.toRadians(i * 45);
            int x = i == PLACE ? cx : cx + (int) Math.round(Math.sin(t) * 69), y = i == PLACE ? cy : cy - (int) Math.round(Math.cos(t) * 69);
            g.blit(ICONS, x - ICON / 2, y - ICON / 2 - 5, ICON, ICON, i * SRC, 0, SRC, SRC, SRC * 9, SRC);
            label(g, Component.translatable(G + (i == ANCHOR && tool.anchored() ? "release" : KEYS[i])), x, y + 7, i == PLACE ? 50 : 52, i == hov ? 0xFFFFFFFF : TermKit.col(color(i)));
        }
        g.drawCenteredString(font, tool.name(), cx, cy - OUTER - 25, 0xFFFFFFFF);
        g.drawCenteredString(font, Component.translatable(G + "hint"), cx, cy - OUTER - 13, 0xFFC8CED6);
    }

    private int color(int id) {
        return id == PLACE ? tool.free() ? TermKit.GREEN : TermKit.RED : id == ROTATE || id == ANCHOR ? TermKit.AMBER : TermKit.CYAN;
    }

    private void label(GuiGraphics g, Component c, int x, int y, int max, int color) {
        float k = Math.min(1f, max / (float) font.width(c));
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - k) * 4, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, c, -font.width(c) / 2, 0, color);
        g.pose().popPose();
    }

    private static void slice(GuiGraphics g, int cx, int cy, double from, double to, float r0, float r1, int color) {
        VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        int n = (int) Math.ceil((to - from) / 45 * STEPS);
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(from + (to - from) * i / n), b = Math.toRadians(from + (to - from) * (i + 1) / n);
            float ax = (float) Math.sin(a), ay = (float) -Math.cos(a), bx = (float) Math.sin(b), by = (float) -Math.cos(b);
            out.addVertex(m, cx + ax * r1, cy + ay * r1, 0).setColor(color);
            out.addVertex(m, cx + ax * r0, cy + ay * r0, 0).setColor(color);
            out.addVertex(m, cx + bx * r0, cy + by * r0, 0).setColor(color);
            out.addVertex(m, cx + bx * r1, cy + by * r1, 0).setColor(color);
        }
        g.flush();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) act(at(mx, my));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (dy != 0 && tool.ready()) {
            used = true;
            tool.rotate(dy > 0 ? 1 : 3);
        }
        return true;
    }

    @Override
    public void tick() {
        idle = tool.ready() ? 0 : idle + 1;
        if (idle > 2) onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
