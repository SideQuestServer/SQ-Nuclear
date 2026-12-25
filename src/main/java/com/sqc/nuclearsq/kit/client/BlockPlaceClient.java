package com.sqc.nuclearsq.kit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.conveyor.Conveyor;
import com.sqc.nuclearsq.conveyor.ConveyorBlock;
import com.sqc.nuclearsq.kit.BlockPlacePayload;
import com.sqc.nuclearsq.kit.MachineKitItem;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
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
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class BlockPlaceClient {
    private BlockPlaceClient() {}

    private static ConveyorBlock block;
    private static BlockPos pos;
    private static Direction facing = Direction.NORTH;
    private static BlockState state;
    private static boolean anchored, armed = true;

    private static void reset() {
        block = null;
        pos = null;
        state = null;
        anchored = false;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static boolean open(Minecraft mc) {
        return mc.screen instanceof PlaceWheelScreen;
    }

    private static void aim(Minecraft mc) {
        pos = null;
        if (!(mc.player.pick(NuclearConfig.kitRange(), 1f, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        pos = MachineKitItem.target(mc.level, hit.getBlockPos(), hit.getDirection());
        BlockState s = block.getStateForPlacement(new BlockPlaceContext(mc.player, InteractionHand.MAIN_HAND, mc.player.getMainHandItem(), hit));
        facing = s == null ? mc.player.getDirection() : s.getValue(Conveyor.FACING);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean pressed = false;
        while (KitHologramClient.ANCHOR.consumeClick()) pressed = true;
        pressed &= armed;
        if (!PlaceWheelScreen.keyDown()) armed = true;
        if (mc.player == null || mc.level == null) return;
        ConveyorBlock now = BlockPlacePayload.block(mc.player.getMainHandItem());
        if (now != block) reset();
        block = now;
        boolean wheel = pressed && mc.screen == null;
        if (block != null && !anchored && (wheel || open(mc))) aim(mc);
        if (wheel) {
            PlaceTool tool = KitHologramClient.TOOL.ready() ? KitHologramClient.TOOL : TOOL;
            if (tool.ready()) {
                armed = false;
                mc.setScreen(new PlaceWheelScreen(tool));
            }
        }
        if (block == null || pos == null || !anchored && !open(mc)) {
            state = null;
            return;
        }
        if (anchored && mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > NuclearConfig.kitRange() * 2) {
            reset();
            mc.player.displayClientMessage(Component.translatable("message.nuclearsq.kit.dropped").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        state = BlockPlacePayload.state(mc.player, pos, facing);
        mc.player.displayClientMessage(state == null ? Component.translatable("message.nuclearsq.kit.blocked", 1).withStyle(ChatFormatting.RED)
                : !BlockPlacePayload.near(mc.player, pos) ? Component.translatable("message.nuclearsq.kit.too_far", NuclearConfig.kitRange()).withStyle(ChatFormatting.RED)
                : Component.translatable(anchored ? "message.nuclearsq.kit.anchored" : "message.nuclearsq.kit.ready", block.getName()).withStyle(ChatFormatting.AQUA), true);
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!anchored || pos == null || mc.player == null || mc.screen != null || BlockPlacePayload.block(mc.player.getMainHandItem()) != block) return;
        if (!event.isAttack() && !event.isUseItem()) return;
        event.setCanceled(true);
        event.setSwingHand(event.isUseItem());
        if (event.isUseItem()) {
            if (event.getHand() == InteractionHand.MAIN_HAND) TOOL.place();
            return;
        }
        reset();
        mc.player.displayClientMessage(Component.translatable("message.nuclearsq.kit.cancelled").withStyle(ChatFormatting.GRAY), true);
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!anchored || Minecraft.getInstance().screen != null || event.getScrollDeltaY() == 0) return;
        TOOL.rotate(event.getScrollDeltaY() > 0 ? 1 : 3);
        event.setCanceled(true);
    }

    static final PlaceTool TOOL = new PlaceTool() {
        @Override
        public boolean ready() {
            return block != null && pos != null;
        }

        @Override
        public boolean anchored() {
            return anchored;
        }

        @Override
        public boolean free() {
            return state != null && BlockPlacePayload.near(Minecraft.getInstance().player, pos);
        }

        @Override
        public Component name() {
            return block == null ? Component.empty() : block.getName();
        }

        @Override
        public void anchor(boolean on) {
            anchored = on;
            if (!on) Minecraft.getInstance().player.displayClientMessage(Component.translatable("message.nuclearsq.kit.released", name()).withStyle(ChatFormatting.AQUA), true);
        }

        @Override
        public void rotate(int steps) {
            anchored = true;
            facing = Direction.from2DDataValue(facing.get2DDataValue() + steps);
        }

        @Override
        public void move(Direction dir) {
            anchored = true;
            pos = pos.relative(dir);
        }

        @Override
        public void place() {
            PacketDistributor.sendToServer(new BlockPlacePayload(pos, facing));
        }
    };

    private record Ghost(VertexConsumer out, int alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            out.setColor(r, g, b, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || block == null || pos == null || !anchored && !open(mc)) return;
        BlockState s = state != null ? state : block.defaultBlockState().setValue(Conveyor.FACING, facing);
        boolean ok = TOOL.free();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        ps.pushPose();
        ps.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), new Ghost(buf.getBuffer(Sheets.translucentCullBlockSheet()), 170), s, mc.getBlockRenderer().getBlockModel(s),
                1f, ok ? 1f : 0.35f, ok ? 1f : 0.35f, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        buf.endBatch(Sheets.translucentCullBlockSheet());
        LevelRenderer.renderLineBox(ps, buf.getBuffer(RenderType.lines()), new AABB(BlockPos.ZERO).inflate(0.01), ok ? 0.3f : 1f, ok ? 0.8f : 0.25f, ok ? 1f : 0.25f, 1f);
        buf.endBatch(RenderType.lines());
        ps.popPose();
    }
}
