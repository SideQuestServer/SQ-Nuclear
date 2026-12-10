package com.sqc.nuclearsq.transport.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.transport.ConduitBlock;
import com.sqc.nuclearsq.transport.ConduitSide;
import com.sqc.nuclearsq.transport.WrenchItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ConduitOutline {
    private ConduitOutline() {}

    private static final int MAX = 256;
    private static final int REFRESH = 10;
    private static Level lastLevel;
    private static Set<BlockPos> net = Set.of();
    private static List<BlockPos> order = List.of();
    private static List<VoxelShape> shapes = List.of();
    private static BlockPos origin = BlockPos.ZERO;
    private static float[] edges = new float[0];
    private static long checked = Long.MIN_VALUE;

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !Screen.hasControlDown()) return;
        if (!(mc.player.getMainHandItem().getItem() instanceof WrenchItem) && !(mc.player.getOffhandItem().getItem() instanceof WrenchItem)) return;
        Level level = mc.level;
        BlockPos start = event.getTarget().getBlockPos();
        if (level == null || !(level.getBlockState(start).getBlock() instanceof ConduitBlock)) return;
        long now = level.getGameTime();
        if (level != lastLevel || !net.contains(start) || now - checked >= REFRESH || now < checked) {
            refresh(mc, level, start);
            checked = now;
        }
        if (net.size() < 2) return;
        Vec3 cam = event.getCamera().getPosition();
        float ox = (float) (origin.getX() - cam.x), oy = (float) (origin.getY() - cam.y), oz = (float) (origin.getZ() - cam.z);
        VertexConsumer vc = event.getMultiBufferSource().getBuffer(RenderType.lines());
        PoseStack.Pose pose = event.getPoseStack().last();
        float[] e = edges;
        for (int i = 0; i + 8 < e.length; i += 9) {
            vc.addVertex(pose, e[i] + ox, e[i + 1] + oy, e[i + 2] + oz).setColor(1, 1, 0, 0.4F).setNormal(pose, e[i + 6], e[i + 7], e[i + 8]);
            vc.addVertex(pose, e[i + 3] + ox, e[i + 4] + oy, e[i + 5] + oz).setColor(1, 1, 0, 0.4F).setNormal(pose, e[i + 6], e[i + 7], e[i + 8]);
        }
        event.setCanceled(true);
    }

    private static void refresh(Minecraft mc, Level level, BlockPos start) {
        CollisionContext ctx = mc.player == null ? CollisionContext.empty() : CollisionContext.of(mc.player);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        List<BlockPos> ord = new ArrayList<>();
        List<VoxelShape> shp = new ArrayList<>();
        seen.add(start.immutable());
        todo.add(start.immutable());
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            ord.add(p);
            shp.add(level.getBlockState(p).getShape(level, p, ctx));
            int conn = ConduitBlock.connOf(level, p);
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.size() >= MAX || ConduitSide.of(conn, d) == ConduitSide.NONE || seen.contains(n)) continue;
                if (!(level.getBlockState(n).getBlock() instanceof ConduitBlock) || ConduitBlock.sideAt(level, n, d.getOpposite()) == ConduitSide.NONE) continue;
                seen.add(n);
                todo.add(n);
            }
        }
        lastLevel = level;
        if (seen.equals(net) && sameShapes(ord, shp)) return;
        net = seen;
        order = ord;
        shapes = shp;
        origin = start.immutable();
        List<float[]> out = new ArrayList<>();
        for (int k = 0; k < ord.size(); k++) {
            BlockPos p = ord.get(k);
            float bx = p.getX() - origin.getX(), by = p.getY() - origin.getY(), bz = p.getZ() - origin.getZ();
            shp.get(k).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                float dx = (float) (x2 - x1), dy = (float) (y2 - y1), dz = (float) (z2 - z1);
                float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
                if (len <= 0) return;
                out.add(new float[] {(float) x1 + bx, (float) y1 + by, (float) z1 + bz, (float) x2 + bx, (float) y2 + by, (float) z2 + bz, dx / len, dy / len, dz / len});
            });
        }
        float[] e = new float[out.size() * 9];
        for (int i = 0; i < out.size(); i++) System.arraycopy(out.get(i), 0, e, i * 9, 9);
        edges = e;
    }

    private static boolean sameShapes(List<BlockPos> ord, List<VoxelShape> shp) {
        if (ord.size() != order.size()) return false;
        java.util.Map<BlockPos, VoxelShape> old = new java.util.HashMap<>();
        for (int i = 0; i < order.size(); i++) old.put(order.get(i), shapes.get(i));
        for (int i = 0; i < ord.size(); i++) if (old.get(ord.get(i)) != shp.get(i)) return false;
        return true;
    }
}
