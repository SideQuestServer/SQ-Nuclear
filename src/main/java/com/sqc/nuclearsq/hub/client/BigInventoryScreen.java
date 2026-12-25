package com.sqc.nuclearsq.hub.client;

import java.util.function.Supplier;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.client.FitScale;
import com.sqc.nuclearsq.client.RecipeLink;
import com.sqc.nuclearsq.client.Skins;
import com.sqc.nuclearsq.exo.ExoCoreItem;
import com.sqc.nuclearsq.exo.ExoArmorItem;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.machine.client.TermKit;
import com.sqc.nuclearsq.mixin.SlotAccessor;
import com.sqc.nuclearsq.radiation.DosimeterItem;
import com.sqc.nuclearsq.radiation.ProtectionRegistry;
import com.sqc.nuclearsq.radiation.RadiationState;
import com.sqc.nuclearsq.radiation.RadiationValues;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class BigInventoryScreen extends AbstractContainerScreen<InventoryMenu> implements FitScale.Sized {
    private static final int W = 394, H = 252, S = 26, RX = 150, CX = RX + 7 * S, ROW = 42, GRID = 118, PIN_W = 126, PIN_H = 104;

    private final Ui ui = new Ui();
    private final Player player;
    private int[][] old;
    private int asked, seen, still, pinX, pinY, wait;
    private long stored = -1;
    private boolean linked, stale = true;
    private Slot pinned;
    private ItemStack trash = ItemStack.EMPTY;

    public BigInventoryScreen(Player player) {
        super(player.inventoryMenu, player.getInventory(), Ui.t("inv.title"));
        this.player = player;
        imageWidth = W;
        imageHeight = H;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onOpen(ScreenEvent.Opening e) {
        Player p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null && e.getNewScreen() != null && e.getNewScreen().getClass() == InventoryScreen.class && !p.hasInfiniteMaterials()
                && NuclearClientConfig.largeInventory()) e.setNewScreen(new BigInventoryScreen(p));
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post e) {
        if (e.getScreen().getClass() != InventoryScreen.class || !NuclearClientConfig.skins()) return;
        InventoryScreen s = (InventoryScreen) e.getScreen();
        int w = s.getMinecraft().font.width(Ui.t("skin")) + 12;
        e.addListener(new Button(s.getGuiLeft() + s.getXSize() - w, s.getGuiTop() - 16, w, 14, Ui.t("skin"), b -> Skins.toggle(b.getRight(), b.getBottom() + 2), Supplier::get) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
                setX(s.getGuiLeft() + s.getXSize() - width);
                super.renderWidget(g, mx, my, partial);
            }

            @Override
            public void playDownSound(SoundManager m) {}
        });
    }

    @Override
    public int needW() {
        return W;
    }

    @Override
    public int needH() {
        return H;
    }

    @Override
    public int percent() {
        return NuclearClientConfig.inventoryScale();
    }

    @Override
    protected void init() {
        super.init();
        if (old == null) {
            old = new int[menu.slots.size()][];
            for (int i = 0; i < old.length; i++) old[i] = new int[] {menu.slots.get(i).x, menu.slots.get(i).y};
        }
        for (int i = 0; i < menu.slots.size(); i++) {
            int[] at = place(i);
            if (at != null) move(menu.slots.get(i), at[0] + 5, at[1] + 5);
        }
        stale = true;
    }

    private static int[] place(int i) {
        if (i == 0) return new int[] {RX + 76, 55};
        if (i < 5) return new int[] {RX + (i - 1) % 2 * S, 42 + (i - 1) / 2 * S};
        if (i < 9) return new int[] {10, 30 + (i - 5) * S};
        if (i < 36) return new int[] {RX + (i - 9) % 9 * S, GRID + (i - 9) / 9 * S};
        if (i < 45) return new int[] {RX + (i - 36) * S, GRID + 3 * S + 5};
        return i == 45 ? new int[] {10, 134} : null;
    }

    private static void move(Slot s, int x, int y) {
        ((SlotAccessor) s).nuclearsq$setX(x);
        ((SlotAccessor) s).nuclearsq$setY(y);
    }

    @Override
    public void removed() {
        super.removed();
        for (int i = 0; old != null && i < old.length; i++) move(menu.slots.get(i), old[i][0], old[i][1]);
    }

    void receive(String kind, CompoundTag c) {
        if (kind.equals("trash")) trash = c.contains("item") ? ItemStack.parseOptional(player.registryAccess(), c.getCompound("item")) : ItemStack.EMPTY;
        else {
            linked = c.getLong("n") >= 0;
            if (c.getInt("slot") == asked) stored = c.getLong("n");
        }
    }

    @Override
    protected void containerTick() {
        if (player.hasInfiniteMaterials()) {
            minecraft.setScreen(new InventoryScreen(player));
            return;
        }
        if (++wait % 40 == 0) stale = true;
        int i = slot(shown());
        still = i == seen ? still + 1 : 0;
        seen = i;
        if (still < 2 || i == asked && !stale) return;
        if (i != asked) stored = -1;
        asked = i;
        stale = false;
        HubClient.send(Op.COUNT, i, "", "");
    }

    private void step(int dir) {
        NuclearClientConfig.stepInventoryScale(dir);
        minecraft.resizeDisplay();
    }

    @Override
    protected boolean isHovering(int x, int y, int w, int h, double mx, double my) {
        if (pinned != null || com.sqc.nuclearsq.client.Skins.open()) return false;
        return w == 16 ? super.isHovering(x - 4, y - 4, 24, 24, mx, my) : super.isHovering(x, y, w, h, mx, my);
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics g, Slot s, int mx, int my, float partial) {}

    private Slot shown() {
        return pinned != null ? pinned : hoveredSlot;
    }

    private static int slot(Slot s) {
        return s != null && s.container instanceof net.minecraft.world.entity.player.Inventory && s.hasItem() ? s.getContainerSlot() : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (pinned != null && (!hasAltDown() || !pinned.hasItem())) pinned = null;
        super.render(g, mx, my, partial);
        if (pinned == null && hasAltDown() && slot(hoveredSlot) >= 0 && menu.getCarried().isEmpty()) {
            pinned = hoveredSlot;
            pinX = Math.min(leftPos + pinned.x + 24, width - PIN_W - 2);
            pinY = Math.min(topPos + pinned.y + 9, height - PIN_H - 2);
        }
        if (pinned != null) pin(g);
        else renderTooltip(g, mx, my);
        ui.scan(leftPos, topPos, W, H);
        if (pinned == null) ui.end();
    }

    private Object count(boolean storage) {
        if (storage) return !linked ? Ui.t("inv.nostorage") : stored < 0 ? "..." : String.format("%,d", stored);
        return shown() == null ? 0 : player.getInventory().countItem(shown().getItem().getItem());
    }

    private void pin(GuiGraphics g) {
        var p = ui.p;
        ItemStack s = pinned.getItem();
        int x = pinX, y = pinY;
        g.pose().pushPose();
        g.pose().translate(0, 0, 320);
        ui.box(x, y, PIN_W, PIN_H, p.gold(), p.bg());
        ui.fill(x + 1, y + 1, x + PIN_W - 1, y + 16, p.head());
        ui.rule(x + 1, y + 16, PIN_W - 2);
        ui.hit(x, y, PIN_W, PIN_H, () -> {});
        ui.fit(s.getHoverName(), x + 6, y + 5, PIN_W - 12, p.gold());
        ui.field(x + 6, y + 22, PIN_W - 12, Ui.t("inv.here"), count(false), p.text());
        ui.field(x + 6, y + 33, PIN_W - 12, Ui.t("inv.stored"), count(true), p.text());
        ui.rule(x + 6, y + 45, PIN_W - 12);
        boolean jei = RecipeLink.jei();
        ui.button(x + 6, y + 50, PIN_W - 12, 14, Ui.t("inv.recipe"), p.gold(), false, jei, () -> RecipeLink.showRecipe(s));
        ui.button(x + 6, y + 67, PIN_W - 12, 14, Ui.t("inv.uses"), p.gold(), false, jei, () -> RecipeLink.showUses(s));
        int slot = pinned.getContainerSlot();
        ui.button(x + 6, y + 84, PIN_W - 12, 14, Ui.t("inv.store"), p.gold(), false, linked, () -> HubClient.send(Op.STORE_SLOT, slot, "", ""));
        g.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {}

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        ui.begin(g, mx, my);
        int x = leftPos, y = topPos;
        boolean crt = !NuclearClientConfig.modern();
        if (crt) ui.tube(x, y, W, H);
        var p = ui.p;
        if (crt) TermKit.rule(g, x + 10, y + 21, W - 20, p.edge());
        else ui.box(x, y, W, H, p.edge(), p.bg());
        com.sqc.nuclearsq.client.Skins.back(ui.g, x, y, W, H);
        if (!crt) {
            ui.fill(x + 1, y + 1, x + W - 1, y + 21, p.head());
            ui.fill(x + 1, y + 21, x + W - 1, y + 22, p.gold());
        }
        ui.text(title, x + 10, y + 7, p.white());
        int nx = x + 20 + ui.width(title);
        ui.face(player.getUUID(), player.getGameProfile().getName(), nx, y + 5, 12);
        ui.text(player.getGameProfile().getName(), nx + 16, y + 7, p.text());
        ui.skinBar(x + W - 8, y + 4, percent(), this::step);
        for (int i = 0; i < menu.slots.size(); i++) {
            int[] at = place(i);
            if (at == null) continue;
            Slot s = menu.slots.get(i);
            boolean hv = s == hoveredSlot || s == pinned || i >= 36 && i < 45 && i - 36 == player.getInventory().selected;
            ui.box(x + at[0], y + at[1], S, S, hv ? p.gold() : crt ? TermKit.FAINT : p.edge(), s == hoveredSlot ? p.active() : p.track());
        }
        ui.box(x + 40, y + 30, 98, 130, p.edge(), p.track());
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 41, y + 31, x + 137, y + 159, 54, 0.0625f, mx, my, player);
        bars(x + 10, y + 165);
        tools(x + CX, y + ROW);
        if (crt) TermKit.frame(g, font, x + RX - 5, y + 34, 244, 65, Ui.t("inv.craft"), p.edge());
        else ui.text(Ui.t("inv.craft"), x + RX, y + 30, p.muted());
        ui.text(">>", x + RX + 59, y + 64, p.gold());
        ui.box(x + 10, y + 227, 24, 14, p.edge(), p.track());
        ui.center("ALT", x + 22, y + 230, p.white());
        ui.wrap(Ui.t("inv.alt"), x + 38, y + 225, 108, 2, p.muted());
    }

    private void tools(int x, int y) {
        var p = ui.p;
        tool(x, y, 0, true, Ui.t("inv.sort"), () -> HubClient.send(Op.SORT));
        tool(x + S, y, 1, linked, storage("inv.storeall"), () -> HubClient.send(Op.STORE_ALL, asked, "", ""));
        tool(x, y + S, 2, linked, storage("inv.refill"), () -> HubClient.send(Op.REFILL, asked, "", ""));
        int tx = x + S, ty = y + S;
        boolean tv = ui.over(tx, ty, S, S);
        ui.box(tx, ty, S, S, p.red(), tv ? p.active() : p.track());
        if (trash.isEmpty()) bin(tx + 8, ty + 7);
        else {
            ui.g.renderItem(trash, tx + 5, ty + 5);
            ui.g.renderItemDecorations(font, trash, tx + 5, ty + 5);
        }
        if (tv) ui.tip(titled("inv.trash", "inv.trash.tip"));
        ui.hit(tx, ty, S, S, () -> HubClient.send(Op.TRASH));
    }

    private static Component titled(String name, String tip) {
        return Ui.t(name).copy().append(": ").append(Ui.t(tip));
    }

    private Component storage(String name) {
        return titled(name, linked ? name + ".tip" : "inv.nostorage.tip");
    }

    private void tool(int x, int y, int icon, boolean enabled, Component tip, Runnable run) {
        var p = ui.p;
        boolean hv = ui.over(x, y, S, S);
        ui.box(x, y, S, S, (hv || ui.tube) && enabled ? p.gold() : p.edge(), hv && enabled ? p.active() : p.card());
        int c = enabled ? p.gold() : p.dim(), l = x + 6;
        if (icon == 0) for (int k = 0; k < 4; k++) ui.fill(l, y + 6 + k * 4, l + 14 - k * 3, y + 8 + k * 4, c);
        else {
            ui.fill(l, y + 13, l + 2, y + 20, c);
            ui.fill(l + 12, y + 13, l + 14, y + 20, c);
            ui.fill(l, y + 18, l + 14, y + 20, c);
            ui.fill(l + 6, y + 6, l + 8, y + 15, c);
            for (int k = 0; k < 4; k++) {
                int yy = icon == 1 ? y + 15 - k : y + 5 + k;
                ui.fill(l + 6 - k, yy, l + 8 + k, yy + 1, c);
            }
        }
        if (hv) ui.tip(tip);
        if (enabled) ui.hit(x, y, S, S, () -> {
            Ui.click();
            run.run();
        });
    }

    private void bin(int x, int y) {
        int r = ui.p.red(), b = ui.p.track();
        ui.fill(x + 3, y, x + 7, y + 1, r);
        ui.fill(x - 1, y + 1, x + 11, y + 3, r);
        ui.fill(x, y + 4, x + 10, y + 14, r);
        for (int k : new int[] {2, 5}) ui.fill(x + k, y + 6, x + k + 1, y + 12, b);
        ui.fill(x + 8, y + 6, x + 9, y + 12, b);
    }

    private void bars(int x, int y) {
        var p = ui.p;
        boolean exo = false;
        for (ItemStack a : player.getArmorSlots()) exo |= a.getItem() instanceof ExoArmorItem;
        if (exo) {
            long fe = 0, max = 0;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack s = player.getInventory().getItem(i);
                if (!(s.getItem() instanceof ExoCoreItem)) continue;
                fe += ExoCoreItem.energy(s);
                max += ExoCoreItem.capacity(s);
            }
            double f = max == 0 ? 0 : fe / (double) max;
            y = gauge(x, y, "inv.exo", max == 0 ? "-" : Math.round(f * 100) + " %", f, p.gold());
        }
        if (player.getInventory().countItem(ProtectionRegistry.DOSIMETER.get()) > 0) {
            float d = RadiationState.current();
            double f = d / RadiationValues.SV_DAMAGE;
            y = gauge(x, y, "f.dose", DosimeterItem.fmtDose(d), f, f < 0.5 ? p.green() : f < 1 ? p.gold() : p.red());
        }
        gauge(x, y, "inv.armor", String.valueOf(player.getArmorValue()), player.getArmorValue() / 20.0, p.blue());
    }

    private int gauge(int x, int y, String key, String value, double f, int c) {
        ui.field(x, y, 128, Ui.t(key), value, c);
        ui.bar(x, y + 11, 128, 5, f, c);
        return y + 20;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (pinned != null) {
            if (button == 0) ui.press(mx, my);
            return true;
        }
        return button == 0 && ui.press(mx, my) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return pinned != null || super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return pinned != null && key != 256 || super.keyPressed(key, scan, mods);
    }

    @Override
    protected void slotClicked(Slot s, int id, int button, ClickType type) {
        super.slotClicked(s, id, button, type);
        stale = true;
    }
}
