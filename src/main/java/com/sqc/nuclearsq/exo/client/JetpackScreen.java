package com.sqc.nuclearsq.exo.client;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.exo.ExoJetpack;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class JetpackScreen extends Screen {
    private static final int W = 260, H = 196, IN = W - 16, PRESET_Y = 28, BLOCK_Y = 54, BLOCK_H = 70, GRAPH_H = 32, SLIDER_Y = 49, SLIDER_H = 13;
    private static final double MAX = 0.6;
    private static final int[] PRESETS = {0, ExoJetpack.NORMAL, 100};
    private static final String[] NAMES = {"climb", "steer"};

    private final int[] value = {NuclearClientConfig.jetpackClimb(), NuclearClientConfig.jetpackSteer()};
    private int drag = -1;

    public JetpackScreen() {
        super(t("title"));
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.jetpack." + key, args);
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int preset(double mx, double my) {
        return over(mx, my, left() + 8, top() + PRESET_Y, IN, 16) ? Math.min(2, (int) ((mx - left() - 8) * 3 / IN)) : -1;
    }

    private int slider(double mx, double my) {
        for (int i = 0; i < 2; i++) if (over(mx, my, left() + 8, top() + BLOCK_Y + i * BLOCK_H + SLIDER_Y - 2, IN, SLIDER_H + 4)) return i;
        return -1;
    }

    private void drag(double mx) {
        value[drag] = Mth.clamp((int) Math.round((mx - left() - 13) * 20 / (IN - 10)) * 5, 0, 100);
    }

    private void save() {
        NuclearClientConfig.setJetpack(value[0], value[1]);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (TermKit.styleClick(mx, my)) return true;
        int p = preset(mx, my);
        if (p >= 0) {
            value[0] = value[1] = PRESETS[p];
            save();
            return true;
        }
        drag = slider(mx, my);
        if (drag < 0) return super.mouseClicked(mx, my, button);
        drag(mx);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag < 0) return super.mouseDragged(mx, my, button, dx, dy);
        drag(mx);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag < 0) return super.mouseReleased(mx, my, button);
        drag = -1;
        save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int i = slider(mx, my);
        if (i < 0 || sy == 0) return super.mouseScrolled(mx, my, sx, sy);
        value[i] = Mth.clamp(value[i] + (sy > 0 ? 5 : -5), 0, 100);
        save();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!ExoJetpackClient.SETTINGS_KEY.matches(key, scan)) return super.keyPressed(key, scan, mods);
        onClose();
        return true;
    }

    @Override
    public void removed() {
        if (drag >= 0) save();
    }

    private void graph(GuiGraphics g, int x, int y, int i) {
        TermKit.frame(g, font, x, y, IN, GRAPH_H, null, TermKit.DIM);
        int n = 40, base = y + GRAPH_H - 4, h = GRAPH_H - 8, px = x + 4, py = base;
        double v = 0;
        for (int k = 1; k <= n; k++) {
            double to = k <= n / 2 ? MAX : 0;
            v = i == 0 ? ExoJetpack.climb(v, to, value[0]) : ExoJetpack.steer(v, to, value[1]);
            int nx = x + 4 + k * (IN - 9) / n, ny = base - (int) Math.round(h * v / MAX);
            TermKit.line(g, px, py, nx, ny, TermKit.CYAN);
            px = nx;
            py = ny;
        }
        TermKit.tip(x, y, IN, GRAPH_H, t("graph"), t("graph." + NAMES[i]));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        int x = left(), y = top();
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.title(g, font, title, x + 8, y + 7, IN);
        int now = -1;
        for (int i = 0; i < 3; i++) if (value[0] == PRESETS[i] && value[1] == PRESETS[i]) now = i;
        TermKit.segments(g, font, x + 8, y + PRESET_Y, IN, 16, new Component[] {t("soft"), t("normal"), t("direct")}, now, TermKit.GREEN, preset(mx, my));
        for (int i = 0; i < 2; i++) {
            int by = y + BLOCK_Y + i * BLOCK_H;
            TermKit.fit(g, font, t(NAMES[i]), x + 8, by, IN - 36, TermKit.GREEN);
            TermKit.right(g, font, Component.literal(value[i] + " %"), x + 8 + IN, by, TermKit.AMBER);
            graph(g, x + 8, by + 12, i);
            TermKit.slider(g, font, x + 8, by + SLIDER_Y, IN, SLIDER_H, 20, value[i] / 100f, Component.empty());
            TermKit.tip(x + 8, by + SLIDER_Y - 2, IN, SLIDER_H + 4, t(NAMES[i]), t(NAMES[i] + ".tip"));
        }
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        TermKit.renderTip(g, font, mx, my);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
