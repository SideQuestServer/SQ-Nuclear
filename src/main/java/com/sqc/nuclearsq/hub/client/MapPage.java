package com.sqc.nuclearsq.hub.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.hub.client.map.MapStore;
import com.sqc.nuclearsq.hub.client.map.MapView;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

final class MapPage {
    private static final int W = 410, H = 186, TOP = 18, LABELS = 550;
    private static final double TILT = 0.62, TURN = -0.62, FLAT = 1.5607;

    private static boolean flat, players = true, plants = true;

    private final MapView view = new MapView();
    private final MapView.Camera cam = new MapView.Camera(), to = new MapView.Camera();
    private final List<Rect2i> taken = new ArrayList<>();
    private Ui ui;
    private int x, y, held = -1;
    private long last = Util.getMillis();

    MapPage() {
        to.dist = 270;
        turn();
        home();
        cam.set(to);
    }

    private void home() {
        Player p = Minecraft.getInstance().player;
        to.x = p.getX();
        to.y = p.getY();
        to.z = p.getZ();
        to.dist = Math.min(to.dist, flat ? 420 : 270);
    }

    private void all() {
        int[] b = MapStore.bounds();
        if (b == null) return;
        to.x = (b[0] + b[2]) / 2.0;
        to.z = (b[1] + b[3]) / 2.0;
        to.dist = Mth.clamp(Math.max(b[2] - b[0], (b[3] - b[1]) * 1.6), 400, MapView.MAX_DIST);
    }

    private void turn() {
        double round = Math.PI * 2 * Math.round(to.yaw / (Math.PI * 2));
        to.pitch = flat ? FLAT : TILT;
        to.yaw = round + (flat ? 0 : TURN);
    }

    private void mode(boolean flat) {
        MapPage.flat = flat;
        turn();
    }

    void close() {
        view.close();
    }

    void draw(Ui ui, int x, int y, Runnable back) {
        this.ui = ui;
        this.x = x;
        this.y = y + TOP;
        var p = ui.p;
        ui.button(x, y, 14, 14, "<", p.gold(), back);
        ui.button(x + 18, y, 48, 14, Ui.t("map.all"), p.gold(), this::all);
        ui.button(x + 72, y, 32, 14, "3D", p.gold(), !flat, true, () -> mode(false));
        ui.button(x + 107, y, 32, 14, "2D", p.gold(), flat, true, () -> mode(true));
        ui.button(x + 145, y, 66, 14, Ui.t("map.players"), p.gold(), players, true, () -> players = !players);
        ui.button(x + 214, y, 66, 14, Ui.t("map.plants"), p.gold(), plants, true, () -> plants = !plants);
        ui.button(x + W - 92, y, 92, 14, Ui.t("map.me"), p.gold(), this::home);
        long now = Util.getMillis();
        cam.follow(to, Math.min(0.1f, (now - last) / 1000f));
        last = now;
        ui.box(x - 1, this.y - 1, W + 2, H + 2, p.edge(), p.track());
        ui.g.flush();
        double scale = ui.mc.getWindow().getGuiScale();
        blit(view.render(cam, (int) Math.round(W * scale), (int) Math.round(H * scale)));
        ui.g.enableScissor(x, this.y, x + W, this.y + H);
        tags();
        if (!MapStore.visited(to.x, to.z)) ui.center(Ui.t("map.empty"), x + W / 2, this.y + H / 2, p.ink());
        ui.g.disableScissor();
    }

    private void blit(int texture) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f m = ui.g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.addVertex(m, x, y, 0).setUv(0, 1);
        b.addVertex(m, x, y + H, 0).setUv(0, 0);
        b.addVertex(m, x + W, y + H, 0).setUv(1, 0);
        b.addVertex(m, x + W, y, 0).setUv(1, 1);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private record Mark(Vector3f at, Component name, UUID face, int color) {}

    private void tags() {
        taken.clear();
        String dim = ui.mc.level.dimension().location().toString();
        UUID me = ui.mc.player.getUUID();
        List<Mark> marks = new ArrayList<>();
        mark(marks, ui.mc.player.getX(), ui.mc.player.getY(), ui.mc.player.getZ(), ui.mc.player.getName(), me, ui.p.gold());
        if (players) for (Tag t : HubClient.hub.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            UUID id = c.getUUID("id");
            if (id.equals(me) || !c.getString("dim").equals(dim)) continue;
            Player near = ui.mc.level.getPlayerByUUID(id);
            BlockPos at = near == null ? BlockPos.of(c.getLong("at")) : near.blockPosition();
            mark(marks, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Component.literal(c.getString("name")), id, ui.p.blue());
        }
        for (Mark m : marks) tag(m, true);
        if (!plants) return;
        marks.clear();
        MapStore.plants().forEach((k, name) -> mark(marks, BlockPos.getX(k) + 0.5, BlockPos.getY(k), BlockPos.getZ(k) + 0.5, plant(name), null, ui.p.green()));
        marks.sort(Comparator.comparingDouble(m -> m.at.z));
        for (Mark m : marks) tag(m, false);
    }

    private static Component plant(String id) {
        String kit = Component.translatable("item.nuclearsq." + id + "_kit_sqc").getString();
        return Component.literal(kit.substring(Math.max(kit.lastIndexOf(':'), kit.lastIndexOf('\uFF1A')) + 1).strip());
    }

    private void mark(List<Mark> to, double wx, double wy, double wz, Component name, UUID face, int color) {
        Vector3f at = view.project(wx, Math.max(wy, MapStore.height(wx, wz)) + 3, wz);
        if (at != null) to.add(new Mark(at, name, face, color));
    }

    private void tag(Mark m, boolean always) {
        int px = x + Math.round(m.at.x * W), py = y + Math.round(m.at.y * H), left = m.face == null ? 4 : 14, w = ui.font.width(m.name) + left + 4;
        int tx = Mth.clamp(px - w / 2, x + 1, x + W - w - 1), ty = Math.max(y + 1, py - 17);
        boolean room = taken.stream().noneMatch(r -> tx < r.getX() + r.getWidth() && r.getX() < tx + w && ty < r.getY() + r.getHeight() && r.getY() < ty + 14);
        if (!always && (!room || cam.dist > LABELS)) {
            if (taken.stream().anyMatch(r -> r.contains(px, py))) return;
            ui.box(px - 2, py - 2, 5, 5, ui.p.track(), m.color);
            if (ui.over(px - 3, py - 3, 7, 7)) ui.tip(m.name);
            return;
        }
        taken.add(new Rect2i(tx, ty, w, 14));
        for (int i = 0; i < 3; i++) ui.fill(px - 2 + i, ty + 14 + i, px + 3 - i, ty + 15 + i, m.color);
        ui.box(tx, ty, w, 14, m.color, ui.p.head());
        if (m.face != null) ui.face(m.face, m.name.getString(), tx + 3, ty + 3, 8);
        ui.text(m.name, tx + left, ty + 3, ui.p.white());
    }

    private boolean inside(double mx, double my) {
        return ui != null && mx >= x && mx < x + W && my >= y && my < y + H;
    }

    boolean press(double mx, double my, int button) {
        if (!inside(mx, my)) return false;
        held = button;
        return true;
    }

    void release() {
        held = -1;
    }

    boolean drag(double dx, double dy) {
        if (held < 0) return false;
        if (held == 0 && !flat) {
            to.yaw -= dx * 0.012;
            to.pitch = Mth.clamp(to.pitch + dy * 0.01, 0.12, 1.5);
            return true;
        }
        double k = to.dist / H * 0.9, s = Math.sin(to.yaw), c = Math.cos(to.yaw);
        to.x -= (dx * c + dy * s) * k;
        to.z -= (dy * c - dx * s) * k;
        int h = MapStore.height(to.x, to.z);
        if (h > Short.MIN_VALUE) to.y += (h - to.y) * 0.2;
        return true;
    }

    boolean zoom(double mx, double my, double by) {
        if (!inside(mx, my)) return false;
        to.dist = Mth.clamp(to.dist * Math.exp(-by * 0.15), MapView.MIN_DIST, MapView.MAX_DIST);
        return true;
    }
}
