package com.sqc.nuclearsq.portal.client;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.portal.PortalBlockEntity;
import com.sqc.nuclearsq.portal.PortalBookPayload;
import com.sqc.nuclearsq.portal.PortalDialPayload;
import com.sqc.nuclearsq.portal.PortalNetwork;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

public class PortalDialScreen extends Screen {
    private static final ResourceLocation SYM = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/portal_symbols_sqc.png");
    private static final int W = 364, LW = 236, H = 274, PX = 242, PW = 112, LIST_Y = 84, ROW = 14, KEY = 22, GRID_X = 41, GRID_Y = 80, SLOT_Y = 52;
    private static final int[][] KEYS = keys();
    private final BlockPos pos;
    private final List<Integer> input = new ArrayList<>();
    private EditBox name;

    public PortalDialScreen(BlockPos pos) {
        super(Component.translatable("block.nuclearsq.portal_sqc"));
        this.pos = pos.immutable();
    }

    @Override
    protected void init() {
        String old = name == null ? "" : name.getValue();
        name = new EditBox(font, left() + PX, top() + 46, PW, 14, t("name"));
        name.setMaxLength(PortalBlockEntity.NAME_LEN);
        name.setHint(t("name"));
        name.setValue(old);
        addWidget(name);
    }

    private boolean overSave(double mx, double my) {
        int x = left() + PX, y = top() + 64;
        return mx >= x && mx < x + PW && my >= y && my < y + 14;
    }

    private int rowAt(double mx, double my, PortalBlockEntity p) {
        if (p == null) return -1;
        int x = left() + PX, y = top() + LIST_Y;
        if (mx < x || mx >= x + PW || my < y) return -1;
        int r = (int) ((my - y) / ROW);
        return r < p.book().size() ? r : -1;
    }

    private boolean overDelete(double mx) {
        return mx >= left() + PX + PW - 12;
    }

    private static int[][] keys() {
        int[][] k = new int[PortalNetwork.SYMBOLS][];
        int n = 0;
        for (int gy = 0; gy < 7; gy++) {
            for (int gx = 0; gx < 7; gx++) {
                if ((gx == 0 || gx == 6) && (gy == 0 || gy == 6)) continue;
                if (gx >= 2 && gx <= 4 && gy >= 2 && gy <= 4) continue;
                k[n++] = new int[] {gx, gy};
            }
        }
        return k;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("gui.nuclearsq.portal." + key, args);
    }

    private PortalBlockEntity portal() {
        return Minecraft.getInstance().level != null && Minecraft.getInstance().level.getBlockEntity(pos) instanceof PortalBlockEntity p ? p : null;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private int keyAt(double mx, double my) {
        for (int i = 0; i < KEYS.length; i++) {
            int x = left() + GRID_X + KEYS[i][0] * KEY, y = top() + GRID_Y + KEYS[i][1] * KEY;
            if (mx >= x && mx < x + KEY - 2 && my >= y && my < y + KEY - 2) return i;
        }
        return -1;
    }

    private boolean overCenter(double mx, double my) {
        int x = left() + GRID_X + 2 * KEY, y = top() + GRID_Y + 2 * KEY;
        return mx >= x && mx < x + 3 * KEY - 2 && my >= y && my < y + 3 * KEY - 2;
    }

    private boolean overClear(double mx, double my) {
        int x = left() + LW - 58, y = top() + SLOT_Y + 1;
        return mx >= x && mx < x + 48 && my >= y && my < y + 14;
    }

    private boolean active(PortalBlockEntity p) {
        return p != null && p.state() != PortalBlockEntity.IDLE && p.state() != PortalBlockEntity.FAILED;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && TermKit.styleClick(mx, my)) return true;
        if (button != 0) return super.mouseClicked(mx, my, button);
        PortalBlockEntity p = portal();
        if (name.mouseClicked(mx, my, button)) {
            setFocused(name);
            name.setFocused(true);
            return true;
        }
        name.setFocused(false);
        if (overSave(mx, my)) {
            if (input.size() == PortalNetwork.LENGTH) {
                int[] s = input.stream().mapToInt(Integer::intValue).toArray();
                PacketDistributor.sendToServer(new PortalBookPayload(pos, PortalBookPayload.ADD, PortalNetwork.encode(s), name.getValue()));
                name.setValue("");
            }
            return true;
        }
        int row = rowAt(mx, my, p);
        if (row >= 0) {
            if (overDelete(mx)) PacketDistributor.sendToServer(new PortalBookPayload(pos, PortalBookPayload.REMOVE, row, ""));
            else if (!active(p)) {
                input.clear();
                for (int v : PortalNetwork.decode(p.book().get(row).code())) input.add(v);
            }
            return true;
        }
        if (overClear(mx, my)) {
            input.clear();
            return true;
        }
        if (overCenter(mx, my)) {
            if (active(p)) PacketDistributor.sendToServer(new PortalDialPayload(pos, PortalDialPayload.CLOSE, 0));
            else if (input.size() == PortalNetwork.LENGTH) {
                int[] s = input.stream().mapToInt(Integer::intValue).toArray();
                PacketDistributor.sendToServer(new PortalDialPayload(pos, PortalDialPayload.DIAL, PortalNetwork.encode(s)));
            }
            return true;
        }
        int k = keyAt(mx, my);
        if (k >= 0 && !active(p) && input.size() < PortalNetwork.LENGTH && !input.contains(k)) {
            input.add(k);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (name != null && name.isFocused()) {
            if (key == 256) return super.keyPressed(key, scan, mods);
            return name.keyPressed(key, scan, mods) || true;
        }
        if (key == 259 && !input.isEmpty()) {
            input.remove(input.size() - 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void symbol(GuiGraphics g, int s, int x, int y, int size) {
        g.blit(SYM, x, y, size, size, 0, s * 32, 32, 32, 32, 32 * PortalNetwork.SYMBOLS);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = left(), y = top();
        PortalBlockEntity p = portal();
        TermKit.monitor(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.text(g, font, title, x + 8, y + 8, TermKit.GREEN);
        TermKit.rule(g, x + 8, y + 20, W - 16, TermKit.DIM);
        if (p == null) {
            TermKit.text(g, font, t("lost"), x + 10, y + 30, TermKit.RED);
            TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
            return;
        }
        TermKit.text(g, font, t("own"), x + 10, y + 28, TermKit.MID);
        int[] own = p.address();
        for (int i = 0; i < PortalNetwork.LENGTH; i++) symbol(g, own[i], x + 92 + i * 14, y + 26, 12);
        TermKit.text(g, font, t("target"), x + 10, y + SLOT_Y + 4, TermKit.MID);
        long now = Minecraft.getInstance().level.getGameTime();
        boolean act = active(p);
        int locked = p.locked(now);
        for (int i = 0; i < PortalNetwork.LENGTH; i++) {
            int sx = x + 54 + i * 17, sy = y + SLOT_Y;
            int c = act ? i < locked ? TermKit.AMBER : TermKit.DIM : i < input.size() ? TermKit.GREEN : TermKit.DIM;
            TermKit.fill(g, sx, sy, sx + 16, sy + 16, c);
            TermKit.fill(g, sx + 1, sy + 1, sx + 15, sy + 15, TermKit.SCREEN);
            int s = act ? p.dialed()[i] : i < input.size() ? input.get(i) : -1;
            if (s >= 0 && (!act || i < locked)) symbol(g, s, sx + 1, sy + 1, 14);
        }
        TermKit.button(g, font, x + LW - 58, y + SLOT_Y + 1, 48, 14, t("clear"), TermKit.CYAN, !act && !input.isEmpty(), overClear(mx, my), false);
        int hover = keyAt(mx, my);
        for (int i = 0; i < KEYS.length; i++) {
            int kx = x + GRID_X + KEYS[i][0] * KEY, ky = y + GRID_Y + KEYS[i][1] * KEY;
            boolean used = input.contains(i) || act;
            int c = used ? TermKit.FAINT : i == hover ? TermKit.GREEN : TermKit.DIM;
            TermKit.fill(g, kx, ky, kx + KEY - 2, ky + KEY - 2, c);
            TermKit.fill(g, kx + 1, ky + 1, kx + KEY - 3, ky + KEY - 3, TermKit.SCREEN);
            symbol(g, i, kx + 2, ky + 2, KEY - 6);
            if (used) TermKit.fill(g, kx + 1, ky + 1, kx + KEY - 3, ky + KEY - 3, 0xA0040A06);
        }
        int cx = x + GRID_X + 2 * KEY, cy = y + GRID_Y + 2 * KEY, cs = 3 * KEY - 2;
        boolean ready = act || input.size() == PortalNetwork.LENGTH;
        boolean hc = overCenter(mx, my);
        TermKit.fill(g, cx, cy, cx + cs, cy + cs, ready ? hc ? 0xFFFF7A6E : 0xFFB0302A : 0xFF4A1A18);
        TermKit.fill(g, cx + 3, cy + 3, cx + cs - 3, cy + cs - 3, ready ? hc ? 0xFFFF5A4E : 0xFFD8443A : 0xFF5A2420);
        TermKit.center(g, font, t(act ? "close" : "dial"), cx + cs / 2, cy + cs / 2 - 4, ready ? 0xFFFFFFFF : 0xFF9A6A66);
        int by = y + GRID_Y + 7 * KEY + 4;
        String st = switch (p.state()) {
            case PortalBlockEntity.DIALING -> "dialing";
            case PortalBlockEntity.OPEN -> "open";
            case PortalBlockEntity.INCOMING, PortalBlockEntity.RINGING -> "incoming";
            case PortalBlockEntity.FAILED -> "failed";
            default -> "idle";
        };
        int sc = switch (p.state()) {
            case PortalBlockEntity.OPEN, PortalBlockEntity.INCOMING, PortalBlockEntity.RINGING -> TermKit.CYAN;
            case PortalBlockEntity.DIALING -> TermKit.AMBER;
            case PortalBlockEntity.FAILED -> TermKit.RED;
            default -> TermKit.GREEN;
        };
        TermKit.text(g, font, t("state." + st), x + 10, by, sc);
        TermKit.right(g, font, Component.literal(String.format("%,d FE", p.stored())), x + LW - 10, by, TermKit.MID);
        TermKit.bar(g, x + 10, by + 12, LW - 20, 6, p.stored() / (float) PortalBlockEntity.BUFFER, p.stored() < PortalBlockEntity.DIAL_COST ? TermKit.RED : TermKit.CYAN);
        TermKit.fill(g, x + LW, y + 26, x + LW + 1, y + H - 18, TermKit.FAINT);
        TermKit.text(g, font, t("saved"), x + PX, y + 28, TermKit.MID);
        name.render(g, mx, my, pt);
        TermKit.button(g, font, x + PX, y + 64, PW, 14, t("save"), TermKit.GREEN, input.size() == PortalNetwork.LENGTH, overSave(mx, my), false);
        int hr = rowAt(mx, my, p);
        if (p.book().isEmpty()) TermKit.text(g, font, t("empty"), x + PX, y + LIST_Y + 3, TermKit.DIM);
        for (int i = 0; i < p.book().size(); i++) {
            PortalBlockEntity.Entry e = p.book().get(i);
            int ry = y + LIST_Y + i * ROW;
            if (i == hr) TermKit.fill(g, x + PX, ry, x + PX + PW, ry + ROW - 1, 0x40FFFFFF);
            int[] sy = PortalNetwork.decode(e.code());
            for (int k = 0; k < sy.length; k++) symbol(g, sy[k], x + PX + 1 + k * 11, ry + 1, 11);
            TermKit.fit(g, font, Component.literal(e.name()), x + PX + 58, ry + 3, PW - 72, TermKit.GREEN);
            TermKit.text(g, font, Component.literal("x"), x + PX + PW - 9, ry + 3, i == hr && overDelete(mx) ? TermKit.RED : TermKit.DIM);
        }
        TermKit.prompt(g, font, x + 8, y + H - 12, t("hint"), TermKit.DIM);
        TermKit.scanlines(g, x - 4, y - 4, W + 8, H + 8);
        TermKit.renderTip(g, font, mx, my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        renderTransparentBackground(g);
    }
}
