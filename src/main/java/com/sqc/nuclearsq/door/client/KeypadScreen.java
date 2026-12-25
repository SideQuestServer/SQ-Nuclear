package com.sqc.nuclearsq.door.client;

import org.lwjgl.glfw.GLFW;

import com.sqc.nuclearsq.machine.client.TermScreen;
import com.sqc.nuclearsq.door.KeypadBlockEntity;
import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.client.AccessScreen;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class KeypadScreen extends TermScreen<DeviceMenu> {
    private static final int W = 160, H = 214, KW = 40, KH = 22, KG = 6, KX = 14, KY = 52;
    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK"};
    private static final int[] TIME_STEPS = {-10, -1, 1, 10};

    private String typed = "";
    private boolean settings, fresh;
    private int lastResult = 0, seen = 0;

    public KeypadScreen(DeviceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = H;
        this.titleLabelY = -100;
        this.inventoryLabelY = -100;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.keypad." + key, args);
    }

    private boolean flag(int f) {
        return (menu.u(0) & f) != 0;
    }

    private boolean setting() {
        return !flag(KeypadBlockEntity.FLAG_CODE) || settings;
    }

    private boolean choice() {
        return !flag(KeypadBlockEntity.FLAG_CODE) && flag(KeypadBlockEntity.FLAG_PIN) && !fresh;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int keyAt(double mx, double my) {
        for (int i = 0; i < KEYS.length; i++) {
            if (in(mx, my, leftPos + KX + (i % 3) * (KW + KG), topPos + KY + (i / 3) * (KH + KG), KW, KH)) return i;
        }
        return -1;
    }

    private void send(int action, int value) {
        seen = -1;
        PacketDistributor.sendToServer(new DeviceControlPayload(action, value));
    }

    private void press(String k) {
        if (k.equals("C")) typed = "";
        else if (k.equals("OK")) submit();
        else if (typed.length() < KeypadBlockEntity.MAX_LEN) typed += k;
    }

    private void submit() {
        if (typed.length() >= KeypadBlockEntity.MIN_LEN) send(setting() ? DeviceControlPayload.KEYPAD_SET : DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode(typed));
        else lastResult = KeypadBlockEntity.R_LENGTH;
        typed = "";
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button != 0) return super.mouseClicked(mx, my, button);
        int x = leftPos, y = topPos;
        if (choice()) {
            if (in(mx, my, x + 14, y + 80, W - 28, 18)) send(DeviceControlPayload.KEYPAD_SAME, 0);
            else if (in(mx, my, x + 14, y + 104, W - 28, 18)) fresh = true;
            return true;
        }
        if (flag(KeypadBlockEntity.FLAG_LOGIN) && flag(KeypadBlockEntity.FLAG_CODE) && in(mx, my, x + W - 36, y + 6, 28, 11)) {
            settings = !settings;
            typed = "";
            return true;
        }
        int k = keyAt(mx, my);
        if (k >= 0) {
            press(KEYS[k]);
            return true;
        }
        if (setting() && flag(KeypadBlockEntity.FLAG_LOGIN)) {
            for (int i = 0; i < TIME_STEPS.length; i++) {
                if (in(mx, my, x + 14 + i * 30 + (i > 1 ? 24 : 0), y + 164, 24, 12)) {
                    send(DeviceControlPayload.KEYPAD_TIME, menu.u(1) + TIME_STEPS[i]);
                    return true;
                }
            }
            if (in(mx, my, x + 14, y + 182, 60, 12) && flag(KeypadBlockEntity.FLAG_PIN)) {
                send(DeviceControlPayload.KEYPAD_SAME, 0);
                return true;
            }
            if (in(mx, my, x + W - 58, y + 182, 44, 12)) {
                AccessScreen.request(menu.pos);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!choice()) {
            if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
                press(String.valueOf(key - GLFW.GLFW_KEY_0));
                return true;
            }
            if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
                press(String.valueOf(key - GLFW.GLFW_KEY_KP_0));
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                submit();
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!flag(KeypadBlockEntity.FLAG_LOGIN)) settings = false;
        int r = menu.u(4);
        if (r == seen) return;
        seen = r;
        if (r == KeypadBlockEntity.R_SAVED) settings = false;
        lastResult = r;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        boolean open = flag(KeypadBlockEntity.FLAG_OPEN), blocked = flag(KeypadBlockEntity.FLAG_BLOCKED), edit = flag(KeypadBlockEntity.FLAG_LOGIN);
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.text(g, font, title, x + 8, y + 8, TermKit.GREEN);
        if (edit && flag(KeypadBlockEntity.FLAG_CODE))
            TermKit.button(g, font, x + W - 36, y + 6, 28, 11, t("set"), TermKit.CYAN, true, in(mx, my, x + W - 36, y + 6, 28, 11), settings);
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);
        if (choice()) {
            TermKit.text(g, font, t("setup"), x + 14, y + 30, TermKit.MID);
            TermKit.text(g, font, t("setup_have"), x + 14, y + 44, TermKit.DIM);
            TermKit.button(g, font, x + 14, y + 80, W - 28, 18, t("same_pin"), TermKit.GREEN, true, in(mx, my, x + 14, y + 80, W - 28, 18), false);
            TermKit.button(g, font, x + 14, y + 104, W - 28, 18, t("new_pin"), TermKit.CYAN, true, in(mx, my, x + 14, y + 104, W - 28, 18), false);
            TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
            return;
        }
        TermKit.text(g, font, setting() ? t(flag(KeypadBlockEntity.FLAG_CODE) ? "change" : "setup") : open ? t("open", menu.u(5)) : blocked ? t("blocked", menu.u(2)) : t("enter"),
                x + 14, y + 26, open ? TermKit.GREEN : blocked ? TermKit.AMBER : setting() ? TermKit.CYAN : TermKit.MID);
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < KeypadBlockEntity.MAX_LEN; i++) shown.append(i < typed.length() ? (setting() ? typed.charAt(i) : '*') : '_').append(' ');
        TermKit.text(g, font, Component.literal(shown.toString().trim()), x + 14, y + 38, TermKit.GREEN);
        for (int i = 0; i < KEYS.length; i++) {
            int kx = x + KX + (i % 3) * (KW + KG), ky = y + KY + (i / 3) * (KH + KG);
            int c = KEYS[i].equals("C") ? TermKit.RED : TermKit.GREEN;
            TermKit.button(g, font, kx, ky, KW, KH, Component.literal(KEYS[i]), c, !blocked || setting(), in(mx, my, kx, ky, KW, KH), KEYS[i].equals("OK"));
        }
        if (setting() && edit) {
            TermKit.text(g, font, t("duration", menu.u(1)), x + 14, y + 154, TermKit.MID);
            String[] lbl = {"-10", "-1", "+1", "+10"};
            for (int i = 0; i < TIME_STEPS.length; i++) {
                int bx = x + 14 + i * 30 + (i > 1 ? 24 : 0);
                TermKit.button(g, font, bx, y + 164, 24, 12, Component.literal(lbl[i]), TermKit.CYAN, true, in(mx, my, bx, y + 164, 24, 12), false);
            }
            TermKit.text(g, font, Component.literal(menu.u(1) + " s"), x + 72, y + 166, TermKit.GREEN);
            if (flag(KeypadBlockEntity.FLAG_PIN))
                TermKit.button(g, font, x + 14, y + 182, 60, 12, t("same_pin"), TermKit.GREEN, true, in(mx, my, x + 14, y + 182, 60, 12), false);
            TermKit.button(g, font, x + W - 58, y + 182, 44, 12, Component.translatable("gui.nuclearsq.access.button"), TermKit.CYAN, true, in(mx, my, x + W - 58, y + 182, 44, 12), false);
        } else {
            TermKit.text(g, font, t("tries", menu.u(3)), x + 14, y + 158, TermKit.DIM);
        }
        if (lastResult > 0) {
            int r = lastResult;
            int c = r == KeypadBlockEntity.R_OPEN || r == KeypadBlockEntity.R_SAVED || r == KeypadBlockEntity.R_TIME ? TermKit.GREEN
                    : r == KeypadBlockEntity.R_WRONG || r == KeypadBlockEntity.R_RIGHTS ? TermKit.RED : TermKit.AMBER;
            TermKit.prompt(g, font, x + 8, y + H - 12, t("result." + r), c);
        } else {
            TermKit.prompt(g, font, x + 8, y + H - 12, t(setting() ? "hint_set" : "hint"), TermKit.DIM);
        }
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
    }
}
