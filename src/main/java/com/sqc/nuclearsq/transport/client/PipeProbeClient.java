package com.sqc.nuclearsq.transport.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.PipeProbePayloads;
import com.sqc.nuclearsq.transport.WrenchItem;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class PipeProbeClient {
    private PipeProbeClient() {}

    private static PipeProbePayloads.Info last;
    private static long lastMs;
    private static int tick;
    private static final String ARROW = "\u2191";

    public static void receive(PipeProbePayloads.Info p) {
        last = p;
        lastMs = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "pipe_probe"), PipeProbeClient::render);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        BlockPos pos = target(Minecraft.getInstance());
        if (pos == null) {
            tick = 0;
            return;
        }
        if (last == null || !last.pos().equals(pos)) tick = 0;
        if (tick++ % 5 == 0) PacketDistributor.sendToServer(new PipeProbePayloads.Ask(pos));
    }

    private static BlockPos target(Minecraft mc) {
        if (mc.level == null || mc.player == null) return null;
        if (!(mc.player.getMainHandItem().getItem() instanceof WrenchItem) && !(mc.player.getOffhandItem().getItem() instanceof WrenchItem)) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        return mc.level.getBlockEntity(pos) instanceof ConduitBlockEntity c && c.kind() != 3 ? pos : null;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        BlockPos pos = target(mc);
        PipeProbePayloads.Info p = last;
        if (pos == null || p == null || !p.pos().equals(pos) || System.currentTimeMillis() - lastMs > 1500L) return;
        List<Component> lines = new ArrayList<>();
        lines.add(content(p));
        lines.add(rate(p));
        Vec3 v = flowVector(p.flow());
        double flat = Math.sqrt(v.x * v.x + v.z * v.z);
        Component vertical = v.y > 0.01 ? k("up") : v.y < -0.01 ? k("down") : null;
        if (flat < 0.01) lines.add(vertical != null ? vertical : k("dir_none"));
        Font font = mc.font;
        int y = g.guiHeight() / 2 + 12, cx = g.guiWidth() / 2, w = 0;
        for (Component c : lines) w = Math.max(w, font.width(c));
        int arrowH = flat < 0.01 ? 0 : 22;
        g.fill(cx - w / 2 - 4, y - 3, cx + w / 2 + 4, y + lines.size() * 10 + arrowH + 1, 0x90000000);
        for (Component c : lines) {
            g.drawString(font, c, cx - font.width(c) / 2, y, 0xFFFFFFFF, false);
            y += 10;
        }
        if (arrowH > 0) {
            float yaw = (float) Math.toRadians(mc.player.getViewYRot(delta.getGameTimeDeltaPartialTick(true)));
            double fwd = v.x * -Math.sin(yaw) + v.z * Math.cos(yaw);
            double right = v.x * -Math.cos(yaw) + v.z * -Math.sin(yaw);
            float angle = (float) Math.toDegrees(Math.atan2(right, fwd));
            g.pose().pushPose();
            g.pose().translate(cx, y + 10, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
            g.pose().scale(2f, 2f, 1f);
            g.drawString(font, ARROW, -font.width(ARROW) / 2, -4, 0xFFFFD228, false);
            g.pose().popPose();
            if (vertical != null) g.drawString(font, vertical, cx + 14, y + 6, 0xFFFFD228, false);
        }
    }

    private static Vec3 flowVector(int flow) {
        Vec3 v = Vec3.ZERO;
        for (Direction d : Direction.values()) {
            Vec3 n = Vec3.atLowerCornerOf(d.getNormal());
            if ((flow & 1 << (d.ordinal() + 6)) != 0) v = v.add(n);
            if ((flow & 1 << d.ordinal()) != 0) v = v.subtract(n);
        }
        return v;
    }

    private static Component content(PipeProbePayloads.Info p) {
        Component what = switch (p.kind()) {
            case 0 -> p.fluid().isEmpty() ? k("empty") : k("fluid", p.fluid().getHoverName(), num(p.amount()));
            case 1 -> p.item().isEmpty() ? k("empty") : k("item", p.item().getHoverName(), p.amount());
            default -> p.amount() <= 0 ? k("empty") : k("energy", num(p.amount()));
        };
        return k("content", what);
    }

    private static Component rate(PipeProbePayloads.Info p) {
        return switch (p.kind()) {
            case 0 -> k("rate_fluid", perTick(p.moved()), num(p.capacity()));
            case 1 -> k("rate_item", num(p.moved()));
            default -> k("rate_energy", perTick(p.moved()), num(p.capacity()));
        };
    }

    private static String perTick(int per20) {
        return per20 > 0 && per20 < 200 ? String.format(Locale.ROOT, "%.1f", per20 / 20f) : num(per20 / 20);
    }

    private static String num(int v) {
        return Integer.toString(v);
    }

    private static MutableComponent k(String key, Object... args) {
        return Component.translatable("hud.nuclearsq.pipe." + key, args);
    }
}
