package com.sqc.nuclearsq.camera.client;

import com.sqc.nuclearsq.camera.CameraBlockEntity;
import com.sqc.nuclearsq.camera.CameraConfig;
import com.sqc.nuclearsq.camera.CameraSetPayload;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

public class CameraScreen extends Screen {
    private static final int W = 400, H = 172, SX = 10, SW = 210, SH = 12, PX = 230, PY = 44, PW = 160, PH = 90;
    private static final int[] MIN = {CameraBlockEntity.MIN_YAW, CameraBlockEntity.MIN_PITCH, CameraBlockEntity.MIN_FOV};
    private static final int[] MAX = {CameraBlockEntity.MAX_YAW, CameraBlockEntity.MAX_PITCH, CameraBlockEntity.MAX_FOV};
    private static final String[] KEYS = {"yaw", "pitch", "zoom"};

    private final BlockPos pos;
    private final int[] values = new int[3];
    private boolean sweep, dirty;
    private int drag = -1, left, top;
    private EditBox name;

    public CameraScreen(BlockPos pos) {
        super(Component.translatable("gui.nuclearsq.camera.title"));
        this.pos = pos;
    }

    private CameraBlockEntity camera() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof CameraBlockEntity c ? c : null;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.camera." + key, args);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        CameraBlockEntity c = camera();
        String initial = "";
        if (c != null && name == null) {
            values[0] = c.yaw();
            values[1] = c.pitch();
            values[2] = c.fov();
            sweep = c.sweep();
            initial = c.name();
        } else if (name != null) {
            initial = name.getValue();
        }
        name = new EditBox(font, left + 60, top + 44, PX - 70, 14, t("name"));
        name.setMaxLength(CameraBlockEntity.MAX_NAME);
        name.setValue(initial);
        name.setResponder(s -> dirty = true);
        addRenderableWidget(name);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int sliderY(int i) {
        return top + 74 + i * 26;
    }

    private boolean overSweep(double mx, double my) {
        return mx >= left + SX && mx < left + SX + 100 && my >= top + H - 22 && my < top + H - 8;
    }

    private void setFromMouse(int i, double mx) {
        float f = Mth.clamp((float) ((mx - left - SX - 5) / (SW - 10)), 0f, 1f);
        if (i == 2) f = 1f - f;
        int v = Math.round(MIN[i] + f * (MAX[i] - MIN[i]));
        if (v != values[i]) {
            values[i] = v;
            dirty = true;
            preview();
        }
    }

    private void preview() {
        CameraBlockEntity c = camera();
        if (c != null) c.apply(c.name(), values[0], values[1], values[2], sweep);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button == 0) {
            for (int i = 0; i < 3; i++)
                if (mx >= left + SX && mx < left + SX + SW && my >= sliderY(i) - 2 && my < sliderY(i) + SH + 2) {
                    drag = i;
                    setFromMouse(i, mx);
                    return true;
                }
            if (overSweep(mx, my)) {
                sweep = !sweep;
                dirty = true;
                preview();
                send();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag >= 0) {
            setFromMouse(drag, mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag >= 0) {
            drag = -1;
            send();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    private void send() {
        if (!dirty) return;
        dirty = false;
        PacketDistributor.sendToServer(new CameraSetPayload(pos, name.getValue(), values[0], values[1], values[2], sweep));
    }

    @Override
    public void removed() {
        send();
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        CameraBlockEntity c = camera();
        TermKit.monitor(g, left - 4, top - 4, W + 8, H + 8);
        TermKit.text(g, font, title, left + 8, top + 8, TermKit.GREEN);
        TermKit.rule(g, left + 8, top + 20, W - 16, TermKit.DIM);
        boolean on = c != null && c.powered();
        TermKit.text(g, font, t(on ? "live" : "no_power"), left + 10, top + 27, on ? TermKit.GREEN : TermKit.RED);
        TermKit.text(g, font, t("name"), left + 10, top + 47, TermKit.MID);
        for (int i = 0; i < 3; i++) {
            TermKit.text(g, font, t(KEYS[i]), left + SX, sliderY(i) - 11, TermKit.MID);
            float f = (values[i] - MIN[i]) / (float) (MAX[i] - MIN[i]);
            Component v = Component.literal(values[i] + "°");
            if (i == 2) {
                f = 1f - f;
                v = Component.literal(String.format(java.util.Locale.ROOT, "%.1fx", Math.tan(Math.toRadians(35)) / Math.tan(Math.toRadians(values[i] / 2.0))));
            }
            TermKit.slider(g, font, left + SX, sliderY(i), SW, SH, 12, f, v);
        }
        CameraFeed feed = on && CameraConfig.enabled() ? CameraFeeds.request(pos, 0, CameraConfig.height()) : null;
        g.fill(left + PX - 1, top + PY - 1, left + PX + PW + 1, top + PY + PH + 1, 0xFF0A0F0A);
        if (feed != null && feed.hasFrame()) {
            g.blit(feed.location, left + PX, top + PY, PW, PH, 0f, PH, PW, -PH, PW, PH);
            if (feed.progress() < 1f) TermKit.text(g, font, t("loading", Math.round(feed.progress() * 100)), left + PX + 4, top + PY + 4, TermKit.AMBER);
        } else {
            Component msg = !on ? t("off") : CameraConfig.enabled() ? t("connecting") : t("no_signal");
            TermKit.text(g, font, msg, left + PX + (PW - font.width(msg)) / 2, top + PY + PH / 2 - 4, TermKit.DIM);
        }
        TermKit.button(g, font, left + SX, top + H - 22, 100, 14, t(sweep ? "sweep_on" : "sweep_off"), sweep ? TermKit.AMBER : TermKit.GREEN, true,
                overSweep(mx, my), sweep);
        TermKit.prompt(g, font, left + 118, top + H - 19, t("hint"), TermKit.DIM);
        super.render(g, mx, my, partial);
        TermKit.scanlines(g, left - 4, top - 4, W + 8, H + 8);
        TermKit.renderTip(g, font, mx, my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
    }
}
