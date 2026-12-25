package com.sqc.nuclearsq.tool.client;

import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.client.VeinMinerClient;
import com.sqc.nuclearsq.nanobot.NanoGadget;
import com.sqc.nuclearsq.tool.BuildingInfo;
import com.sqc.nuclearsq.tool.BuildingTemplatePayload;
import com.sqc.nuclearsq.tool.BuildingToolItem;
import com.sqc.nuclearsq.tool.BuildingToolPayload;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class BuildingToolPreview {
    private BuildingToolPreview() {}


    private record BuildKey(BlockPos pos, Direction face, BuildingToolItem.Settings settings, Direction look, int y, long time) {}

    private record PasteKey(UUID id, int rot, boolean mirror) {}

    private static final Map<UUID, BuildingTemplatePayload> TEMPLATES = new HashMap<>();
    private static final Set<UUID> ASKED = new HashSet<>();
    private static BuildKey buildKey;
    private static List<BlockPos> buildTargets = List.of();
    private static BlockState blockState;
    private static BuildingGhost blockGhost;
    private static PasteKey pasteKey;
    private static BuildingGhost pasteGhost;
    private static BlockPos hiddenAt;
    private static long hiddenTime;
    private static BitSet hidden;

    public static void template(BuildingTemplatePayload payload) {
        if (TEMPLATES.size() >= 4) {
            TEMPLATES.clear();
            ASKED.clear();
        }
        TEMPLATES.put(payload.id(), payload);
        pasteKey = null;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TEMPLATES.clear();
        ASKED.clear();
        buildKey = null;
        buildTargets = List.of();
        blockState = null;
        blockGhost = null;
        pasteKey = null;
        pasteGhost = null;
        hiddenAt = null;
        hidden = null;
    }

    public static final KeyMapping WHEEL = new KeyMapping("key.nuclearsq.building_wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.nuclearsq");

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(WHEEL);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (WHEEL.consumeClick()) if (mc.screen == null && !tool(mc).isEmpty()) mc.setScreen(new BuildingWheelScreen());
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ItemStack stack = tool(mc);
        if (mc.screen != null || stack.isEmpty() || !VeinMinerClient.VEIN_MINE.isDown() || event.getScrollDeltaY() == 0) return;
        BuildingToolItem.Settings s = BuildingToolItem.fit(mc.player, BuildingToolItem.settings(stack));
        if (s.mode() == BuildingToolItem.COPY || s.mode() == BuildingToolItem.PASTE) return;
        BuildingWheelScreen.resize(s, event.getScrollDeltaY() > 0 ? 1 : -1);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || !Screen.hasAltDown() || event.getHand() != InteractionHand.MAIN_HAND || mc.player == null
                || !(mc.player.getMainHandItem().getItem() instanceof BuildingToolItem)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        BlockPos at = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getBlockPos() : null;
        if (at == null && mc.player.getOffhandItem().isEmpty()) return;
        PacketDistributor.sendToServer(new BuildingToolPayload(BuildingToolPayload.PICK, at != null ? at : mc.player.blockPosition(), BlockPos.ZERO));
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide && event.getEntity().isShiftKeyDown() && event.getItemStack().getItem() instanceof BuildingToolItem) {
            Minecraft.getInstance().setScreen(new BuildingWheelScreen());
        }
    }

    private static ItemStack tool(Minecraft mc) {
        if (mc.player == null) return ItemStack.EMPTY;
        ItemStack s = mc.player.getMainHandItem();
        if (s.getItem() instanceof BuildingToolItem) return s;
        s = mc.player.getOffhandItem();
        return s.getItem() instanceof BuildingToolItem ? s : ItemStack.EMPTY;
    }

    private static AABB box(BlockPos a, BlockPos b, Vec3 cam) {
        return new AABB(Vec3.atLowerCornerOf(BlockPos.min(a, b)), Vec3.atLowerCornerOf(BlockPos.max(a, b).offset(1, 1, 1))).move(-cam.x, -cam.y, -cam.z);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ItemStack stack = tool(mc);
        if (stack.isEmpty() || mc.level == null) return;
        Vec3 cam = event.getCamera().getPosition();
        BlockHitResult hit = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h : null;
        BuildingToolItem.Settings s = BuildingToolItem.fit(mc.player, BuildingToolItem.settings(stack));
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        switch (s.mode()) {
            case BuildingToolItem.BUILD -> {
                if (hit != null) build(mc, ps, buf, cam, s, hit);
            }
            case BuildingToolItem.ERASE, BuildingToolItem.REPLACE -> {
                if (hit != null) erase(mc, ps, buf, cam, s, hit);
            }
            case BuildingToolItem.COPY -> {
                copy(ps, buf, cam, BuildingToolItem.corner(stack), BuildingToolItem.corner2(stack), hit == null ? null : hit.getBlockPos());
            }
            default -> {
                BlockPos anchor = BuildingToolItem.anchor(stack);
                if (anchor == null && hit != null) anchor = hit.getBlockPos().relative(hit.getDirection());
                if (anchor != null) paste(mc, ps, buf, cam, stack, s, anchor);
            }
        }
        buf.endBatch(Sheets.translucentCullBlockSheet());
        buf.endBatch(RenderType.lines());
    }

    private static void build(Minecraft mc, PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, BuildingToolItem.Settings s, BlockHitResult hit) {
        BuildingToolItem.Area area = BuildingToolItem.buildArea(hit.getBlockPos(), hit.getDirection(), s);
        boolean surface = s.kind() == BuildingToolItem.SURFACE;
        if (!surface || (long) area.w() * area.h() <= NuclearClientConfig.buildingPreview()) {
            BuildKey key = new BuildKey(hit.getBlockPos(), hit.getDirection(), s, mc.player.getDirection(), mc.player.blockPosition().getY(), mc.level.getGameTime() / 5);
            if (!key.equals(buildKey)) {
                buildKey = key;
                buildTargets = BuildingToolItem.buildTargets(mc.level, mc.player, hit.getBlockPos(), hit.getDirection(), s, NuclearClientConfig.buildingPreview());
            }
            BlockState state = BuildingToolItem.buildState(mc.level, hit.getBlockPos(), s);
            if (BuildingToolItem.buildable(state)) {
                if (state != blockState) {
                    blockState = state;
                    blockGhost = BuildingGhost.of(Map.of(BlockPos.ZERO, state));
                }
                int have = mc.player.getAbilities().instabuild ? Integer.MAX_VALUE
                        : Math.min(BuildingToolItem.affordable(mc.player), BuildingToolItem.count(mc.player.getInventory(), BuildingToolItem.item(state)) / BuildingToolItem.cost(state));
                for (int i = 0; i < buildTargets.size(); i++) {
                    BlockPos p = buildTargets.get(i);
                    if (i >= have) LevelRenderer.renderLineBox(ps, buf.getBuffer(RenderType.lines()), box(p, p, cam).deflate(0.05), 1f, 0.3f, 0.25f, 1f);
                    else if (blockGhost != null) blockGhost.draw(ps, buf.getBuffer(Sheets.translucentCullBlockSheet()), cam, p, null);
                }
            }
        }
        if (surface) LevelRenderer.renderLineBox(ps, buf.getBuffer(RenderType.lines()), box(area.min(), area.max(), cam).inflate(0.02), 1f, 0.85f, 0.3f, 1f);
    }

    private static void erase(Minecraft mc, PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, BuildingToolItem.Settings s, BlockHitResult hit) {
        BuildingToolItem.Area area = BuildingToolItem.eraseArea(hit.getBlockPos(), hit.getDirection(), s);
        boolean surface = s.kind() == BuildingToolItem.SURFACE;
        VertexConsumer lines = buf.getBuffer(RenderType.lines());
        if (!surface || (long) area.w() * area.h() <= NuclearClientConfig.buildingPreview()) {
            BuildKey key = new BuildKey(hit.getBlockPos(), hit.getDirection(), s, mc.player.getDirection(), mc.player.blockPosition().getY(), mc.level.getGameTime() / 5);
            if (!key.equals(buildKey)) {
                buildKey = key;
                buildTargets = s.mode() == BuildingToolItem.REPLACE
                        ? BuildingToolItem.replaceTargets(mc.level, mc.player, hit.getBlockPos(), hit.getDirection(), s, NuclearClientConfig.buildingPreview())
                        : BuildingToolItem.eraseTargets(mc.level, mc.player, hit.getBlockPos(), hit.getDirection(), s, NuclearClientConfig.buildingPreview());
            }
            float g = s.mode() == BuildingToolItem.REPLACE ? 0.85f : 0.3f;
            for (BlockPos p : buildTargets) LevelRenderer.renderLineBox(ps, lines, box(p, p, cam).inflate(0.02), 1f, g, 0.25f, 1f);
        }
        if (surface) LevelRenderer.renderLineBox(ps, lines, box(area.min(), area.max(), cam).inflate(0.04), 1f, 0.3f, 0.25f, 1f);
    }

    private static void copy(PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, @Nullable BlockPos a, @Nullable BlockPos b, @Nullable BlockPos look) {
        BlockPos from = a != null ? a : b != null ? b : look, to = b != null ? b : a != null && look == null ? a : look;
        if (from == null || to == null) return;
        VertexConsumer lines = buf.getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(ps, lines, box(from, to, cam).inflate(0.02), 0.35f, 0.95f, 0.9f, 1f);
        if (a != null) LevelRenderer.renderLineBox(ps, lines, box(a, a, cam).inflate(0.04), 0.3f, 1f, 0.35f, 1f);
        if (b != null) LevelRenderer.renderLineBox(ps, lines, box(b, b, cam).inflate(0.04), 1f, 0.3f, 0.25f, 1f);
    }

    private static void paste(Minecraft mc, PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, ItemStack stack, BuildingToolItem.Settings s, BlockPos anchor) {
        BuildingInfo t = BuildingToolItem.info(stack);
        if (t == null) {
            LevelRenderer.renderLineBox(ps, buf.getBuffer(RenderType.lines()), box(anchor, anchor, cam).inflate(0.02), 1f, 0.4f, 0.3f, 1f);
            return;
        }
        BuildingGhost ghost = ghost(t, s);
        if (ghost != null) {
            long time = mc.level.getGameTime() / 10;
            if (hidden == null || !anchor.equals(hiddenAt) || time != hiddenTime) {
                hiddenAt = anchor;
                hiddenTime = time;
                hidden = new BitSet(ghost.rel.length);
                for (int i = 0; i < ghost.rel.length; i++) hidden.set(i, !mc.level.getBlockState(anchor.offset(ghost.rel[i])).canBeReplaced());
            }
            ghost.draw(ps, buf.getBuffer(Sheets.translucentCullBlockSheet()), cam, anchor, hidden);
        }
        BlockPos a = BuildingToolItem.pastePos(anchor, s, BlockPos.ZERO);
        BlockPos b = BuildingToolItem.pastePos(anchor, s, new BlockPos(t.sx() - 1, t.sy() - 1, t.sz() - 1));
        VertexConsumer lines = buf.getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(ps, lines, box(a, b, cam).inflate(0.02), 0.4f, 1f, 0.5f, 1f);
        LevelRenderer.renderLineBox(ps, lines, box(a, a, cam).deflate(0.1), 1f, 0.85f, 0.3f, 1f);
    }

    @Nullable
    private static BuildingGhost ghost(BuildingInfo t, BuildingToolItem.Settings s) {
        if (t.count() > BuildingToolPayload.SYNC_MAX) return null;
        BuildingTemplatePayload p = TEMPLATES.get(t.id());
        if (p == null) {
            if (ASKED.add(t.id())) PacketDistributor.sendToServer(new BuildingToolPayload(BuildingToolPayload.TEMPLATE, BlockPos.ZERO, BlockPos.ZERO));
            return null;
        }
        PasteKey key = new PasteKey(t.id(), s.rot(), s.mirror());
        if (!key.equals(pasteKey)) {
            pasteKey = key;
            hidden = null;
            Map<BlockPos, BlockState> blocks = new HashMap<>();
            for (int k = 0; k < p.at().length; k++) {
                int i = p.at()[k];
                BlockPos rel = new BlockPos(i % p.sx(), i / (p.sx() * p.sz()), i / p.sx() % p.sz());
                blocks.put(NanoGadget.transform(rel, s.rot(), s.mirror()), NanoGadget.transform(p.palette().get(p.idx()[k]), s.rot(), s.mirror()));
            }
            pasteGhost = BuildingGhost.of(blocks);
        }
        return pasteGhost;
    }
}
