package com.sqc.nuclearsq.crane.client;

import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.crane.CraneRemoteItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CraneHud {
    private CraneHud() {}

    private static final int RANGE = 8;
    @Nullable
    private static UUID id;
    @Nullable
    private static BlockPos anchor;
    private static int missing;

    public static void start(UUID crane, @Nullable BlockPos at) {
        id = crane;
        anchor = at;
        missing = 0;
    }

    @Nullable
    static UUID active() {
        return id;
    }

    public static void stop() {
        id = null;
        anchor = null;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (id == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isShiftKeyDown()
                || (anchor == null ? !holdsRemote(mc) : mc.player.blockPosition().distSqr(anchor) > RANGE * RANGE)) {
            stop();
            return;
        }
        missing = CraneEndBlockEntity.find(mc.level, id) == null ? missing + 1 : 0;
        if (missing > 100) stop();
    }

    private static boolean holdsRemote(Minecraft mc) {
        for (InteractionHand h : InteractionHand.values()) if (id != null && id.equals(CraneRemoteItem.linked(mc.player.getItemInHand(h)))) return true;
        return false;
    }

    @SubscribeEvent
    public static void onRender(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (id == null || mc.level == null || mc.options.hideGui) return;
        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        CraneEndBlockEntity c = CraneEndBlockEntity.find(mc.level, id);
        Component keys = Component.translatable("gui.nuclearsq.crane.hud_keys");
        int W = Math.max(176, font.width(keys) + 8);
        int x = 4, y = 4, lines = c == null ? 1 : 7;
        int h = 16 + lines * 10 + 12;
        g.fill(x, y, x + W, y + h, 0xA0202428);
        g.fill(x, y, x + W, y + 12, 0xD0D99A00);
        g.drawString(font, Component.translatable("gui.nuclearsq.crane.title"), x + 4, y + 2, 0xFF1A1A1A, false);
        int ly = y + 16;
        if (c == null) {
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.not_found"), x + 4, ly, 0xFFFF6060, false);
            ly += 10;
        } else {
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.span", c.span()), x + 4, ly, 0xFFE0E0E0, false);
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.pos", c.trolley(), c.span() - 1, c.depth(), CraneEndBlockEntity.MAX_DEPTH), x + 4, ly + 10,
                    0xFFE0E0E0, false);
            BlockState top = c.load().isEmpty() ? null : c.load().get(0);
            g.drawString(font, top == null ? Component.translatable("gui.nuclearsq.crane.load.none")
                    : Component.translatable("gui.nuclearsq.crane.load.some", c.load().size(), top.getBlock().getName()), x + 4, ly + 20, 0xFFE0E0E0, false);
            g.drawString(font, Component.translatable("gui.nuclearsq.crane.energy", c.stored(), CraneEndBlockEntity.BUFFER), x + 4, ly + 30, 0xFFE0E0E0, false);
            g.drawString(font, Component.translatable(c.head().isEmpty() ? "gui.nuclearsq.crane.docker.none" : "gui.nuclearsq.crane.docker.on"), x + 4, ly + 40,
                    0xFFE0E0E0, false);
            String p = c.problem();
            g.drawString(font, Component.translatable(p.isEmpty() ? "gui.nuclearsq.crane.problem.ok" : "gui.nuclearsq.crane.problem." + p), x + 4, ly + 50,
                    p.isEmpty() ? 0xFF7CD67C : 0xFFFFA040, false);
            g.drawString(font, Component.translatable(c.grid() ? "gui.nuclearsq.crane.mode.grid" : "gui.nuclearsq.crane.mode.free"), x + 4, ly + 60, 0xFFE0E0E0, false);
            ly += 70;
        }
        g.drawString(font, keys, x + 4, ly + 2, 0xFF9AA0A8, false);
    }
}
