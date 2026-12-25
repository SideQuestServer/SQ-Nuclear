package com.sqc.nuclearsq.hub.client;

import java.util.List;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.client.FitScale;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class SkinScreen extends Screen implements FitScale.Sized {
    protected final Ui ui = new Ui();
    private final int w, h;
    protected int x, y;

    protected SkinScreen(Component title, int w, int h) {
        super(title);
        this.w = w;
        this.h = h;
    }

    protected abstract void draw();

    protected abstract List<TextArea> areas();

    @Override
    public int needW() {
        return w;
    }

    @Override
    public int needH() {
        return h;
    }

    @Override
    public int percent() {
        return NuclearClientConfig.hubScale();
    }

    protected void step(int dir) {
        NuclearClientConfig.stepHubScale(dir);
        minecraft.resizeDisplay();
    }

    protected Runnable focus() {
        return this::blur;
    }

    protected void blur() {
        for (TextArea a : areas()) a.focused = false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderTransparentBackground(g);
        x = (width - w) / 2;
        y = (height - h) / 2;
        ui.begin(g, mx, my);
        draw();
        ui.scan(x, y, w, h);
        ui.end();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        blur();
        return ui.press(mx, my);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return ui.drag(my);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        ui.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        return ui.wheel(mx, my, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256) {
            onClose();
            return true;
        }
        for (TextArea a : areas()) if (a.key(key)) return true;
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        for (TextArea a : areas()) if (a.type(c)) return true;
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
