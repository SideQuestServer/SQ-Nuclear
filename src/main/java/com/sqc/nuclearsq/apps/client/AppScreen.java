package com.sqc.nuclearsq.apps.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class AppScreen extends Screen {
    protected float scale = 1f;

    protected AppScreen(Component title) {
        super(title);
    }

    protected void draw(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
    }

    protected boolean clicked(double mx, double my, int button) {
        return super.mouseClicked(mx, my, button);
    }

    protected boolean scrolled(double mx, double my, double sx, double sy) {
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private double sc(double v) {
        return v / scale;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1f);
        draw(g, (int) sc(mx), (int) sc(my), pt);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return clicked(sc(mx), sc(my), button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return super.mouseReleased(sc(mx), sc(my), button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return super.mouseDragged(sc(mx), sc(my), button, sc(dx), sc(dy));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return scrolled(sc(mx), sc(my), sx, sy);
    }

    @Override
    public void mouseMoved(double mx, double my) {
        super.mouseMoved(sc(mx), sc(my));
    }
}
