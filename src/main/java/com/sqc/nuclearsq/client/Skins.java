package com.sqc.nuclearsq.client;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearClientConfig.TerminalStyle;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.hub.client.BigInventoryScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class Skins {
    private Skins() {}

    public record Palette(int bg, int head, int edge, int card, int active, int track, int text, int white, int muted, int soft,
                          int gold, int blue, int green, int ink, int dim, int red, int violet, boolean light) {}

    public static final TerminalStyle[] ORDER = {TerminalStyle.MODERN, TerminalStyle.LAB, TerminalStyle.CONTROL_ROOM,
            TerminalStyle.CRT, TerminalStyle.CHERENKOV, TerminalStyle.WARNING, TerminalStyle.PINK, TerminalStyle.SCIFI, TerminalStyle.SIGNAL};

    private static final Palette DARK = p(0x202022, 0x19191B, 0x38383C, 0x2A2A2D, 0x30323C, 0x161618, 0xDDDDE0, 0xFFFFFF, 0x8E8E96, 0x6E6E76,
            0xE8A33D, 0xB4C2FF, 0x46C46A, 0x14171D, 0x4A4A50, 0xE05A5A, 0xA070D8, false);
    private static final Palette LAB = p(0xF2F5F7, 0xFFFFFF, 0xC3CCD4, 0xFFFFFF, 0xDDF1F4, 0xE3E9ED, 0x34414C, 0x17212A, 0x5E6C78, 0x71808C,
            0x0A7F93, 0x2B62B8, 0x1E8A48, 0xFFFFFF, 0xA3AEB8, 0xC23B3B, 0x7A48B8, true);
    private static final Palette CONTROL = p(0xCFCDB4, 0xDEDCC6, 0x8F9379, 0xE0DEC9, 0xB9CDB4, 0xBDBCA3, 0x33392E, 0x1C211A, 0x565C4C, 0x666B58,
            0xA3321F, 0x23577A, 0x2B6B35, 0xFFFFFF, 0x9A9C84, 0xB02A1C, 0x6A3E96, true);
    private static final Palette CRT = p(0x07120B, 0x0A1A10, 0x1E5232, 0x0B1C12, 0x123A22, 0x030A06, 0x7CF0A0, 0xC8FFD8, 0x4FB873, 0x3C8F59,
            0x5CFF92, 0x8FF5C8, 0x5CFF92, 0x03140A, 0x1E5232, 0xFF5A4E, 0x9C8CFF, false);
    private static final Palette CHERENKOV = p(0x0B1626, 0x081120, 0x1F4468, 0x10213A, 0x153C60, 0x060D18, 0xC6E4FA, 0xFFFFFF, 0x7FA6C6, 0x6388A8,
            0x35C8FF, 0x8DB4FF, 0x4DE0B0, 0x04121E, 0x35506C, 0xFF6B6B, 0xB08CFF, false);
    private static final Palette WARNING = p(0x1C1B17, 0x121210, 0x4A4532, 0x28261F, 0x3D3820, 0x100F0C, 0xE6E2D2, 0xFFFFFF, 0xA29C86, 0x857F6A,
            0xFFD21F, 0xFFB07A, 0x7FD05A, 0x14130F, 0x5A5440, 0xF0604A, 0xC48CE0, false);
    private static final Palette PINK = p(0xFBE4EE, 0xFFF3F8, 0xE3A5C2, 0xFFF1F7, 0xF9C3DA, 0xF1CFDE, 0x55283F, 0x34101F, 0x86536C, 0x96627C,
            0xC42A78, 0x5A4CB4, 0x23784A, 0xFFFFFF, 0xC795AD, 0xC4262E, 0x8E3FA8, true);
    private static final Palette SCIFI = p(0x0D0B1E, 0x151030, 0x3B2F78, 0x17133A, 0x2C1F66, 0x080614, 0xD9D4FF, 0xFFFFFF, 0x9088CC, 0x7067AC,
            0x1FF2D8, 0xFF5AD0, 0x59F58C, 0x061512, 0x463C80, 0xFF5470, 0xA878FF, false);
    private static final Palette SIGNAL = p(0x0B0B0B, 0x000000, 0x8A7200, 0x161614, 0x4A3E00, 0x000000, 0xFFE04A, 0xFFF6C0, 0xBCA233, 0x98842C,
            0xFFD500, 0xFF9A1F, 0x9BE03A, 0x0A0A00, 0x5E5210, 0xFF4A2E, 0xE0E0E0, false);

    private static final Palette PLAIN = p(0xC6C6C6, 0xB8B8B8, 0x555555, 0xD6D6D6, 0xEDEDED, 0xA6A6A6, 0x303030, 0x101010, 0x404040, 0x4A4A4A,
            0x2F4E8C, 0x5A3F8C, 0x1C5E2A, 0xFFFFFF, 0x8B8B8B, 0x9C1F1F, 0x6A3A9A, true);

    private static Palette p(int bg, int head, int edge, int card, int active, int track, int text, int white, int muted, int soft,
                             int gold, int blue, int green, int ink, int dim, int red, int violet, boolean light) {
        int a = 0xFF000000;
        return new Palette(a | bg, a | head, a | edge, a | card, a | active, a | track, a | text, a | white, a | muted, a | soft,
                a | gold, a | blue, a | green, a | ink, a | dim, a | red, a | violet, light);
    }

    public static Palette palette(TerminalStyle s) {
        return switch (s) {
            case MODERN -> DARK;
            case LAB -> LAB;
            case CONTROL_ROOM -> CONTROL;
            case CRT -> CRT;
            case CHERENKOV -> CHERENKOV;
            case WARNING -> WARNING;
            case PINK -> PINK;
            case SCIFI -> SCIFI;
            case SIGNAL -> SIGNAL;
        };
    }

    public static Palette now() {
        return NuclearClientConfig.skins() ? palette(NuclearClientConfig.style()) : PLAIN;
    }

    public static Component name(TerminalStyle s) {
        return Component.translatable("gui.nuclearsq.skin." + s.name().toLowerCase(java.util.Locale.ROOT));
    }

    public static void back(GuiGraphics g, int x, int y, int w, int h) {
        if (NuclearClientConfig.style() == TerminalStyle.SIGNAL) stripes(g, x, y, w, h);
        if (NuclearClientConfig.style() != TerminalStyle.SCIFI) return;
        int cyan = SCIFI.gold(), pink = SCIFI.blue();
        for (int i = 1; i < 5; i++) g.renderOutline(x - i, y - i, w + 2 * i, h + 2 * i, (0x38 - i * 11) << 24 | cyan & 0xFFFFFF);
        for (int k = 0; k < 4; k++) {
            boolean right = (k & 1) == 1, low = k > 1;
            int cx = right ? x + w - 20 : x - 2, cy = low ? y + h : y - 2, vx = right ? x + w : x - 2, vy = low ? y + h - 20 : y - 2, c = right == low ? cyan : pink;
            g.fill(cx, cy, cx + 22, cy + 2, c);
            g.fill(vx, vy, vx + 2, vy + 22, c);
        }
    }

    private static void stripes(GuiGraphics g, int x, int y, int w, int h) {
        for (int top : new int[] {y - 6, y + h}) {
            g.fill(x, top, x + w, top + 6, 0xFF000000);
            for (int j = 0; j < 6; j++) for (int i = -j; i < w; i += 16) g.fill(Math.max(x, x + i), top + j, Math.min(x + w, x + i + 8), top + j + 1, SIGNAL.gold());
        }
        g.fill(x - 1, y - 6, x, y + h + 6, SIGNAL.gold());
        g.fill(x + w, y - 6, x + w + 1, y + h + 6, SIGNAL.gold());
    }

    private static final int W = 124, ROW = 14, ROWS = ORDER.length + 1;
    private static Screen owner;
    private static int px, py;

    public static void toggle(int xRight, int y) {
        Screen s = Minecraft.getInstance().screen;
        click();
        if (owner == s) {
            owner = null;
            return;
        }
        owner = s;
        px = Math.max(2, xRight - W);
        py = Math.max(2, Math.min(y, s == null ? y : s.height - ROW * ROWS - 7));
    }

    public static boolean open() {
        return owner != null && owner == Minecraft.getInstance().screen;
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private static int row(double mx, double my) {
        if (mx < px || mx >= px + W || my < py + 2) return -1;
        int r = (int) (my - py - 2) / ROW;
        return r < ORDER.length ? r : my >= py + 5 + ROW * ORDER.length && my < py + 5 + ROW * ROWS ? ORDER.length : -1;
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post e) {
        if (!open()) return;
        GuiGraphics g = e.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        Palette p = now();
        int h = ROW * ROWS + 7, hover = row(e.getMouseX(), e.getMouseY());
        g.pose().pushPose();
        g.pose().translate(0, 0, 600);
        g.fill(px, py, px + W, py + h, p.gold());
        g.fill(px + 1, py + 1, px + W - 1, py + h - 1, p.bg());
        for (int i = 0; i < ORDER.length; i++) {
            Palette q = palette(ORDER[i]);
            int y = py + 2 + i * ROW;
            boolean on = ORDER[i] == NuclearClientConfig.style();
            if (i == hover || on) g.fill(px + 2, y, px + W - 2, y + ROW, p.active());
            g.fill(px + 5, y + 2, px + 25, y + ROW - 2, q.edge());
            g.fill(px + 6, y + 3, px + 15, y + ROW - 3, q.bg());
            g.fill(px + 15, y + 3, px + 24, y + ROW - 3, q.gold());
            g.drawString(font, name(ORDER[i]), px + 30, y + 3, on ? p.gold() : i == hover ? p.white() : p.text(), false);
        }
        int y = py + 5 + ORDER.length * ROW;
        boolean on = NuclearClientConfig.largeInventory(), hot = hover == ORDER.length;
        g.fill(px + 5, y - 2, px + W - 5, y - 1, p.edge());
        if (hot) g.fill(px + 2, y, px + W - 2, y + ROW, p.active());
        g.fill(px + 10, y + 2, px + 20, y + 12, on ? p.gold() : p.edge());
        g.fill(px + 11, y + 3, px + 19, y + 11, p.track());
        if (on) g.fill(px + 13, y + 5, px + 17, y + 9, p.gold());
        g.drawString(font, Component.translatable("gui.nuclearsq.skin.inventory"), px + 30, y + 3, hot ? p.white() : p.text(), false);
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!open()) return;
        int r = row(e.getMouseX(), e.getMouseY());
        e.setCanceled(true);
        owner = null;
        if (r < 0) return;
        click();
        if (r < ORDER.length) NuclearClientConfig.setStyle(ORDER[r]);
        else {
            NuclearClientConfig.setLargeInventory(!NuclearClientConfig.largeInventory());
            if (e.getScreen() instanceof BigInventoryScreen || e.getScreen() instanceof InventoryScreen) Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player));
        }
    }

    @SubscribeEvent
    public static void onClose(ScreenEvent.Closing e) {
        owner = null;
    }
}
