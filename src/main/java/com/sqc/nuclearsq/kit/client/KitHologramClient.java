package com.sqc.nuclearsq.kit.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitPlacePayload;
import com.sqc.nuclearsq.kit.MachineKitItem;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.client.BigMachineRenderer;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;
import com.sqc.nuclearsq.turbine.client.TurbineRenderer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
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
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class KitHologramClient {
    private KitHologramClient() {}

    static final int MAX_FACES = 6000;
    private static final int MAX_BLOCKED = 1500;
    private static final int CHECK_TICKS = 5;

    private static final RenderType GHOST = RenderType.create("nuclearsq_kit_hologram", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1 << 16, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    record Shape(int[] cells, int[] faces, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    private static final Map<String, Shape> SHAPES = new HashMap<>();

    private static MachineKits.Placement current;
    private static Shape shape;
    private static List<BlockPos> blocked = List.of();
    private static Set<BlockPos> blockedSet = Set.of();
    private static int age, windGap;
    private static boolean dirty;
    private static boolean anchored;
    private static BlockPos target;
    private static int rot;
    private static BlockEntity preview;
    private static MachineKits.Placement previewFor;
    private static final Set<String> BROKEN = new HashSet<>();

    public static final KeyMapping ANCHOR = new KeyMapping("key.nuclearsq.kit_anchor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.nuclearsq");

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(ANCHOR);
    }

    private static void reset() {
        current = null;
        anchored = false;
        target = null;
        preview = null;
        previewFor = null;
        blocked = List.of();
        blockedSet = Set.of();
        windGap = 0;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
        BROKEN.clear();
    }

    private static boolean offhand(Minecraft mc) {
        return !(mc.player.getMainHandItem().getItem() instanceof MachineKitItem);
    }

    private static double distance(Minecraft mc) {
        BlockPos a = current.anchor();
        return MachineKits.distance(a.getX() + shape.minX(), a.getY() + shape.minY(), a.getZ() + shape.minZ(),
                a.getX() + shape.maxX() + 1, a.getY() + shape.maxY() + 1, a.getZ() + shape.maxZ() + 1, mc.player.getEyePosition());
    }

    private static MachineKitItem held(Minecraft mc) {
        if (mc.player == null) return null;
        ItemStack s = mc.player.getMainHandItem();
        if (s.getItem() instanceof MachineKitItem k) return k;
        return mc.player.getOffhandItem().getItem() instanceof MachineKitItem k ? k : null;
    }

    static Shape shape(MachineKits.Def def, int rot) {
        return SHAPES.computeIfAbsent(def.id() + "/" + rot, k -> build(new MachineKits.Placement(def, BlockPos.ZERO, rot).footprint()));
    }

    static Shape build(List<BlockPos> all) {
        Set<BlockPos> set = new HashSet<>(all);
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        int[] cells = new int[all.size() * 3];
        List<int[]> faces = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            BlockPos p = all.get(i);
            cells[i * 3] = p.getX();
            cells[i * 3 + 1] = p.getY();
            cells[i * 3 + 2] = p.getZ();
            for (Direction d : Direction.values()) {
                if (!set.contains(p.relative(d))) faces.add(new int[] {p.getX(), p.getY(), p.getZ(), d.ordinal()});
            }
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        int step = Math.max(1, (faces.size() + MAX_FACES - 1) / MAX_FACES);
        List<int[]> keep = faces;
        while (step > 1 && (keep = thin(faces, step, y0, y1)).size() > MAX_FACES) step++;
        int[] flat = new int[keep.size() * 4];
        for (int i = 0; i < keep.size(); i++) System.arraycopy(keep.get(i), 0, flat, i * 4, 4);
        return new Shape(cells, flat, x0, y0, z0, x1, y1, z1);
    }

    private static List<int[]> thin(List<int[]> faces, int step, int y0, int y1) {
        List<int[]> out = new ArrayList<>();
        for (int[] f : faces) {
            int y = f[1];
            boolean layer = (y - y0) % step == 0 || y == y1;
            boolean side = f[3] >= 2;
            if (layer && (side || y == y0 && f[3] == 0 || y == y1 && f[3] == 1)) out.add(f);
        }
        return out;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        MachineKitItem kit = held(mc);
        if (kit == null || mc.level == null || kit.def() == null) {
            if (current != null || anchored) reset();
            return;
        }
        int range = NuclearConfig.kitRange();
        if (anchored && current != null && current.def() != kit.def()) reset();
        if (!anchored) {
            if (!(mc.player.pick(range, 1f, false) instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) {
                current = null;
                preview = null;
                previewFor = null;
                return;
            }
            target = MachineKitItem.target(mc.level, bhr.getBlockPos(), bhr.getDirection());
            rot = MultiblockStructure.rotFor(mc.player.getDirection());
        }
        MachineKits.Placement pl = MachineKits.placement(mc.level, kit.def(), target, rot);
        if (current == null || current.def() != pl.def() || !current.anchor().equals(pl.anchor()) || current.rot() != pl.rot()) {
            current = pl;
            shape = shape(pl.def(), pl.rot());
            dirty = true;
        }
        Component name = new ItemStack(kit).getHoverName();
        double dist = distance(mc);
        if (anchored && dist > range * 2) {
            reset();
            mc.player.displayClientMessage(Component.translatable("message.nuclearsq.kit.dropped").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (++age >= CHECK_TICKS || dirty && age >= 2) {
            age = 0;
            dirty = false;
            List<BlockPos> b = new ArrayList<>();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            int[] c = shape.cells();
            BlockPos a = pl.anchor();
            for (int i = 0; i < c.length; i += 3) {
                m.set(a.getX() + c[i], a.getY() + c[i + 1], a.getZ() + c[i + 2]);
                if (!MachineKits.free(mc.level, m)) b.add(m.immutable());
            }
            blocked = b;
            blockedSet = new HashSet<>(b);
            windGap = MachineKits.windGap(mc.level, pl);
        }
        mc.player.displayClientMessage(!blocked.isEmpty()
                ? Component.translatable("message.nuclearsq.kit.blocked", blocked.size()).withStyle(ChatFormatting.RED)
                : windGap > 0 ? Component.translatable("message.nuclearsq.kit.wind_gap", windGap).withStyle(ChatFormatting.RED)
                : dist > range ? Component.translatable("message.nuclearsq.kit.too_far", range).withStyle(ChatFormatting.RED)
                : anchored ? Component.translatable("message.nuclearsq.kit.anchored", name).withStyle(ChatFormatting.AQUA)
                : Component.translatable("message.nuclearsq.kit.ready", name).withStyle(ChatFormatting.AQUA), true);
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (current == null || mc.player == null || mc.screen != null || held(mc) == null) return;
        boolean off = offhand(mc);
        if (event.getHand() != (off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)) return;
        if (event.isAttack()) {
            if (!anchored) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            reset();
            mc.player.displayClientMessage(Component.translatable("message.nuclearsq.kit.cancelled").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!event.isUseItem()) return;
        boolean near = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK;
        if (!anchored && near) return;
        event.setCanceled(true);
        event.setSwingHand(true);
        send(mc);
    }

    private static boolean fits(Minecraft mc) {
        return blocked.isEmpty() && windGap == 0 && distance(mc) <= NuclearConfig.kitRange();
    }

    private static void send(Minecraft mc) {
        PacketDistributor.sendToServer(new KitPlacePayload(offhand(mc), target, rot));
        if (anchored && fits(mc)) reset();
    }

    static final PlaceTool TOOL = new PlaceTool() {
        @Override
        public boolean ready() {
            return current != null && held(Minecraft.getInstance()) != null;
        }

        @Override
        public boolean anchored() {
            return anchored;
        }

        @Override
        public boolean free() {
            return ready() && fits(Minecraft.getInstance());
        }

        @Override
        public Component name() {
            MachineKitItem kit = held(Minecraft.getInstance());
            return kit == null ? Component.empty() : new ItemStack(kit).getHoverName();
        }

        @Override
        public void anchor(boolean on) {
            anchored = on;
            Minecraft.getInstance().player.displayClientMessage(Component.translatable(on ? "message.nuclearsq.kit.anchored" : "message.nuclearsq.kit.released", name())
                    .withStyle(ChatFormatting.AQUA), true);
        }

        @Override
        public void rotate(int steps) {
            anchored = true;
            rot = rot + steps & 3;
        }

        @Override
        public void move(Direction dir) {
            anchored = true;
            target = target.relative(dir);
        }

        @Override
        public void place() {
            send(Minecraft.getInstance());
        }
    };

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!anchored || current == null || mc.screen != null || held(mc) == null || event.getScrollDeltaY() == 0) return;
        rot = (rot + (event.getScrollDeltaY() > 0 ? 1 : 3)) & 3;
        event.setCanceled(true);
    }

    private static BlockEntity preview(Minecraft mc, MachineKits.Placement pl) {
        if (pl.equals(previewFor)) return preview;
        previewFor = pl;
        preview = null;
        if (BROKEN.contains(pl.def().id())) return null;
        Block b = pl.def().controller();
        if (!(b instanceof EntityBlock eb)) return null;
        BlockEntity be = eb.newBlockEntity(pl.anchor(), b.defaultBlockState());
        if (be == null) return null;
        CompoundTag geo = new CompoundTag();
        geo.putBoolean("formed", true);
        geo.putInt("rot", pl.rot());
        CompoundTag tag = new CompoundTag();
        tag.put("geo", geo);
        try {
            be.loadCustomOnly(tag, mc.level.registryAccess());
        } catch (RuntimeException e) {
            BROKEN.add(pl.def().id());
            return null;
        }
        be.setLevel(mc.level);
        preview = be;
        return be;
    }

    private static void drawModel(Minecraft mc, PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, boolean ok) {
        BlockEntity be = preview(mc, current);
        if (be == null) return;
        if (be instanceof BigMachineBlockEntity b && mc.player != null) {
            var kit = mc.player.getMainHandItem().getItem() instanceof MachineKitItem ? mc.player.getMainHandItem() : mc.player.getOffhandItem();
            b.previewBands(kit.get(net.minecraft.core.component.DataComponents.BASE_COLOR));
        }
        int color = ok ? 0x80FFFFFF : 0x80FF5050;
        ps.pushPose();
        ps.translate(be.getBlockPos().getX() - cam.x, be.getBlockPos().getY() - cam.y, be.getBlockPos().getZ() - cam.z);
        try {
            var r = mc.getBlockEntityRenderDispatcher().getRenderer(be);
            if ((Object) r instanceof BigMachineRenderer bm && be instanceof BigMachineBlockEntity b) bm.renderPreview(b, ps, buf, color);
            else if ((Object) r instanceof TurbineRenderer tr && be instanceof TurbineControllerBlockEntity t) tr.renderPreview(t, ps, buf, color);
            buf.endBatch();
        } catch (RuntimeException e) {
            BROKEN.add(current.def().id());
            preview = null;
        } finally {
            ps.popPose();
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || current == null || shape == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (held(mc) == null) return;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        BlockPos a = current.anchor();
        boolean ok = blocked.isEmpty() && windGap == 0;
        drawModel(mc, ps, buf, cam, ok);
        ps.pushPose();
        ps.translate(a.getX() - cam.x, a.getY() - cam.y, a.getZ() - cam.z);
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(GHOST);
        int[] f = shape.faces();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < f.length; i += 4) {
            if (!ok && blockedSet.contains(at.set(a.getX() + f[i], a.getY() + f[i + 1], a.getZ() + f[i + 2]))) continue;
            BlockFaces.face(vc, m, f[i], f[i + 1], f[i + 2], f[i + 3], 64, 179, 255, 41);
        }
        int n = 0;
        for (BlockPos p : blocked) {
            if (n++ >= MAX_BLOCKED) break;
            for (int d = 0; d < 6; d++) BlockFaces.face(vc, m, p.getX() - a.getX(), p.getY() - a.getY(), p.getZ() - a.getZ(), d, 255, 51, 51, 102);
        }
        buf.endBatch(GHOST);
        VertexConsumer lines = buf.getBuffer(RenderType.lines());
        float r = ok ? 0.3f : 1f, g = ok ? 0.8f : 0.25f, b = ok ? 1f : 0.25f;
        LevelRenderer.renderLineBox(ps, lines, new AABB(shape.minX(), shape.minY(), shape.minZ(),
                shape.maxX() + 1, shape.maxY() + 1, shape.maxZ() + 1).inflate(0.01), r, g, b, 1f);
        n = 0;
        for (BlockPos p : blocked) {
            if (n++ >= MAX_BLOCKED) break;
            LevelRenderer.renderLineBox(ps, lines, new AABB(p.subtract(a)).deflate(0.02), 1f, 0.2f, 0.2f, 1f);
        }
        ps.popPose();
        buf.endBatch(RenderType.lines());
    }
}
