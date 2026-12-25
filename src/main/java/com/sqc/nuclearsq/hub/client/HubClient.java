package com.sqc.nuclearsq.hub.client;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.client.Skins;
import com.sqc.nuclearsq.hub.HubPayloads;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.client.map.MapStore;

import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class HubClient {
    private HubClient() {}

    public static final KeyMapping TICKETS = new KeyMapping("key.nuclearsq.tickets", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_COMMA, "key.categories.nuclearsq");

    private static final int W = 28, H = 26, POPUP_MS = 8000;

    static CompoundTag hub = new CompoundTag(), list = new CompoundTag(), ticket = new CompoundTag(), admin = new CompoundTag();
    private static CompoundTag badge = new CompoundTag();
    private static long fresh;
    static boolean held;
    private static Ui UI;

    static void send(Op op, int id, String a, String b) {
        PacketDistributor.sendToServer(new HubPayloads.Action(op, id, a, b));
    }

    static void send(Op op) {
        send(op, 0, "", "");
    }

    public static void receive(HubPayloads.State p) {
        CompoundTag c = p.data();
        Screen s = Minecraft.getInstance().screen;
        switch (p.kind()) {
            case "hub" -> {
                hub = c;
                MapStore.plants(c.getList("plants", Tag.TAG_COMPOUND));
            }
            case "list" -> list = c;
            case "admin" -> admin = c;
            case "ticket" -> {
                ticket = c;
                if (s instanceof HubScreen h) h.opened(c.getInt("id"));
            }
            case "badge" -> {
                badge = c;
                if (c.getBoolean("fresh") && !(s instanceof TicketScreen)) {
                    fresh = Util.getMillis();
                    Ui.click();
                }
                if (s instanceof TicketScreen t) t.changed(c.getInt("changed"));
                if (s instanceof HubScreen h) h.changed(c.getInt("changed"));
            }
            case "count", "trash" -> {
                if (s instanceof BigInventoryScreen b) b.receive(p.kind(), c);
            }
            default -> {
            }
        }
    }

    static boolean staff() {
        return (hub.contains("staff") ? hub : badge).getBoolean("staff");
    }

    static int unread() {
        return badge.getInt("n") + badge.getInt("own");
    }

    static int own() {
        return badge.getInt("own");
    }

    static void link(String url) {
        Minecraft mc = Minecraft.getInstance();
        Screen back = mc.screen;
        if (url.startsWith("https://")) mc.setScreen(new ConfirmLinkScreen(yes -> {
            if (yes) Util.getPlatform().openUri(url);
            mc.setScreen(back);
        }, url, true));
    }

    static void chat(String text) {
        Minecraft.getInstance().setScreen(new ChatScreen(text));
    }

    static void command(String c) {
        if (Minecraft.getInstance().getConnection() != null) Minecraft.getInstance().getConnection().sendCommand(c);
    }

    static void openTickets() {
        fresh = 0;
        Minecraft mc = Minecraft.getInstance();
        if (staff() && (badge.getInt("n") > 0 || badge.getInt("own") == 0)) mc.setScreen(new TicketScreen(badge.getInt("n") > 0 ? badge.getInt("id") : 0));
        else mc.setScreen(new HubScreen(HubScreen.SUPPORT, badge.getInt("id")));
    }

    static boolean down(KeyMapping k) {
        long w = Minecraft.getInstance().getWindow().getWindow();
        InputConstants.Key key = k.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(w, key.getValue()) == GLFW.GLFW_PRESS;
        return key.getValue() > 0 && InputConstants.isKeyDown(w, key.getValue());
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        boolean was = held, hit = false;
        held = down(mc.options.keyPlayerList);
        while (mc.options.keyPlayerList.consumeClick()) hit = !was;
        if (mc.player == null || mc.screen != null) return;
        while (TICKETS.consumeClick()) openTickets();
        if (NuclearClientConfig.tabMenu() && mc.screen == null && hit) mc.setScreen(new HubScreen());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        hub = new CompoundTag();
        list = new CompoundTag();
        ticket = new CompoundTag();
        badge = new CompoundTag();
        admin = new CompoundTag();
    }

    @SubscribeEvent
    public static void onLayer(RenderGuiLayerEvent.Pre e) {
        if (e.getName().equals(VanillaGuiLayers.TAB_LIST) && NuclearClientConfig.tabMenu()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent e) {
        e.register(TICKETS);
    }

    @SubscribeEvent
    public static void onLayers(RegisterGuiLayersEvent e) {
        e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "hub_mail"), HubClient::layer);
    }

    private static void layer(GuiGraphics g, DeltaTracker d) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.hideGui && mc.screen == null) mail(g, -1, -1);
    }

    private static boolean clickable(Screen s) {
        return s instanceof ChatScreen || s instanceof InventoryScreen || s instanceof BigInventoryScreen || s instanceof HubScreen;
    }

    private static int y(int height) {
        return height * 2 / 5;
    }

    public static List<Rect2i> area() {
        Minecraft mc = Minecraft.getInstance();
        if (unread() == 0 || !clickable(mc.screen)) return List.of();
        return List.of(new Rect2i(mc.screen.width - W - 6, y(mc.screen.height) - 5, W + 6, H + 5));
    }

    private static void mail(GuiGraphics g, int mx, int my) {
        int n = unread();
        if (n == 0) return;
        if (UI == null) UI = new Ui();
        UI.begin(g, mx, my);
        int x = g.guiWidth() - W - 6, y = y(g.guiHeight());
        boolean hv = UI.over(x, y, W, H);
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        UI.box(x, y, W, H, UI.p.gold(), hv ? UI.p.active() : UI.p.bg());
        UI.mail(x + 7, y + 8, UI.p.gold(), UI.p.head());
        UI.badge(x + 14, y - 5, n);
        if ((hv || Util.getMillis() - fresh < POPUP_MS && !(Minecraft.getInstance().screen instanceof SkinScreen)) && badge.contains("id")) {
            int w = 196, tx = x - w - 6, ty = y - 12;
            UI.box(tx, ty, w, 58, UI.p.edge(), UI.p.bg());
            UI.fill(tx, ty + 1, tx + 3, ty + 57, UI.p.gold());
            UI.face(badge.getUUID("from"), badge.getString("name"), tx + 10, ty + 8, 20);
            UI.text(Ui.t(badge.getInt("n") > 0 ? "hud.new" : "hud.answer", number(badge.getInt("id"))), tx + 36, ty + 7, UI.p.gold());
            UI.fit(badge.getString("name"), tx + 36, ty + 18, w - 42, UI.p.white());
            String text = badge.getString("text");
            UI.wrap(text.isEmpty() ? Ui.t("ticket.link") : text, tx + 10, ty + 33, w - 16, 2, UI.p.text());
        }
        g.pose().popPose();
    }

    static String number(int id) {
        return String.format("#%04d", id);
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Render.Post e) {
        if (clickable(e.getScreen()) && !Skins.open()) mail(e.getGuiGraphics(), e.getMouseX(), e.getMouseY());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (e.getButton() != 0 || unread() == 0 || !clickable(e.getScreen())) return;
        int x = e.getScreen().width - W - 6, y = y(e.getScreen().height);
        if (e.getMouseX() < x || e.getMouseX() >= x + W || e.getMouseY() < y || e.getMouseY() >= y + H) return;
        openTickets();
        e.setCanceled(true);
    }
}
